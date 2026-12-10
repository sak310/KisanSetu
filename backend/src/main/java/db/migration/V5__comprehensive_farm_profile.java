package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;

/**
 * Cross-database (MySQL 8 + H2) idempotent migration V5:
 * Adds comprehensive editable farm & farmer profile columns safely.
 */
public class V5__comprehensive_farm_profile extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        V4__real_market_tracking.addColumnIfMissing(conn, "farmers", "state", "VARCHAR(80) NOT NULL DEFAULT 'Maharashtra'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farmers", "preferred_language", "VARCHAR(10) DEFAULT 'en'");

        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "land_unit", "VARCHAR(20) DEFAULT 'ACRE'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "irrigated_area", "DOUBLE DEFAULT 3.5");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "rainfed_area", "DOUBLE DEFAULT 1.5");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "soil_fertility", "VARCHAR(30) DEFAULT 'Medium'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "soil_ph", "DOUBLE DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "land_slope", "VARCHAR(40) DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "water_availability", "VARCHAR(30) DEFAULT 'Medium'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "irrigation_cycles", "VARCHAR(60) DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "current_crops", "VARCHAR(255) DEFAULT 'Onion'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "previous_crops", "VARCHAR(255) DEFAULT 'Soybean, Wheat'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "crop_rotation_history", "VARCHAR(300) DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "preferred_crops", "VARCHAR(255) DEFAULT 'Onion, Soybean, Tomato'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "farming_experience_years", "INT DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "farming_method", "VARCHAR(40) DEFAULT 'Modern'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "sowing_season", "VARCHAR(40) DEFAULT 'Rabi'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "expected_sowing_date", "DATE DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "expected_harvest_period", "VARCHAR(80) DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "fertilizer_availability", "VARCHAR(40) DEFAULT 'Available'");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "organic_manure_available", "BOOLEAN DEFAULT TRUE");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "machinery_access", "VARCHAR(150) DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "farming_constraints", "VARCHAR(500) DEFAULT NULL");
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "soil_test_report_name", "VARCHAR(200) DEFAULT NULL");
        String dbProduct = conn.getMetaData().getDatabaseProductName();
        String textType = (dbProduct != null && dbProduct.toLowerCase().contains("mysql"))
                ? "LONGTEXT DEFAULT NULL" : "CLOB DEFAULT NULL";
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "soil_test_report_data", textType);
        V4__real_market_tracking.addColumnIfMissing(conn, "farms", "last_changed_parameters", "VARCHAR(400) DEFAULT NULL");
    }
}
