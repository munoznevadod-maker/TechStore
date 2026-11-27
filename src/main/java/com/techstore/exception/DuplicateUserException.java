package com.techstore.exception;

public class DuplicateUserException extends RuntimeException {
    public DuplicateUserException() {
        super("El correo electrónico o el nombre de usuario ya están registrados");
    }
}