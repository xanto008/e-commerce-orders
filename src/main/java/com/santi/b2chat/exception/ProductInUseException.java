package com.santi.b2chat.exception;

public class ProductInUseException extends RuntimeException {

    public ProductInUseException(Long productId) {
        super("No se puede eliminar el producto id=" + productId
                + ": ya esta referenciado en al menos un pedido");
    }
}
