package com.despacha.infrastructure.config;

import com.despacha.application.port.in.ConfirmOrder;
import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.in.GetOrder;
import com.despacha.application.port.in.ListOrders;
import com.despacha.application.port.in.ListProducts;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.application.port.out.OutboxRepository;
import com.despacha.application.port.out.ProductRepository;
import com.despacha.application.service.ConfirmOrderService;
import com.despacha.application.service.CreateOrderService;
import com.despacha.application.service.GetOrderService;
import com.despacha.application.service.ListOrdersService;
import com.despacha.application.service.ListProductsService;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class UseCaseConfig {

    @Bean
    GetOrder getOrder(OrderRepository orders) {
        return new GetOrderService(orders);
    }

    @Bean
    ListProducts listProducts(ProductRepository products) {
        return new ListProductsService(products);
    }

    @Bean
    ListOrders listOrders(OrderRepository orders) {
        return new ListOrdersService(orders);
    }

    @Bean
    ConfirmOrder confirmOrder(OrderRepository orders) {
        return new ConfirmOrderService(orders, Clock.systemUTC());
    }

    @Bean
    CreateOrder createOrder(
            OrderRepository orders, ProductRepository products, OutboxRepository outbox) {
        return new CreateOrderService(orders, products, outbox, Clock.systemUTC());
    }
}
