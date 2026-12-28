package com.despacha.application.service;

import com.despacha.application.port.in.ListOrders;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.domain.OrderPage;
import com.despacha.domain.OrderStatus;
import org.springframework.transaction.annotation.Transactional;

public class ListOrdersService implements ListOrders {

    private final OrderRepository orders;

    public ListOrdersService(OrderRepository orders) {
        this.orders = orders;
    }

    @Override
    @Transactional(readOnly = true)
    public OrderPage list(OrderStatus status, int page, int size) {
        return orders.findPage(status, page, size);
    }
}
