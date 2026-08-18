package com.santi.b2chat.exception;

public class InsufficientStockException extends RuntimeException {

    public InsufficientStockException(Long productId, int requested, int available) {
        super("Stock insuficiente para el producto id=" + productId
                + ": solicitado=" + requested + ", disponible=" + available);
    }
}
