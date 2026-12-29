package com.despacha.infrastructure.out.messaging;

import com.despacha.application.port.out.EventPublisher;
import com.despacha.application.port.out.OutboxRepository.PendingEvent;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.services.sqs.SqsClient;

/**
 * Sustituto local del bus: copia cada evento a las colas que lo consumen, como harán las reglas de
 * EventBridge en AWS.
 */
public class SqsEventPublisher implements EventPublisher {

    private static final Map<String, List<String>> ROUTES =
            Map.of("order.created", List.of("notifications", "audit"));

    private final SqsClient sqs;

    public SqsEventPublisher(SqsClient sqs) {
        this.sqs = sqs;
    }

    @Override
    public void publish(PendingEvent event) {
        var queues = ROUTES.get(event.type());
        if (queues == null) {
            throw new IllegalStateException("No hay ruta para el evento " + event.type());
        }
        for (var queue : queues) {
            var url = sqs.getQueueUrl(r -> r.queueName(queue)).queueUrl();
            sqs.sendMessage(r -> r.queueUrl(url).messageBody(event.payload()));
        }
    }
}
