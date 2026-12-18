package com.kisansetu.service;

import java.util.*;

public final class AgronomicCatalog {

    private AgronomicCatalog() {}

    public static class CropAgronomicProfile {
        public final String name;
        public final String localNameMr;
        public final String localNameHi;
        public final String imageFile;
        public final String rotationFamily;
        public final Set<String> idealSoils;
        public final Set<String> tolerableSoils;
        public final double minPh;
        public final double maxPh;
        public final String waterNeed; // LOW | MEDIUM | HIGH
        public final boolean dripFriendly;
        public final Set<String> seasons; // KHARIF | RABI | ZAID
        public final int durationDays;
        public final double minTempC;
        public final double maxTempC;
        public final double minRainfallMm;
        public final double maxRainfallMm;
        public final double minYieldQPerAcre;
        public final double maxYieldQPerAcre;
        public final double baseCostPerAcre;

        public CropAgronomicProfile(
                String name, String localNameMr, String localNameHi, String imageFile, String rotationFamily,
                Set<String> idealSoils, Set<String> tolerableSoils,
                double minPh, double maxPh, String waterNeed, boolean dripFriendly,
                Set<String> seasons, int durationDays,
                double minTempC, double maxTempC, double minRainfallMm, double maxRainfallMm,
                double minYieldQPerAcre, double maxYieldQPerAcre, double baseCostPerAcre) {
            this.name = name;
            this.localNameMr = localNameMr;
            this.localNameHi = localNameHi;
            this.imageFile = imageFile;
            this.rotationFamily = rotationFamily;
            this.idealSoils = idealSoils;
            this.tolerableSoils = tolerableSoils;
            this.minPh = minPh;
            this.maxPh = maxPh;
            this.waterNeed = waterNeed;
            this.dripFriendly = dripFriendly;
            this.seasons = seasons;
            this.durationDays = durationDays;
            this.minTempC = minTempC;
            this.maxTempC = maxTempC;
            this.minRainfallMm = minRainfallMm;
            this.maxRainfallMm = maxRainfallMm;
            this.minYieldQPerAcre = minYieldQPerAcre;
            this.maxYieldQPerAcre = maxYieldQPerAcre;
            this.baseCostPerAcre = baseCostPerAcre;
        }
    }

    private static Set<String> setOf(String... vals) {
        return Collections.unmodifiableSet(new LinkedHashSet<>(Arrays.asList(vals)));
    }

    private static final Map<String, CropAgronomicProfile> CATALOG = new LinkedHashMap<>();

    static {
        add(new CropAgronomicProfile("Onion", "कांदा", "प्याज", "onion.png", "ALLIUM",
                setOf("black", "alluvial"), setOf("red", "other"), 6.0, 7.8, "MEDIUM", true,
                setOf("RABI", "KHARIF"), 120, 14, 34, 450, 1000, 75, 110, 32000));

        add(new CropAgronomicProfile("Soybean", "सोयाबीन", "सोयाबीन", "soybean.png", "LEGUME",
                setOf("black", "alluvial"), setOf("red", "clay"), 6.0, 7.5, "MEDIUM", false,
                setOf("KHARIF"), 100, 20, 36, 550, 1200, 8, 13, 16500));

        add(new CropAgronomicProfile("Wheat", "गहू", "गेहूं", "wheat.png", "CEREAL",
                setOf("black", "alluvial", "clay"), setOf("red"), 6.0, 8.0, "MEDIUM", false,
                setOf("RABI"), 115, 10, 30, 400, 1100, 14, 21, 18000));

        add(new CropAgronomicProfile("Tomato", "टोमॅटो", "टमाटर", "tomato.png", "SOLANACEAE",
                setOf("red", "alluvial", "black"), setOf("sandy", "other"), 5.8, 7.2, "MEDIUM", true,
                setOf("KHARIF", "RABI", "ZAID"), 90, 16, 34, 450, 1200, 110, 165, 42000));

        add(new CropAgronomicProfile("Cotton", "कापूस", "कपास", "Cotton.png", "MALVACEAE",
                setOf("black"), setOf("alluvial", "red"), 6.0, 8.2, "MEDIUM", true,
                setOf("KHARIF"), 160, 20, 38, 500, 1100, 9, 14, 24000));

        add(new CropAgronomicProfile("Gram", "हरभरा", "चना", "gram.jpg", "LEGUME",
                setOf("black", "alluvial"), setOf("red", "clay"), 6.0, 8.0, "LOW", false,
                setOf("RABI"), 110, 12, 30, 400, 850, 7, 11, 14000));

        add(new CropAgronomicProfile("Groundnut", "भुईमूग", "मूंगफली", "groundnut.jpg", "LEGUME",
                setOf("sandy", "red", "alluvial"), setOf("black"), 6.0, 7.5, "LOW", true,
                setOf("KHARIF", "ZAID"), 110, 20, 37, 450, 1000, 9, 14, 21000));

        add(new CropAgronomicProfile("Maize", "मका", "मक्का", "maize.jpg", "CEREAL",
                setOf("alluvial", "black", "red"), setOf("sandy"), 5.8, 7.8, "MEDIUM", false,
                setOf("KHARIF", "RABI"), 95, 16, 36, 500, 1300, 16, 24, 17500));

        add(new CropAgronomicProfile("Potato", "बटाटा", "आलू", "potato.jpg", "SOLANACEAE",
                setOf("alluvial", "sandy"), setOf("red", "black"), 5.5, 7.0, "MEDIUM", true,
                setOf("RABI", "KHARIF"), 95, 12, 28, 450, 1100, 75, 110, 38000));

        add(new CropAgronomicProfile("Garlic", "लसूण", "लहसुन", "garlic.jpg", "ALLIUM",
                setOf("alluvial", "black"), setOf("red"), 6.0, 7.5, "MEDIUM", true,
                setOf("RABI"), 135, 12, 30, 450, 1000, 30, 45, 45000));

        add(new CropAgronomicProfile("Chili", "मिरची", "मिर्च", "chili.png", "SOLANACEAE",
                setOf("black", "red", "alluvial"), setOf("sandy"), 6.0, 7.5, "MEDIUM", true,
                setOf("KHARIF", "ZAID"), 130, 18, 36, 500, 1200, 35, 55, 36000));

        add(new CropAgronomicProfile("Turmeric", "हळद", "हल्दी", "turmeric.png", "SPICE",
                setOf("red", "alluvial", "black"), setOf("other"), 5.5, 7.5, "HIGH", true,
                setOf("KHARIF"), 240, 20, 35, 750, 2000, 22, 32, 48000));

        add(new CropAgronomicProfile("Rice", "तांदूळ", "चावल", "rice.jpg", "CEREAL",
                setOf("clay", "alluvial"), setOf("black"), 5.5, 7.5, "HIGH", false,
                setOf("KHARIF"), 125, 20, 37, 1000, 2500, 16, 25, 22000));

        add(new CropAgronomicProfile("Sugarcane", "ऊस", "गन्ना", "sugarcane.jpg", "SUGARCANE",
                setOf("black", "alluvial", "clay"), setOf("red"), 6.0, 8.0, "HIGH", true,
                setOf("KHARIF", "RABI"), 360, 18, 38, 850, 2200, 350, 500, 55000));

        add(new CropAgronomicProfile("Jowar", "ज्वारी", "ज्वार", "jowar.jpg", "CEREAL",
                setOf("black", "alluvial"), setOf("red", "sandy"), 6.0, 8.2, "LOW", false,
                setOf("RABI", "KHARIF"), 110, 16, 36, 400, 900, 10, 16, 13000));

        add(new CropAgronomicProfile("Bajra", "बाजरी", "बाजरा", "bajra.jpg", "CEREAL",
                setOf("sandy", "red", "other"), setOf("black", "alluvial"), 5.8, 8.0, "LOW", false,
                setOf("KHARIF"), 90, 20, 40, 350, 750, 9, 15, 11500));

        add(new CropAgronomicProfile("Grapes", "द्राक्षे", "अंगूर", "grapes.jpg", "HORTICULTURE",
                setOf("red", "alluvial", "black"), setOf("other"), 6.2, 7.8, "MEDIUM", true,
                setOf("RABI", "KHARIF"), 150, 14, 34, 450, 900, 90, 130, 85000));

        add(new CropAgronomicProfile("Banana", "केळी", "केला", "banana.jpg", "HORTICULTURE",
                setOf("alluvial", "black"), setOf("red", "clay"), 6.0, 7.8, "HIGH", true,
                setOf("KHARIF", "RABI"), 300, 18, 37, 800, 1900, 220, 310, 68000));
    }

    private static void add(CropAgronomicProfile p) {
        CATALOG.put(p.name.toLowerCase(), p);
    }

    public static List<CropAgronomicProfile> getAllProfiles() {
        return new ArrayList<>(CATALOG.values());
    }

    public static boolean hasExactProfile(String cropName) {
        if (cropName == null || cropName.trim().isEmpty()) return false;
        String normalized = CropTaxonomyCatalog.standardizeCropName(cropName);
        if (CATALOG.containsKey(normalized.toLowerCase())) return true;
        String mNorm = MarketRecordIngestionService.normalizeCropName(cropName);
        return CATALOG.containsKey(mNorm.toLowerCase());
    }

    public static CropAgronomicProfile getProfile(String cropName) {
        String normalized = MarketRecordIngestionService.normalizeCropName(cropName != null ? cropName : "Onion");
        CropAgronomicProfile p = CATALOG.get(normalized.toLowerCase());
        return p != null ? p : CATALOG.get("onion");
    }
}

