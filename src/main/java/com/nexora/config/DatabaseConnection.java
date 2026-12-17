package com.nexora.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import java.sql.Connection;
import java.sql.SQLException;

public final class DatabaseConnection {
    private static volatile HikariDataSource dataSource;
    private DatabaseConnection() {}

    public static synchronized void initialize() {
        if (dataSource != null && !dataSource.isClosed()) return;
        String host = required("DB_HOST");
        String port = required("DB_PORT");
        String database = required("DB_NAME");
        HikariConfig config = new HikariConfig();
        config.setPoolName("NexoraPool");
        config.setConnectionInitSql("SET TIME ZONE 'UTC'");
        config.setJdbcUrl("jdbc:postgresql://" + host + ":" + port + "/" + database + "?connectTimeout=5&socketTimeout=30&tcpKeepAlive=true");
        config.setDriverClassName("org.postgresql.Driver");
        config.setUsername(required("DB_USER"));
        config.setPassword(required("DB_PASSWORD"));
        config.setMaximumPoolSize(5);
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10000);
        config.setValidationTimeout(3000);
        config.setInitializationFailTimeout(-1);
        config.setMaxLifetime(1800000);
        dataSource = new HikariDataSource(config);
    }

    public static synchronized HikariDataSource getDataSource() {
        if (dataSource == null || dataSource.isClosed()) initialize();
        return dataSource;
    }

    public static Connection getConnection() throws SQLException {
        return getDataSource().getConnection();
    }

    public static synchronized void shutdown() {
        if (dataSource != null) {
            dataSource.close();
            dataSource = null;
        }
    }

    private static String required(String key) {
        String value = System.getenv(key);
        if (value == null || value.isBlank()) throw new IllegalStateException("Required environment variable missing: " + key);
        return value;
    }
}
