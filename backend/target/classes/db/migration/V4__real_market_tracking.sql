-- =========================================================
-- KisanSetu Migration V4: Real AGMARKNET Tracking & Sync Log
-- =========================================================

ALTER TABLE market_prices
    ADD COLUMN IF NOT EXISTS variety VARCHAR(80) DEFAULT 'Other',
    ADD COLUMN IF NOT EXISTS grade VARCHAR(50) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS commodity_code VARCHAR(30) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS data_source VARCHAR(60) DEFAULT NULL,
    ADD COLUMN IF NOT EXISTS is_estimated BOOLEAN DEFAULT FALSE;

-- Clean out legacy synthetic seed rows so only real AGMARKNET/CSV/API records remain
DELETE FROM market_prices WHERE data_source IS NULL;

CREATE TABLE IF NOT EXISTS market_sync_status (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    source_name VARCHAR(80) NOT NULL,
    resource_id VARCHAR(80),
    last_sync_attempt_at TIMESTAMP NOT NULL,
    last_successful_sync_at TIMESTAMP NULL,
    latest_reporting_date DATE NULL,
    records_fetched INT DEFAULT 0,
    records_inserted INT DEFAULT 0,
    records_skipped_duplicate INT DEFAULT 0,
    status VARCHAR(30),
    message VARCHAR(500)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

