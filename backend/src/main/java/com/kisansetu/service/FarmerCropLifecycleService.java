package com.kisansetu.service;

import com.kisansetu.entity.*;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class FarmerCropLifecycleService {

    private static final List<String> ALLOWED_STAGES = Arrays.asList(
            "PLANNED", "SOWN", "GROWING", "FLOWERING", "FRUITING", "HARVESTING", "HARVESTED", "CANCELLED"
    );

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

    private Farmer requireFarmer(Long userId) {
        return farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
    }

    @Transactional(readOnly = true)
    public List<FarmerCurrentCrop> getCurrentCrops(Long userId) {
        Farmer farmer = requireFarmer(userId);
        return currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId());
    }

    @Transactional
    public FarmerCurrentCrop addCurrentCrop(Long userId, Map<String, Object> req) {
        Farmer farmer = requireFarmer(userId);
        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);

        String cropName = nonBlankStr(req.get("cropName"), null);
        if (cropName == null) throw new BadRequestException("Crop name is required.");
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(cropName);

        Double area = parseDouble(req.get("cultivatedArea"));
        if (area == null || area <= 0 || area > 10000) {
            throw new BadRequestException("Cultivated area must be a positive number.");
        }

        FarmerCurrentCrop crop = new FarmerCurrentCrop();
        crop.setFarmer(farmer);
        crop.setCropName(stdCrop);
        crop.setVariety(nonBlankStr(req.get("variety"), "Local"));
        crop.setCultivatedArea(round2(area));
        crop.setAreaUnit(normalizeUnit(nonBlankStr(req.get("areaUnit"), farm != null ? farm.getLandUnit() : "ACRE")));
        crop.setDistrict(MarketRecordIngestionService.normalizeDistrict(nonBlankStr(req.get("district"), farmer.getDistrict())));
        String defaultLoc = buildFarmLocation(farmer);
        crop.setFarmLocation(nonBlankStr(req.get("farmLocation"), defaultLoc));

        LocalDate sowDate = parseDateObj(req.get("sowingDate"));
        LocalDate harvDate = parseDateObj(req.get("expectedHarvestDate"));
        crop.setSowingDate(sowDate);
        if (harvDate == null && sowDate != null) {
            int dur = AgronomicCatalog.getProfile(stdCrop).durationDays;
            crop.setExpectedHarvestDate(sowDate.plusDays(dur));
        } else {
            crop.setExpectedHarvestDate(harvDate);
        }

        crop.setSeason(nonBlankStr(req.get("season"), farm != null && farm.getSowingSeason() != null ? farm.getSowingSeason() : "Rabi"));
        crop.setIrrigationMethod(nonBlankStr(req.get("irrigationMethod"), farm != null && farm.getIrrigationType() != null ? farm.getIrrigationType() : "Drip"));

        String stage = normalizeStage(nonBlankStr(req.get("growthStage"), nonBlankStr(req.get("cropStatus"), "PLANNED")));
        crop.setGrowthStage(stage);
        crop.setCropStatus(stage);
        crop.setExpectedYield(parseDouble(req.get("expectedYield")));
        crop.setYieldUnit(nonBlankStr(req.get("yieldUnit"), "Quintal"));
        crop.setNotes(nonBlankStr(req.get("notes"), null));
        crop.setArchivedToPrevious(false);
        crop.setIsDemo(Boolean.TRUE.equals(farmer.getIsDemo()));

        FarmerCurrentCrop saved = currentCropRepository.save(crop);
        syncFarmCurrentCropsSummary(farmer);
        return saved;
    }

    @Transactional
    public FarmerCurrentCrop updateCurrentCrop(Long userId, Long cropId, Map<String, Object> req) {
        Farmer farmer = requireFarmer(userId);
        FarmerCurrentCrop crop = currentCropRepository.findByIdAndFarmerId(cropId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CurrentCrop", "id", cropId));

        if (req.containsKey("cropName") && nonBlankStr(req.get("cropName"), null) != null) {
            crop.setCropName(CropTaxonomyCatalog.standardizeCropName(nonBlankStr(req.get("cropName"), crop.getCropName())));
        }
        if (req.containsKey("variety")) crop.setVariety(nonBlankStr(req.get("variety"), "Local"));
        if (req.containsKey("cultivatedArea")) {
            Double a = parseDouble(req.get("cultivatedArea"));
            if (a == null || a <= 0) throw new BadRequestException("Cultivated area must be positive.");
            crop.setCultivatedArea(round2(a));
        }
        if (req.containsKey("areaUnit")) crop.setAreaUnit(normalizeUnit(nonBlankStr(req.get("areaUnit"), crop.getAreaUnit())));
        if (req.containsKey("district") && nonBlankStr(req.get("district"), null) != null) {
            crop.setDistrict(MarketRecordIngestionService.normalizeDistrict(nonBlankStr(req.get("district"), crop.getDistrict())));
        }
        if (req.containsKey("farmLocation")) crop.setFarmLocation(nonBlankStr(req.get("farmLocation"), crop.getFarmLocation()));
        if (req.containsKey("sowingDate")) crop.setSowingDate(parseDateObj(req.get("sowingDate")));
        if (req.containsKey("expectedHarvestDate")) crop.setExpectedHarvestDate(parseDateObj(req.get("expectedHarvestDate")));
        if (req.containsKey("season")) crop.setSeason(nonBlankStr(req.get("season"), crop.getSeason()));
        if (req.containsKey("irrigationMethod")) crop.setIrrigationMethod(nonBlankStr(req.get("irrigationMethod"), crop.getIrrigationMethod()));
        if (req.containsKey("growthStage") || req.containsKey("cropStatus")) {
            String next = normalizeStage(nonBlankStr(req.get("growthStage"), nonBlankStr(req.get("cropStatus"), crop.getGrowthStage())));
            crop.setGrowthStage(next);
            crop.setCropStatus(next);
        }
        if (req.containsKey("expectedYield")) crop.setExpectedYield(parseDouble(req.get("expectedYield")));
        if (req.containsKey("yieldUnit")) crop.setYieldUnit(nonBlankStr(req.get("yieldUnit"), "Quintal"));
        if (req.containsKey("notes")) crop.setNotes(nonBlankStr(req.get("notes"), null));

        FarmerCurrentCrop saved = currentCropRepository.save(crop);
        syncFarmCurrentCropsSummary(farmer);
        return saved;
    }

    @Transactional
    public void deleteCurrentCrop(Long userId, Long cropId) {
        Farmer farmer = requireFarmer(userId);
        FarmerCurrentCrop crop = currentCropRepository.findByIdAndFarmerId(cropId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CurrentCrop", "id", cropId));
        currentCropRepository.delete(crop);
        syncFarmCurrentCropsSummary(farmer);
    }

    @Transactional
    public Map<String, Object> markCropHarvested(Long userId, Long cropId, Map<String, Object> req) {
        Farmer farmer = requireFarmer(userId);
        FarmerCurrentCrop crop = currentCropRepository.findByIdAndFarmerId(cropId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CurrentCrop", "id", cropId));

        crop.setGrowthStage("HARVESTED");
        crop.setCropStatus("HARVESTED");

        boolean moveToPrev = req == null || req.get("moveToPrevious") == null || Boolean.parseBoolean(String.valueOf(req.get("moveToPrevious")));
        FarmerPreviousCrop savedPrev = null;
        if (moveToPrev) {
            FarmerPreviousCrop prev = new FarmerPreviousCrop();
            prev.setFarmer(farmer);
            prev.setSourceCurrentCropId(crop.getId());
            prev.setCropName(crop.getCropName());
            prev.setVariety(crop.getVariety());
            prev.setCultivatedArea(crop.getCultivatedArea());
            prev.setAreaUnit(crop.getAreaUnit());
            prev.setSowingDate(crop.getSowingDate());
            LocalDate hDate = req != null ? parseDateObj(req.get("harvestDate")) : null;
            LocalDate resolvedHarv = hDate != null ? hDate : LocalDate.now();
            prev.setHarvestDate(resolvedHarv);
            prev.setCropYear(resolvedHarv.getYear());
            prev.setSeason(nonBlankStr(req != null ? req.get("season") : null, crop.getSeason()));
            prev.setIsDemo(Boolean.TRUE.equals(farmer.getIsDemo()));
            prev.setYieldUnit(nonBlankStr(req != null ? req.get("yieldUnit") : null, crop.getYieldUnit() != null ? crop.getYieldUnit() : "Quintal"));

            Double actYield = req != null ? parseDouble(req.get("actualYield")) : null;
            Double sellPrice = req != null ? parseDouble(req.get("sellingPrice")) : null;
            Double totRev = req != null ? parseDouble(req.get("totalRevenue")) : null;
            Double exp = req != null ? parseDouble(req.get("cultivationExpenses")) : null;

            prev.setActualYield(actYield);
            prev.setSellingPrice(sellPrice);
            prev.setMandiSold(nonBlankStr(req != null ? req.get("mandiSold") : null, null));
            // Only compute revenue if farmer entered both actual yield & selling price; never invent!
            if (totRev == null && actYield != null && sellPrice != null) {
                totRev = round2(actYield * sellPrice);
            }
            prev.setTotalRevenue(totRev);
            prev.setCultivationExpenses(exp);
            prev.setNotes(nonBlankStr(req != null ? req.get("notes") : null, crop.getNotes()));

            savedPrev = previousCropRepository.save(prev);
            crop.setArchivedToPrevious(true);
        }
        FarmerCurrentCrop updated = currentCropRepository.save(crop);
        syncFarmCurrentCropsSummary(farmer);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("currentCrop", updated);
        out.put("previousCrop", savedPrev);
        out.put("movedToPrevious", savedPrev != null);
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getPreviousCropsSummary(Long userId) {
        Farmer farmer = requireFarmer(userId);
        List<FarmerPreviousCrop> list = previousCropRepository.findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(farmer.getId());

        Map<String, Map<String, Object>> cropAgg = new LinkedHashMap<>();
        Map<String, Map<String, Object>> seasonAgg = new LinkedHashMap<>();

        for (FarmerPreviousCrop p : list) {
            String cname = p.getCropName();
            Map<String, Object> ca = cropAgg.computeIfAbsent(cname, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("cropName", k);
                m.put("recordsCount", 0);
                m.put("totalArea", 0.0);
                m.put("totalActualYield", 0.0);
                m.put("yieldRecordsCount", 0);
                m.put("totalRevenue", 0.0);
                m.put("revenueRecordsCount", 0);
                m.put("totalExpenses", 0.0);
                m.put("expenseRecordsCount", 0);
                return m;
            });
            ca.put("recordsCount", ((Number) ca.get("recordsCount")).intValue() + 1);
            if (p.getCultivatedArea() != null) {
                ca.put("totalArea", round2(((Number) ca.get("totalArea")).doubleValue() + toAcres(p.getCultivatedArea(), p.getAreaUnit())));
            }
            if (p.getActualYield() != null) {
                ca.put("totalActualYield", round2(((Number) ca.get("totalActualYield")).doubleValue() + p.getActualYield()));
                ca.put("yieldRecordsCount", ((Number) ca.get("yieldRecordsCount")).intValue() + 1);
            }
            if (p.getTotalRevenue() != null) {
                ca.put("totalRevenue", round2(((Number) ca.get("totalRevenue")).doubleValue() + p.getTotalRevenue()));
                ca.put("revenueRecordsCount", ((Number) ca.get("revenueRecordsCount")).intValue() + 1);
            }
            if (p.getCultivationExpenses() != null) {
                ca.put("totalExpenses", round2(((Number) ca.get("totalExpenses")).doubleValue() + p.getCultivationExpenses()));
                ca.put("expenseRecordsCount", ((Number) ca.get("expenseRecordsCount")).intValue() + 1);
            }

            String seasonKey = p.getSeason() != null ? p.getSeason() : "Unknown";
            Map<String, Object> sa = seasonAgg.computeIfAbsent(seasonKey, k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("season", k);
                m.put("cropsCount", 0);
                m.put("totalYieldQuintals", 0.0);
                m.put("yieldCount", 0);
                m.put("totalRevenue", 0.0);
                m.put("revenueCount", 0);
                return m;
            });
            sa.put("cropsCount", ((Number) sa.get("cropsCount")).intValue() + 1);
            if (p.getActualYield() != null) {
                sa.put("totalYieldQuintals", round2(((Number) sa.get("totalYieldQuintals")).doubleValue() + p.getActualYield()));
                sa.put("yieldCount", ((Number) sa.get("yieldCount")).intValue() + 1);
            }
            if (p.getTotalRevenue() != null) {
                sa.put("totalRevenue", round2(((Number) sa.get("totalRevenue")).doubleValue() + p.getTotalRevenue()));
                sa.put("revenueCount", ((Number) sa.get("revenueCount")).intValue() + 1);
            }
        }

        // Compute net profit strictly ONLY where both actual revenue & actual expenses were recorded
        for (Map<String, Object> ca : cropAgg.values()) {
            int revCnt = ((Number) ca.get("revenueRecordsCount")).intValue();
            int expCnt = ((Number) ca.get("expenseRecordsCount")).intValue();
            if (revCnt > 0 && expCnt > 0) {
                double rev = ((Number) ca.get("totalRevenue")).doubleValue();
                double exp = ((Number) ca.get("totalExpenses")).doubleValue();
                ca.put("netProfit", round2(rev - exp));
            } else {
                ca.put("netProfit", null);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("records", list);
        out.put("cropSummaries", new ArrayList<>(cropAgg.values()));
        out.put("seasonComparisons", new ArrayList<>(seasonAgg.values()));
        return out;
    }

    @Transactional
    public FarmerPreviousCrop addPreviousCrop(Long userId, Map<String, Object> req) {
        Farmer farmer = requireFarmer(userId);
        String cropName = nonBlankStr(req.get("cropName"), null);
        if (cropName == null) throw new BadRequestException("Crop name is required.");

        FarmerPreviousCrop prev = new FarmerPreviousCrop();
        prev.setFarmer(farmer);
        prev.setCropName(CropTaxonomyCatalog.standardizeCropName(cropName));
        prev.setVariety(nonBlankStr(req.get("variety"), "Local"));
        prev.setCultivatedArea(parseDouble(req.get("cultivatedArea")));
        prev.setAreaUnit(normalizeUnit(nonBlankStr(req.get("areaUnit"), "ACRE")));
        LocalDate sowD = parseDateObj(req.get("sowingDate"));
        LocalDate harvD = parseDateObj(req.get("harvestDate"));
        prev.setSowingDate(sowD);
        prev.setHarvestDate(harvD);
        Integer yearObj = req.get("cropYear") instanceof Number ? ((Number) req.get("cropYear")).intValue() : (harvD != null ? harvD.getYear() : null);
        prev.setCropYear(yearObj);
        prev.setSowingPeriod(nonBlankStr(req.get("sowingPeriod"), null));
        prev.setHarvestPeriod(nonBlankStr(req.get("harvestPeriod"), null));
        prev.setIsDemo(Boolean.TRUE.equals(farmer.getIsDemo()));
        Double actYield = parseDouble(req.get("actualYield"));
        Double sellPrice = parseDouble(req.get("sellingPrice"));
        Double rev = parseDouble(req.get("totalRevenue"));
        if (rev == null && actYield != null && sellPrice != null) {
            rev = round2(actYield * sellPrice);
        }
        prev.setActualYield(actYield);
        prev.setYieldUnit(nonBlankStr(req.get("yieldUnit"), "Quintal"));
        prev.setSellingPrice(sellPrice);
        prev.setMandiSold(nonBlankStr(req.get("mandiSold"), null));
        prev.setTotalRevenue(rev);
        prev.setCultivationExpenses(parseDouble(req.get("cultivationExpenses")));
        prev.setSeason(nonBlankStr(req.get("season"), "Rabi"));
        prev.setNotes(nonBlankStr(req.get("notes"), null));
        return previousCropRepository.save(prev);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getFarmingProgress(Long userId) {
        Farmer farmer = requireFarmer(userId);
        return getFarmingProgressForFarmerId(farmer.getId());
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getFarmingProgressForFarmerId(Long farmerId) {
        List<FarmerCurrentCrop> allCurrent = currentCropRepository.findByFarmerIdOrderByCreatedAtDesc(farmerId);

        String[] buckets = new String[]{"PLANNED", "SOWN", "GROWING", "FLOWERING_FRUITING", "HARVESTING", "HARVESTED"};
        Map<String, List<FarmerCurrentCrop>> grouped = new LinkedHashMap<>();
        for (String b : buckets) grouped.put(b, new ArrayList<>());

        int activeCount = 0;
        double totalAcres = 0.0;
        Map<String, Double> cropAreaAcres = new LinkedHashMap<>();

        for (FarmerCurrentCrop c : allCurrent) {
            String raw = c.getCropStatus() != null ? c.getCropStatus().toUpperCase() : "PLANNED";
            String bucket;
            if ("FLOWERING".equals(raw) || "FRUITING".equals(raw)) {
                bucket = "FLOWERING_FRUITING";
            } else if (grouped.containsKey(raw)) {
                bucket = raw;
            } else {
                bucket = "PLANNED";
            }
            grouped.get(bucket).add(c);
            if (!"HARVESTED".equals(bucket) && !Boolean.TRUE.equals(c.getArchivedToPrevious())) {
                activeCount++;
                double ac = toAcres(c.getCultivatedArea(), c.getAreaUnit());
                totalAcres += ac;
                cropAreaAcres.put(c.getCropName(), round2(cropAreaAcres.getOrDefault(c.getCropName(), 0.0) + ac));
            }
        }

        int totalCrops = allCurrent.size();
        List<Map<String, Object>> slices = new ArrayList<>();
        for (String b : buckets) {
            List<FarmerCurrentCrop> list = grouped.get(b);
            double pct = totalCrops > 0 ? round1((list.size() * 100.0) / totalCrops) : 0.0;
            Map<String, Object> slice = new LinkedHashMap<>();
            slice.put("stageKey", b);
            slice.put("count", list.size());
            slice.put("percentage", pct);
            slice.put("crops", list);
            slices.add(slice);
        }

        List<Map<String, Object>> areaDistribution = new ArrayList<>();
        for (Map.Entry<String, Double> e : cropAreaAcres.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("cropName", e.getKey());
            item.put("acres", e.getValue());
            item.put("percentage", totalAcres > 0 ? round1((e.getValue() * 100.0) / totalAcres) : 0.0);
            areaDistribution.add(item);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("measurementUnit", "CROP_COUNT");
        out.put("totalCrops", totalCrops);
        out.put("activeCropsCount", activeCount);
        out.put("totalActiveAcres", round2(totalAcres));
        out.put("slices", slices);
        out.put("areaDistribution", areaDistribution);
        return out;
    }

    @Transactional(readOnly = true)
    public List<FarmerIrrigationLog> getIrrigationLogs(Long userId) {
        Farmer farmer = requireFarmer(userId);
        return irrigationLogRepository.findByFarmerIdOrderByIrrigationDateDescCreatedAtDesc(farmer.getId());
    }

    @Transactional
    public FarmerIrrigationLog addIrrigationLog(Long userId, Map<String, Object> req) {
        Farmer farmer = requireFarmer(userId);
        Long currentCropId = parseLong(req.get("currentCropId"));
        String cropName = nonBlankStr(req.get("cropName"), null);
        if (currentCropId != null) {
            FarmerCurrentCrop cc = currentCropRepository.findByIdAndFarmerId(currentCropId, farmer.getId())
                    .orElseThrow(() -> new BadRequestException("Selected crop does not belong to authenticated farmer."));
            if (cropName == null) cropName = cc.getCropName();
        }
        if (cropName == null) throw new BadRequestException("Crop name is required.");

        LocalDate irrDate = parseDateObj(req.get("irrigationDate"));
        FarmerIrrigationLog log = new FarmerIrrigationLog();
        log.setFarmer(farmer);
        log.setCurrentCropId(currentCropId);
        log.setCropName(CropTaxonomyCatalog.standardizeCropName(cropName));
        log.setIrrigationDate(irrDate != null ? irrDate : LocalDate.now());
        log.setWaterQuantityLiters(parseDouble(req.get("waterQuantityLiters")));
        log.setIrrigationMethod(nonBlankStr(req.get("irrigationMethod"), "Drip"));
        Integer mins = parseInt(req.get("durationMinutes"));
        log.setDurationMinutes(mins);
        String st = nonBlankStr(req.get("taskStatus"), "COMPLETED").toUpperCase();
        log.setTaskStatus("SCHEDULED".equals(st) ? "SCHEDULED" : "COMPLETED");
        log.setNotes(nonBlankStr(req.get("notes"), null));
        return irrigationLogRepository.save(log);
    }

    @Transactional
    public FarmerIrrigationLog markIrrigationCompleted(Long userId, Long logId) {
        Farmer farmer = requireFarmer(userId);
        FarmerIrrigationLog log = irrigationLogRepository.findByIdAndFarmerId(logId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("IrrigationLog", "id", logId));
        log.setTaskStatus("COMPLETED");
        return irrigationLogRepository.save(log);
    }

    @Transactional(readOnly = true)
    public List<FarmerFertilizerLog> getFertilizerLogs(Long userId) {
        Farmer farmer = requireFarmer(userId);
        return fertilizerLogRepository.findByFarmerIdOrderByApplicationDateDescCreatedAtDesc(farmer.getId());
    }

    @Transactional
    public FarmerFertilizerLog addFertilizerLog(Long userId, Map<String, Object> req) {
        Farmer farmer = requireFarmer(userId);
        Long currentCropId = parseLong(req.get("currentCropId"));
        String cropName = nonBlankStr(req.get("cropName"), null);
        if (currentCropId != null) {
            FarmerCurrentCrop cc = currentCropRepository.findByIdAndFarmerId(currentCropId, farmer.getId())
                    .orElseThrow(() -> new BadRequestException("Selected crop does not belong to authenticated farmer."));
            if (cropName == null) cropName = cc.getCropName();
        }
        if (cropName == null) throw new BadRequestException("Crop name is required.");

        String fertName = nonBlankStr(req.get("fertilizerName"), null);
        if (fertName == null) throw new BadRequestException("Fertilizer or organic input name is required.");

        LocalDate appDate = parseDateObj(req.get("applicationDate"));
        FarmerFertilizerLog log = new FarmerFertilizerLog();
        log.setFarmer(farmer);
        log.setCurrentCropId(currentCropId);
        log.setCropName(CropTaxonomyCatalog.standardizeCropName(cropName));
        log.setFertilizerName(fertName);
        log.setNutrientCategory(nonBlankStr(req.get("nutrientCategory"), "NPK_COMPLEX"));
        log.setApplicationDate(appDate != null ? appDate : LocalDate.now());
        log.setQuantity(parseDouble(req.get("quantity")));
        log.setQuantityUnit(nonBlankStr(req.get("quantityUnit"), "kg"));
        log.setAreaTreated(parseDouble(req.get("areaTreated")));
        log.setApplicationMethod(nonBlankStr(req.get("applicationMethod"), "Soil Application"));
        log.setGrowthStage(nonBlankStr(req.get("growthStage"), null));
        log.setNotes(nonBlankStr(req.get("notes"), null));
        return fertilizerLogRepository.save(log);
    }

    private String buildFarmLocation(Farmer f) {
        List<String> parts = new ArrayList<>();
        if (f.getVillage() != null && !f.getVillage().trim().isEmpty()) parts.add(f.getVillage().trim());
        if (f.getTaluka() != null && !f.getTaluka().trim().isEmpty()) parts.add(f.getTaluka().trim());
        if (f.getDistrict() != null && !f.getDistrict().trim().isEmpty()) parts.add(f.getDistrict().trim());
        return String.join(", ", parts);
    }

    private void syncFarmCurrentCropsSummary(Farmer farmer) {
        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);
        if (farm == null) return;
        List<FarmerCurrentCrop> activeRows = currentCropRepository
                .findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId());
        List<String> names = new ArrayList<>();
        for (FarmerCurrentCrop cc : activeRows) {
            String st = cc.getCropStatus() != null ? cc.getCropStatus().toUpperCase() : "";
            if (!"HARVESTED".equals(st) && !"CANCELLED".equals(st) && cc.getCropName() != null) {
                if (!names.contains(cc.getCropName())) names.add(cc.getCropName());
            }
        }
        farm.setCurrentCrops(names.isEmpty() ? null : String.join(", ", names));
        farmRepository.save(farm);
    }

    private String normalizeStage(String raw) {
        String s = raw == null ? "PLANNED" : raw.trim().toUpperCase().replace(" ", "_");
        if (ALLOWED_STAGES.contains(s)) return s;
        if (s.contains("CANCEL")) return "CANCELLED";
        if (s.contains("FLOWER")) return "FLOWERING";
        if (s.contains("FRUIT")) return "FRUITING";
        if (s.contains("HARVESTING")) return "HARVESTING";
        if (s.contains("HARVESTED")) return "HARVESTED";
        if (s.contains("GROW")) return "GROWING";
        if (s.contains("SOW")) return "SOWN";
        return "PLANNED";
    }

    private String normalizeUnit(String u) {
        return (u != null && u.toUpperCase().contains("HEC")) ? "HECTARE" : "ACRE";
    }

    private double toAcres(Double area, String unit) {
        if (area == null || area <= 0) return 0.0;
        return "HECTARE".equalsIgnoreCase(unit) ? area * 2.47105 : area;
    }

    private String nonBlankStr(Object o, String def) {
        if (o == null) return def;
        String s = String.valueOf(o).trim();
        return s.isEmpty() || "null".equalsIgnoreCase(s) ? def : s;
    }

    private Double parseDouble(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try {
            double v = Double.parseDouble(s);
            return Double.isFinite(v) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Integer parseInt(Object o) {
        Double d = parseDouble(o);
        return d != null ? (int) Math.round(d) : null;
    }

    private Long parseLong(Object o) {
        if (o == null) return null;
        String s = String.valueOf(o).trim();
        if (s.isEmpty() || "null".equalsIgnoreCase(s)) return null;
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private LocalDate parseDateObj(Object o) {
        if (o == null) return null;
        return MarketRecordIngestionService.parseDate(String.valueOf(o));
    }

    private double round1(double v) { return Math.round(v * 10.0) / 10.0; }
    private double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
