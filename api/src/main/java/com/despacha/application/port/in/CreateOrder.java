package com.despacha.application.port.in;

import com.despacha.domain.Order;
import java.util.List;
import java.util.UUID;

public interface CreateOrder {

    Result create(Command command);

    record Line(UUID productId, int quantity) {
    }

    record Command(String idempotencyKey, String customerEmail, List<Line> lines) {
    }

    /** created es false cuando la petición repite una anterior. */
    record Result(Order order, boolean created) {
    }
}
