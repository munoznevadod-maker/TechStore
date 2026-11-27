package com.techstore.config;

import com.techstore.dao.UsuarioDao;
import com.techstore.model.RolUsuario;
import com.techstore.model.Usuario;
import com.techstore.service.PasswordHasher;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.logging.Logger;
import java.util.regex.Pattern;

public final class AdminBootstrap {
    private static final Logger LOGGER = Logger.getLogger(AdminBootstrap.class.getName());
    private static final String[] VARIABLES = {"ADMIN_NOMBRE", "ADMIN_APELLIDOS", "ADMIN_USERNAME", "ADMIN_EMAIL", "ADMIN_PASSWORD"};
    private static final Pattern USERNAME = Pattern.compile("[a-zA-Z0-9._-]{3,30}");
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}$");

    private AdminBootstrap() {
    }

    public static Optional<Usuario> inicializar(UsuarioDao usuarioDao, PasswordHasher passwordHasher,
                                                 Map<String, String> environment) {
        boolean anyConfigured = false;
        boolean allConfigured = true;
        for (String variable : VARIABLES) {
            String value = environment.get(variable);
            anyConfigured |= value != null && !value.isBlank();
            allConfigured &= value != null && !value.isBlank();
        }
        if (!anyConfigured) {
            LOGGER.info("Cuenta ADMIN no inicializada: configura ADMIN_* para crearla de forma segura");
            return Optional.empty();
        }
        if (!allConfigured) {
            throw new IllegalStateException("Configura todas las variables ADMIN_* o déjalas todas vacías");
        }

        String nombre = environment.get("ADMIN_NOMBRE").trim();
        String apellidos = environment.get("ADMIN_APELLIDOS").trim();
        String username = environment.get("ADMIN_USERNAME").trim().toLowerCase(Locale.ROOT);
        String email = environment.get("ADMIN_EMAIL").trim().toLowerCase(Locale.ROOT);
        String password = environment.get("ADMIN_PASSWORD");
        if (nombre.isBlank() || nombre.length() > 80 || apellidos.isBlank() || apellidos.length() > 120
                || !USERNAME.matcher(username).matches() || email.length() > 160 || !EMAIL.matcher(email).matches()
                || password.length() < 12 || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalStateException("Los datos de ADMIN_* no cumplen las reglas de validación");
        }
        if (usuarioDao.existePorEmailOUsername(email, username)) {
            LOGGER.info("La cuenta inicial ADMIN ya existe; no se modificó ninguna cuenta existente");
            return Optional.empty();
        }
        Usuario admin = new Usuario(0, nombre, apellidos, username, email, passwordHasher.hash(password),
                RolUsuario.ADMIN, LocalDateTime.now());
        LOGGER.info("Se ha creado la cuenta inicial ADMIN indicada mediante variables de entorno");
        return Optional.of(usuarioDao.insertar(admin));
    }
}