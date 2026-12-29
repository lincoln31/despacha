package com.despacha.infrastructure.in.scheduler;

import com.despacha.application.port.in.PublishPendingEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;

/** Revisa el outbox cada poco. Se activa en la configuración de mensajería. */
public class OutboxScheduler {

    private static final Logger log = LoggerFactory.getLogger(OutboxScheduler.class);
    private static final int BATCH = 20;

    private final PublishPendingEvents publishPendingEvents;

    public OutboxScheduler(PublishPendingEvents publishPendingEvents) {
        this.publishPendingEvents = publishPendingEvents;
    }

    @Scheduled(
            initialDelayString = "${despacha.events.delay:1s}",
            fixedDelayString = "${despacha.events.delay:1s}")
    public void publishPending() {
        var result = publishPendingEvents.publish(BATCH);
        if (result.published() > 0) {
            log.info("Eventos publicados: {}", result.published());
        }
        if (result.failure() != null) {
            log.warn("No se pudo publicar, se reintentará: {}", result.failure().toString());
        }
    }
}
