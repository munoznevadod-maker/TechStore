package com.techstore.model;

import java.time.LocalDateTime;

public record Usuario(long idUsuario, String nombre, String apellidos, String username, String email,
                      String passwordHash, RolUsuario rol, LocalDateTime fechaRegistro) {
}