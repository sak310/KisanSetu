package com.kisansetu.service;

import com.kisansetu.entity.*;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.util.*;

/**
 * Privacy-preserving community crop cultivation & estimated harvest analytics service.
 * Aggregates ONLY verified non-personal plot metrics from farmer_current_crops,
 * isolates 150 DEMO/TEST farmers out of genuine statistics by default,
 * deduplicates distinct farmers across multi-plot holdings,
 * and estimates community harvest strictly from documented DES / agronomic yield benchmarks.
 */
@Service
public class CropStatisticsService {

    private static final double HECTARE_TO_ACRE = 2.47105;

    private static final Set<String> GROWING_STATUSES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "SOWN", "GROWING", "FLOWERING", "FRUITING", "HARVESTING"
    )));

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private FarmerPreviousCropRepository previousCropRepository;

    @Autowired
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private CropMasterRepository cropMasterRepository;

    private static class YieldBenchmark {
        final double tonnesPerHa;
        final String sourceLabel;
        final Integer minYear;
        final Integer maxYear;
        final long sampleCount;

        YieldBenchmark(double tonnesPerHa, String sourceLabel, Integer minYear, Integer maxYear, long sampleCount) {
            this.tonnesPerHa = tonnesPerHa;
            this.sourceLabel = sourceLabel;
            this.minYear = minYear;
            this.maxYear = maxYear;
            this.sampleCount = sampleCount;
        }
    }

    private static class PlotMetric {
        final Long farmerId;
        final String district;
        final String season;
        final String status;
        final double areaHa;
        final double areaAcres;
        final LocalDate sowingDate;
        final LocalDate expectedHarvestDate;
        final boolean isDemo;

        PlotMetric(Long farmerId, String district, String season, String status,
                   double areaHa, double areaAcres, LocalDate sowingDate, LocalDate expectedHarvestDate, boolean isDemo) {
            this.farmerId = farmerId;
            this.district = district;
            this.season = season;
            this.status = status;
            this.areaHa = areaHa;
            this.areaAcres = areaAcres;
            this.sowingDate = sowingDate;
            this.expectedHarvestDate = expectedHarvestDate;
            this.isDemo = isDemo;
        }
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getCropStatisticsForFarmer(Long userId, String cropIdentifier, boolean includeDemo) {
        Farmer authFarmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        List<FarmerCurrentCrop> authCrops = currentCropRepository
                .findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(authFarmer.getId());
        Farm authFarm = farmRepository.findFirstByFarmerId(authFarmer.getId()).orElse(null);

        String resolvedCrop = resolveCropName(cropIdentifier, authCrops, authFarm);
        Map<String, Object> result = buildAggregateStatistics(resolvedCrop, includeDemo, authFarmer, authCrops);
        result.put("farmerCurrentCrops", buildFarmerCurrentCropSelectors(authCrops));
        result.put("availableCrops", buildAvailableCropOptions(authCrops));
        result.put("communityOverview", buildCommunityOverview(includeDemo));
        return result;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDistrictStatisticsForCrop(Long userId, String cropIdentifier, boolean includeDemo) {
        Farmer authFarmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        List<FarmerCurrentCrop> authCrops = currentCropRepository
                .findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(authFarmer.getId());
        Farm authFarm = farmRepository.findFirstByFarmerId(authFarmer.getId()).orElse(null);

        String resolvedCrop = resolveCropName(cropIdentifier, authCrops, authFarm);
        Map<String, Object> full = buildAggregateStatistics(resolvedCrop, includeDemo, authFarmer, authCrops);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cropId", full.get("cropId"));
        out.put("cropName", full.get("cropName"));
        out.put("demoIncluded", full.get("demoIncluded"));
        out.put("dataScope", full.get("dataScope"));
        out.put("distinctDistrictsCount", ((List<?>) full.get("districtBreakdown")).size());
        out.put("districtBreakdown", full.get("districtBreakdown"));
        out.put("dataSource", full.get("dataSource"));
        out.put("reportingPeriod", full.get("reportingPeriod"));
        out.put("lastUpdated", full.get("lastUpdated"));
        return out;
    }

    private Map<String, Object> buildAggregateStatistics(
            String stdCrop,
            boolean includeDemo,
            Farmer authFarmer,
            List<FarmerCurrentCrop> authCrops) {

        Crop catalogCrop = cropRepository.findByNameIgnoreCase(stdCrop).orElse(null);
        CropMaster cropMaster = cropMasterRepository.findByStandardizedNameIgnoreCase(stdCrop).orElse(null);
        Long cropId = catalogCrop != null ? catalogCrop.getId()
                : (cropMaster != null ? cropMaster.getCropId() : null);
        String imageUrl = catalogCrop != null && catalogCrop.getImageUrl() != null
                ? catalogCrop.getImageUrl()
                : resolveDefaultCropImage(stdCrop);
        int durationDays = resolveCropDurationDays(stdCrop, catalogCrop, cropMaster);

        // Fetch only non-PII scalar tuples for requested scope
        List<Object[]> rawRows = currentCropRepository.findAnonymizedPlotsByCropName(stdCrop, includeDemo);

        // Also compute pure genuine count & pure demo count cleanly when viewing default genuine mode
        Set<Long> separateDemoGrowingFarmers = new HashSet<>();
        if (!includeDemo) {
            for (Object[] r : currentCropRepository.findAnonymizedPlotsByCropName(stdCrop, true)) {
                boolean rowIsDemo = Boolean.TRUE.equals(r[11]) || Boolean.TRUE.equals(r[12]) || Boolean.TRUE.equals(r[13]);
                String st = r[4] != null ? String.valueOf(r[4]).trim().toUpperCase(Locale.ROOT) : "PLANNED";
                if (rowIsDemo && GROWING_STATUSES.contains(st)) {
                    separateDemoGrowingFarmers.add(((Number) r[0]).longValue());
                }
            }
        }

        List<PlotMetric> growingPlots = new ArrayList<>();
        Set<Long> growingFarmerIds = new LinkedHashSet<>();
        Set<Long> plannedFarmerIds = new LinkedHashSet<>();
        double totalGrowingHa = 0.0;
        double totalGrowingAcres = 0.0;
        double totalPlannedHa = 0.0;
        int harvestedCount = 0;
        int cancelledCount = 0;

        for (Object[] r : rawRows) {
            Long fId = ((Number) r[0]).longValue();
            String cropDist = r[1] != null ? String.valueOf(r[1]).trim() : "";
            String farmerDist = r[2] != null ? String.valueOf(r[2]).trim() : "";
            String rawDist = !cropDist.isEmpty() ? cropDist : farmerDist;
            String dist = normalizeVerifiedMaharashtraDistrict(rawDist);
            String rawSeason = r[3] != null ? String.valueOf(r[3]).trim() : "";
            String season = !rawSeason.isEmpty() ? normalizeSeason(rawSeason) : "Whole Year";
            String status = r[4] != null ? String.valueOf(r[4]).trim().toUpperCase(Locale.ROOT) : "PLANNED";
            Double rawArea = r[5] instanceof Number ? ((Number) r[5]).doubleValue() : null;
            String unit = r[6] != null ? String.valueOf(r[6]).trim() : "ACRE";
            LocalDate sowDate = (r[7] instanceof LocalDate) ? (LocalDate) r[7] : null;
            LocalDate expHarv = (r[8] instanceof LocalDate) ? (LocalDate) r[8] : null;
            boolean rowDemo = Boolean.TRUE.equals(r[11]) || Boolean.TRUE.equals(r[12]) || Boolean.TRUE.equals(r[13]);

            double areaHa = toHectares(rawArea, unit);
            double areaAc = toAcres(rawArea, unit);

            if (GROWING_STATUSES.contains(status)) {
                growingFarmerIds.add(fId);
                totalGrowingHa += areaHa;
                totalGrowingAcres += areaAc;
                LocalDate computedHarv = expHarv != null ? expHarv : (sowDate != null ? sowDate.plusDays(durationDays) : null);
                growingPlots.add(new PlotMetric(fId, dist, season, status, areaHa, areaAc, sowDate, computedHarv, rowDemo));
            } else if ("PLANNED".equals(status)) {
                plannedFarmerIds.add(fId);
                totalPlannedHa += areaHa;
            } else if ("HARVESTED".equals(status)) {
                harvestedCount++;
            } else if ("CANCELLED".equals(status)) {
                cancelledCount++;
            }
        }

        // Fetch verified DES yield benchmarks in a single aggregate SQL query
        Map<String, YieldBenchmark> distSeasonBenchmarks = new HashMap<>();
        Map<String, YieldBenchmark> distBenchmarks = new HashMap<>();
        YieldBenchmark stateBenchmark = loadDesYieldBenchmarks(stdCrop, distSeasonBenchmarks, distBenchmarks);
        YieldBenchmark agronomicRef = loadAgronomicFallbackBenchmark(stdCrop);

        // Check genuine farmer previous harvest history validation
        long actualFarmerValidationCount = 0;
        Double actualFarmerAvgTonnesHa = null;
        try {
            List<Object[]> prevAgg = previousCropRepository.summarizeGenuineHistoricalYieldKgBasis(stdCrop, includeDemo);
            if (prevAgg != null && !prevAgg.isEmpty()) {
                Object[] pr = prevAgg.get(0);
                long cnt = pr[0] instanceof Number ? ((Number) pr[0]).longValue() : 0L;
                Double avgQuintalsPerHa = pr[1] instanceof Number ? ((Number) pr[1]).doubleValue() : null;
                if (cnt > 0 && avgQuintalsPerHa != null && avgQuintalsPerHa > 0) {
                    actualFarmerValidationCount = cnt;
                    actualFarmerAvgTonnesHa = round2(avgQuintalsPerHa / 10.0); // 10 quintals = 1 tonne
                }
            }
        } catch (Exception ignored) {}

        // Aggregate district-wise metrics & compute community harvest from per-plot area * benchmark
        Map<String, List<PlotMetric>> plotsByDistrict = new LinkedHashMap<>();
        Map<String, Set<Long>> plannedByDistrict = new HashMap<>();
        for (Object[] r : rawRows) {
            String st = r[4] != null ? String.valueOf(r[4]).trim().toUpperCase(Locale.ROOT) : "PLANNED";
            if ("PLANNED".equals(st)) {
                String cD = r[1] != null ? String.valueOf(r[1]).trim() : "";
                String fD = r[2] != null ? String.valueOf(r[2]).trim() : "";
                String d = normalizeVerifiedMaharashtraDistrict(!cD.isEmpty() ? cD : fD);
                if (d != null) {
                    plannedByDistrict.computeIfAbsent(d, k -> new HashSet<>()).add(((Number) r[0]).longValue());
                }
            }
        }

        double coveredAreaHa = 0.0;
        double sumEstimatedTonnes = 0.0;
        LocalDate earliestHarv = null;
        LocalDate latestHarv = null;
        Set<String> sourcesUsed = new LinkedHashSet<>();
        Integer minDesYear = null;
        Integer maxDesYear = null;

        for (PlotMetric pm : growingPlots) {
            if (pm.expectedHarvestDate != null) {
                if (earliestHarv == null || pm.expectedHarvestDate.isBefore(earliestHarv)) earliestHarv = pm.expectedHarvestDate;
                if (latestHarv == null || pm.expectedHarvestDate.isAfter(latestHarv)) latestHarv = pm.expectedHarvestDate;
            }
            if (pm.district != null) {
                plotsByDistrict.computeIfAbsent(pm.district, k -> new ArrayList<>()).add(pm);
            }
            YieldBenchmark bm = selectBestBenchmark(pm.district, pm.season, distSeasonBenchmarks, distBenchmarks, stateBenchmark, agronomicRef);
            if (bm != null && pm.areaHa > 0) {
                coveredAreaHa += pm.areaHa;
                sumEstimatedTonnes += (pm.areaHa * bm.tonnesPerHa);
                sourcesUsed.add(bm.sourceLabel);
                if (bm.minYear != null && (minDesYear == null || bm.minYear < minDesYear)) minDesYear = bm.minYear;
                if (bm.maxYear != null && (maxDesYear == null || bm.maxYear > maxDesYear)) maxDesYear = bm.maxYear;
            }
        }

        double yieldCoveragePct = totalGrowingHa > 0 ? round1((coveredAreaHa * 100.0) / totalGrowingHa) : 0.0;
        boolean hasPlots = !growingPlots.isEmpty();
        boolean harvestEstAvailable = hasPlots && coveredAreaHa > 0 && yieldCoveragePct >= 50.0;
        Double estHarvestTonnes = harvestEstAvailable ? round2(sumEstimatedTonnes) : null;
        Double estHarvestQuintals = harvestEstAvailable ? round2(sumEstimatedTonnes * 10.0) : null;

        // Build district-wise breakdown sorted descending by total cultivated area
        List<Map<String, Object>> districtBreakdown = new ArrayList<>();
        for (Map.Entry<String, List<PlotMetric>> e : plotsByDistrict.entrySet()) {
            String distName = e.getKey();
            List<PlotMetric> dPlots = e.getValue();
            Set<Long> dFarmers = new HashSet<>();
            double dAreaHa = 0.0;
            double dAreaAc = 0.0;
            double dCoveredHa = 0.0;
            double dEstTonnes = 0.0;
            LocalDate dMinHarv = null;
            LocalDate dMaxHarv = null;
            String dSource = null;

            for (PlotMetric pm : dPlots) {
                dFarmers.add(pm.farmerId);
                dAreaHa += pm.areaHa;
                dAreaAc += pm.areaAcres;
                if (pm.expectedHarvestDate != null) {
                    if (dMinHarv == null || pm.expectedHarvestDate.isBefore(dMinHarv)) dMinHarv = pm.expectedHarvestDate;
                    if (dMaxHarv == null || pm.expectedHarvestDate.isAfter(dMaxHarv)) dMaxHarv = pm.expectedHarvestDate;
                }
                YieldBenchmark bm = selectBestBenchmark(distName, pm.season, distSeasonBenchmarks, distBenchmarks, stateBenchmark, agronomicRef);
                if (bm != null && pm.areaHa > 0) {
                    dCoveredHa += pm.areaHa;
                    dEstTonnes += (pm.areaHa * bm.tonnesPerHa);
                    if (dSource == null) dSource = bm.sourceLabel;
                }
            }

            boolean dEstOk = dCoveredHa > 0 && dAreaHa > 0;
            Map<String, Object> dm = new LinkedHashMap<>();
            dm.put("districtName", distName);
            dm.put("distinctFarmersCount", dFarmers.size());
            dm.put("plotsCount", dPlots.size());
            dm.put("plannedFarmersCount", plannedByDistrict.getOrDefault(distName, Collections.emptySet()).size());
            dm.put("totalAreaHectares", round2(dAreaHa));
            dm.put("totalAreaAcres", round2(dAreaAc));
            dm.put("estimatedHarvestAvailable", dEstOk);
            dm.put("estimatedHarvestTonnes", dEstOk ? round2(dEstTonnes) : null);
            dm.put("estimatedHarvestQuintals", dEstOk ? round2(dEstTonnes * 10.0) : null);
            dm.put("yieldTonnesPerHaUsed", (dEstOk && dCoveredHa > 0) ? round2(dEstTonnes / dCoveredHa) : null);
            dm.put("yieldSource", dSource != null ? dSource : "Insufficient yield data");
            dm.put("expectedHarvestPeriod", formatHarvestWindow(dMinHarv, dMaxHarv));
            districtBreakdown.add(dm);
        }
        districtBreakdown.sort((a, b) -> Double.compare(
                ((Number) b.get("totalAreaHectares")).doubleValue(),
                ((Number) a.get("totalAreaHectares")).doubleValue()));

        // Authenticated farmer's own contribution (strictly scoped to authenticated user)
        Map<String, Object> myContrib = buildFarmerContribution(
                stdCrop, authFarmer, authCrops, includeDemo, totalGrowingHa, estHarvestTonnes,
                distSeasonBenchmarks, distBenchmarks, stateBenchmark, agronomicRef);

        String confidenceLevel;
        if (!hasPlots || !harvestEstAvailable) {
            confidenceLevel = "INSUFFICIENT_DATA";
        } else if (sourcesUsed.stream().anyMatch(s -> s.contains("DES")) && yieldCoveragePct >= 90.0 && growingPlots.size() >= 3) {
            confidenceLevel = "HIGH";
        } else if (yieldCoveragePct >= 75.0) {
            confidenceLevel = "MODERATE";
        } else {
            confidenceLevel = "LOW";
        }

        String reportingPeriod = "Active Snapshot (" + LocalDate.now() + ")";
        if (minDesYear != null && maxDesYear != null) {
            reportingPeriod += " + DES APY Yield Baseline (" + minDesYear + "-" + maxDesYear + ")";
        }

        String limitationNotice = null;
        if (!hasPlots) {
            limitationNotice = includeDemo
                    ? "No active growing plots recorded for " + stdCrop + " in selected scope."
                    : "No genuine registered farmers are currently marked as actively growing " + stdCrop + ".";
        } else if (!harvestEstAvailable) {
            limitationNotice = "Insufficient data for reliable harvest estimation.";
        } else if (sourcesUsed.stream().noneMatch(s -> s.contains("DES"))) {
            limitationNotice = "DES district production history unavailable for this crop; using ICAR/KisanSetu agronomic reference yield.";
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cropId", cropId);
        out.put("cropName", stdCrop);
        out.put("imageUrl", imageUrl);
        out.put("durationDays", durationDays);

        out.put("farmersGrowingCount", growingFarmerIds.size());
        out.put("activePlotsCount", growingPlots.size());
        out.put("plannedFarmersCount", plannedFarmerIds.size());
        out.put("plannedAreaHectares", round2(totalPlannedHa));
        out.put("excludedHarvestedCount", harvestedCount);
        out.put("excludedCancelledCount", cancelledCount);

        out.put("totalAreaHectares", round2(totalGrowingHa));
        out.put("totalAreaAcres", round2(totalGrowingAcres));

        out.put("estimatedHarvestAvailable", harvestEstAvailable);
        out.put("estimatedHarvestTonnes", estHarvestTonnes);
        out.put("estimatedHarvestQuintals", estHarvestQuintals);
        out.put("harvestUnit", "Tonnes");
        out.put("estimationFormula", "Community Estimated Tonnes = SUM(plot_cultivated_ha * regional_yield_tonnes_per_ha)");
        out.put("actualFarmerYieldValidationCount", actualFarmerValidationCount);
        out.put("actualFarmerAvgTonnesPerHa", actualFarmerAvgTonnesHa);

        out.put("expectedHarvestPeriod", hasPlots ? formatHarvestWindow(earliestHarv, latestHarv) : null);
        out.put("earliestHarvestDate", earliestHarv != null ? earliestHarv.toString() : null);
        out.put("latestHarvestDate", latestHarv != null ? latestHarv.toString() : null);

        out.put("districtBreakdown", districtBreakdown);
        out.put("farmerContribution", myContrib);

        out.put("demoIncluded", includeDemo);
        out.put("dataScope", includeDemo ? "TESTING_MODE_INCLUDES_DEMO" : "GENUINE_FARMERS_ONLY");
        out.put("demoFarmersGrowingAvailableCount", includeDemo ? growingFarmerIds.size() : separateDemoGrowingFarmers.size());
        out.put("dataSource", sourcesUsed.isEmpty() ? "Farmer Current Crops (farmer_current_crops)" : "Farmer Current Crops + " + String.join(", ", sourcesUsed));
        out.put("reportingPeriod", reportingPeriod);
        out.put("confidenceLevel", confidenceLevel);
        out.put("yieldCoveragePct", yieldCoveragePct);
        out.put("limitationNotice", limitationNotice);
        out.put("lastUpdated", LocalDateTime.now().toString());
        return out;
    }

    private Map<String, Object> buildFarmerContribution(
            String stdCrop,
            Farmer authFarmer,
            List<FarmerCurrentCrop> authCrops,
            boolean includeDemo,
            double communityTotalHa,
            Double communityEstTonnes,
            Map<String, YieldBenchmark> distSeasonBenchmarks,
            Map<String, YieldBenchmark> distBenchmarks,
            YieldBenchmark stateBenchmark,
            YieldBenchmark agronomicRef) {

        boolean authIsDemo = Boolean.TRUE.equals(authFarmer.getIsDemo())
                || (authFarmer.getUser() != null && Boolean.TRUE.equals(authFarmer.getUser().getIsDemo()));

        int myGrowingPlots = 0;
        int myPlannedPlots = 0;
        double myGrowingHa = 0.0;
        double myGrowingAcres = 0.0;
        double myPlannedHa = 0.0;
        double myEstTonnes = 0.0;
        boolean myEstOk = false;

        for (FarmerCurrentCrop cc : authCrops) {
            if (cc.getCropName() == null || !CropTaxonomyCatalog.standardizeCropName(cc.getCropName()).equalsIgnoreCase(stdCrop)) {
                continue;
            }
            String st = cc.getCropStatus() != null ? cc.getCropStatus().toUpperCase(Locale.ROOT) : "PLANNED";
            double ha = toHectares(cc.getCultivatedArea(), cc.getAreaUnit());
            double ac = toAcres(cc.getCultivatedArea(), cc.getAreaUnit());
            if (GROWING_STATUSES.contains(st)) {
                myGrowingPlots++;
                myGrowingHa += ha;
                myGrowingAcres += ac;
                String dist = normalizeVerifiedMaharashtraDistrict(cc.getDistrict() != null ? cc.getDistrict() : authFarmer.getDistrict());
                String seas = normalizeSeason(cc.getSeason());
                YieldBenchmark bm = selectBestBenchmark(dist, seas, distSeasonBenchmarks, distBenchmarks, stateBenchmark, agronomicRef);
                if (bm != null && ha > 0) {
                    myEstTonnes += (ha * bm.tonnesPerHa);
                    myEstOk = true;
                }
            } else if ("PLANNED".equals(st)) {
                myPlannedPlots++;
                myPlannedHa += ha;
            }
        }

        boolean countedInCommunity = (!authIsDemo || includeDemo);
        Double areaSharePct = (countedInCommunity && myGrowingHa > 0 && communityTotalHa > 0)
                ? round1(Math.min(100.0, (myGrowingHa * 100.0) / communityTotalHa))
                : null;
        Double prodSharePct = (countedInCommunity && myEstOk && communityEstTonnes != null && communityEstTonnes > 0)
                ? round1(Math.min(100.0, (myEstTonnes * 100.0) / communityEstTonnes))
                : null;

        Map<String, Object> m = new LinkedHashMap<>();
        m.put("farmerHasActiveCrop", myGrowingPlots > 0);
        m.put("farmerIsPlannedOnly", myGrowingPlots == 0 && myPlannedPlots > 0);
        m.put("farmerIsDemoAccount", authIsDemo);
        m.put("countedInCurrentScope", countedInCommunity);
        m.put("myPlotsCount", myGrowingPlots);
        m.put("myPlannedPlotsCount", myPlannedPlots);
        m.put("myAreaHectares", round2(myGrowingHa));
        m.put("myAreaAcres", round2(myGrowingAcres));
        m.put("myPlannedAreaHectares", round2(myPlannedHa));
        m.put("myEstimatedHarvestTonnes", myEstOk ? round2(myEstTonnes) : null);
        m.put("areaSharePct", areaSharePct);
        m.put("productionSharePct", prodSharePct);
        return m;
    }

    private YieldBenchmark loadDesYieldBenchmarks(
            String stdCrop,
            Map<String, YieldBenchmark> distSeasonOut,
            Map<String, YieldBenchmark> distOut) {

        List<Object[]> rows = historicalCropProductionRepository.summarizeYieldByDistrictAndSeason(stdCrop);
        if (rows == null || rows.isEmpty()) {
            return null;
        }
        boolean isCotton = "Cotton".equalsIgnoreCase(stdCrop);

        Map<String, double[]> distAcc = new HashMap<>(); // [weightedSumTonnesHa, weight, minYr, maxYr]
        double stateWeightedSum = 0.0;
        long stateCount = 0L;
        Integer stateMinYr = null;
        Integer stateMaxYr = null;

        for (Object[] r : rows) {
            String rawDist = r[0] != null ? String.valueOf(r[0]) : "";
            String dist = normalizeVerifiedMaharashtraDistrict(rawDist);
            if (dist == null) continue;
            String season = normalizeSeason(r[1] != null ? String.valueOf(r[1]) : "Whole Year");
            double rawAvg = r[2] instanceof Number ? ((Number) r[2]).doubleValue() : 0.0;
            long cnt = r[3] instanceof Number ? ((Number) r[3]).longValue() : 1L;
            Integer minYr = r[4] instanceof Number ? ((Number) r[4]).intValue() : null;
            Integer maxYr = r[5] instanceof Number ? ((Number) r[5]).intValue() : null;
            if (rawAvg <= 0) continue;

            // HistoricalCropProduction stores kg/Ha for all non-cotton crops and Bales(170kg)/Ha for Cotton
            double tonnesPerHa = isCotton ? (rawAvg * 170.0) / 1000.0 : (rawAvg / 1000.0);
            if (tonnesPerHa <= 0 || tonnesPerHa > 250.0) continue;

            String key = (dist + "|" + season).toLowerCase(Locale.ROOT);
            distSeasonOut.put(key, new YieldBenchmark(
                    round2(tonnesPerHa),
                    "DES District Seasonal History",
                    minYr, maxYr, cnt));

            double[] acc = distAcc.computeIfAbsent(dist.toLowerCase(Locale.ROOT), k -> new double[]{0.0, 0.0, 9999.0, 0.0});
            acc[0] += tonnesPerHa * cnt;
            acc[1] += cnt;
            if (minYr != null) acc[2] = Math.min(acc[2], minYr);
            if (maxYr != null) acc[3] = Math.max(acc[3], maxYr);

            stateWeightedSum += tonnesPerHa * cnt;
            stateCount += cnt;
            if (minYr != null && (stateMinYr == null || minYr < stateMinYr)) stateMinYr = minYr;
            if (maxYr != null && (stateMaxYr == null || maxYr > stateMaxYr)) stateMaxYr = maxYr;
        }

        for (Map.Entry<String, double[]> e : distAcc.entrySet()) {
            double[] a = e.getValue();
            if (a[1] > 0) {
                distOut.put(e.getKey(), new YieldBenchmark(
                        round2(a[0] / a[1]),
                        "DES District Historical Average",
                        a[2] < 9999 ? (int) a[2] : null,
                        a[3] > 0 ? (int) a[3] : null,
                        (long) a[1]));
            }
        }

        if (stateCount > 0) {
            return new YieldBenchmark(
                    round2(stateWeightedSum / stateCount),
                    "DES Maharashtra State Baseline",
                    stateMinYr, stateMaxYr, stateCount);
        }
        return null;
    }

    private YieldBenchmark loadAgronomicFallbackBenchmark(String stdCrop) {
        if (!AgronomicCatalog.hasExactProfile(stdCrop)) {
            return null;
        }
        AgronomicCatalog.CropAgronomicProfile prof = AgronomicCatalog.getProfile(stdCrop);
        double midQPerAcre = (prof.minYieldQPerAcre + prof.maxYieldQPerAcre) / 2.0;
        double tonnesPerHa = round2((midQPerAcre * HECTARE_TO_ACRE) / 10.0);
        return new YieldBenchmark(tonnesPerHa, "ICAR / KisanSetu Agronomic Reference", null, null, 1L);
    }

    private YieldBenchmark selectBestBenchmark(
            String district,
            String season,
            Map<String, YieldBenchmark> distSeason,
            Map<String, YieldBenchmark> distAvg,
            YieldBenchmark stateAvg,
            YieldBenchmark agronomicRef) {

        if (district != null) {
            YieldBenchmark b1 = distSeason.get((district + "|" + season).toLowerCase(Locale.ROOT));
            if (b1 != null) return b1;
            YieldBenchmark b2 = distAvg.get(district.toLowerCase(Locale.ROOT));
            if (b2 != null) return b2;
        }
        if (stateAvg != null) return stateAvg;
        return agronomicRef;
    }

    private List<Map<String, Object>> buildCommunityOverview(boolean includeDemo) {
        List<Object[]> rows = currentCropRepository.summarizeActiveGrowingCrops(includeDemo);
        List<Map<String, Object>> out = new ArrayList<>();
        for (Object[] r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cropName", r[0]);
            m.put("farmersGrowingCount", r[1] instanceof Number ? ((Number) r[1]).longValue() : 0L);
            m.put("totalAreaHectares", r[2] instanceof Number ? round2(((Number) r[2]).doubleValue()) : 0.0);
            out.add(m);
        }
        return out;
    }

    private List<Map<String, Object>> buildFarmerCurrentCropSelectors(List<FarmerCurrentCrop> authCrops) {
        List<Map<String, Object>> list = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (FarmerCurrentCrop cc : authCrops) {
            String st = cc.getCropStatus() != null ? cc.getCropStatus().toUpperCase(Locale.ROOT) : "PLANNED";
            if ("HARVESTED".equals(st) || "CANCELLED".equals(st)) continue;
            String std = CropTaxonomyCatalog.standardizeCropName(cc.getCropName());
            if (!seen.add(std.toLowerCase(Locale.ROOT))) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("cropName", std);
            m.put("cropStatus", st);
            m.put("isGrowingStatus", GROWING_STATUSES.contains(st));
            list.add(m);
        }
        return list;
    }

    private List<Map<String, Object>> buildAvailableCropOptions(List<FarmerCurrentCrop> authCrops) {
        Map<String, Map<String, Object>> byName = new LinkedHashMap<>();
        for (Crop c : cropRepository.findAll()) {
            String std = CropTaxonomyCatalog.standardizeCropName(c.getName());
            byName.computeIfAbsent(std.toLowerCase(Locale.ROOT), k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("cropId", c.getId());
                m.put("cropName", std);
                m.put("localNameMr", c.getLocalNameMr());
                m.put("localNameHi", c.getLocalNameHi());
                return m;
            });
        }
        for (CropMaster cm : cropMasterRepository.findByActiveStatusTrueOrderByStandardizedNameAsc()) {
            String std = cm.getStandardizedName();
            byName.computeIfAbsent(std.toLowerCase(Locale.ROOT), k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("cropId", cm.getCropId());
                m.put("cropName", std);
                return m;
            });
        }
        for (FarmerCurrentCrop cc : authCrops) {
            String std = CropTaxonomyCatalog.standardizeCropName(cc.getCropName());
            byName.computeIfAbsent(std.toLowerCase(Locale.ROOT), k -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("cropId", null);
                m.put("cropName", std);
                return m;
            });
        }
        return new ArrayList<>(byName.values());
    }

    private String resolveCropName(String cropIdentifier, List<FarmerCurrentCrop> authCrops, Farm authFarm) {
        if (cropIdentifier != null && !cropIdentifier.trim().isEmpty()) {
            String trimmed = cropIdentifier.trim();
            if (trimmed.matches("^\\d+$")) {
                Long id = Long.parseLong(trimmed);
                Optional<Crop> cOpt = cropRepository.findById(id);
                if (cOpt.isPresent()) return CropTaxonomyCatalog.standardizeCropName(cOpt.get().getName());
                Optional<CropMaster> cmOpt = cropMasterRepository.findById(id);
                if (cmOpt.isPresent()) return cmOpt.get().getStandardizedName();
                throw new ResourceNotFoundException("Crop", "id", id);
            }
            return CropTaxonomyCatalog.standardizeCropName(trimmed);
        }

        // Default priority: 1) logged-in farmer's active growing crop, 2) planned current crop, 3) farm CSV, 4) Onion
        for (FarmerCurrentCrop cc : authCrops) {
            String st = cc.getCropStatus() != null ? cc.getCropStatus().toUpperCase(Locale.ROOT) : "";
            if (GROWING_STATUSES.contains(st) && cc.getCropName() != null) {
                return CropTaxonomyCatalog.standardizeCropName(cc.getCropName());
            }
        }
        for (FarmerCurrentCrop cc : authCrops) {
            String st = cc.getCropStatus() != null ? cc.getCropStatus().toUpperCase(Locale.ROOT) : "";
            if (!"HARVESTED".equals(st) && !"CANCELLED".equals(st) && cc.getCropName() != null) {
                return CropTaxonomyCatalog.standardizeCropName(cc.getCropName());
            }
        }
        if (authFarm != null && authFarm.getCurrentCrops() != null && !authFarm.getCurrentCrops().trim().isEmpty()) {
            return CropTaxonomyCatalog.standardizeCropName(authFarm.getCurrentCrops().split(",")[0].trim());
        }
        return "Onion";
    }

    private int resolveCropDurationDays(String stdCrop, Crop crop, CropMaster cm) {
        if (crop != null && crop.getDurationDays() != null && crop.getDurationDays() > 0) return crop.getDurationDays();
        if (cm != null && cm.getCropDurationDays() != null && cm.getCropDurationDays() > 0) return cm.getCropDurationDays();
        CropTaxonomyCatalog.TaxonomyEntry tax = CropTaxonomyCatalog.resolveTaxonomy(stdCrop);
        if (tax != null && tax.durationDays != null && tax.durationDays > 0) return tax.durationDays;
        return AgronomicCatalog.getProfile(stdCrop).durationDays;
    }

    private String resolveDefaultCropImage(String stdCrop) {
        String key = stdCrop != null ? stdCrop.toLowerCase(Locale.ROOT) : "";
        if (key.contains("onion")) return "assets/images/onion.png";
        if (key.contains("soybean")) return "assets/images/soybean.png";
        if (key.contains("wheat")) return "assets/images/wheat.png";
        if (key.contains("tomato")) return "assets/images/tomato.png";
        if (key.contains("cotton")) return "assets/images/Cotton.png";
        if (key.contains("chili")) return "assets/images/chili.png";
        if (key.contains("sugarcane")) return "assets/images/sugarcane.jpg";
        if (key.contains("rice")) return "assets/images/rice.jpg";
        if (key.contains("maize")) return "assets/images/maize.jpg";
        if (key.contains("potato")) return "assets/images/potato.jpg";
        if (key.contains("groundnut")) return "assets/images/groundnut.jpg";
        if (key.contains("gram")) return "assets/images/gram.jpg";
        if (key.contains("jowar")) return "assets/images/jowar.jpg";
        if (key.contains("bajra")) return "assets/images/bajra.jpg";
        if (key.contains("garlic")) return "assets/images/garlic.jpg";
        if (key.contains("turmeric")) return "assets/images/turmeric.png";
        if (key.contains("grapes")) return "assets/images/grapes.jpg";
        if (key.contains("banana")) return "assets/images/banana.jpg";
        return "assets/images/crop-prediction.png";
    }

    private String normalizeVerifiedMaharashtraDistrict(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        MaharashtraGeoCatalog.DistrictInfo info = MaharashtraGeoCatalog.findDistrict(raw);
        return info != null ? info.canonicalName : null;
    }

    private String normalizeSeason(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "Whole Year";
        String s = raw.trim().toLowerCase(Locale.ROOT);
        if (s.contains("kharif")) return "Kharif";
        if (s.contains("rabi")) return "Rabi";
        if (s.contains("summer") || s.contains("zaid")) return "Summer";
        return "Whole Year";
    }

    private String formatHarvestWindow(LocalDate minD, LocalDate maxD) {
        if (minD == null || maxD == null) {
            return "Insufficient sowing date data";
        }
        String m1 = minD.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        String m2 = maxD.getMonth().getDisplayName(TextStyle.FULL, Locale.ENGLISH);
        int y1 = minD.getYear();
        int y2 = maxD.getYear();
        if (y1 == y2 && m1.equals(m2)) {
            return m1 + " " + y1;
        }
        if (y1 == y2) {
            return m1 + "–" + m2 + " " + y1;
        }
        return m1 + " " + y1 + "–" + m2 + " " + y2;
    }

    private double toHectares(Double area, String unit) {
        if (area == null || area <= 0) return 0.0;
        return (unit != null && unit.toUpperCase(Locale.ROOT).contains("HEC")) ? area : (area / HECTARE_TO_ACRE);
    }

    private double toAcres(Double area, String unit) {
        if (area == null || area <= 0) return 0.0;
        return (unit != null && unit.toUpperCase(Locale.ROOT).contains("HEC")) ? (area * HECTARE_TO_ACRE) : area;
    }

    private double round1(double v) { return Math.round(v * 10.0) / 10.0; }
    private double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
