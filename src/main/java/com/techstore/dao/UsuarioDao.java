package com.techstore.dao;

import com.techstore.model.Usuario;

import java.util.Optional;

public interface UsuarioDao {
    Optional<Usuario> buscarPorEmail(String email);

    boolean existePorEmailOUsername(String email, String username);

    Usuario insertar(Usuario usuario);
}