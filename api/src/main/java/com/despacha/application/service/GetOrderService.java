package com.despacha.application.service;

import com.despacha.application.port.in.GetOrder;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.domain.Order;
import com.despacha.domain.OrderNotFoundException;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;

public class GetOrderService implements GetOrder {

    private final OrderRepository orders;

    public GetOrderService(OrderRepository orders) {
        this.orders = orders;
    }

    @Override
    @Transactional(readOnly = true)
    public Order get(UUID id) {
        return orders.findByOrderId(id).orElseThrow(() -> new OrderNotFoundException(id));
    }
}
