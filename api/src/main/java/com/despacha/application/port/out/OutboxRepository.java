package com.despacha.application.port.out;

import com.despacha.domain.DomainEvent;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface OutboxRepository {

    /** Evento guardado y todavía sin publicar. El payload es el JSON completo. */
    record PendingEvent(UUID eventId, String type, String payload) {
    }

    void add(DomainEvent event);

    /**
     * Toma los eventos pendientes más antiguos y los bloquea hasta que termine la transacción.
     * Los que ya estén bloqueados por otra transacción se omiten.
     */
    List<PendingEvent> lockPending(int limit);

    void markPublished(UUID eventId, Instant publishedAt);
}
