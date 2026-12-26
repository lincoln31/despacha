package com.despacha.domain;

import java.util.UUID;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(UUID productId) {
        super("No hay existencias suficientes para el producto " + productId);
    }
}
