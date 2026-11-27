package com.techstore.dto;

public record SesionResponse(UsuarioResponse usuario, String csrfToken) {
}