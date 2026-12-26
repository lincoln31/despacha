package com.despacha.domain;

public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException() {
        super("La Idempotency-Key ya se usó con un pedido distinto");
    }
}
