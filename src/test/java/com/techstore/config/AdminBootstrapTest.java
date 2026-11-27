package com.techstore.config;

import com.techstore.dao.UsuarioDao;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;
import com.techstore.service.BCryptPasswordHasher;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AdminBootstrapTest {
    @Test
    void creaAdminSoloDesdeVariablesDeEntorno() {
        UsuarioDao dao = mock(UsuarioDao.class);
        when(dao.existePorEmailOUsername("admin@example.invalid", "admin")).thenReturn(false);
        when(dao.insertar(any(Usuario.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Optional<Usuario> result = AdminBootstrap.inicializar(dao, new BCryptPasswordHasher(), Map.of(
                "ADMIN_NOMBRE", "Admin", "ADMIN_APELLIDOS", "TechStore", "ADMIN_USERNAME", "ADMIN",
                "ADMIN_EMAIL", "ADMIN@example.invalid", "ADMIN_PASSWORD", "ClaveSegura#2026"));

        assertTrue(result.isPresent());
        assertEquals(RolUsuario.ADMIN, result.orElseThrow().rol());
        assertEquals("admin@example.invalid", result.orElseThrow().email());
        assertFalse(result.orElseThrow().passwordHash().contains("ClaveSegura#2026"));
    }

    @Test
    void noModificaUnaCuentaExistenteNiAceptaConfiguracionParcial() {
        UsuarioDao dao = mock(UsuarioDao.class);
        when(dao.existePorEmailOUsername("admin@example.invalid", "admin")).thenReturn(true);
        Map<String, String> config = Map.of("ADMIN_NOMBRE", "Admin", "ADMIN_APELLIDOS", "TechStore",
                "ADMIN_USERNAME", "admin", "ADMIN_EMAIL", "admin@example.invalid",
                "ADMIN_PASSWORD", "ClaveSegura#2026");

        assertTrue(AdminBootstrap.inicializar(dao, new BCryptPasswordHasher(), config).isEmpty());
        assertTrue(AdminBootstrap.inicializar(dao, new BCryptPasswordHasher(), Map.of()).isEmpty());
        assertThrows(IllegalStateException.class, () -> AdminBootstrap.inicializar(dao,
                new BCryptPasswordHasher(), Map.of("ADMIN_USERNAME", "admin")));

        verify(dao, never()).insertar(any(Usuario.class));
    }
}