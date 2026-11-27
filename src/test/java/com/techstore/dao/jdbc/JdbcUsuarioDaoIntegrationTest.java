package com.techstore.dao.jdbc;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.techstore.config.DatabaseMigration;
import com.techstore.exception.DataAccessException;
import com.techstore.exception.AuthenticationException;
import com.techstore.exception.DuplicateUserException;
import com.techstore.dto.RegistroRequest;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;
import com.techstore.service.AuthService;
import com.techstore.service.BCryptPasswordHasher;
import com.techstore.service.LoginAttemptLimiter;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Connection;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
class JdbcUsuarioDaoIntegrationTest {
    @Container
    private static final MySQLContainer<?> MYSQL = new MySQLContainer<>("mysql:8.4")
            .withDatabaseName("techstore_auth_test")
            .withUsername("techstore_test")
            .withPassword("techstore_test")
            .withInitScript("db/init.sql");

    private static HikariDataSource dataSource;
    private static JdbcUsuarioDao usuarioDao;
    private static AuthService authService;

    @BeforeAll
    static void crearDao() {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(MYSQL.getJdbcUrl());
        config.setUsername(MYSQL.getUsername());
        config.setPassword(MYSQL.getPassword());
        dataSource = new HikariDataSource(config);
        usuarioDao = new JdbcUsuarioDao(dataSource);
        authService = new AuthService(usuarioDao, new BCryptPasswordHasher(),
                new LoginAttemptLimiter(5, Duration.ofMinutes(15), Duration.ofMinutes(15), Clock.systemUTC()));
    }

    @AfterAll
    static void cerrarDataSource() {
        if (dataSource != null) dataSource.close();
    }

    @BeforeEach
    void limpiarUsuariosDePrueba() throws Exception {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate("DELETE FROM usuarios");
        }
    }

    @Test
    void insertaYConsultaUsuarioConPreparedStatements() {
        Usuario created = usuarioDao.insertar(usuario("ana", "ana@example.invalid", RolUsuario.USUARIO));

        assertTrue(created.idUsuario() > 0);
        assertEquals(Optional.of(created), usuarioDao.buscarPorEmail("ana@example.invalid"));
        assertTrue(usuarioDao.existePorEmailOUsername("ana@example.invalid", "otro"));
        assertTrue(usuarioDao.existePorEmailOUsername("otro@example.invalid", "ana"));
        assertFalse(usuarioDao.existePorEmailOUsername("otro@example.invalid", "otro"));
        assertEquals(RolUsuario.USUARIO, created.rol());
    }

    @Test
    void unicidadDeCorreoYUsernameSeImponeEnLaBase() {
        usuarioDao.insertar(usuario("ana", "ana@example.invalid", RolUsuario.USUARIO));

        assertThrows(DataAccessException.class,
                () -> usuarioDao.insertar(usuario("otra", "ana@example.invalid", RolUsuario.USUARIO)));
        assertThrows(DataAccessException.class,
                () -> usuarioDao.insertar(usuario("ana", "otra@example.invalid", RolUsuario.USUARIO)));
    }

    @Test
    void migracionIdempotenteNoEliminaUsuariosExistentes() {
        Usuario existing = usuarioDao.insertar(usuario("admin", "admin@example.invalid", RolUsuario.ADMIN));

        DatabaseMigration.aplicar(dataSource);

        assertEquals(existing, usuarioDao.buscarPorEmail("admin@example.invalid").orElseThrow());
    }

    @Test
    void registroRealPersisteSoloHashYAsignaRolUsuario() {
        String password = "PruebaSegura#2026";

        Usuario created = authService.registrar(registro("ana", "ana@example.invalid", password));
        Usuario stored = usuarioDao.buscarPorEmail("ana@example.invalid").orElseThrow();
        BCryptPasswordHasher hasher = new BCryptPasswordHasher();

        assertEquals(RolUsuario.USUARIO, created.rol());
        assertEquals(RolUsuario.USUARIO, stored.rol());
        assertFalse(stored.passwordHash().contains(password));
        assertTrue(hasher.coincide(password, stored.passwordHash()));
    }

    @Test
    void registroRealDetectaEmailYUsernameDuplicados() {
        authService.registrar(registro("ana", "ana@example.invalid", "PruebaSegura#2026"));

        assertThrows(DuplicateUserException.class,
                () -> authService.registrar(registro("otra", "ana@example.invalid", "OtraClave#2026")));
        assertThrows(DuplicateUserException.class,
                () -> authService.registrar(registro("ana", "otra@example.invalid", "OtraClave#2026")));
    }

    @Test
    void inicioRealAceptaClaveCorrectaYRechazaIncorrecta() {
        authService.registrar(registro("ana", "ana@example.invalid", "PruebaSegura#2026"));

        assertEquals(RolUsuario.USUARIO,
                authService.autenticar("ana@example.invalid", "PruebaSegura#2026", "127.0.0.1").rol());
        assertThrows(AuthenticationException.class,
                () -> authService.autenticar("ana@example.invalid", "Incorrecta#2026", "127.0.0.1"));
    }

    private RegistroRequest registro(String username, String email, String password) {
        return new RegistroRequest("Ana", "Pérez", username, email, password, password);
    }

    private Usuario usuario(String username, String email, RolUsuario rol) {
        return new Usuario(0, "Usuario", "Prueba", username, email, "$2a$12$hash-de-prueba", rol,
                LocalDateTime.now());
    }
}