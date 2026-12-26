package com.despacha.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Sobre común de los eventos. Su forma se define en contracts/. */
public record DomainEvent(
        UUID eventId,
        String type,
        int version,
        Instant occurredAt,
        UUID correlationId,
        Object data) {

    public record Item(UUID productId, int quantity) {
    }

    public record OrderCreated(UUID orderId, String customerEmail, long total, List<Item> items) {
    }

    public static DomainEvent orderCreated(Order order) {
        var items = order.items().stream().map(i -> new Item(i.productId(), i.quantity())).toList();
        return new DomainEvent(
                UUID.randomUUID(),
                "order.created",
                1,
                order.createdAt(),
                order.id(),
                new OrderCreated(order.id(), order.customerEmail(), order.total(), items));
    }
}
