package com.despacha.infrastructure.out.persistence;

import com.despacha.domain.OrderStatus;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.BatchSize;

@Entity
@Table(name = "orders")
class OrderEntity {

    @Id
    UUID id;
    @Column(name = "idempotency_key")
    String idempotencyKey;
    @Column(name = "request_hash")
    String requestHash;
    @Column(name = "customer_email")
    String customerEmail;
    @Enumerated(EnumType.STRING)
    OrderStatus status;
    long total;
    @Column(name = "created_at")
    Instant createdAt;
    @Column(name = "updated_at")
    Instant updatedAt;

    // Carga las líneas de varios pedidos en una consulta, no en una por pedido.
    @BatchSize(size = 100)
    @ElementCollection
    @CollectionTable(name = "order_items", joinColumns = @JoinColumn(name = "order_id"))
    List<Item> items = new ArrayList<>();

    @Embeddable
    static class Item {
        @Column(name = "product_id")
        UUID productId;
        int quantity;
        @Column(name = "unit_price")
        long unitPrice;

        protected Item() {
        }

        Item(UUID productId, int quantity, long unitPrice) {
            this.productId = productId;
            this.quantity = quantity;
            this.unitPrice = unitPrice;
        }
    }
}
