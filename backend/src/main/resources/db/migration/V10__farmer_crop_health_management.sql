-- =========================================================
-- KisanSetu Database Schema Migration V7
-- Farmer Profile Dashboard: Current Crops, Previous Crops,
-- Irrigation Logs, Fertilizer Logs, Disease Analyses & Alerts
-- =========================================================

ALTER TABLE users ADD COLUMN IF NOT EXISTS email VARCHAR(150) DEFAULT NULL;

CREATE TABLE IF NOT EXISTS farmer_current_crops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    crop_name VARCHAR(80) NOT NULL,
    variety VARCHAR(100) DEFAULT 'Local',
    cultivated_area DOUBLE NOT NULL,
    area_unit VARCHAR(20) NOT NULL DEFAULT 'ACRE',
    district VARCHAR(80) NOT NULL,
    farm_location VARCHAR(180) DEFAULT NULL,
    sowing_date DATE DEFAULT NULL,
    expected_harvest_date DATE DEFAULT NULL,
    season VARCHAR(40) NOT NULL DEFAULT 'Rabi',
    irrigation_method VARCHAR(60) DEFAULT 'Drip',
    growth_stage VARCHAR(40) NOT NULL DEFAULT 'PLANNED',
    crop_status VARCHAR(40) NOT NULL DEFAULT 'PLANNED',
    expected_yield DOUBLE DEFAULT NULL,
    yield_unit VARCHAR(30) DEFAULT 'Quintal',
    notes TEXT,
    archived_to_previous BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_cur_crops_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farmer_previous_crops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    source_current_crop_id BIGINT DEFAULT NULL,
    crop_name VARCHAR(80) NOT NULL,
    variety VARCHAR(100) DEFAULT 'Local',
    cultivated_area DOUBLE DEFAULT NULL,
    area_unit VARCHAR(20) DEFAULT 'ACRE',
    sowing_date DATE DEFAULT NULL,
    harvest_date DATE DEFAULT NULL,
    actual_yield DOUBLE DEFAULT NULL,
    yield_unit VARCHAR(30) DEFAULT 'Quintal',
    selling_price DOUBLE DEFAULT NULL,
    mandi_sold VARCHAR(120) DEFAULT NULL,
    total_revenue DOUBLE DEFAULT NULL,
    cultivation_expenses DOUBLE DEFAULT NULL,
    season VARCHAR(40) NOT NULL DEFAULT 'Rabi',
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prev_crops_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farmer_irrigation_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    current_crop_id BIGINT DEFAULT NULL,
    crop_name VARCHAR(80) NOT NULL,
    irrigation_date DATE NOT NULL,
    water_quantity_liters DOUBLE DEFAULT NULL,
    irrigation_method VARCHAR(60) DEFAULT 'Drip',
    duration_minutes INT DEFAULT NULL,
    task_status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    notes VARCHAR(500) DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_irr_logs_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farmer_fertilizer_logs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    current_crop_id BIGINT DEFAULT NULL,
    crop_name VARCHAR(80) NOT NULL,
    fertilizer_name VARCHAR(120) NOT NULL,
    nutrient_category VARCHAR(60) DEFAULT NULL,
    application_date DATE NOT NULL,
    quantity DOUBLE DEFAULT NULL,
    quantity_unit VARCHAR(30) DEFAULT 'kg',
    area_treated DOUBLE DEFAULT NULL,
    application_method VARCHAR(80) DEFAULT 'Soil Application',
    growth_stage VARCHAR(40) DEFAULT NULL,
    notes VARCHAR(500) DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fert_logs_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farmer_disease_analyses (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    current_crop_id BIGINT DEFAULT NULL,
    selected_crop VARCHAR(80) DEFAULT NULL,
    identified_crop VARCHAR(80) DEFAULT NULL,
    predicted_disease VARCHAR(160) NOT NULL,
    disease_key VARCHAR(120) DEFAULT NULL,
    confidence_pct DOUBLE DEFAULT NULL,
    is_healthy BOOLEAN DEFAULT FALSE,
    reliable BOOLEAN DEFAULT FALSE,
    model_architecture VARCHAR(80) DEFAULT NULL,
    image_path VARCHAR(500) NOT NULL,
    original_filename VARCHAR(255) DEFAULT NULL,
    precautions_summary TEXT,
    farmer_feedback VARCHAR(500) DEFAULT NULL,
    analysis_date TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_dis_analyses_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farmer_crop_alerts (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    current_crop_id BIGINT DEFAULT NULL,
    crop_name VARCHAR(80) DEFAULT NULL,
    alert_type VARCHAR(40) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'INFO',
    title_en VARCHAR(200) NOT NULL,
    title_mr VARCHAR(250) DEFAULT NULL,
    title_hi VARCHAR(250) DEFAULT NULL,
    reason_en VARCHAR(500) NOT NULL,
    reason_mr VARCHAR(600) DEFAULT NULL,
    reason_hi VARCHAR(600) DEFAULT NULL,
    alert_date DATE NOT NULL,
    resolved BOOLEAN NOT NULL DEFAULT FALSE,
    resolved_at TIMESTAMP DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_crop_alerts_farmer FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE INDEX idx_cur_crops_farmer ON farmer_current_crops(farmer_id);
CREATE INDEX idx_prev_crops_farmer ON farmer_previous_crops(farmer_id);
CREATE INDEX idx_irr_logs_farmer ON farmer_irrigation_logs(farmer_id);
CREATE INDEX idx_fert_logs_farmer ON farmer_fertilizer_logs(farmer_id);
CREATE INDEX idx_dis_analyses_farmer ON farmer_disease_analyses(farmer_id);
CREATE INDEX idx_crop_alerts_farmer ON farmer_crop_alerts(farmer_id);
