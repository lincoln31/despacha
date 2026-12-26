package com.despacha.domain;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record Order(
        UUID id,
        String customerEmail,
        OrderStatus status,
        List<OrderItem> items,
        long total,
        Instant createdAt) {

    public static Order pending(UUID id, String customerEmail, List<OrderItem> items, Instant now) {
        if (items.isEmpty()) {
            throw new IllegalArgumentException("Un pedido necesita al menos un producto");
        }
        long total = items.stream().mapToLong(OrderItem::subtotal).reduce(0, Math::addExact);
        return new Order(id, customerEmail, OrderStatus.PENDING, List.copyOf(items), total, now);
    }
}
