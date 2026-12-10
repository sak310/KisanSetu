-- =========================================================
-- KisanSetu Database Schema Migration V1
-- Target Database: MySQL 8.x (Normalized 3NF Architecture)
-- =========================================================

CREATE TABLE IF NOT EXISTS users (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    username VARCHAR(60) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    full_name VARCHAR(120) NOT NULL,
    mobile VARCHAR(20) NOT NULL,
    role VARCHAR(30) NOT NULL DEFAULT 'FARMER',
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farmers (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    state VARCHAR(80) NOT NULL DEFAULT 'Maharashtra',
    district VARCHAR(80) NOT NULL,
    taluka VARCHAR(80) NOT NULL,
    village VARCHAR(80) NOT NULL,
    preferred_language VARCHAR(10) DEFAULT 'en',
    age INT,
    aadhaar_hash VARCHAR(255),
    profile_photo_url LONGTEXT DEFAULT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_farmers_users FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS farms (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    farm_name VARCHAR(120) DEFAULT 'My Farm',
    land_unit VARCHAR(20) DEFAULT 'ACRE',
    total_area DOUBLE NOT NULL DEFAULT 5.0,
    cultivated_area DOUBLE NOT NULL DEFAULT 4.5,
    irrigated_area DOUBLE DEFAULT 3.5,
    rainfed_area DOUBLE DEFAULT 1.5,
    ownership_type VARCHAR(50) DEFAULT 'Owned',
    land_type VARCHAR(60) DEFAULT 'Agricultural Land',
    soil_type VARCHAR(60) DEFAULT 'Black',
    soil_fertility VARCHAR(30) DEFAULT 'Medium',
    soil_ph DOUBLE DEFAULT NULL,
    land_slope VARCHAR(40) DEFAULT NULL,
    irrigation_type VARCHAR(60) DEFAULT 'Drip',
    water_availability VARCHAR(30) DEFAULT 'Medium',
    water_source VARCHAR(60) DEFAULT 'Open Well',
    irrigation_cycles VARCHAR(60) DEFAULT NULL,
    current_crops VARCHAR(255) DEFAULT 'Onion',
    previous_crops VARCHAR(255) DEFAULT 'Soybean, Wheat',
    crop_rotation_history VARCHAR(300) DEFAULT NULL,
    preferred_crops VARCHAR(255) DEFAULT 'Onion, Soybean, Tomato',
    farming_experience_years INT DEFAULT NULL,
    farming_method VARCHAR(40) DEFAULT 'Modern',
    sowing_season VARCHAR(40) DEFAULT 'Rabi',
    expected_sowing_date DATE DEFAULT NULL,
    expected_harvest_period VARCHAR(80) DEFAULT NULL,
    fertilizer_availability VARCHAR(40) DEFAULT 'Available',
    organic_manure_available BOOLEAN DEFAULT TRUE,
    machinery_access VARCHAR(150) DEFAULT NULL,
    farming_constraints VARCHAR(500) DEFAULT NULL,
    soil_test_report_name VARCHAR(200) DEFAULT NULL,
    soil_test_report_data LONGTEXT DEFAULT NULL,
    last_changed_parameters VARCHAR(400) DEFAULT NULL,
    tractor_available BOOLEAN DEFAULT TRUE,
    drip_available BOOLEAN DEFAULT TRUE,
    storage_available BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_farms_farmers FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS crops (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(80) NOT NULL UNIQUE,
    local_name_mr VARCHAR(100),
    local_name_hi VARCHAR(100),
    category VARCHAR(60),
    duration_days INT,
    ideal_soil VARCHAR(100),
    season VARCHAR(50),
    image_url VARCHAR(255),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS crop_history (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farm_id BIGINT NOT NULL,
    crop_id BIGINT NOT NULL,
    season VARCHAR(50) NOT NULL,
    harvest_year INT NOT NULL,
    yield_quintals DOUBLE,
    market_price_received DOUBLE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_crophistory_farms FOREIGN KEY (farm_id) REFERENCES farms(id) ON DELETE CASCADE,
    CONSTRAINT fk_crophistory_crops FOREIGN KEY (crop_id) REFERENCES crops(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS markets (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    district VARCHAR(80) NOT NULL,
    state VARCHAR(80) NOT NULL DEFAULT 'Maharashtra',
    apmc_code VARCHAR(50),
    is_active BOOLEAN DEFAULT TRUE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS market_prices (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    crop_id BIGINT NOT NULL,
    market_id BIGINT NOT NULL,
    modal_price DOUBLE NOT NULL,
    min_price DOUBLE NOT NULL,
    max_price DOUBLE NOT NULL,
    price_date DATE NOT NULL,
    trend VARCHAR(20) DEFAULT 'UP',
    demand_level VARCHAR(20) DEFAULT NULL,
    supply_level VARCHAR(20) DEFAULT NULL,
    arrival_quintals DOUBLE DEFAULT NULL,
    variety VARCHAR(80) DEFAULT 'Other',
    grade VARCHAR(50) DEFAULT NULL,
    commodity_code VARCHAR(30) DEFAULT NULL,
    data_source VARCHAR(60) DEFAULT NULL,
    is_estimated BOOLEAN DEFAULT FALSE,
    CONSTRAINT fk_marketprices_crops FOREIGN KEY (crop_id) REFERENCES crops(id),
    CONSTRAINT fk_marketprices_markets FOREIGN KEY (market_id) REFERENCES markets(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS schemes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(200) NOT NULL,
    title_mr VARCHAR(250),
    title_hi VARCHAR(250),
    category VARCHAR(60) NOT NULL,
    short_description TEXT,
    full_description TEXT,
    eligibility TEXT,
    benefits TEXT,
    application_link VARCHAR(255),
    image_url VARCHAR(255),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS crop_loss_applications (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    farmer_id BIGINT NOT NULL,
    reference_no VARCHAR(60) NOT NULL UNIQUE,
    crop_name VARCHAR(80) NOT NULL,
    cause_of_loss VARCHAR(100) NOT NULL,
    calamity_date DATE NOT NULL,
    affected_area DOUBLE NOT NULL,
    loss_percentage INT NOT NULL,
    expected_compensation DOUBLE,
    status VARCHAR(40) DEFAULT 'UNDER_REVIEW',
    photo_url VARCHAR(255),
    remarks TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_croploss_farmers FOREIGN KEY (farmer_id) REFERENCES farmers(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Indexes for high-frequency queries
CREATE INDEX idx_users_username ON users(username);
CREATE INDEX idx_farmers_user ON farmers(user_id);
CREATE INDEX idx_farms_farmer ON farms(farmer_id);
CREATE INDEX idx_prices_crop_date ON market_prices(crop_id, price_date);
CREATE INDEX idx_prices_market ON market_prices(market_id);
CREATE INDEX idx_schemes_category ON schemes(category);
CREATE INDEX idx_croploss_farmer ON crop_loss_applications(farmer_id);
CREATE INDEX idx_croploss_ref ON crop_loss_applications(reference_no);

