package com.despacha.infrastructure.in.messaging;

import com.despacha.application.port.in.ConfirmOrder;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import software.amazon.awssdk.services.sqs.SqsClient;
import software.amazon.awssdk.services.sqs.model.Message;
import tools.jackson.databind.json.JsonMapper;

/**
 * Lee api-results. Un mensaje solo se borra si se procesó; si no, SQS lo vuelve a entregar y, tras
 * varios intentos, lo pasa a la dead-letter queue.
 */
public class ApiResultsListener {

    private static final Logger log = LoggerFactory.getLogger(ApiResultsListener.class);
    private static final String QUEUE = "api-results";

    private final SqsClient sqs;
    private final ConfirmOrder confirmOrder;
    private final JsonMapper json;

    public ApiResultsListener(SqsClient sqs, ConfirmOrder confirmOrder, JsonMapper json) {
        this.sqs = sqs;
        this.confirmOrder = confirmOrder;
        this.json = json;
    }

    @Scheduled(
            initialDelayString = "${despacha.events.delay:1s}",
            fixedDelayString = "${despacha.events.delay:1s}")
    public void poll() {
        try {
            var url = sqs.getQueueUrl(r -> r.queueName(QUEUE)).queueUrl();
            // La espera debe ser menor que el tiempo máximo por llamada del cliente.
            var messages = sqs.receiveMessage(r -> r.queueUrl(url)
                    .waitTimeSeconds(3)
                    .maxNumberOfMessages(10)).messages();
            messages.forEach(m -> process(url, m));
        } catch (RuntimeException e) {
            log.warn("No se pudo leer {}, se reintentará: {}", QUEUE, e.toString());
        }
    }

    private void process(String url, Message message) {
        try {
            var event = json.readTree(message.body());
            var type = event.path("type").asString("");
            var version = event.path("version").asInt(0);
            if (!type.equals("notification.sent") || version != 1) {
                throw new IllegalArgumentException("Evento no soportado: " + type + " v" + version);
            }
            var orderId = UUID.fromString(event.path("data").path("orderId").asString(""));
            confirmOrder.confirm(orderId);
            sqs.deleteMessage(r -> r.queueUrl(url).receiptHandle(message.receiptHandle()));
            log.info("Aviso enviado, pedido {} atendido", orderId);
        } catch (RuntimeException e) {
            log.error("Mensaje {} no procesado: {}", message.messageId(), e.toString());
        }
    }
}
