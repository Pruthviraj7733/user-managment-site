package com.nexora.config;

import org.flywaydb.core.Flyway;

public final class DatabaseMigration {
    private DatabaseMigration() {}
    public static void migrate() {
        Flyway.configure()
            .dataSource(DatabaseConnection.getDataSource())
            .locations("classpath:db/migration")
            .baselineOnMigrate(false)
            .validateOnMigrate(true)
            .cleanDisabled(true)
            .connectRetries(10)
            .load()
            .migrate();
    }
}
