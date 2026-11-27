package com.techstore.service;

public interface PasswordHasher {
    String hash(String password);

    boolean coincide(String password, String passwordHash);
}