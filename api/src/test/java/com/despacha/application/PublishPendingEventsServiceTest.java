package com.despacha.application;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.despacha.application.port.out.OutboxRepository;
import com.despacha.application.service.PublishPendingEventsService;
import com.despacha.domain.DomainEvent;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PublishPendingEventsServiceTest {

    private final List<OutboxRepository.PendingEvent> pending = new ArrayList<>(
            List.of(event(), event(), event()));
    private final List<UUID> marked = new ArrayList<>();

    private final OutboxRepository outbox = new OutboxRepository() {
        @Override
        public void add(DomainEvent event) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<PendingEvent> lockPending(int limit) {
            return pending.stream().limit(limit).toList();
        }

        @Override
        public void markPublished(UUID eventId, Instant publishedAt) {
            marked.add(eventId);
        }
    };

    private static OutboxRepository.PendingEvent event() {
        return new OutboxRepository.PendingEvent(UUID.randomUUID(), "order.created", "{}");
    }

    @Test
    void marksEveryPublishedEvent() {
        var result = new PublishPendingEventsService(outbox, e -> {
        }, Clock.systemUTC()).publish(10);

        assertEquals(3, result.published());
        assertNull(result.failure());
        assertEquals(pending.stream().map(OutboxRepository.PendingEvent::eventId).toList(), marked);
    }

    @Test
    void stopsAtTheFirstFailureAndKeepsTheRestPending() {
        var second = pending.get(1);
        var result = new PublishPendingEventsService(outbox, e -> {
            if (e.equals(second)) {
                throw new IllegalStateException("bus caído");
            }
        }, Clock.systemUTC()).publish(10);

        assertEquals(1, result.published());
        assertNotNull(result.failure());
        assertEquals(List.of(pending.get(0).eventId()), marked);
    }
}
