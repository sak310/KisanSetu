package com.kisansetu.service;

import com.kisansetu.entity.*;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Generates authentic crop-wise growth updates, stage- & weather-aware irrigation schedules,
 * soil/stage/previous-crop fertilizer guidance (with explicit safety & soil-test notices),
 * and synced crop health alerts for the authenticated farmer.
 */
@Service
public class FarmerGuidanceAndAlertsService {

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private FarmerPreviousCropRepository previousCropRepository;

    @Autowired
    private FarmerIrrigationLogRepository irrigationLogRepository;

    @Autowired
    private FarmerFertilizerLogRepository fertilizerLogRepository;

    @Autowired
    private FarmerDiseaseAnalysisRepository diseaseAnalysisRepository;

    @Autowired
    private FarmerCropAlertRepository cropAlertRepository;

    @Autowired
    private WeatherService weatherService;

    @Transactional
    public Map<String, Object> buildUnifiedFarmGuidance(Long userId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);

        List<FarmerCurrentCrop> activeCrops = currentCropRepository
                .findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId());
        List<FarmerPreviousCrop> prevCrops = previousCropRepository
                .findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(farmer.getId());
        List<FarmerIrrigationLog> irrLogs = irrigationLogRepository
                .findByFarmerIdOrderByIrrigationDateDescCreatedAtDesc(farmer.getId());
        List<FarmerFertilizerLog> fertLogs = fertilizerLogRepository
                .findByFarmerIdOrderByApplicationDateDescCreatedAtDesc(farmer.getId());
        List<FarmerDiseaseAnalysis> diseaseLogs = diseaseAnalysisRepository
                .findByFarmerIdOrderByAnalysisDateDesc(farmer.getId());

        String district = farmer.getDistrict() != null && !farmer.getDistrict().trim().isEmpty()
                ? farmer.getDistrict() : "Pune";
        WeatherService.DistrictWeather weather = null;
        try {
            weather = weatherService.getWeatherForDistrict(district);
        } catch (Exception ignored) {}

        double recentRainMm = (weather != null && weather.getPrecipitationMm() != null) ? weather.getPrecipitationMm() : 0.0;
        double forecast3DayRainMm = 0.0;
        int maxForecastRainProb = 0;
        if (weather != null && weather.getForecast() != null) {
            int days = Math.min(3, weather.getForecast().size());
            for (int i = 0; i < days; i++) {
                WeatherService.DailyForecast df = weather.getForecast().get(i);
                if (df.getPrecipitationMm() != null) forecast3DayRainMm += df.getPrecipitationMm();
                if (df.getPrecipProbabilityPct() != null && df.getPrecipProbabilityPct() > maxForecastRainProb) {
                    maxForecastRainProb = df.getPrecipProbabilityPct();
                }
            }
        }
        forecast3DayRainMm = Math.round(forecast3DayRainMm * 10.0) / 10.0;

        String soilType = farm != null && farm.getSoilType() != null ? farm.getSoilType() : "Not provided";
        String soilFertility = farm != null && farm.getSoilFertility() != null ? farm.getSoilFertility() : "Unknown";
        String waterSupply = farm != null && farm.getWaterAvailability() != null ? farm.getWaterAvailability() : "Medium";
        boolean hasSoilTest = farm != null && ((farm.getSoilPh() != null)
                || (farm.getSoilTestReportName() != null && !farm.getSoilTestReportName().trim().isEmpty()));
        boolean hasRainfedPortion = farm != null && farm.getRainfedArea() != null && farm.getRainfedArea() > 0
                && (farm.getIrrigatedArea() == null || farm.getIrrigatedArea() <= 0);

        List<Map<String, Object>> cropUpdates = new ArrayList<>();
        List<Map<String, Object>> irrigationSchedules = new ArrayList<>();
        List<Map<String, Object>> fertilizerGuidance = new ArrayList<>();
        List<FarmerCropAlert> newOrSyncedAlerts = new ArrayList<>();

        int healthyCount = 0;
        int observationCount = 0;
        int diseasedCount = 0;
        LocalDate today = LocalDate.now();

        for (FarmerCurrentCrop c : activeCrops) {
            AgronomicCatalog.CropAgronomicProfile profile = AgronomicCatalog.getProfile(c.getCropName());
            Integer cropAgeDays = c.getSowingDate() != null
                    ? (int) Math.max(0, ChronoUnit.DAYS.between(c.getSowingDate(), today))
                    : null;
            String stage = c.getGrowthStage() != null ? c.getGrowthStage().toUpperCase() : "PLANNED";
            String nextStage = computeNextStage(stage);

            String harvPeriod = c.getExpectedHarvestDate() != null
                    ? c.getExpectedHarvestDate().toString()
                    : ("~ " + profile.durationDays + " days after sowing");

            // A. Crop Updates & Stage Guidance
            Map<String, Object> upd = new LinkedHashMap<>();
            upd.put("cropId", c.getId());
            upd.put("cropName", c.getCropName());
            upd.put("localNameMr", profile.localNameMr);
            upd.put("localNameHi", profile.localNameHi);
            upd.put("variety", c.getVariety());
            upd.put("imageFile", profile.imageFile);
            upd.put("currentStage", stage);
            upd.put("nextStage", nextStage);
            upd.put("cropAgeDays", cropAgeDays);
            upd.put("expectedDurationDays", profile.durationDays);
            upd.put("expectedHarvestPeriod", harvPeriod);
            upd.put("activitiesEn", stageActivities(c.getCropName(), stage, "en"));
            upd.put("activitiesMr", stageActivities(c.getCropName(), stage, "mr"));
            upd.put("activitiesHi", stageActivities(c.getCropName(), stage, "hi"));
            upd.put("pestPrecautionsEn", stagePestPrecautions(c.getCropName(), stage, recentRainMm + forecast3DayRainMm, "en"));
            upd.put("pestPrecautionsMr", stagePestPrecautions(c.getCropName(), stage, recentRainMm + forecast3DayRainMm, "mr"));
            upd.put("pestPrecautionsHi", stagePestPrecautions(c.getCropName(), stage, recentRainMm + forecast3DayRainMm, "hi"));

            // B. Crop- & Weather-specific Irrigation Guidance
            Map<String, Object> irr = buildIrrigationGuidance(
                    c, profile, soilType, waterSupply, hasRainfedPortion,
                    weather, recentRainMm, forecast3DayRainMm, maxForecastRainProb, irrLogs, today);
            upd.put("irrigationSummaryEn", irr.get("intervalLabelEn"));
            upd.put("irrigationSummaryMr", irr.get("intervalLabelMr"));
            upd.put("irrigationSummaryHi", irr.get("intervalLabelHi"));
            irrigationSchedules.add(irr);

            // C. Crop- & Soil-specific Fertilizer & Nutrient Guidance
            Map<String, Object> fert = buildFertilizerGuidance(
                    c, profile, soilType, soilFertility, hasSoilTest, prevCrops, fertLogs);
            upd.put("nutrientSummaryEn", fert.get("recommendedFocusEn"));
            upd.put("nutrientSummaryMr", fert.get("recommendedFocusMr"));
            upd.put("nutrientSummaryHi", fert.get("recommendedFocusHi"));
            fertilizerGuidance.add(fert);

            cropUpdates.add(upd);

            // D. Track Crop Health status & Generate Verified Alerts
            FarmerDiseaseAnalysis latestDis = diseaseLogs.stream()
                    .filter(d -> Objects.equals(d.getCurrentCropId(), c.getId())
                            || c.getCropName().equalsIgnoreCase(d.getIdentifiedCrop())
                            || c.getCropName().equalsIgnoreCase(d.getSelectedCrop()))
                    .findFirst().orElse(null);

            boolean hasRecentDisease = latestDis != null && Boolean.TRUE.equals(latestDis.getReliable()) && !Boolean.TRUE.equals(latestDis.getIsHealthy());
            boolean needsObservation = false;

            if (hasRecentDisease) {
                diseasedCount++;
            } else {
                if (forecast3DayRainMm >= 20.0 || (weather != null && weather.getMaxTempC() != null && weather.getMaxTempC() >= 38.0)) {
                    needsObservation = true;
                }
                if (needsObservation) observationCount++;
                else healthyCount++;
            }

            // Generate non-duplicate verified alerts for today
            if (forecast3DayRainMm >= 20.0 || recentRainMm >= 12.0) {
                ensureAlert(farmer, c, "WEATHER", "WARNING", today,
                        "Heavy Rainfall Expected — Pause Irrigation & Check Drainage",
                        "मुसळधार पावसाचा अंदाज — सिंचन थांबवा व पाण्याचा निचरा करा",
                        "तेज़ बारिश की संभावना — सिंचाई रोकें व जल निकासी जांचें",
                        String.format(Locale.US, "Open-Meteo forecast for %s shows %.1f mm rainfall in next 3 days. Avoid excess irrigation to prevent root rot in %s.", district, forecast3DayRainMm, c.getCropName()),
                        String.format(Locale.US, "%s जिल्ह्यात पुढील ३ दिवसांत %.1f मिमी पावसाचा अंदाज आहे. %s पिकात मुळकुज होऊ नये म्हणून अतिरिक्त पाणी देणे टाळा.", district, forecast3DayRainMm, profile.localNameMr),
                        String.format(Locale.US, "%s जिले में अगले 3 दिनों में %.1f मिमी बारिश संभावित है। %s फसल में जड़ सड़न रोकने के लिए अतिरिक्त सिंचाई न करें।", district, forecast3DayRainMm, profile.localNameHi));
            }
            if (!Boolean.TRUE.equals(irr.get("skipDueToRain")) && irr.get("nextRecommendedDate") != null) {
                LocalDate nextIrr = LocalDate.parse(String.valueOf(irr.get("nextRecommendedDate")));
                if (!nextIrr.isAfter(today.plusDays(1)) && !"HARVESTING".equals(stage) && !"HARVESTED".equals(stage)) {
                    ensureAlert(farmer, c, "IRRIGATION", "INFO", today,
                            "Irrigation Due for " + c.getCropName(),
                            profile.localNameMr + " पिकासाठी सिंचनाची वेळ",
                            profile.localNameHi + " फसल के लिए सिंचाई अनुस्मारक",
                            "Based on " + stage + " stage, " + soilType + " soil and dry forecast (" + forecast3DayRainMm + " mm), inspect soil moisture for irrigation.",
                            stage + " अवस्था, " + soilType + " जमीन व कोरड्या हवामानानुसार जमिनीतील ओलावा तपासून पाणी द्या.",
                            stage + " अवस्था, " + soilType + " मिट्टी और शुष्क मौसम के अनुसार मिट्टी की नमी जांचकर सिंचाई करें।");
                }
            }
            if (c.getExpectedHarvestDate() != null && !c.getExpectedHarvestDate().isBefore(today)
                    && c.getExpectedHarvestDate().isBefore(today.plusDays(12)) && !"HARVESTED".equals(stage)) {
                ensureAlert(farmer, c, "HARVEST", "INFO", today,
                        "Upcoming Harvest Window: " + c.getCropName(),
                        "काढणी कालावधी जवळ आला आहे: " + profile.localNameMr,
                        "कटाई का समय नजदीक है: " + profile.localNameHi,
                        "Expected harvest date is " + c.getExpectedHarvestDate() + ". Plan curing/storage and review Market Prediction & Nearby Mandis.",
                        "अपेक्षित काढणी तारीख " + c.getExpectedHarvestDate() + " आहे. काढणी व जवळच्या मंडीतील भावाचे नियोजन करा.",
                        "अपेक्षित कटाई तिथि " + c.getExpectedHarvestDate() + " है। भंडारण और नजदीकी मंडी भाव की योजना बनाएं।");
            }
        }

        List<FarmerCropAlert> alerts = cropAlertRepository.findByFarmerIdOrderByResolvedAscAlertDateDescIdDesc(farmer.getId());

        Map<String, Object> healthDash = new LinkedHashMap<>();
        healthDash.put("healthyCropsCount", healthyCount);
        healthDash.put("underObservationCount", observationCount);
        healthDash.put("diseaseReportedCount", diseasedCount);
        healthDash.put("recentDiseaseDetections", diseaseLogs.stream().limit(5).toArray());
        healthDash.put("unresolvedAlertsCount", alerts.stream().filter(a -> !Boolean.TRUE.equals(a.getResolved())).count());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("district", district);
        out.put("weather", weather);
        out.put("recentRainMm", recentRainMm);
        out.put("forecast3DayRainMm", forecast3DayRainMm);
        out.put("maxForecastRainProb", maxForecastRainProb);
        out.put("cropUpdates", cropUpdates);
        out.put("irrigationSchedules", irrigationSchedules);
        out.put("fertilizerGuidance", fertilizerGuidance);
        out.put("cropHealthDashboard", healthDash);
        out.put("alerts", alerts);
        return out;
    }

    @Transactional
    public FarmerCropAlert resolveAlert(Long userId, Long alertId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        FarmerCropAlert alert = cropAlertRepository.findByIdAndFarmerId(alertId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CropAlert", "id", alertId));
        alert.setResolved(true);
        alert.setResolvedAt(LocalDateTime.now());
        return cropAlertRepository.save(alert);
    }

    private void ensureAlert(Farmer farmer, FarmerCurrentCrop crop, String type, String sev, LocalDate date,
                             String tEn, String tMr, String tHi, String rEn, String rMr, String rHi) {
        List<FarmerCropAlert> existing = cropAlertRepository.findByFarmerIdOrderByResolvedAscAlertDateDescIdDesc(farmer.getId());
        for (FarmerCropAlert a : existing) {
            if (!Boolean.TRUE.equals(a.getResolved())
                    && Objects.equals(a.getCurrentCropId(), crop.getId())
                    && type.equalsIgnoreCase(a.getAlertType())
                    && date.minusDays(2).isBefore(a.getAlertDate())) {
                return; // Already active recent alert of same type for this crop
            }
        }
        FarmerCropAlert alert = new FarmerCropAlert();
        alert.setFarmer(farmer);
        alert.setCurrentCropId(crop.getId());
        alert.setCropName(crop.getCropName());
        alert.setAlertType(type);
        alert.setSeverity(sev);
        alert.setTitleEn(tEn);
        alert.setTitleMr(tMr);
        alert.setTitleHi(tHi);
        alert.setReasonEn(rEn);
        alert.setReasonMr(rMr);
        alert.setReasonHi(rHi);
        alert.setAlertDate(date);
        alert.setResolved(false);
        cropAlertRepository.save(alert);
    }

    private Map<String, Object> buildIrrigationGuidance(
            FarmerCurrentCrop crop,
            AgronomicCatalog.CropAgronomicProfile profile,
            String soilType,
            String waterSupply,
            boolean rainfedOnly,
            WeatherService.DistrictWeather weather,
            double recentRainMm,
            double forecast3DayRainMm,
            int rainProb,
            List<FarmerIrrigationLog> logs,
            LocalDate today) {
        Map<String, Object> m = new LinkedHashMap<>();
        String stage = crop.getGrowthStage() != null ? crop.getGrowthStage().toUpperCase() : "PLANNED";
        String method = crop.getIrrigationMethod() != null ? crop.getIrrigationMethod() : "Drip";

        // Determine crop + soil + method + stage interval
        int baseDays = "HIGH".equals(profile.waterNeed) ? 4 : ("LOW".equals(profile.waterNeed) ? 10 : 7);
        if (method.toLowerCase().contains("drip")) baseDays = Math.max(2, baseDays - 2);
        if (soilType.toLowerCase().contains("sandy")) baseDays = Math.max(2, baseDays - 1);
        else if (soilType.toLowerCase().contains("black") || soilType.toLowerCase().contains("clay")) baseDays += 1;
        if ("FLOWERING".equals(stage) || "FRUITING".equals(stage)) baseDays = Math.max(2, baseDays - 1);
        if (weather != null && weather.getMaxTempC() != null && weather.getMaxTempC() >= 36.0) baseDays = Math.max(2, baseDays - 1);

        boolean skipDueToRain = (recentRainMm >= 10.0) || (forecast3DayRainMm >= 12.0 && rainProb >= 55);
        boolean holdHarvestDry = "HARVESTING".equals(stage) || "HARVESTED".equals(stage);

        FarmerIrrigationLog lastLog = logs.stream()
                .filter(l -> "COMPLETED".equalsIgnoreCase(l.getTaskStatus())
                        && (Objects.equals(l.getCurrentCropId(), crop.getId()) || crop.getCropName().equalsIgnoreCase(l.getCropName())))
                .findFirst().orElse(null);

        LocalDate baseRefDate = lastLog != null ? lastLog.getIrrigationDate() : (crop.getSowingDate() != null ? crop.getSowingDate() : today);
        LocalDate nextDate = (skipDueToRain || holdHarvestDry) ? null : baseRefDate.plusDays(baseDays);
        if (nextDate != null && nextDate.isBefore(today)) nextDate = today;

        String intervalEn;
        String intervalMr;
        String intervalHi;
        if (holdHarvestDry) {
            intervalEn = "Withhold heavy irrigation during harvesting/curing stage for " + crop.getCropName() + ".";
            intervalMr = profile.localNameMr + " काढणीच्या टप्प्यात जड सिंचन टाळा.";
            intervalHi = profile.localNameHi + " कटाई के समय भारी सिंचाई रोकें।";
        } else if (skipDueToRain) {
            intervalEn = String.format(Locale.US, "Pause irrigation: %.1f mm rainfall expected/recorded (%d%% probability). Re-check soil moisture first.", Math.max(recentRainMm, forecast3DayRainMm), rainProb);
            intervalMr = String.format(Locale.US, "सिंचन टाळा: %.1f मिमी पावसाची शक्यता (%d%%). आधी जमिनीतील ओलावा तपासा.", Math.max(recentRainMm, forecast3DayRainMm), rainProb);
            intervalHi = String.format(Locale.US, "सिंचाई टालें: %.1f मिमी बारिश अनुमानित (%d%% संभावना). पहले मिट्टी की नमी जांचें।", Math.max(recentRainMm, forecast3DayRainMm), rainProb);
        } else if ("Rain-fed".equalsIgnoreCase(method) || rainfedOnly) {
            intervalEn = "Rain-fed crop: depend on rainfall; apply protective life-saving irrigation only during prolonged dry spells if farm pond water is available.";
            intervalMr = "जिरायती पीक: पावसावर अवलंबून; दीर्घ खंड पडल्यास संरक्षित पाणी द्या.";
            intervalHi = "वर्षा आधारित फसल: लंबे सूखे की स्थिति में ही जीवन रक्षक सिंचाई दें।";
        } else {
            intervalEn = "Approximate interval: every " + baseDays + " days via " + method + " (verify root-zone moisture before irrigating).";
            intervalMr = "अंदाजे अंतर: दर " + baseDays + " दिवसांनी (" + method + ") — ओलावा तपासून पाणी द्या.";
            intervalHi = "अनुमानित अंतराल: हर " + baseDays + " दिन (" + method + ") — नमी जांचकर सिंचाई करें।";
        }

        m.put("cropId", crop.getId());
        m.put("cropName", crop.getCropName());
        m.put("localNameMr", profile.localNameMr);
        m.put("localNameHi", profile.localNameHi);
        m.put("growthStage", stage);
        m.put("irrigationMethod", method);
        m.put("waterNeedLevel", profile.waterNeed);
        m.put("recommendedIntervalDays", holdHarvestDry || skipDueToRain ? null : baseDays);
        m.put("skipDueToRain", skipDueToRain);
        m.put("holdForHarvest", holdHarvestDry);
        m.put("nextRecommendedDate", nextDate != null ? nextDate.toString() : null);
        m.put("lastIrrigatedDate", lastLog != null ? lastLog.getIrrigationDate().toString() : null);
        m.put("recentRainMm", recentRainMm);
        m.put("forecast3DayRainMm", forecast3DayRainMm);
        m.put("waterSupplyNote", "Water Availability: " + waterSupply);
        m.put("uncertaintyNoticeEn", "Exact liter volume depends on soil moisture probe/evapotranspiration; use finger-feel soil check before running pump.");
        m.put("uncertaintyNoticeMr", "अचूक पाण्याचे प्रमाण जमिनीतील ओलाव्यावर अवलंबून असते; पाणी देण्यापूर्वी ओलावा तपासा.");
        m.put("uncertaintyNoticeHi", "सटीक पानी की मात्रा मिट्टी की नमी पर निर्भर करती है; सिंचाई से पहले नमी अवश्य जांचें।");
        m.put("waterSavingTipEn", profile.dripFriendly ? "Use drip irrigation & organic mulch around rows to cut evaporation by 25-40%." : "Irrigate during early morning or evening and avoid bund overflow.");
        m.put("waterSavingTipMr", profile.dripFriendly ? "बाष्पीभवन कमी करण्यासाठी ठिबक सिंचन व सेंद्रिय आच्छादन (मल्चिंग) वापरा." : "बाष्पीभवन टाळण्यासाठी सकाळी लवकर किंवा संध्याकाळी पाणी द्या.");
        m.put("waterSavingTipHi", profile.dripFriendly ? "वाष्पीकरण कम करने के लिए ड्रिप सिंचाई व जैविक मल्चिंग अपनाएं।" : "सुबह या शाम के समय सिंचाई करें ताकि पानी की बचत हो।");
        m.put("intervalLabelEn", intervalEn);
        m.put("intervalLabelMr", intervalMr);
        m.put("intervalLabelHi", intervalHi);
        return m;
    }

    private Map<String, Object> buildFertilizerGuidance(
            FarmerCurrentCrop crop,
            AgronomicCatalog.CropAgronomicProfile profile,
            String soilType,
            String soilFertility,
            boolean hasSoilTest,
            List<FarmerPreviousCrop> prevCrops,
            List<FarmerFertilizerLog> logs) {
        Map<String, Object> f = new LinkedHashMap<>();
        String stage = crop.getGrowthStage() != null ? crop.getGrowthStage().toUpperCase() : "PLANNED";
        String family = profile.rotationFamily;
        boolean prevWasLegume = !prevCrops.isEmpty() && ("LEGUME".equals(AgronomicCatalog.getProfile(prevCrops.get(0).getCropName()).rotationFamily));

        String nutrientFocusEn;
        String nutrientFocusMr;
        String nutrientFocusHi;
        String suitableCategories;

        if ("LEGUME".equals(family)) {
            nutrientFocusEn = "Balanced Phosphorus (P), Potassium (K), Sulphur & Rhizobium culture focus; avoid excess Nitrogen (N) as legumes fix atmospheric N.";
            nutrientFocusMr = "संतुलित स्फुरद (P), पालाश (K), गंधक व रायझोबियम जिवाणू संवर्धकावर भर द्या; अतिरिक्त नत्र (N) टाळा.";
            nutrientFocusHi = "संतुलित फॉस्फोरस (P), पोटाश (K), सल्फर व राइज़ोबियम पर ध्यान दें; अधिक नाइट्रोजन (N) से बचें।";
            suitableCategories = "Phosphatic fertilizers (SSP / DAP category), Potash (MOP category), Sulphur, Compost + Rhizobium/PSB biofertilizers";
        } else if ("PLANNED".equals(stage) || "SOWN".equals(stage)) {
            nutrientFocusEn = "Basal Phosphorus (P) & Potassium (K) establishment + well-decomposed Organic FYM; keep initial Nitrogen (N) moderate."
                    + (prevWasLegume ? " (Previous legume crop noted: lower basal N needed.)" : "");
            nutrientFocusMr = "लागवडीसाठी स्फुरद (P), पालाश (K) व कुजलेले शेणखत; सुरुवातीचा नत्र (N) मर्यादित ठेवा.";
            nutrientFocusHi = "बुवाई हेतु फॉस्फोरस (P), पोटाश (K) और सड़ी गोबर खाद; प्रारंभिक नाइट्रोजन (N) मध्यम रखें।";
            suitableCategories = "FYM / Vermicompost, Basal NPK Complex or SSP + MOP categories";
        } else if ("GROWING".equals(stage)) {
            nutrientFocusEn = "Vegetative split Nitrogen (N) support + Micronutrients (Zinc/Boron if deficiency symptoms appear) paired with adequate soil moisture.";
            nutrientFocusMr = "वाढीच्या अवस्थेत विभागून नत्र (N) व कमतरतेनुसार सूक्ष्म अन्नद्रव्ये पुरेश्या ओलाव्यात द्या.";
            nutrientFocusHi = "बढ़वार अवस्था में विभाजित नाइट्रोजन (N) और आवश्यकतानुसार सूक्ष्म पोषक तत्व नमी की उपस्थिति में दें।";
            suitableCategories = "Split Nitrogenous source (Neem-coated Urea category), Water-soluble NPK, Chelated Micronutrients";
        } else if ("FLOWERING".equals(stage) || "FRUITING".equals(stage)) {
            nutrientFocusEn = "Flowering & Bulb/Fruit setting focus: Potassium (K), Calcium & Boron support; stop heavy Nitrogen (N) to prevent excessive leafy growth or rot.";
            nutrientFocusMr = "फुलोरा/फळधारणा अवस्थेत पालाश (K), कॅल्शियम व बोरॉनवर भर द्या; जास्त नत्र (N) देणे थांबवा.";
            nutrientFocusHi = "फूल/फल अवस्था में पोटाश (K), कैल्शियम व बोरॉन पर ध्यान दें; अधिक नाइट्रोजन (N) रोकें।";
            suitableCategories = "Potash-rich water-soluble grades (e.g. 0:52:34 / 0:0:50 category), Calcium/Boron foliar category, Vermicompost";
        } else {
            nutrientFocusEn = "Maturity/Harvest stage: do not apply Nitrogen fertilizers; maintain crop cleanliness and plan post-harvest soil organic matter restoration.";
            nutrientFocusMr = "पक्वता/काढणी टप्प्यात रासायनिक नत्र देऊ नका; काढणीनंतर सेंद्रिय खताचे नियोजन करा.";
            nutrientFocusHi = "पकने/कटाई चरण में नाइट्रोजन खाद न डालें; कटाई के बाद जैविक खाद से मिट्टी सुधारें।";
            suitableCategories = "No chemical top-dressing advised near harvest; post-harvest Green Manure / FYM";
        }

        f.put("cropId", crop.getId());
        f.put("cropName", crop.getCropName());
        f.put("growthStage", stage);
        f.put("cultivatedArea", crop.getCultivatedArea() + " " + crop.getAreaUnit());
        f.put("soilType", soilType + " (Fertility: " + soilFertility + ")");
        f.put("soilTestCompleted", hasSoilTest);
        f.put("needsSoilTestAdvisory", !hasSoilTest);
        f.put("soilTestMessageEn", hasSoilTest
                ? "Follow your uploaded Soil Health Card NPK values for exact field-specific dosing."
                : "Soil Test Recommended: Exact kg/acre NPK dosages depend on laboratory soil-test N-P-K and pH values; consult MPKV/ICAR KVK Soil Health Card before fixed chemical dosing.");
        f.put("soilTestMessageMr", hasSoilTest
                ? "अचूक मात्रेसाठी तुमच्या माती परीक्षण अहवालातील NPK मूल्यांचे पालन करा."
                : "माती परीक्षण आवश्यक: अचूक रासायनिक खत मात्रेसाठी प्रयोगशाळेचा मृदा आरोग्य पत्रिका अहवाल तपासा.");
        f.put("soilTestMessageHi", hasSoilTest
                ? "सटीक मात्रा के लिए अपनी मृदा स्वास्थ्य कार्ड की NPK रिपोर्ट का पालन करें।"
                : "मिट्टी जांच की सलाह: सटीक मात्रा के लिए लैब मृदा परीक्षण (Soil Health Card) अवश्य करवाएं।");
        f.put("recommendedFocusEn", nutrientFocusEn);
        f.put("recommendedFocusMr", nutrientFocusMr);
        f.put("recommendedFocusHi", nutrientFocusHi);
        f.put("suitableCategories", suitableCategories);
        f.put("organicOptionsEn", "Farmyard Manure (FYM), Vermicompost, Jeevamrut, Azotobacter / PSB / Potash Mobilizing Biofertilizers.");
        f.put("safetyPrecautionsEn", "1. Never over-apply urea/nitrogen. 2. Apply when soil has light moisture (not waterlogged or bone-dry). 3. NEVER mix incompatible fertilizers or pesticides in the same tank without verified compatibility chart & agricultural officer advice.");
        f.put("safetyPrecautionsMr", "१. अति युरिया/नत्र वापर टाळा. २. वापस्यावरच खत द्या. ३. तज्ञांच्या सल्ल्याशिवाय कोणतेही खत व कीटकनाशक एकत्र मिसळू नका.");
        f.put("safetyPrecautionsHi", "1. अत्यधिक यूरिया से बचें। 2. हल्की नमी होने पर ही खाद दें। 3. विशेषज्ञ सलाह के बिना उर्वरक और कीटनाशक आपस में न मिलाएं।");
        long prevApplicationsCount = logs.stream()
                .filter(l -> Objects.equals(l.getCurrentCropId(), crop.getId()) || crop.getCropName().equalsIgnoreCase(l.getCropName()))
                .count();
        f.put("loggedApplicationsCount", prevApplicationsCount);
        return f;
    }

    private String computeNextStage(String stage) {
        switch (stage) {
            case "PLANNED": return "SOWN";
            case "SOWN": return "GROWING";
            case "GROWING": return "FLOWERING";
            case "FLOWERING": return "FRUITING";
            case "FRUITING": return "HARVESTING";
            case "HARVESTING": return "HARVESTED";
            default: return "COMPLETED";
        }
    }

    private String stageActivities(String crop, String stage, String lang) {
        if ("mr".equals(lang)) {
            if ("PLANNED".equals(stage) || "SOWN".equals(stage)) return crop + ": प्रमाणित बियाणे, बीजप्रक्रिया आणि मशागत पूर्ण करा.";
            if ("GROWING".equals(stage)) return crop + ": तण नियंत्रण, आंतरमशागत आणि संतुलित खत व्यवस्थापन करा.";
            if ("FLOWERING".equals(stage) || "FRUITING".equals(stage)) return crop + ": फुलोरा व फळधारणा अवस्थेत ताण पडू देऊ नका आणि कीड निरीक्षण करा.";
            return crop + ": काढणी, प्रतवारी आणि सुरक्षित साठवणुकीची तयारी करा.";
        }
        if ("hi".equals(lang)) {
            if ("PLANNED".equals(stage) || "SOWN".equals(stage)) return crop + ": प्रमाणित बीज, बीजोपचार और खेत की तैयारी पूरी करें।";
            if ("GROWING".equals(stage)) return crop + ": निराई-गुड़ाई, खरपतवार नियंत्रण और संतुलित पोषण दें।";
            if ("FLOWERING".equals(stage) || "FRUITING".equals(stage)) return crop + ": फूल व फल बनने की अवस्था में नमी बनाए रखें और कीट निगरानी करें।";
            return crop + ": कटाई, ग्रेडिंग और सुरक्षित भंडारण की तैयारी करें।";
        }
        if ("PLANNED".equals(stage) || "SOWN".equals(stage)) return crop + ": Complete seedbed preparation, certified seed treatment, and initial weed barrier.";
        if ("GROWING".equals(stage)) return crop + ": Perform intercultural weeding, monitor vegetative canopy vigor, and split nutrient feeding.";
        if ("FLOWERING".equals(stage) || "FRUITING".equals(stage)) return crop + ": Maintain uniform root moisture during flowering/fruit/bulb set and scout leaves regularly.";
        return crop + ": Prepare harvesting schedule, curing/drying, grading, and nearby mandi price check.";
    }

    private String stagePestPrecautions(String crop, String stage, double rain3d, String lang) {
        boolean humidRisk = rain3d >= 10.0;
        if ("mr".equals(lang)) {
            return (humidRisk ? "दमट हवामानामुळे बुरशीजन्य रोगांचा (करपा/डाऊनी) धोका वाढू शकतो. " : "")
                    + "पिवळे/निळे चिकट सापळे लावा व संशयित पाने तपासून KVK सल्ला घ्या.";
        }
        if ("hi".equals(lang)) {
            return (humidRisk ? "नमी बढ़ने से फफूंद रोगों (झुलसा/मिल्ड्यू) का खतरा बढ़ सकता है। " : "")
                    + "फेरोमोन/चिपचिपे ट्रैप लगाएं और रोग के लक्षण दिखने पर तुरंत जांच या KVK सलाह लें।";
        }
        return (humidRisk ? "Elevated moisture risk (" + rain3d + " mm rain): monitor closely for fungal blight/mildew lesions. " : "")
                + "Inspect underside of leaves weekly, use yellow/blue sticky traps, and upload leaf photos in Crop Disease Detection if spots appear.";
    }
}
