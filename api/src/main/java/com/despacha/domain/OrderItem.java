package com.despacha.domain;

import java.util.UUID;

public record OrderItem(UUID productId, int quantity, long unitPrice) {

    public OrderItem {
        if (quantity <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que cero");
        }
    }

    public long subtotal() {
        return Math.multiplyExact(unitPrice, quantity);
    }
}
