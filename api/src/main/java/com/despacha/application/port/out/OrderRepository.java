package com.despacha.application.port.out;

import com.despacha.domain.Order;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    /** Serializa las peticiones con la misma clave hasta que termine la transacción. */
    void lockIdempotencyKey(String key);

    Optional<Order> findByOrderId(UUID id);

    Optional<Stored> findByIdempotencyKey(String key);

    void save(Order order, String idempotencyKey, String requestHash);

    record Stored(Order order, String requestHash) {
    }
}
