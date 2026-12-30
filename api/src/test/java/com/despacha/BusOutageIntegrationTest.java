package com.despacha;

import static org.awaitility.Awaitility.await;
import static org.junit.jupiter.api.Assertions.assertEquals;

import com.despacha.application.port.in.CreateOrder;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;
import software.amazon.awssdk.services.sqs.SqsClient;
import tools.jackson.databind.json.JsonMapper;

/** Prueba de fallos: con el bus caído se siguen aceptando pedidos y ningún evento se pierde. */
@Testcontainers
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
// Intervalo corto: aquí es el programador quien debe reintentar, sin ayuda de la prueba.
@SpringBootTest(properties = {"despacha.events.delay=200ms", "despacha.api-key=test-key"})
// El contexto se cierra al terminar para que el programador no siga buscando un bus que ya no existe.
@DirtiesContext
class BusOutageIntegrationTest {

    private static final UUID PRODUCT = UUID.fromString("0b6f7c2a-1d34-4f7e-8b2a-9c5d3e1f6a70");

    @Container
    static final GenericContainer<?> ELASTICMQ =
            new GenericContainer<>("softwaremill/elasticmq-native:1.7.1")
                    .withCopyFileToContainer(
                            MountableFile.forHostPath("../infra/local/elasticmq.conf"),
                            "/opt/elasticmq.conf")
                    .withExposedPorts(9324);

    @DynamicPropertySource
    static void events(DynamicPropertyRegistry registry) {
        registry.add("despacha.events.endpoint", () -> URI.create(
                "http://" + ELASTICMQ.getHost() + ":" + ELASTICMQ.getMappedPort(9324)).toString());
    }

    @Autowired
    CreateOrder createOrder;
    @Autowired
    SqsClient sqs;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    JsonMapper json;

    // Pausar congela el contenedor sin cambiar su puerto: las llamadas se quedan sin respuesta.
    private static void pauseBus() {
        ELASTICMQ.getDockerClient().pauseContainerCmd(ELASTICMQ.getContainerId()).exec();
    }

    private static void resumeBus() {
        ELASTICMQ.getDockerClient().unpauseContainerCmd(ELASTICMQ.getContainerId()).exec();
    }

    private String createOrder() {
        var command = new CreateOrder.Command(
                UUID.randomUUID().toString(), "cliente@example.com",
                List.of(new CreateOrder.Line(PRODUCT, 1)));
        return createOrder.create(command).order().id().toString();
    }

    private int pending() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM outbox WHERE published_at IS NULL", Integer.class);
    }

    private List<String> receivedOrderIds(String queue, int expected) {
        var url = sqs.getQueueUrl(r -> r.queueName(queue)).queueUrl();
        var ids = new ArrayList<String>();
        await().atMost(Duration.ofSeconds(20)).until(() -> {
            sqs.receiveMessage(r -> r.queueUrl(url).waitTimeSeconds(1).maxNumberOfMessages(10))
                    .messages()
                    .forEach(m -> {
                        ids.add(json.readTree(m.body()).get("data").get("orderId").asString());
                        sqs.deleteMessage(d -> d.queueUrl(url).receiptHandle(m.receiptHandle()));
                    });
            return ids.size() >= expected;
        });
        return ids;
    }

    @Test
    void eventsWaitInTheOutboxUntilTheBusComesBack(CapturedOutput output) {
        var orders = new ArrayList<String>();
        pauseBus();
        try {
            for (int i = 0; i < 3; i++) {
                orders.add(createOrder());
            }
            // Sin esta espera la prueba pasaría aunque nadie hubiera intentado publicar.
            await().atMost(Duration.ofSeconds(30))
                    .until(() -> output.getAll().contains("No se pudo publicar"));
            assertEquals(3, pending());
        } finally {
            resumeBus();
        }

        await().atMost(Duration.ofSeconds(30)).until(() -> pending() == 0);

        for (var queue : List.of("notifications", "audit")) {
            var received = receivedOrderIds(queue, orders.size());
            assertEquals(orders.stream().sorted().toList(), received.stream().sorted().toList(), queue);
        }
    }
}
