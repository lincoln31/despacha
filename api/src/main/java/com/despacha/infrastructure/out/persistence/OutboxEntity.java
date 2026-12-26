package com.despacha.infrastructure.out.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "outbox")
class OutboxEntity {

    @Id
    @Column(name = "event_id")
    UUID eventId;
    @Column(name = "event_type")
    String eventType;
    @JdbcTypeCode(SqlTypes.JSON)
    String payload;
    @Column(name = "created_at")
    Instant createdAt;
    @Column(name = "published_at")
    Instant publishedAt;
}
