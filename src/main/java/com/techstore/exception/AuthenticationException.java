package com.techstore.exception;

public class AuthenticationException extends RuntimeException {
    public AuthenticationException() {
        super("El correo electrónico o la contraseña no son correctos");
    }
}