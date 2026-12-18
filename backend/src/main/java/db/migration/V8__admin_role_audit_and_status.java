package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.Statement;

/**
 * Cross-database (MySQL 8 + H2) idempotent migration V8:
 * Adds users.active column for farmer account activation/deactivation
 * and creates admin_audit_logs for tracking administrative operations.
 */
public class V8__admin_role_audit_and_status extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        V4__real_market_tracking.addColumnIfMissing(conn, "users", "active", "BOOLEAN NOT NULL DEFAULT TRUE");

        try (Statement st = conn.createStatement()) {
            st.execute(
                "CREATE TABLE IF NOT EXISTS admin_audit_logs (" +
                "audit_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "admin_user_id BIGINT NOT NULL, " +
                "admin_username VARCHAR(60) NOT NULL, " +
                "action_type VARCHAR(60) NOT NULL, " +
                "target_type VARCHAR(40) DEFAULT NULL, " +
                "target_id VARCHAR(80) DEFAULT NULL, " +
                "details VARCHAR(1000) DEFAULT NULL, " +
                "ip_address VARCHAR(64) DEFAULT NULL, " +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                ")"
            );
        }
    }
}
