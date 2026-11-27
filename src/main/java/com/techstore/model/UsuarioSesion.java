package com.techstore.model;

import java.io.Serializable;

public record UsuarioSesion(long idUsuario, String nombre, String apellidos, String username, String email,
                            RolUsuario rol) implements Serializable {
    public static final String SESSION_ATTRIBUTE = UsuarioSesion.class.getName();

    public static UsuarioSesion desde(Usuario usuario) {
        return new UsuarioSesion(usuario.idUsuario(), usuario.nombre(), usuario.apellidos(), usuario.username(),
                usuario.email(), usuario.rol());
    }
}