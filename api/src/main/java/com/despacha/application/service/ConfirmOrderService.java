package com.despacha.application.service;

import com.despacha.application.port.in.ConfirmOrder;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.domain.OrderNotFoundException;
import java.time.Clock;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class ConfirmOrderService implements ConfirmOrder {

    private final OrderRepository orders;
    private final Clock clock;

    public ConfirmOrderService(OrderRepository orders, Clock clock) {
        this.orders = orders;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void confirm(UUID orderId) {
        // Si no estaba pendiente no se toca, pero un pedido que no existe sí es un error.
        if (!orders.confirmIfPending(orderId, clock.instant())
                && orders.findByOrderId(orderId).isEmpty()) {
            throw new OrderNotFoundException(orderId);
        }
    }
}
