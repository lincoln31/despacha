package com.despacha.application.service;

import com.despacha.application.port.in.PublishPendingEvents;
import com.despacha.application.port.out.EventPublisher;
import com.despacha.application.port.out.OutboxRepository;
import java.time.Clock;
import org.springframework.transaction.annotation.Transactional;

public class PublishPendingEventsService implements PublishPendingEvents {

    private final OutboxRepository outbox;
    private final EventPublisher publisher;
    private final Clock clock;

    public PublishPendingEventsService(OutboxRepository outbox, EventPublisher publisher, Clock clock) {
        this.outbox = outbox;
        this.publisher = publisher;
        this.clock = clock;
    }

    @Override
    @Transactional
    public Result publish(int limit) {
        int published = 0;
        for (var event : outbox.lockPending(limit)) {
            try {
                publisher.publish(event);
            } catch (RuntimeException e) {
                // Se detiene aquí: lo ya publicado queda marcado y el resto se reintenta después.
                return new Result(published, e);
            }
            outbox.markPublished(event.eventId(), clock.instant());
            published++;
        }
        return new Result(published, null);
    }
}
