package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.Statement;

/**
 * Cross-database (MySQL 8 + H2) idempotent migration V4:
 * Adds real AGMARKNET tracking columns and market_sync_status table safely.
 */
public class V4__real_market_tracking extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        addColumnIfMissing(conn, "market_prices", "variety", "VARCHAR(80) DEFAULT 'Other'");
        addColumnIfMissing(conn, "market_prices", "grade", "VARCHAR(50) DEFAULT NULL");
        addColumnIfMissing(conn, "market_prices", "commodity_code", "VARCHAR(30) DEFAULT NULL");
        addColumnIfMissing(conn, "market_prices", "data_source", "VARCHAR(60) DEFAULT NULL");
        addColumnIfMissing(conn, "market_prices", "is_estimated", "BOOLEAN DEFAULT FALSE");

        try (Statement st = conn.createStatement()) {
            st.execute("DELETE FROM market_prices WHERE data_source IS NULL");
            st.execute(
                "CREATE TABLE IF NOT EXISTS market_sync_status (" +
                "id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "source_name VARCHAR(80) NOT NULL, " +
                "resource_id VARCHAR(80), " +
                "last_sync_attempt_at TIMESTAMP NOT NULL, " +
                "last_successful_sync_at TIMESTAMP NULL, " +
                "latest_reporting_date DATE NULL, " +
                "records_fetched INT DEFAULT 0, " +
                "records_inserted INT DEFAULT 0, " +
                "records_skipped_duplicate INT DEFAULT 0, " +
                "status VARCHAR(30), " +
                "message VARCHAR(500)" +
                ")"
            );
        }
    }

    static void addColumnIfMissing(Connection conn, String table, String column, String definition) throws Exception {
        if (!hasColumn(conn, table, column)) {
            try (Statement st = conn.createStatement()) {
                st.execute("ALTER TABLE " + table + " ADD COLUMN " + column + " " + definition);
            }
        }
    }

    private static boolean hasColumn(Connection conn, String table, String column) throws Exception {
        DatabaseMetaData meta = conn.getMetaData();
        String[] tableVariants = { table, table.toUpperCase() };
        String[] colVariants = { column, column.toUpperCase() };
        for (String t : tableVariants) {
            for (String c : colVariants) {
                try (ResultSet rs = meta.getColumns(conn.getCatalog(), null, t, c)) {
                    if (rs.next()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }
}

