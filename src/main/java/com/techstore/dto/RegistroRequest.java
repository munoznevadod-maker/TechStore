package com.techstore.dto;

public record RegistroRequest(String nombre, String apellidos, String username, String email,
                              String password, String confirmacionPassword) {
}