package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;

/**
 * Cross-database (MySQL 8 + H2) idempotent migration V9:
 * Adds explicit crop_plan_confirmed flag on farms so only explicitly confirmed
 * active cultivation plans contribute to district harvest supply aggregation.
 */
public class V9__confirmed_crop_plan_and_ml_runs extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "crop_plan_confirmed", "BOOLEAN NOT NULL DEFAULT FALSE");
    }
}
