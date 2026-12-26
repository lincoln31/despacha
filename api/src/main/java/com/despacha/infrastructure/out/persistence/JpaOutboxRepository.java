package com.despacha.infrastructure.out.persistence;

import com.despacha.application.port.out.OutboxRepository;
import com.despacha.domain.DomainEvent;
import jakarta.persistence.EntityManager;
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
}
