package com.santi.b2chat.exception;

public class InvalidCredentialsException extends RuntimeException {

    public InvalidCredentialsException() {
        // Mensaje generico a proposito: no confirma ni niega si el email
        // esta registrado (evita habilitar enumeracion de usuarios).
        super("Credenciales invalidas");
    }
}
