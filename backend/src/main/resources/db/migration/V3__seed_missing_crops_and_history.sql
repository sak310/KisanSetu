-- =========================================================
-- KisanSetu Seed Data Migration V3
-- Adds remaining crops shown on Market Prediction & Satara APMC
-- Safe / idempotent for existing MySQL databases
-- =========================================================

INSERT INTO crops (name, local_name_mr, local_name_hi, category, duration_days, ideal_soil, season, image_url)
SELECT 'Rice', 'तांदूळ', 'चावल', 'Cereal Grain', 125, 'Clayey, Alluvial', 'Kharif', '../assets/images/rice.png'
WHERE NOT EXISTS (SELECT 1 FROM crops WHERE LOWER(name) = 'rice');

INSERT INTO crops (name, local_name_mr, local_name_hi, category, duration_days, ideal_soil, season, image_url)
SELECT 'Garlic', 'लसूण', 'लहसुन', 'Spice / Cash Crop', 135, 'Fertile Loamy Soil', 'Rabi', '../assets/images/garlic.png'
WHERE NOT EXISTS (SELECT 1 FROM crops WHERE LOWER(name) = 'garlic');

INSERT INTO crops (name, local_name_mr, local_name_hi, category, duration_days, ideal_soil, season, image_url)
SELECT 'Potato', 'बटाटा', 'आलू', 'Vegetable', 95, 'Sandy Loam, Loamy', 'Rabi / Kharif', '../assets/images/potato.png'
WHERE NOT EXISTS (SELECT 1 FROM crops WHERE LOWER(name) = 'potato');

INSERT INTO crops (name, local_name_mr, local_name_hi, category, duration_days, ideal_soil, season, image_url)
SELECT 'Gram', 'हरभरा', 'चना', 'Pulse / Rabi Crop', 110, 'Medium Black, Loamy', 'Rabi', '../assets/images/gram.png'
WHERE NOT EXISTS (SELECT 1 FROM crops WHERE LOWER(name) = 'gram');

INSERT INTO markets (name, district, state, apmc_code, is_active)
SELECT 'Satara Market Committee', 'Satara', 'Maharashtra', 'MH-SAT-01', TRUE
WHERE NOT EXISTS (SELECT 1 FROM markets WHERE LOWER(district) = 'satara');

