package com.despacha;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.in.GetOrder;
import com.despacha.domain.OrderStatus;
import com.despacha.infrastructure.in.messaging.ApiResultsListener;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.QueueAttributeName;

@Testcontainers
@Import(TestcontainersConfiguration.class)
@SpringBootTest(properties = {"despacha.events.delay=1h", "despacha.api-key=test-key"})
class ConfirmOrderIntegrationTest {

    private static final UUID PRODUCT = UUID.fromString("0b6f7c2a-1d34-4f7e-8b2a-9c5d3e1f6a70");
    private static final String EXAMPLE_ORDER = "c2a9e5f4-8b17-4d2c-a6e3-5f1b9d7c4e82";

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
    GetOrder getOrder;
    @Autowired
    ApiResultsListener listener;
    @Autowired
    SqsClient sqs;

    private String queueUrl() {
        return sqs.getQueueUrl(r -> r.queueName("api-results")).queueUrl();
    }

    private void send(String body) {
        var url = queueUrl();
        sqs.sendMessage(r -> r.queueUrl(url).messageBody(body));
    }

    // El mismo ejemplo que verifica el consumidor en Go, apuntando al pedido de la prueba.
    private String notificationSent(UUID orderId) throws IOException {
        return Files.readString(Path.of("../contracts/examples/notification.sent.json"))
                .replace(EXAMPLE_ORDER, orderId.toString());
    }

    /** Mensajes visibles y en curso: los que no se han borrado. */
    private int remaining() {
        var url = queueUrl();
        var attributes = sqs.getQueueAttributes(r -> r.queueUrl(url).attributeNames(
                QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES,
                QueueAttributeName.APPROXIMATE_NUMBER_OF_MESSAGES_NOT_VISIBLE)).attributes();
        return attributes.values().stream().mapToInt(Integer::parseInt).sum();
    }

    @Test
    void confirmsTheOrderAndKeepsOnlyTheMessagesItCannotProcess() throws IOException {
        var command = new CreateOrder.Command(
                UUID.randomUUID().toString(), "cliente@example.com",
                List.of(new CreateOrder.Line(PRODUCT, 1)));
        var id = createOrder.create(command).order().id();

        // Repetido a propósito: la segunda entrega no debe fallar.
        send(notificationSent(id));
        send(notificationSent(id));
        listener.poll();

        assertEquals(OrderStatus.CONFIRMED, getOrder.get(id).status());
        assertEquals(0, remaining());

        send(notificationSent(UUID.randomUUID()));
        send("no es json");
        listener.poll();

        assertEquals(2, remaining());
    }
}
