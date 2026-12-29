package com.despacha;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.in.PublishPendingEvents;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import tools.jackson.databind.json.JsonMapper;

@Testcontainers
@Import(TestcontainersConfiguration.class)
// El intervalo largo evita que el programador compita con las llamadas de la prueba.
@SpringBootTest(properties = {"despacha.events.delay=1h", "despacha.api-key=test-key"})
class OutboxPublishingIntegrationTest {

    private static final UUID PRODUCT = UUID.fromString("0b6f7c2a-1d34-4f7e-8b2a-9c5d3e1f6a70");

    // Usa la misma definición de colas que Docker Compose.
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
    PublishPendingEvents publishPendingEvents;
    @Autowired
    SqsClient sqs;
    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate transaction;
    @Autowired
    JsonMapper json;

    @BeforeEach
    void reset() {
        jdbc.update("DELETE FROM order_items");
        jdbc.update("DELETE FROM orders");
        jdbc.update("DELETE FROM outbox");
    }

    private UUID createOrder() {
        var command = new CreateOrder.Command(
                UUID.randomUUID().toString(), "cliente@example.com",
                List.of(new CreateOrder.Line(PRODUCT, 1)));
        return createOrder.create(command).order().id();
    }

    private List<Message> receive(String queue) {
        var url = sqs.getQueueUrl(r -> r.queueName(queue)).queueUrl();
        var messages = sqs.receiveMessage(r -> r.queueUrl(url).waitTimeSeconds(2)
                .maxNumberOfMessages(10)).messages();
        messages.forEach(m -> sqs.deleteMessage(r -> r.queueUrl(url).receiptHandle(m.receiptHandle())));
        return messages;
    }

    private int pending() {
        return jdbc.queryForObject(
                "SELECT count(*) FROM outbox WHERE published_at IS NULL", Integer.class);
    }

    @Test
    void publishesToEveryConsumerQueueOnce() {
        var orderId = createOrder();

        assertEquals(1, publishPendingEvents.publish(10).published());
        assertEquals(0, publishPendingEvents.publish(10).published());

        assertEquals(0, pending());
        for (var queue : List.of("notifications", "audit")) {
            var messages = receive(queue);
            assertEquals(1, messages.size(), queue);
            var event = json.readTree(messages.getFirst().body());
            assertEquals("order.created", event.get("type").asString());
            assertEquals(orderId.toString(), event.get("data").get("orderId").asString());
        }
    }

    @Test
    void skipsEventsLockedByAnotherPublisher() throws Exception {
        createOrder();
        createOrder();

        transaction.executeWithoutResult(status -> {
            // Esta transacción hace de otra instancia que ya tomó un evento.
            jdbc.queryForList("SELECT event_id FROM outbox ORDER BY created_at LIMIT 1 FOR UPDATE");
            var other = CompletableFuture.supplyAsync(() -> publishPendingEvents.publish(10));
            assertEquals(1, other.orTimeout(10, TimeUnit.SECONDS).join().published());
        });

        assertEquals(1, pending());
        receive("notifications");
        receive("audit");
    }
}
