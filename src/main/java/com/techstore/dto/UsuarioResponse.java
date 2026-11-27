package com.techstore.dto;

import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;

public record UsuarioResponse(long idUsuario, String nombre, String apellidos, String username, String email,
                              RolUsuario rol) {
    public static UsuarioResponse desde(Usuario usuario) {
        return new UsuarioResponse(usuario.idUsuario(), usuario.nombre(), usuario.apellidos(), usuario.username(),
                usuario.email(), usuario.rol());
    }
}