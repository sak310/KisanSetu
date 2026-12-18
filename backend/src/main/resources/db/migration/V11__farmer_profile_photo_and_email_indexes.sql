-- =========================================================
-- KisanSetu Database Schema Migration V11
-- Permanent farmer profile photo disk path support
-- =========================================================

ALTER TABLE farmers ADD COLUMN IF NOT EXISTS profile_photo_path VARCHAR(300) DEFAULT NULL;
