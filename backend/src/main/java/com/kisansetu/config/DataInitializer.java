package com.kisansetu.config;

import com.kisansetu.entity.*;
import com.kisansetu.repository.*;
import com.kisansetu.service.AgmarknetCsvImportService;
import com.kisansetu.service.HistoricalDataWarehouseService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.util.*;

@Component
public class DataInitializer implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DataInitializer.class);

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private MarketRepository marketRepository;

    @Autowired
    private MarketPriceRepository marketPriceRepository;

    @Autowired
    private SchemeRepository schemeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AgmarknetCsvImportService agmarknetCsvImportService;

    @Autowired
    private HistoricalDataWarehouseService historicalDataWarehouseService;

    @Autowired(required = false)
    private com.kisansetu.service.DemoFarmerSeederService demoFarmerSeederService;

    @Value("${kisansetu.admin.username:admin}")
    private String adminUsername;

    @Value("${kisansetu.admin.password:}")
    private String configuredAdminPassword;

    @Value("${kisansetu.admin.full-name:KisanSetu Administrator}")
    private String adminFullName;

    @Override
    public void run(String... args) throws Exception {
        long startMs = System.currentTimeMillis();
        log.info("Initializing KisanSetu baseline seed data...");

        initDemoFarmer();
        initAdminAccount();
        initCrops();
        initMarkets();
        initSchemes();
        initMarketPrices();
        if (demoFarmerSeederService != null) {
            demoFarmerSeederService.seedDemoFarmersIfNeeded();
        }

        Runtime rt = Runtime.getRuntime();
        long usedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L);
        long maxMb = rt.maxMemory() / (1024L * 1024L);
        log.info("KisanSetu baseline seed data initialized successfully in {}ms (Heap used={}MB / max={}MB).",
                (System.currentTimeMillis() - startMs), usedMb, maxMb);
    }

    private void initDemoFarmer() {
        if (!userRepository.existsByUsername("farmer")) {
            log.info("Creating default demo farmer account: username='farmer'");
            User user = new User(
                    "farmer",
                    passwordEncoder.encode("password123"),
                    "Ramesh Patil",
                    "9876543210",
                    "FARMER"
            );
            User savedUser = userRepository.save(user);

            Farmer farmer = new Farmer(savedUser, "Pune", "Haveli", "Manchar");
            farmer.setState("Maharashtra");
            farmer.setPreferredLanguage("en");
            farmer.setAge(42);
            farmer.setProfilePhotoUrl(null);
            Farmer savedFarmer = farmerRepository.save(farmer);

            Farm farm = new Farm();
            farm.setFarmer(savedFarmer);
            farm.setFarmName("Patil Krishi Farm");
            farm.setLandUnit("ACRE");
            farm.setTotalArea(5.0);
            farm.setCultivatedArea(4.5);
            farm.setIrrigatedArea(3.5);
            farm.setRainfedArea(1.5);
            farm.setOwnershipType("Owned");
            farm.setLandType("Agricultural Land");
            farm.setSoilType("Black");
            farm.setSoilFertility("Medium");
            farm.setSoilPh(7.2);
            farm.setLandSlope("Flat");
            farm.setIrrigationType("Drip");
            farm.setWaterAvailability("Medium");
            farm.setWaterSource("Open Well");
            farm.setIrrigationCycles("Every 2 Days");
            farm.setCurrentCrops("Onion");
            farm.setPreviousCrops("Soybean, Wheat");
            farm.setPreferredCrops("Onion, Soybean, Tomato");
            farm.setFarmingExperienceYears(12);
            farm.setFarmingMethod("Modern");
            farm.setSowingSeason("Rabi");
            farm.setExpectedSowingDate(LocalDate.now());
            farm.setFertilizerAvailability("Available");
            farm.setOrganicManureAvailable(true);
            farm.setMachineryAccess("Tractor, Sprayer");
            farm.setTractorAvailable(true);
            farm.setDripAvailable(true);
            farm.setStorageAvailable(false);
            farmRepository.save(farm);
        }
    }

    private void initAdminAccount() {
        String uname = (adminUsername != null && !adminUsername.trim().isEmpty()) ? adminUsername.trim() : "admin";
        String envPwd = configuredAdminPassword != null ? configuredAdminPassword.trim() : "";

        Optional<User> existingOpt = userRepository.findByUsername(uname);
        if (!envPwd.isEmpty()) {
            User adminUser = existingOpt.orElseGet(() -> new User(
                    uname,
                    passwordEncoder.encode(envPwd),
                    (adminFullName != null && !adminFullName.trim().isEmpty()) ? adminFullName.trim() : "KisanSetu Administrator",
                    "9000000000",
                    "ADMIN"
            ));
            adminUser.setRole("ADMIN");
            adminUser.setActive(true);
            adminUser.setPassword(passwordEncoder.encode(envPwd));
            userRepository.save(adminUser);
            log.info("Initialized/synced ROLE_ADMIN account '{}' from environment configuration (no farmer record created).", uname);
            return;
        }

        if (!userRepository.existsByRoleIgnoreCase("ADMIN")) {
            // Generate one-time cryptographic bootstrap password at runtime — NEVER hardcoded in source code
            byte[] bytes = new byte[12];
            new SecureRandom().nextBytes(bytes);
            String randomPwd = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            User adminUser = new User(
                    uname,
                    passwordEncoder.encode(randomPwd),
                    (adminFullName != null && !adminFullName.trim().isEmpty()) ? adminFullName.trim() : "KisanSetu Administrator",
                    "9000000000",
                    "ADMIN"
            );
            adminUser.setActive(true);
            userRepository.save(adminUser);
            log.warn("Created ROLE_ADMIN account '{}' using random runtime password (set KISANSETU_ADMIN_PASSWORD env var for deterministic Admin login).", uname);
        }
    }

    private void initCrops() {
        log.info("Ensuring complete Maharashtra crop catalog...");
        List<Crop> baselineCrops = Arrays.asList(
                createCrop("Onion", "कांदा", "प्याज", "Vegetable / Cash Crop", 120, "Medium Black, Loamy", "Rabi / Kharif", "assets/images/onion.png"),
                createCrop("Soybean", "सोयाबीन", "सोयाबीन", "Oilseed / Legume", 100, "Black Cotton Soil", "Kharif", "assets/images/soybean.png"),
                createCrop("Wheat", "गहू", "गेहूं", "Cereal Grain", 115, "Clay Loam, Alluvial", "Rabi", "assets/images/wheat.png"),
                createCrop("Cotton", "कापूस", "कपास", "Fiber / Cash Crop", 160, "Deep Black Soil", "Kharif", "assets/images/cotton.png"),
                createCrop("Tomato", "टोमॅटो", "टमाटर", "Vegetable", 90, "Well-drained Loam", "All Seasons", "assets/images/tomato.png"),
                createCrop("Chili", "मिरची", "मिर्च", "Spice / Vegetable", 130, "Light Black, Loam", "Kharif / Summer", "assets/images/chili.png"),
                createCrop("Turmeric", "हळद", "हल्दी", "Spice / Cash Crop", 240, "Sandy Loam, Red Loam", "Kharif", "assets/images/turmeric.png"),
                createCrop("Sugarcane", "ऊस", "गन्ना", "Commercial Cash Crop", 360, "Heavy Deep Soil", "Perennial", "assets/images/sugarcane.png"),
                createCrop("Maize", "मका", "मक्का", "Cereal / Fodder", 95, "Well-aerated Loam", "Kharif / Rabi", "assets/images/maize.png"),
                createCrop("Groundnut", "भुईमूग", "मूंगफली", "Oilseed", 110, "Sandy Loam", "Kharif / Summer", "assets/images/groundnut.png"),
                createCrop("Rice", "तांदूळ", "चावल", "Cereal Grain", 125, "Clayey, Alluvial", "Kharif", "assets/images/rice.png"),
                createCrop("Garlic", "लसूण", "लहसुन", "Spice / Cash Crop", 135, "Fertile Loamy Soil", "Rabi", "assets/images/garlic.png"),
                createCrop("Potato", "बटाटा", "आलू", "Vegetable", 95, "Sandy Loam, Loamy", "Rabi / Kharif", "assets/images/potato.png"),
                createCrop("Gram", "हरभरा", "चना", "Pulse / Rabi Crop", 110, "Medium Black, Loamy", "Rabi", "assets/images/gram.png")
        );

        List<Crop> toSave = new ArrayList<>();
        for (Crop c : baselineCrops) {
            if (!cropRepository.findByNameIgnoreCase(c.getName()).isPresent()) {
                toSave.add(c);
            }
        }
        if (!toSave.isEmpty()) {
            cropRepository.saveAll(toSave);
        }
    }

    private Crop createCrop(String name, String mr, String hi, String category, int days, String soil, String season, String imageUrl) {
        Crop crop = new Crop(name, mr, hi, category, days);
        crop.setIdealSoil(soil);
        crop.setSeason(season);
        crop.setImageUrl(imageUrl);
        return crop;
    }

    private void initMarkets() {
        log.info("Ensuring APMC wholesale markets catalog...");
        List<Market> baselineMarkets = Arrays.asList(
                new Market("Nashik Main APMC", "Nashik", "Maharashtra", "MH-NSK-01"),
                new Market("Lasalgaon APMC (Asia Largest Onion Market)", "Nashik", "Maharashtra", "MH-LSG-02"),
                new Market("Pune Gultekdi APMC", "Pune", "Maharashtra", "MH-PUN-01"),
                new Market("Ahmednagar APMC", "Ahmednagar", "Maharashtra", "MH-AHM-01"),
                new Market("Solapur APMC", "Solapur", "Maharashtra", "MH-SOL-01"),
                new Market("Satara Market Committee", "Satara", "Maharashtra", "MH-SAT-01"),
                new Market("Kolhapur Market Committee", "Kolhapur", "Maharashtra", "MH-KOL-01"),
                new Market("Nagpur Kalamna APMC", "Nagpur", "Maharashtra", "MH-NAG-01"),
                new Market("Latur APMC (Pulses & Oilseed Hub)", "Latur", "Maharashtra", "MH-LAT-01")
        );
        List<Market> existing = marketRepository.findAll();
        Set<String> existingDistricts = new HashSet<>();
        for (Market m : existing) {
            if (m.getDistrict() != null) existingDistricts.add(m.getDistrict().trim().toLowerCase());
        }
        List<Market> toSave = new ArrayList<>();
        for (Market m : baselineMarkets) {
            if (existing.isEmpty() || !existingDistricts.contains(m.getDistrict().trim().toLowerCase())) {
                toSave.add(m);
            }
        }
        if (!toSave.isEmpty()) {
            marketRepository.saveAll(toSave);
        }
    }

    private void initSchemes() {
        if (schemeRepository.count() == 0) {
            log.info("Seeding farmer government assistance schemes...");
            List<Scheme> list = new ArrayList<>();

            Scheme s1 = new Scheme();
            s1.setTitle("PM-KISAN Samman Nidhi");
            s1.setTitleMr("प्रधानमंत्री किसान सन्मान निधी");
            s1.setTitleHi("प्रधानमंत्री किसान सम्मान निधि");
            s1.setCategory("financial");
            s1.setShortDescription("Direct financial support of Rs. 6,000 per year in three installments to farmer families.");
            s1.setFullDescription("The Pradhan Mantri Kisan Samman Nidhi (PM-KISAN) is a central sector scheme with 100% funding from Government of India. Under the scheme, income support of Rs. 6,000/- per year in three equal installments is provided to all landholding farmer families.");
            s1.setEligibility("All landholding farmer families having cultivable landholding in their names.");
            s1.setBenefits("Direct cash benefit of Rs. 6,000 per year directly credited into the bank accounts via DBT.");
            s1.setApplicationLink("https://pmkisan.gov.in");
            s1.setImageUrl("assets/images/pm-kisan.png");
            s1.setIsActive(true);
            list.add(s1);

            Scheme s2 = new Scheme();
            s2.setTitle("Pradhan Mantri Fasal Bima Yojana (PMFBY)");
            s2.setTitleMr("प्रधानमंत्री पीक विमा योजना");
            s2.setTitleHi("प्रधानमंत्री फसल बीमा योजना");
            s2.setCategory("insurance");
            s2.setShortDescription("Comprehensive crop insurance against natural calamities, pests and diseases.");
            s2.setFullDescription("PMFBY provides comprehensive insurance coverage against failure of the crop thus helping in stabilizing the income of the farmers and encouraging them for adoption of innovative practices. Farmers pay nominal premium (1.5% - 2%) while balance is borne by government.");
            s2.setEligibility("Farmers growing notified crops in notified areas including sharecroppers and tenant farmers.");
            s2.setBenefits("Comprehensive risk coverage from pre-sowing to post-harvest loss compensation.");
            s2.setApplicationLink("https://pmfby.gov.in");
            s2.setImageUrl("assets/images/crop-insurance.png");
            s2.setIsActive(true);
            list.add(s2);

            Scheme s3 = new Scheme();
            s3.setTitle("Pradhan Mantri Krishi Sinchayee Yojana (PMKSY)");
            s3.setTitleMr("प्रधानमंत्री कृषी सिंचन योजना");
            s3.setTitleHi("प्रधानमंत्री कृषि सिंचाई योजना");
            s3.setCategory("irrigation");
            s3.setShortDescription("Per Drop More Crop - Subsidies up to 55% for drip and sprinkler irrigation systems.");
            s3.setFullDescription("PMKSY focuses on expanding cultivable area under assured irrigation, improve on-farm water use efficiency (Har Khet Ko Pani, More Crop Per Drop) and introduce precision water application technologies.");
            s3.setEligibility("Farmers owning cultivable agricultural land with an assured water source.");
            s3.setBenefits("Subsidy of up to 55% for small/marginal farmers and 45% for other farmers for micro-irrigation systems.");
            s3.setApplicationLink("https://pmksy.gov.in");
            s3.setImageUrl("assets/images/drip.png");
            s3.setIsActive(true);
            list.add(s3);

            Scheme s4 = new Scheme();
            s4.setTitle("Sub-Mission on Agricultural Mechanization (SMAM)");
            s4.setTitleMr("कृषी यांत्रिकीकरण उप-अभियान");
            s4.setTitleHi("कृषि यंत्रीकरण उप-मिशन");
            s4.setCategory("machinery");
            s4.setShortDescription("Financial subsidy up to 50% for purchasing tractors, rotavators, and modern harvesters.");
            s4.setFullDescription("SMAM aims to increase the reach of farm mechanization to small and marginal farmers and to regions where availability of farm power is low, through establishing custom hiring centres and direct subsidies.");
            s4.setEligibility("Small, marginal, SC/ST, and women farmers are prioritized.");
            s4.setBenefits("40% to 50% subsidy on procurement of farm equipment, tractors and implements.");
            s4.setApplicationLink("https://agrimachinery.nic.in");
            s4.setImageUrl("assets/images/tractor.png");
            s4.setIsActive(true);
            list.add(s4);

            Scheme s5 = new Scheme();
            s5.setTitle("Soil Health Card Scheme");
            s5.setTitleMr("मृदा आरोग्य पत्रिका योजना");
            s5.setTitleHi("मृदा स्वास्थ्य कार्ड योजना");
            s5.setCategory("soil");
            s5.setShortDescription("Soil nutrient status testing and crop-wise fertilizer recommendations for farmers.");
            s5.setFullDescription("Soil Health Card Scheme provides farmers with periodic soil nutrient reports (N, P, K, micronutrients) and dosage advisories to improve soil fertility and crop productivity.");
            s5.setEligibility("All landholding farmers across India.");
            s5.setBenefits("Free soil health testing and balanced nutrient recommendations every 2-3 years.");
            s5.setApplicationLink("https://soilhealth.dac.gov.in");
            s5.setImageUrl("assets/images/soil-health.png");
            s5.setIsActive(true);
            list.add(s5);

            Scheme s6 = new Scheme();
            s6.setTitle("Quality Seed Support Scheme (Seednet India)");
            s6.setTitleMr("गुणवत्तापूर्ण बियाणे सहाय्य योजना (सीडनेट)");
            s6.setTitleHi("गुणवत्ता बीज सहायता योजना (सीडनेट इंडिया)");
            s6.setCategory("financial");
            s6.setShortDescription("Certified quality seeds, notified crop varieties, and seed testing/minikit support.");
            s6.setFullDescription("Department of Agriculture & Farmers Welfare Seednet India portal connects farmers with certified seed varieties, seed certification agencies, and subsidized seed distribution programs.");
            s6.setEligibility("Registered farmers and seed producers across notified states.");
            s6.setBenefits("Certified high-yielding seed access, varietal guidance, and quality testing support.");
            s6.setApplicationLink("https://seednet.gov.in");
            s6.setImageUrl("assets/images/seeds.png");
            s6.setIsActive(true);
            list.add(s6);

            schemeRepository.saveAll(list);
        }
    }

    private void initMarketPrices() {
        agmarknetCsvImportService.importBundledDatasetIfNeeded();
        historicalDataWarehouseService.initializeWarehouseOnStartup();
    }
}

