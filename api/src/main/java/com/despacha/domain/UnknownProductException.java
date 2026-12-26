package com.despacha.domain;

import java.util.UUID;

public class UnknownProductException extends RuntimeException {

    public UnknownProductException(UUID productId) {
        super("El producto " + productId + " no existe");
    }
}
