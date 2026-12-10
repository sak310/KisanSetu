-- Ensure all seeded government schemes carry verified official .gov.in / .nic.in links
INSERT INTO schemes (title, title_mr, title_hi, category, short_description, full_description, eligibility, benefits, application_link, image_url, is_active, created_at)
SELECT 'Soil Health Card Scheme', 'मृदा आरोग्य पत्रिका योजना', 'मृदा स्वास्थ्य कार्ड योजना', 'soil',
       'Soil nutrient status testing and crop-wise fertilizer recommendations for farmers.',
       'Soil Health Card Scheme provides farmers with periodic soil nutrient reports and dosage advisories.',
       'All landholding farmers across India.',
       'Free soil health testing and balanced nutrient recommendations.',
       'https://soilhealth.dac.gov.in', 'assets/images/soil-health.png', TRUE, NOW()
WHERE NOT EXISTS (SELECT 1 FROM schemes WHERE title = 'Soil Health Card Scheme');

INSERT INTO schemes (title, title_mr, title_hi, category, short_description, full_description, eligibility, benefits, application_link, image_url, is_active, created_at)
SELECT 'Quality Seed Support Scheme (Seednet India)', 'गुणवत्तापूर्ण बियाणे सहाय्य योजना (सीडनेट)', 'गुणवत्ता बीज सहायता योजना (सीडनेट इंडिया)', 'financial',
       'Certified quality seeds, notified crop varieties, and seed testing/minikit support.',
       'Official Seed Division portal for certified seeds, varietal guidance, and DBT seed support.',
       'Registered farmers and seed producers across notified states.',
       'Certified high-yielding seed access and quality support.',
       'https://seednet.gov.in', 'assets/images/seeds.png', TRUE, NOW()
WHERE NOT EXISTS (SELECT 1 FROM schemes WHERE title LIKE '%Seednet%' OR title LIKE 'Quality Seed%');

