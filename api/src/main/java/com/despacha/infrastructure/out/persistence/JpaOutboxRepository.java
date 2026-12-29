package com.despacha.infrastructure.out.persistence;

import com.despacha.application.port.out.OutboxRepository;
import com.despacha.domain.DomainEvent;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
class JpaOutboxRepository implements OutboxRepository {

    private final EntityManager entityManager;
    private final JsonMapper json;

    JpaOutboxRepository(EntityManager entityManager, JsonMapper json) {
        this.entityManager = entityManager;
        this.json = json;
    }

    @Override
    public void add(DomainEvent event) {
        var entity = new OutboxEntity();
        entity.eventId = event.eventId();
        entity.eventType = event.type();
        entity.payload = json.writeValueAsString(event);
        entity.createdAt = event.occurredAt();
        entityManager.persist(entity);
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<PendingEvent> lockPending(int limit) {
        // SKIP LOCKED: dos instancias de la API nunca toman el mismo evento.
        List<OutboxEntity> rows = entityManager.createNativeQuery("""
                        SELECT * FROM outbox WHERE published_at IS NULL
                        ORDER BY created_at, event_id LIMIT :limit FOR UPDATE SKIP LOCKED""",
                        OutboxEntity.class)
                .setParameter("limit", limit)
                .getResultList();
        return rows.stream().map(r -> new PendingEvent(r.eventId, r.eventType, r.payload)).toList();
    }

    @Override
    public void markPublished(UUID eventId, Instant publishedAt) {
        entityManager.find(OutboxEntity.class, eventId).publishedAt = publishedAt;
    }
}
