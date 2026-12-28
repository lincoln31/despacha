package com.despacha.domain;

import java.util.UUID;

public class OrderNotFoundException extends RuntimeException {

    public OrderNotFoundException(UUID orderId) {
        super("El pedido " + orderId + " no existe");
    }
}
