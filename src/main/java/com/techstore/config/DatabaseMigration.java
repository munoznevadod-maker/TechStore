package com.techstore.config;

import javax.sql.DataSource;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class DatabaseMigration {
    private static final String MIGRATION = "/db/migrations/V2__usuarios.sql";

    private DatabaseMigration() {
    }

    public static void aplicar(DataSource dataSource) {
        try (InputStream input = DatabaseMigration.class.getResourceAsStream(MIGRATION)) {
            if (input == null) {
                throw new IllegalStateException("No se encontró la migración " + MIGRATION);
            }
            String sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        } catch (IOException | SQLException exception) {
            throw new IllegalStateException("No se pudo aplicar la migración de usuarios", exception);
        }
    }
}