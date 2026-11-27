package com.techstore.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.techstore.config.JsonConfig;
import com.techstore.dao.UsuarioDao;
import com.techstore.dto.RegistroRequest;
import com.techstore.exception.AuthenticationException;
import com.techstore.exception.DuplicateUserException;
import com.techstore.exception.RateLimitException;
import com.techstore.exception.ValidationException;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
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

class AuthServiceTest {
    private static final String PASSWORD = "TechStore#Pass2026";
    private static String passwordHash;
    private final PasswordHasher passwordHasher = new BCryptPasswordHasher();
    private UsuarioDao usuarioDao;
    private AuthService authService;

    @BeforeAll
    static void crearHashDePrueba() {
        passwordHash = new BCryptPasswordHasher().hash(PASSWORD);
    }

    @BeforeEach
    void setUp() {
        usuarioDao = mock(UsuarioDao.class);
        authService = new AuthService(usuarioDao, passwordHasher,
                new LoginAttemptLimiter(2, Duration.ofMinutes(10), Duration.ofMinutes(10), Clock.systemUTC()));
    }

    @Test
    void registroCreaUsuarioNormalizadoConRolUsuarioYHashBcrypt() {
        when(usuarioDao.existePorEmailOUsername("maria@example.com", "maria.pc")).thenReturn(false);
        when(usuarioDao.insertar(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario user = invocation.getArgument(0);
            return new Usuario(1, user.nombre(), user.apellidos(), user.username(), user.email(), user.passwordHash(),
                    user.rol(), LocalDateTime.now());
        });

        Usuario creado = authService.registrar(registro(" María ", " Pérez ", " Maria.PC ", " MARIA@EXAMPLE.COM ",
                PASSWORD, PASSWORD));

        assertEquals(RolUsuario.USUARIO, creado.rol());
        assertEquals("maria.pc", creado.username());
        assertEquals("maria@example.com", creado.email());
        assertTrue(creado.passwordHash().startsWith("$2a$"));
        assertFalse(creado.passwordHash().contains(PASSWORD));
        assertTrue(passwordHasher.coincide(PASSWORD, creado.passwordHash()));
    }

    @Test
    void registroDuplicadoDevuelveConflictoDeDominio() {
        when(usuarioDao.existePorEmailOUsername("maria@example.com", "maria.pc")).thenReturn(true);

        assertThrows(DuplicateUserException.class, () -> authService.registrar(registro()));

        verify(usuarioDao, never()).insertar(any(Usuario.class));
    }

    @Test
    void registroRechazaCamposObligatoriosFormatoPasswordDebilYConfirmacionDistinta() {
        assertThrows(ValidationException.class, () -> authService.registrar(null));
        assertThrows(ValidationException.class, () -> authService.registrar(
                registro(" ", "Pérez", "maria.pc", "maria@example.com", PASSWORD, PASSWORD)));
        assertThrows(ValidationException.class, () -> authService.registrar(
                registro("María", "Pérez", "bad username", "maria@example.com", PASSWORD, PASSWORD)));
        assertThrows(ValidationException.class, () -> authService.registrar(
                registro("María", "Pérez", "maria.pc", "correo-invalido", PASSWORD, PASSWORD)));
        assertThrows(ValidationException.class, () -> authService.registrar(
                registro("María", "Pérez", "maria.pc", "maria@example.com", "corta", "corta")));
        assertThrows(ValidationException.class, () -> authService.registrar(
                registro("María", "Pérez", "maria.pc", "maria@example.com", "á".repeat(37), "á".repeat(37))));
        assertThrows(ValidationException.class, () -> authService.registrar(
                registro("María", "Pérez", "maria.pc", "maria@example.com", PASSWORD, "OtraClave#2026")));

        verify(usuarioDao, never()).insertar(any(Usuario.class));
    }

    @Test
    void usuarioPuedeIniciarSesionConCorreoNormalizado() {
        Usuario user = usuario(RolUsuario.ADMIN);
        when(usuarioDao.buscarPorEmail("admin@example.com")).thenReturn(Optional.of(user));

        Usuario autenticado = authService.autenticar(" ADMIN@EXAMPLE.COM ", PASSWORD, "127.0.0.1");

        assertEquals(RolUsuario.ADMIN, autenticado.rol());
        verify(usuarioDao).buscarPorEmail("admin@example.com");
    }

    @Test
    void credencialesIncorrectasSonGenericasYSeLimitanLosIntentos() {
        when(usuarioDao.buscarPorEmail("nadie@example.com")).thenReturn(Optional.empty());

        assertThrows(AuthenticationException.class,
                () -> authService.autenticar("nadie@example.com", "incorrecta", "127.0.0.1"));
        assertThrows(AuthenticationException.class,
                () -> authService.autenticar("nadie@example.com", "incorrecta", "127.0.0.1"));
        assertThrows(RateLimitException.class,
                () -> authService.autenticar("nadie@example.com", "incorrecta", "127.0.0.1"));
    }

    @Test
    void solicitudPublicaNoPuedeIncluirUnRolAdminEnElDto() {
        assertThrows(JsonProcessingException.class, () -> JsonConfig.MAPPER.readValue("""
                {"nombre":"Admin","apellidos":"Prueba","username":"admin","email":"admin@example.com",
                "password":"TechStore#Pass2026","confirmacionPassword":"TechStore#Pass2026","rol":"ADMIN"}
                """, RegistroRequest.class));
    }

    private Usuario usuario(RolUsuario rol) {
        return new Usuario(3, "Admin", "TechStore", "admin", "admin@example.com", passwordHash, rol,
                LocalDateTime.now());
    }

    private RegistroRequest registro() {
        return registro("María", "Pérez", "maria.pc", "maria@example.com", PASSWORD, PASSWORD);
    }

    private RegistroRequest registro(String nombre, String apellidos, String username, String email,
                                     String password, String confirmacion) {
        return new RegistroRequest(nombre, apellidos, username, email, password, confirmacion);
    }
}