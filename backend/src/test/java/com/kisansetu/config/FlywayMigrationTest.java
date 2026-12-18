package com.kisansetu.config;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.output.MigrateResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FlywayMigrationTest {

    @Test
    void executesAllFlywayMigrationsCleanlyOnH2MysqlMode() {
        Flyway flyway = Flyway.configure()
                .dataSource("jdbc:h2:mem:flyway_verify;MODE=MySQL;NON_KEYWORDS=USER,VALUE;DB_CLOSE_DELAY=-1", "sa", "")
                .locations("classpath:db/migration")
                .load();

        MigrateResult result = flyway.migrate();
        assertTrue(result.success);
        assertEquals(12, result.migrationsExecuted);
    }
}

