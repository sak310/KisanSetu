package db.migration;

import org.flywaydb.core.api.migration.BaseJavaMigration;
import org.flywaydb.core.api.migration.Context;

import java.sql.Connection;
import java.sql.Statement;

/**
 * Cross-database (MySQL 8 + H2) idempotent migration V7:
 * Creates the normalized 5-year Maharashtra agricultural & market historical warehouse:
 * crop_master, district_master, mandi_master, historical_market_prices,
 * historical_market_arrivals, historical_crop_production,
 * crop_agronomic_requirements, and data_import_logs.
 */
public class V7__historical_5yr_agriculture_db extends BaseJavaMigration {

    @Override
    public void migrate(Context context) throws Exception {
        Connection conn = context.getConnection();
        try (Statement st = conn.createStatement()) {
            st.execute(
                "CREATE TABLE IF NOT EXISTS crop_master (" +
                "crop_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "crop_name VARCHAR(100) NOT NULL, " +
                "standardized_name VARCHAR(100) NOT NULL UNIQUE, " +
                "crop_category VARCHAR(60) DEFAULT 'Other Crops', " +
                "crop_scientific_name VARCHAR(120) DEFAULT NULL, " +
                "crop_duration_days INT DEFAULT NULL, " +
                "default_price_unit VARCHAR(40) NOT NULL DEFAULT 'INR/Quintal', " +
                "active_status BOOLEAN NOT NULL DEFAULT TRUE, " +
                "legacy_crop_id BIGINT NULL, " +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS district_master (" +
                "district_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "district_name VARCHAR(100) NOT NULL, " +
                "state_name VARCHAR(80) NOT NULL DEFAULT 'Maharashtra', " +
                "district_code VARCHAR(30) DEFAULT NULL, " +
                "CONSTRAINT uk_district_state_name UNIQUE (state_name, district_name)" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS mandi_master (" +
                "mandi_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "mandi_name VARCHAR(140) NOT NULL, " +
                "district_id BIGINT NOT NULL, " +
                "state_name VARCHAR(80) NOT NULL DEFAULT 'Maharashtra', " +
                "source_market_id VARCHAR(80) DEFAULT NULL, " +
                "legacy_market_id BIGINT NULL, " +
                "CONSTRAINT uk_mandi_district_name UNIQUE (district_id, mandi_name), " +
                "CONSTRAINT fk_mandi_district FOREIGN KEY (district_id) REFERENCES district_master(district_id)" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS historical_market_prices (" +
                "record_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "crop_id BIGINT NOT NULL, " +
                "mandi_id BIGINT NOT NULL, " +
                "arrival_date DATE NOT NULL, " +
                "data_year INT NOT NULL, " +
                "is_current_year BOOLEAN NOT NULL DEFAULT FALSE, " +
                "variety VARCHAR(100) NOT NULL DEFAULT 'Other', " +
                "grade VARCHAR(60) NOT NULL DEFAULT 'FAQ', " +
                "min_price DOUBLE NOT NULL, " +
                "max_price DOUBLE NOT NULL, " +
                "modal_price DOUBLE NOT NULL, " +
                "price_unit VARCHAR(40) NOT NULL DEFAULT 'INR/Quintal', " +
                "source VARCHAR(80) NOT NULL, " +
                "source_record_id VARCHAR(120) DEFAULT NULL, " +
                "imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                "CONSTRAINT uk_hist_price_rec UNIQUE (crop_id, mandi_id, arrival_date, variety, grade), " +
                "CONSTRAINT fk_hist_price_crop FOREIGN KEY (crop_id) REFERENCES crop_master(crop_id), " +
                "CONSTRAINT fk_hist_price_mandi FOREIGN KEY (mandi_id) REFERENCES mandi_master(mandi_id)" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS historical_market_arrivals (" +
                "arrival_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "crop_id BIGINT NOT NULL, " +
                "mandi_id BIGINT NOT NULL, " +
                "arrival_date DATE NOT NULL, " +
                "data_year INT NOT NULL, " +
                "is_current_year BOOLEAN NOT NULL DEFAULT FALSE, " +
                "arrival_quantity DOUBLE NOT NULL, " +
                "arrival_unit VARCHAR(40) NOT NULL DEFAULT 'Quintal', " +
                "source VARCHAR(80) NOT NULL, " +
                "imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                "CONSTRAINT uk_hist_arrival_rec UNIQUE (crop_id, mandi_id, arrival_date), " +
                "CONSTRAINT fk_hist_arrival_crop FOREIGN KEY (crop_id) REFERENCES crop_master(crop_id), " +
                "CONSTRAINT fk_hist_arrival_mandi FOREIGN KEY (mandi_id) REFERENCES mandi_master(mandi_id)" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS historical_crop_production (" +
                "production_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "crop_id BIGINT NOT NULL, " +
                "district_id BIGINT NOT NULL, " +
                "agricultural_year VARCHAR(20) NOT NULL, " +
                "year_start INT NOT NULL, " +
                "season VARCHAR(40) NOT NULL, " +
                "cultivated_area DOUBLE DEFAULT NULL, " +
                "production_quantity DOUBLE DEFAULT NULL, " +
                "yield_per_hectare DOUBLE DEFAULT NULL, " +
                "unit VARCHAR(40) DEFAULT 'Tonnes / Ha', " +
                "source VARCHAR(100) NOT NULL, " +
                "publication_year VARCHAR(20) DEFAULT NULL, " +
                "quality_status VARCHAR(40) DEFAULT 'VERIFIED', " +
                "imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP, " +
                "CONSTRAINT uk_hist_prod_rec UNIQUE (crop_id, district_id, agricultural_year, season), " +
                "CONSTRAINT fk_hist_prod_crop FOREIGN KEY (crop_id) REFERENCES crop_master(crop_id), " +
                "CONSTRAINT fk_hist_prod_district FOREIGN KEY (district_id) REFERENCES district_master(district_id)" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS crop_agronomic_requirements (" +
                "req_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "crop_id BIGINT NOT NULL UNIQUE, " +
                "suitable_soil_types VARCHAR(255) DEFAULT NULL, " +
                "water_requirement VARCHAR(40) DEFAULT NULL, " +
                "suitable_seasons VARCHAR(120) DEFAULT NULL, " +
                "temperature_range VARCHAR(60) DEFAULT NULL, " +
                "rainfall_requirement VARCHAR(60) DEFAULT NULL, " +
                "crop_duration_days INT DEFAULT NULL, " +
                "source VARCHAR(100) DEFAULT 'ICAR / KisanSetu Agronomic Reference', " +
                "reliability_status VARCHAR(40) DEFAULT 'VERIFIED', " +
                "CONSTRAINT fk_agronomic_crop FOREIGN KEY (crop_id) REFERENCES crop_master(crop_id)" +
                ")"
            );

            st.execute(
                "CREATE TABLE IF NOT EXISTS data_import_logs (" +
                "import_id BIGINT AUTO_INCREMENT PRIMARY KEY, " +
                "source_name VARCHAR(100) NOT NULL, " +
                "dataset_name VARCHAR(160) NOT NULL, " +
                "start_date DATE DEFAULT NULL, " +
                "end_date DATE DEFAULT NULL, " +
                "records_imported INT DEFAULT 0, " +
                "records_rejected INT DEFAULT 0, " +
                "records_skipped_duplicate INT DEFAULT 0, " +
                "resume_cursor VARCHAR(255) DEFAULT NULL, " +
                "import_status VARCHAR(40) NOT NULL, " +
                "error_message VARCHAR(1000) DEFAULT NULL, " +
                "imported_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP" +
                ")"
            );

            // Safe indexes (create if missing)
            createIndexSafe(st, "idx_hist_price_crop_date", "historical_market_prices", "crop_id, arrival_date");
            createIndexSafe(st, "idx_hist_price_mandi_date", "historical_market_prices", "mandi_id, arrival_date");
            createIndexSafe(st, "idx_hist_price_year", "historical_market_prices", "data_year, is_current_year");
            createIndexSafe(st, "idx_hist_arr_crop_date", "historical_market_arrivals", "crop_id, arrival_date");
            createIndexSafe(st, "idx_hist_prod_dist_year", "historical_crop_production", "district_id, year_start");

            // Seed crop_master from existing crops table
            st.execute(
                "INSERT INTO crop_master (crop_name, standardized_name, crop_category, crop_duration_days, default_price_unit, active_status, legacy_crop_id) " +
                "SELECT c.name, c.name, COALESCE(c.category, 'Other Crops'), c.duration_days, 'INR/Quintal', TRUE, c.id " +
                "FROM crops c " +
                "WHERE NOT EXISTS (SELECT 1 FROM crop_master cm WHERE cm.standardized_name = c.name)"
            );
        }
    }

    private void createIndexSafe(Statement st, String indexName, String tableName, String columns) {
        try {
            st.execute("CREATE INDEX " + indexName + " ON " + tableName + " (" + columns + ")");
        } catch (Exception ignored) {
            // Index already exists on incremental MySQL run
        }
    }
}

