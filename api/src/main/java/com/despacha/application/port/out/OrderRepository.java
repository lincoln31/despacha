package com.despacha.application.port.out;

import com.despacha.domain.Order;
import com.despacha.domain.OrderPage;
import com.despacha.domain.OrderStatus;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    /** Serializa las peticiones con la misma clave hasta que termine la transacción. */
    void lockIdempotencyKey(String key);

    Optional<Order> findByOrderId(UUID id);

    /** Del más reciente al más antiguo. status null significa todos. */
    OrderPage findPage(OrderStatus status, int page, int size);

    Optional<Stored> findByIdempotencyKey(String key);

    void save(Order order, String idempotencyKey, String requestHash);

    /** Pasa de PENDING a CONFIRMED. false si no había un pedido pendiente con ese id. */
    boolean confirmIfPending(UUID id, Instant at);

    record Stored(Order order, String requestHash) {
    }
}
