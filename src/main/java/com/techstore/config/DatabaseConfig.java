package com.techstore.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import javax.sql.DataSource;

public final class DatabaseConfig {
    private static volatile HikariDataSource dataSource;

    private DatabaseConfig() {
    }

    public static DataSource getDataSource() {
        if (dataSource == null) {
            synchronized (DatabaseConfig.class) {
                if (dataSource == null) {
                    dataSource = createDataSource();
                }
            }
        }
        return dataSource;
    }

    public static void close() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }

    private static HikariDataSource createDataSource() {
        HikariConfig config = new HikariConfig();
        config.setDriverClassName("com.mysql.cj.jdbc.Driver");
        config.setJdbcUrl(environmentValue("DB_URL",
                "jdbc:mysql://localhost:3306/techstore?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"));
        config.setUsername(requiredEnvironmentValue("DB_USER"));
        config.setPassword(requiredEnvironmentValue("DB_PASSWORD"));
        config.setMaximumPoolSize(10);
        config.setMinimumIdle(2);
        config.setPoolName("TechStorePool");
        return new HikariDataSource(config);
    }

    private static String environmentValue(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.isBlank() ? defaultValue : value;
    }

    private static String requiredEnvironmentValue(String name) {
        String value = System.getenv(name);
        if (value == null) {
            throw new IllegalStateException("Falta la variable de entorno obligatoria " + name);
        }
        return value;
    }
}