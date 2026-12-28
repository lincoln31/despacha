package com.despacha.infrastructure.config;

import com.despacha.application.port.in.CreateOrder;
import com.despacha.application.port.in.GetOrder;
import com.despacha.application.port.out.OrderRepository;
import com.despacha.application.port.out.OutboxRepository;
import com.despacha.application.port.out.ProductRepository;
import com.despacha.application.service.CreateOrderService;
import com.despacha.application.service.GetOrderService;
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
    CreateOrder createOrder(
            OrderRepository orders, ProductRepository products, OutboxRepository outbox) {
        return new CreateOrderService(orders, products, outbox, Clock.systemUTC());
    }
}
