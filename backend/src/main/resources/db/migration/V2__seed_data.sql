-- =========================================================
-- KisanSetu Seed Data Migration V2
-- Provides realistic crops, APMC markets, schemes & sample farmer
-- =========================================================

-- 1. Crops Catalog
INSERT INTO crops (id, name, local_name_mr, local_name_hi, category, duration_days, ideal_soil, season, image_url) VALUES
(1, 'Onion', 'कांदा', 'प्याज', 'Vegetable / Cash Crop', 120, 'Medium Black, Loamy', 'Rabi / Kharif', '../assets/images/onion.png'),
(2, 'Soybean', 'सोयाबीन', 'सोयाबीन', 'Oilseed / Legume', 100, 'Black Cotton Soil', 'Kharif', '../assets/images/soybean.png'),
(3, 'Wheat', 'गहू', 'गेहूं', 'Cereal Grain', 115, 'Clay Loam, Alluvial', 'Rabi', '../assets/images/wheat.png'),
(4, 'Cotton', 'कापूस', 'कपास', 'Fiber / Cash Crop', 160, 'Deep Black Soil', 'Kharif', '../assets/images/cotton.png'),
(5, 'Tomato', 'टोमॅटो', 'टमाटर', 'Vegetable', 90, 'Well-drained Loam', 'All Seasons', '../assets/images/tomato.png'),
(6, 'Chili', 'मिरची', 'मिर्च', 'Spice / Vegetable', 130, 'Light Black, Loam', 'Kharif / Summer', '../assets/images/chili.png'),
(7, 'Turmeric', 'हळद', 'हल्दी', 'Spice / Cash Crop', 240, 'Sandy Loam, Red Loam', 'Kharif', '../assets/images/turmeric.png'),
(8, 'Sugarcane', 'ऊस', 'गन्ना', 'Commercial Cash Crop', 360, 'Heavy Deep Soil', 'Perennial', '../assets/images/sugarcane.png'),
(9, 'Maize', 'मका', 'मक्का', 'Cereal / Fodder', 95, 'Well-aerated Loam', 'Kharif / Rabi', '../assets/images/maize.png'),
(10, 'Groundnut', 'भुईमूग', 'मूंगफली', 'Oilseed', 110, 'Sandy Loam', 'Kharif / Summer', '../assets/images/groundnut.png')
ON DUPLICATE KEY UPDATE name=VALUES(name);

-- 2. APMC Wholesale Markets
INSERT INTO markets (id, name, district, state, apmc_code, is_active) VALUES
(1, 'Nashik Main APMC', 'Nashik', 'Maharashtra', 'MH-NSK-01', TRUE),
(2, 'Lasalgaon APMC (Asia Largest Onion Market)', 'Nashik', 'Maharashtra', 'MH-LSG-02', TRUE),
(3, 'Pune Gultekdi APMC', 'Pune', 'Maharashtra', 'MH-PUN-01', TRUE),
(4, 'Ahmednagar APMC', 'Ahmednagar', 'Maharashtra', 'MH-AHM-01', TRUE),
(5, 'Solapur APMC', 'Solapur', 'Maharashtra', 'MH-SOL-01', TRUE),
(6, 'Kolhapur Market Committee', 'Kolhapur', 'Maharashtra', 'MH-KOL-01', TRUE),
(7, 'Nagpur Kalamna APMC', 'Nagpur', 'Maharashtra', 'MH-NAG-01', TRUE),
(8, 'Latur APMC (Pulses & Oilseed Hub)', 'Latur', 'Maharashtra', 'MH-LAT-01', TRUE)
ON DUPLICATE KEY UPDATE name=VALUES(name);

-- 3. Government Agricultural Schemes
INSERT INTO schemes (id, title, title_mr, title_hi, category, short_description, full_description, eligibility, benefits, application_link, image_url, is_active) VALUES
(1, 'PM-KISAN Samman Nidhi', 'प्रधानमंत्री किसान सन्मान निधी', 'प्रधानमंत्री किसान सम्मान निधि', 'financial',
 'Direct financial support of Rs. 6,000 per year in three installments to farmer families.',
 'The Pradhan Mantri Kisan Samman Nidhi (PM-KISAN) is a central sector scheme with 100% funding from Government of India. Under the scheme, income support of Rs. 6,000/- per year in three equal installments is provided to all landholding farmer families.',
 'All landholding farmer families having cultivable landholding in their names.',
 'Direct cash benefit of Rs. 6,000 per year directly credited into the bank accounts via DBT.',
 'https://pmkisan.gov.in', '../assets/images/pm-kisan.png', TRUE),

(2, 'Pradhan Mantri Fasal Bima Yojana (PMFBY)', 'प्रधानमंत्री पीक विमा योजना', 'प्रधानमंत्री फसल बीमा योजना', 'insurance',
 'Comprehensive crop insurance against natural calamities, pests and diseases.',
 'PMFBY provides comprehensive insurance coverage against failure of the crop thus helping in stabilizing the income of the farmers and encouraging them for adoption of innovative practices. Farmers pay nominal premium (1.5% - 2%) while balance is borne by government.',
 'Farmers growing notified crops in notified areas including sharecroppers and tenant farmers.',
 'Comprehensive risk coverage from pre-sowing to post-harvest loss compensation.',
 'https://pmfby.gov.in', '../assets/images/crop-insurance.png', TRUE),

(3, 'Pradhan Mantri Krishi Sinchayee Yojana (PMKSY)', 'प्रधानमंत्री कृषी सिंचन योजना', 'प्रधानमंत्री कृषि सिंचाई योजना', 'irrigation',
 'Per Drop More Crop - Subsidies up to 55% for drip and sprinkler irrigation systems.',
 'PMKSY focuses on expanding cultivable area under assured irrigation, improve on-farm water use efficiency (Har Khet Ko Pani, More Crop Per Drop) and introduce precision water application technologies.',
 'All categories of farmers with cultivable land and an available water source.',
 'Financial assistance up to 55% for small/marginal farmers and 45% for other farmers for micro-irrigation.',
 'https://pmksy.gov.in', '../assets/images/irrigation.png', TRUE),

(4, 'Soil Health Card Scheme', 'मृदा आरोग्य पत्रिका योजना', 'मृदा स्वास्थ्य कार्ड योजना', 'soil',
 'Free soil nutrient testing and customized fertilizer advisory issued every 2 years.',
 'Soil Health Card gives each farmer crop-wise recommendations of nutrients and fertilizers required for their individual farm to help them improve productivity through judicious use of inputs.',
 'Open to all farmers across all agricultural districts.',
 'Detailed report of 12 soil parameters including N, P, K, pH, and micronutrients.',
 'https://soilhealth.dac.gov.in', '../assets/images/soil-health.png', TRUE),

(5, 'Nanaji Deshmukh Krishi Sanjivani Prakalp (PoCRA)', 'नानाजी देशमुख कृषी संजीवनी प्रकल्प', 'नानाजी देशमुख कृषि संजीवनी परियोजना', 'financial',
 'Climate resilient agriculture support for small and marginal farmers across Maharashtra.',
 'Promotes climate-resilient farming systems, drought adaptation, water harvesting and farm pond subsidies across Marathwada and Vidarbha districts.',
 'Small and marginal farmers residing in eligible project villages of Maharashtra.',
 'Direct subsidy for farm ponds, shade nets, horticulture plantation, and sprinkler units.',
 'https://mahapocra.gov.in', '../assets/images/tractor.png', TRUE)
ON DUPLICATE KEY UPDATE title=VALUES(title);

-- Note: Real AGMARKNET historical & live daily prices are imported by AgmarknetCsvImportService and DataGovMarketSyncService.


