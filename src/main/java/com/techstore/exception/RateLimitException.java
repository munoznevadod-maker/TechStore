package com.techstore.exception;

public class RateLimitException extends RuntimeException {
    public RateLimitException() {
        super("Demasiados intentos. Espera unos minutos antes de volver a intentarlo.");
    }
}