package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.*;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Supply Chain analytics service connecting authenticated farmer's active growing
 * current crops (SOWN, GROWING, FLOWERING, FRUITING, HARVESTING) with verified AGMARKNET
 * prices, price-derived demand signals, DES production records, genuine market arrivals,
 * and community cultivation benchmarks. Strictly excludes PLANNED, HARVESTED, CANCELLED,
 * and previous crop history from active growing views, and never mixes DES production with
 * market arrivals or farmer-reported acreage.
 */
@Service
public class SupplyChainService {

    public static final Set<String> ACTIVE_GROWING_STATUSES = Collections.unmodifiableSet(new HashSet<>(Arrays.asList(
            "SOWN", "GROWING", "FLOWERING", "FRUITING", "HARVESTING"
    )));

    private static final DateTimeFormatter MONTH_YR_FMT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    @Autowired
    private HistoricalMarketArrivalRepository historicalMarketArrivalRepository;

    @Autowired
    private MarketService marketService;

    @Autowired
    private CropStatisticsService cropStatisticsService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    private static class FarmerContextSnapshot {
        Farmer farmer;
        Farm farm;
        String farmerName;
        List<FarmerCurrentCrop> allNonArchivedCrops = new ArrayList<>();
    }

    private FarmerContextSnapshot loadFarmerSnapshot(Long userId) {
        return transactionTemplate.execute(status -> {
            Farmer farmer = farmerRepository.findByUserId(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
            Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);
            List<FarmerCurrentCrop> crops = currentCropRepository
                    .findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId());
            FarmerContextSnapshot snap = new FarmerContextSnapshot();
            snap.farmer = farmer;
            snap.farm = farm;
            snap.farmerName = (farmer.getUser() != null && hasText(farmer.getUser().getFullName()))
                    ? farmer.getUser().getFullName() : "Farmer";
            snap.allNonArchivedCrops = crops != null ? crops : Collections.emptyList();
            return snap;
        });
    }

    public Map<String, Object> getMyCurrentCrops(Long userId) {
        FarmerContextSnapshot snap = loadFarmerSnapshot(userId);
        List<Map<String, Object>> activeList = new ArrayList<>();
        int plannedExcluded = 0;
        int harvestedExcluded = 0;
        int cancelledExcluded = 0;

        for (FarmerCurrentCrop c : snap.allNonArchivedCrops) {
            String st = normalizeStatus(c.getCropStatus());
            if ("PLANNED".equals(st)) {
                plannedExcluded++;
                continue;
            }
            if ("HARVESTED".equals(st)) {
                harvestedExcluded++;
                continue;
            }
            if ("CANCELLED".equals(st)) {
                cancelledExcluded++;
                continue;
            }
            if (ACTIVE_GROWING_STATUSES.contains(st)) {
                activeList.add(toCropSummaryMap(c, snap.farmer));
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("farmerId", snap.farmer.getId());
        out.put("farmerName", snap.farmerName);
        out.put("state", hasText(snap.farmer.getState()) ? snap.farmer.getState() : "Maharashtra");
        out.put("district", resolveCanonicalDistrict(snap.farmer.getDistrict(), "Pune"));
        out.put("taluka", snap.farmer.getTaluka());
        out.put("village", snap.farmer.getVillage());
        out.put("landUnit", (snap.farm != null && hasText(snap.farm.getLandUnit())) ? snap.farm.getLandUnit() : "ACRE");
        out.put("currentCrops", activeList);
        out.put("activeCropCount", activeList.size());
        out.put("hasActiveCrops", !activeList.isEmpty());
        out.put("excludedCounts", buildExcludedCounts(plannedExcluded, harvestedExcluded, cancelledExcluded));
        out.put("defaultCropId", activeList.isEmpty() ? 0L : activeList.get(0).get("id"));
        return out;
    }

    public Map<String, Object> getCropOverview(
            Long userId,
            Long cropId,
            String cropNameOverride,
            String stateOverride,
            String districtOverride,
            String mandiOverride,
            String fromDateStr,
            String toDateStr,
            boolean includeDemo) {
        return buildUnifiedPayload(userId, cropId, cropNameOverride, stateOverride, districtOverride,
                mandiOverride, fromDateStr, toDateStr, includeDemo);
    }

    public Map<String, Object> getPriceTrend(
            Long userId,
            Long cropId,
            String cropNameOverride,
            String stateOverride,
            String districtOverride,
            String mandiOverride,
            String fromDateStr,
            String toDateStr) {
        Map<String, Object> full = buildUnifiedPayload(userId, cropId, cropNameOverride, stateOverride,
                districtOverride, mandiOverride, fromDateStr, toDateStr, false);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cropInfo", full.get("cropInfo"));
        out.put("priceAnalysis", full.get("priceAnalysis"));
        return out;
    }

    public Map<String, Object> getDemandAnalysis(
            Long userId,
            Long cropId,
            String cropNameOverride,
            String stateOverride,
            String districtOverride,
            String mandiOverride,
            String fromDateStr,
            String toDateStr) {
        Map<String, Object> full = buildUnifiedPayload(userId, cropId, cropNameOverride, stateOverride,
                districtOverride, mandiOverride, fromDateStr, toDateStr, false);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cropInfo", full.get("cropInfo"));
        out.put("demandAnalysis", full.get("demandAnalysis"));
        out.put("priceSummary", extractPriceSummary((Map<String, Object>) full.get("priceAnalysis")));
        return out;
    }

    public Map<String, Object> getSupplyAnalysis(
            Long userId,
            Long cropId,
            String cropNameOverride,
            String stateOverride,
            String districtOverride,
            String mandiOverride,
            String fromDateStr,
            String toDateStr,
            boolean includeDemo) {
        Map<String, Object> full = buildUnifiedPayload(userId, cropId, cropNameOverride, stateOverride,
                districtOverride, mandiOverride, fromDateStr, toDateStr, includeDemo);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cropInfo", full.get("cropInfo"));
        out.put("supplyAnalysis", full.get("supplyAnalysis"));
        return out;
    }

    public Map<String, Object> getDistrictAnalysis(
            Long userId,
            Long cropId,
            String cropNameOverride,
            String districtOverride,
            boolean includeDemo) {
        Map<String, Object> full = buildUnifiedPayload(userId, cropId, cropNameOverride, null,
                districtOverride, null, null, null, includeDemo);
        Map<String, Object> sup = (Map<String, Object>) full.get("supplyAnalysis");
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("cropInfo", full.get("cropInfo"));
        out.put("communityCultivation", sup != null ? sup.get("communityCultivation") : Collections.emptyMap());
        out.put("desHistoricalProduction", sup != null ? sup.get("desHistoricalProduction") : Collections.emptyMap());
        return out;
    }

    private Map<String, Object> buildUnifiedPayload(
            Long userId,
            Long cropId,
            String cropNameOverride,
            String stateOverride,
            String districtOverride,
            String mandiOverride,
            String fromDateStr,
            String toDateStr,
            boolean includeDemo) {

        FarmerContextSnapshot snap = loadFarmerSnapshot(userId);
        FarmerCurrentCrop selectedCrop = null;

        if (cropId != null && cropId > 0) {
            selectedCrop = transactionTemplate.execute(st ->
                    currentCropRepository.findByIdAndFarmerId(cropId, snap.farmer.getId())
                            .orElseThrow(() -> new ResourceNotFoundException("FarmerCurrentCrop", "id", cropId))
            );
            String st = normalizeStatus(selectedCrop.getCropStatus());
            if (Boolean.TRUE.equals(selectedCrop.getArchivedToPrevious()) || !ACTIVE_GROWING_STATUSES.contains(st)) {
                throw new BadRequestException("Supply Chain active crop analysis applies only to currently growing crops (SOWN to HARVESTING).");
            }
        }

        String targetCropName;
        String targetVariety = null;
        String targetDistrict;
        LocalDate targetSowingDate = null;
        LocalDate targetHarvestDate = null;

        if (selectedCrop != null) {
            targetCropName = CropTaxonomyCatalog.standardizeCropName(selectedCrop.getCropName());
            targetVariety = selectedCrop.getVariety();
            targetDistrict = hasText(districtOverride)
                    ? resolveCanonicalDistrict(districtOverride, snap.farmer.getDistrict())
                    : resolveCanonicalDistrict(selectedCrop.getDistrict(), snap.farmer.getDistrict());
            targetSowingDate = selectedCrop.getSowingDate();
            targetHarvestDate = selectedCrop.getExpectedHarvestDate();
        } else {
            targetCropName = CropTaxonomyCatalog.standardizeCropName(hasText(cropNameOverride) ? cropNameOverride : "Onion");
            targetDistrict = resolveCanonicalDistrict(
                    hasText(districtOverride) ? districtOverride : snap.farmer.getDistrict(),
                    "Pune");
        }

        String targetState = hasText(stateOverride) ? stateOverride.trim()
                : (hasText(snap.farmer.getState()) ? snap.farmer.getState() : "Maharashtra");

        LocalDate fromDate = MarketRecordIngestionService.parseDate(fromDateStr);
        LocalDate toDate = MarketRecordIngestionService.parseDate(toDateStr);

        int durationDays = AgronomicCatalog.getProfile(targetCropName).durationDays;
        MarketAnalysisDto marketDto = (targetSowingDate != null)
                ? marketService.analyzeCropMarketForHarvest(
                        targetCropName, targetState, targetDistrict, mandiOverride, targetVariety,
                        targetSowingDate, durationDays, 5, fromDate, toDate)
                : marketService.analyzeCropMarket(
                        targetCropName, targetState, targetDistrict, mandiOverride, targetVariety,
                        fromDate, toDate, 5);

        // Reuse existing privacy-preserving community crop statistics
        Map<String, Object> communityStats = cropStatisticsService.getCropStatisticsForFarmer(
                userId, targetCropName, includeDemo);
        Map<String, Object> districtStats = cropStatisticsService.getDistrictStatisticsForCrop(
                userId, targetCropName, includeDemo);

        // Load DES historical production + genuine arrivals in brief read-only transaction
        List<HistoricalCropProduction> desRows = transactionTemplate.execute(st ->
                historicalCropProductionRepository.findByDistrictAndCropOrderByYearDesc(targetDistrict, targetCropName));
        List<HistoricalMarketArrival> rawArrivals = transactionTemplate.execute(st ->
                historicalMarketArrivalRepository.findAllByCropNameDesc(targetCropName));

        Map<String, Object> root = new LinkedHashMap<>();
        root.put("selectedFromFarmerCrop", selectedCrop != null);
        root.put("cropInfo", buildCropInfoBlock(selectedCrop, targetCropName, targetVariety, targetDistrict,
                targetState, targetSowingDate, targetHarvestDate, snap.farmer));
        root.put("demandAnalysis", buildDemandAnalysisBlock(targetCropName, targetDistrict, marketDto));
        root.put("supplyAnalysis", buildSupplyAnalysisBlock(targetCropName, targetDistrict, marketDto,
                desRows, rawArrivals, communityStats, districtStats));
        root.put("priceAnalysis", buildPriceAnalysisBlock(marketDto));
        return root;
    }

    private Map<String, Object> buildCropInfoBlock(
            FarmerCurrentCrop c,
            String stdCrop,
            String variety,
            String district,
            String state,
            LocalDate sowingDate,
            LocalDate harvestDate,
            Farmer farmer) {

        Map<String, Object> info = new LinkedHashMap<>();
        info.put("cropId", c != null ? c.getId() : 0L);
        info.put("cropName", c != null ? c.getCropName() : stdCrop);
        info.put("standardizedCrop", stdCrop);
        info.put("variety", c != null ? c.getVariety() : variety);
        info.put("cultivatedArea", c != null ? c.getCultivatedArea() : null);
        info.put("areaUnit", c != null ? c.getAreaUnit() : "ACRE");
        info.put("sowingDate", sowingDate);
        info.put("expectedHarvestDate", harvestDate);
        info.put("expectedHarvestWindow", formatHarvestWindow(sowingDate, harvestDate, stdCrop));
        info.put("growthStage", c != null ? c.getGrowthStage() : null);
        info.put("cropStatus", c != null ? normalizeStatus(c.getCropStatus()) : "EXPLORE");
        AgronomicCatalog.CropAgronomicProfile profile = AgronomicCatalog.getProfile(stdCrop);
        String defaultSeason = (profile != null && profile.seasons != null && !profile.seasons.isEmpty())
                ? profile.seasons.iterator().next() : "Rabi";
        String imgPath = (profile != null && hasText(profile.imageFile))
                ? profile.imageFile : "assets/images/crop-prediction.png";
        info.put("season", c != null ? c.getSeason() : defaultSeason);
        info.put("irrigationMethod", c != null ? c.getIrrigationMethod() : null);
        info.put("expectedYield", c != null ? c.getExpectedYield() : null);
        info.put("yieldUnit", c != null ? c.getYieldUnit() : "Quintal");
        info.put("district", district);
        info.put("state", state);
        info.put("farmLocation", c != null && hasText(c.getFarmLocation()) ? c.getFarmLocation()
                : buildLocationLabel(farmer.getVillage(), farmer.getTaluka(), district));
        info.put("imagePath", imgPath);
        return info;
    }

    private Map<String, Object> buildDemandAnalysisBlock(String cropName, String district, MarketAnalysisDto dto) {
        Map<String, Object> demand = new LinkedHashMap<>();
        String statusCode = (dto != null && hasText(dto.getDemandStatusCode()))
                ? dto.getDemandStatusCode() : "INSUFFICIENT_DATA";
        demand.put("demandStatusCode", statusCode);
        demand.put("demandIsEstimated", true);
        demand.put("demandSignalType", "PRICE_DERIVED_DEMAND_SIGNAL");
        demand.put("demandDisclaimer",
                "Price-derived demand signal computed from verified historical & recent modal price movement; does not directly measure buyer trade volume.");
        demand.put("demandReasonCode", dto != null ? dto.getDemandReasonCode() : "INSUFFICIENT_PRICE_HISTORY");
        demand.put("demandPriceChangePct", dto != null ? dto.getDemandPriceChangePct() : null);
        demand.put("demandComparisonBasis", dto != null ? dto.getDemandComparisonBasis() : "INSUFFICIENT_DATA");
        demand.put("recentPriceMovementCode", dto != null ? dto.getPriceStatusCode() : "UNAVAILABLE");
        demand.put("pctChangeVs7d", dto != null ? dto.getPctChangeVs7d() : null);
        demand.put("pctChangeVs30d", dto != null ? dto.getPctChangeVs30d() : null);
        demand.put("explanation", buildDemandExplanation(cropName, district, dto, statusCode));

        // Build demand trend series from verified historical modal prices (+ optional forecast extension)
        List<Map<String, Object>> series = new ArrayList<>();
        List<MarketAnalysisDto.PricePointDto> hist = (dto != null && dto.getHistoricalSeries() != null)
                ? dto.getHistoricalSeries() : Collections.emptyList();
        if (!hist.isEmpty()) {
            int startIdx = Math.max(0, hist.size() - 24);
            List<MarketAnalysisDto.PricePointDto> slice = hist.subList(startIdx, hist.size());
            double sum = 0.0;
            int count = 0;
            for (MarketAnalysisDto.PricePointDto p : slice) {
                if (p.getModalPrice() != null && p.getModalPrice() > 0) {
                    sum += p.getModalPrice();
                    count++;
                }
            }
            double baseline = count > 0 ? (sum / count) : 1.0;
            for (MarketAnalysisDto.PricePointDto p : slice) {
                if (p.getDate() == null || p.getModalPrice() == null) continue;
                Map<String, Object> pt = new LinkedHashMap<>();
                pt.put("date", p.getDate().toString());
                pt.put("modalPrice", round2(p.getModalPrice()));
                pt.put("priceDerivedDemandIndex", round2((p.getModalPrice() / baseline) * 100.0));
                pt.put("isForecast", false);
                series.add(pt);
            }
            if (dto.isForecastAvailable() && dto.getForecastSeries() != null) {
                for (MarketAnalysisDto.ForecastPointDto f : dto.getForecastSeries()) {
                    if (f.getDate() == null || f.getExpectedPrice() == null) continue;
                    Map<String, Object> pt = new LinkedHashMap<>();
                    pt.put("date", f.getDate().toString());
                    pt.put("modalPrice", round2(f.getExpectedPrice()));
                    pt.put("priceDerivedDemandIndex", round2((f.getExpectedPrice() / baseline) * 100.0));
                    pt.put("isForecast", true);
                    series.add(pt);
                }
            }
        }
        demand.put("demandTrendSeries", series);
        return demand;
    }

    private Map<String, Object> buildSupplyAnalysisBlock(
            String cropName,
            String district,
            MarketAnalysisDto dto,
            List<HistoricalCropProduction> desRows,
            List<HistoricalMarketArrival> rawArrivals,
            Map<String, Object> communityStats,
            Map<String, Object> districtStats) {

        Map<String, Object> sup = new LinkedHashMap<>();

        // 1. DES Historical Production Series (District-level, sorted chronologically by year)
        List<Map<String, Object>> desSeries = new ArrayList<>();
        if (desRows != null) {
            List<HistoricalCropProduction> sorted = new ArrayList<>(desRows);
            sorted.sort(Comparator.comparingInt(p -> p.getYearStart() != null ? p.getYearStart() : 0));
            for (HistoricalCropProduction p : sorted) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("agriculturalYear", p.getAgriculturalYear());
                row.put("yearStart", p.getYearStart());
                row.put("season", p.getSeason());
                row.put("cultivatedAreaHa", p.getCultivatedArea() != null ? round2(p.getCultivatedArea()) : null);
                row.put("productionTonnes", p.getProductionQuantity() != null ? round2(p.getProductionQuantity()) : null);
                row.put("yieldPerHectare", p.getYieldPerHectare() != null ? round2(p.getYieldPerHectare()) : null);
                row.put("unit", p.getUnit());
                row.put("source", p.getSource());
                desSeries.add(row);
            }
        }
        Map<String, Object> desBlock = new LinkedHashMap<>();
        desBlock.put("available", !desSeries.isEmpty() || (dto != null && dto.getDistrictLatestProductionTonnes() != null));
        desBlock.put("sourceLabel", dto != null && hasText(dto.getDistrictProductionSource())
                ? dto.getDistrictProductionSource() : "DES Maharashtra Agricultural Production (APY)");
        desBlock.put("latestYear", dto != null ? dto.getDistrictProductionYear() : null);
        desBlock.put("latestProductionTonnes", dto != null ? dto.getDistrictLatestProductionTonnes() : null);
        desBlock.put("averageYieldKgPerHa", dto != null ? dto.getDistrictAvgYieldKgHa() : null);
        desBlock.put("series", desSeries);
        sup.put("desHistoricalProduction", desBlock);

        // 2. Genuine Mandi Arrivals (Strictly never mixed with DES production or fake zero)
        List<Map<String, Object>> arrivalSeries = new ArrayList<>();
        if (rawArrivals != null) {
            int count = 0;
            for (HistoricalMarketArrival a : rawArrivals) {
                if (a.getArrivalQuantity() == null || a.getArrivalDate() == null) continue;
                String aDist = (a.getMandi() != null && a.getMandi().getDistrict() != null)
                        ? a.getMandi().getDistrict().getDistrictName() : "";
                if (hasText(district) && hasText(aDist) && !aDist.equalsIgnoreCase(district)) continue;
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("date", a.getArrivalDate().toString());
                row.put("mandiName", a.getMandi() != null ? a.getMandi().getMandiName() : null);
                row.put("arrivalQuantity", round2(a.getArrivalQuantity()));
                row.put("arrivalUnit", hasText(a.getArrivalUnit()) ? a.getArrivalUnit() : "Quintal");
                row.put("source", a.getSource());
                arrivalSeries.add(row);
                count++;
                if (count >= 30) break;
            }
            Collections.reverse(arrivalSeries);
        }
        boolean arrAvail = dto != null && Boolean.TRUE.equals(dto.getArrivalsAvailable());
        Map<String, Object> arrivalsBlock = new LinkedHashMap<>();
        arrivalsBlock.put("arrivalsAvailable", arrAvail || !arrivalSeries.isEmpty());
        arrivalsBlock.put("latestArrivalQuantity", dto != null ? dto.getArrivalQuintals() : null);
        arrivalsBlock.put("arrivalUnit", dto != null ? dto.getArrivalUnit() : "Quintal");
        arrivalsBlock.put("avgArrival7d", dto != null ? dto.getAvgArrival7d() : null);
        arrivalsBlock.put("avgArrival30d", dto != null ? dto.getAvgArrival30d() : null);
        arrivalsBlock.put("supplyStatusCode", dto != null ? dto.getSupplyStatusCode() : "INSUFFICIENT_DATA");
        arrivalsBlock.put("supplyChangePct", dto != null ? dto.getSupplyChangePct() : null);
        arrivalsBlock.put("limitationCode", dto != null ? dto.getArrivalLimitationCode() : "ARRIVAL_NOT_REPORTED_BY_SOURCE");
        arrivalsBlock.put("series", arrivalSeries);
        sup.put("mandiArrivals", arrivalsBlock);

        // 3. Farmer-reported community cultivation & expected future harvest (from CropStatisticsService)
        Map<String, Object> comm = new LinkedHashMap<>();
        if (communityStats != null) {
            comm.put("farmersGrowingCount", communityStats.get("farmersGrowingCount"));
            comm.put("totalAreaHectares", communityStats.get("totalAreaHectares"));
            comm.put("totalAreaAcres", communityStats.get("totalAreaAcres"));
            comm.put("estimatedTotalHarvestTonnes", communityStats.get("estimatedTotalHarvestTonnes"));
            comm.put("farmerAreaSharePct", communityStats.get("farmerAreaSharePct"));
            comm.put("farmerEstimatedHarvestTonnes", communityStats.get("farmerEstimatedHarvestTonnes"));
            comm.put("confidenceCode", communityStats.get("confidenceCode"));
            comm.put("methodologyNote", communityStats.get("methodologyNote"));
            comm.put("expectedHarvestPeriod", communityStats.get("expectedHarvestPeriod"));
            comm.put("harvestMonthDistribution", communityStats.get("harvestDistribution"));
            comm.put("topDistrictLabel", communityStats.get("topDistrict"));
        }
        comm.put("districtBreakdown", districtStats != null ? districtStats.get("districts") : Collections.emptyList());
        sup.put("communityCultivation", comm);

        // 4. Regional ML Supply Estimate & Confirmed Farmer Plans (without conflating sources)
        Map<String, Object> regionalEst = new LinkedHashMap<>();
        if (dto != null) {
            regionalEst.put("mlUsed", dto.getMlUsed());
            regionalEst.put("mlModelName", dto.getMlModelName());
            regionalEst.put("mlR2", dto.getMlR2());
            regionalEst.put("estimatedDistrictSupplyTonnes", dto.getEstimatedDistrictSupplyTonnes());
            regionalEst.put("estimatedDistrictYieldKgHa", dto.getEstimatedDistrictYieldKgHa());
            regionalEst.put("expectedSupplySignal", dto.getExpectedSupplySignal());
            regionalEst.put("confirmedFarmerPlanCount", dto.getConfirmedFarmerPlanCount());
            regionalEst.put("confirmedFarmerPlanAcres", dto.getConfirmedFarmerPlanAcres());
            regionalEst.put("confirmedFarmerPlanTonnes", dto.getConfirmedFarmerPlanTonnes());
        }
        sup.put("regionalForecastEstimate", regionalEst);
        return sup;
    }

    private Map<String, Object> buildPriceAnalysisBlock(MarketAnalysisDto dto) {
        Map<String, Object> p = new LinkedHashMap<>();
        if (dto == null) {
            p.put("dataAvailable", false);
            return p;
        }
        p.put("dataAvailable", dto.isDataAvailable());
        p.put("sufficientHistory", dto.isSufficientHistory());
        p.put("forecastAvailable", dto.isForecastAvailable());
        p.put("forecastMethod", dto.getForecastMethod());
        p.put("forecastLimitationCode", dto.getForecastLimitationCode());
        p.put("dataFreshnessStatus", dto.getDataFreshnessStatus());
        p.put("dataSource", dto.getDataSource());
        p.put("marketName", dto.getMarketName());
        p.put("marketDistrict", dto.getMarketDistrict());
        p.put("unit", dto.getUnit());
        p.put("currentPrice", dto.getCurrentPrice());
        p.put("currentPriceDate", dto.getCurrentPriceDate());
        p.put("latestMinPrice", dto.getLatestMinPrice());
        p.put("latestMaxPrice", dto.getLatestMaxPrice());
        p.put("ma7", dto.getMa7());
        p.put("ma30", dto.getMa30());
        p.put("ma90", dto.getMa90());
        p.put("pctChangeVs7d", dto.getPctChangeVs7d());
        p.put("pctChangeVs30d", dto.getPctChangeVs30d());
        p.put("yoyPriceChangePct", dto.getYoyPriceChangePct());
        p.put("priceStatusCode", dto.getPriceStatusCode());
        p.put("recentTrendCode", dto.getRecentTrendCode());
        p.put("nextMonthExpectedPrice", dto.getNextMonthExpectedPrice());
        p.put("averageExpectedPrice", dto.getAverageExpectedPrice());
        p.put("forecastLowBound", dto.getForecastLowBound());
        p.put("forecastHighBound", dto.getForecastHighBound());
        p.put("harvestMonth", dto.getHarvestMonth());
        p.put("harvestDateEstimated", dto.getHarvestDateEstimated());
        p.put("harvestMonthHistoricalAvgPrice", dto.getHarvestMonthHistoricalAvgPrice());
        p.put("harvestMonthExpectedPrice", dto.getHarvestMonthExpectedPrice());
        p.put("harvestMonthExpectedLow", dto.getHarvestMonthExpectedLow());
        p.put("harvestMonthExpectedHigh", dto.getHarvestMonthExpectedHigh());
        p.put("historicalYearRange", dto.getHistoricalYearRange());
        p.put("observationCount", dto.getObservationCount());
        p.put("evaluationAvailable", dto.getEvaluationAvailable());
        p.put("evaluationMae", dto.getEvaluationMae());
        p.put("evaluationMapePct", dto.getEvaluationMapePct());
        p.put("mlUsed", dto.getMlUsed());
        p.put("mlModelName", dto.getMlModelName());
        p.put("mlR2", dto.getMlR2());
        p.put("historicalSeries", dto.getHistoricalSeries() != null ? dto.getHistoricalSeries() : Collections.emptyList());
        p.put("forecastSeries", dto.getForecastSeries() != null ? dto.getForecastSeries() : Collections.emptyList());
        p.put("yearSummaries", dto.getYearSummaries() != null ? dto.getYearSummaries() : Collections.emptyList());
        p.put("marketComparisons", dto.getMarketComparisons() != null ? dto.getMarketComparisons() : Collections.emptyList());
        return p;
    }

    private Map<String, Object> extractPriceSummary(Map<String, Object> p) {
        if (p == null) return Collections.emptyMap();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("currentPrice", p.get("currentPrice"));
        out.put("currentPriceDate", p.get("currentPriceDate"));
        out.put("ma7", p.get("ma7"));
        out.put("ma30", p.get("ma30"));
        out.put("priceStatusCode", p.get("priceStatusCode"));
        out.put("marketName", p.get("marketName"));
        out.put("dataSource", p.get("dataSource"));
        return out;
    }

    private String buildDemandExplanation(String crop, String district, MarketAnalysisDto dto, String statusCode) {
        if (dto == null || !dto.isDataAvailable()) {
            return "Insufficient verified market price records for " + crop + " in " + district + " to derive a demand signal.";
        }
        String chgStr = dto.getDemandPriceChangePct() != null
                ? ((dto.getDemandPriceChangePct() >= 0 ? "+" : "") + round2(dto.getDemandPriceChangePct()) + "%")
                : "N/A";
        String basis = dto.getDemandComparisonBasis() != null ? dto.getDemandComparisonBasis().replace('_', ' ').toLowerCase(Locale.ROOT) : "recent average";
        StringBuilder sb = new StringBuilder();
        sb.append("Estimated as ").append(statusCode).append(" (Price-Derived Signal): ");
        sb.append(crop).append(" latest modal price (Rs ").append(dto.getCurrentPrice() != null ? Math.round(dto.getCurrentPrice()) : "--")
                .append("/qtl in ").append(dto.getMarketName() != null ? dto.getMarketName() : district).append(") moved by ")
                .append(chgStr).append(" vs ").append(basis).append(".");
        if (Boolean.TRUE.equals(dto.getArrivalsAvailable()) && dto.getSupplyChangePct() != null) {
            sb.append(" Reported mandi arrival trend shifted by ")
                    .append((dto.getSupplyChangePct() >= 0 ? "+" : "")).append(round2(dto.getSupplyChangePct())).append("%. ");
        } else {
            sb.append(" Market arrivals are not reported in the current OGD feed, so buyer volume is not directly measured.");
        }
        return sb.toString();
    }

    private Map<String, Object> toCropSummaryMap(FarmerCurrentCrop c, Farmer farmer) {
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(c.getCropName());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", c.getId());
        m.put("cropName", c.getCropName());
        m.put("standardizedCrop", stdCrop);
        m.put("variety", c.getVariety());
        m.put("cultivatedArea", c.getCultivatedArea());
        m.put("areaUnit", c.getAreaUnit());
        m.put("district", resolveCanonicalDistrict(c.getDistrict(), farmer.getDistrict()));
        m.put("farmLocation", c.getFarmLocation());
        m.put("sowingDate", c.getSowingDate());
        m.put("expectedHarvestDate", c.getExpectedHarvestDate());
        m.put("expectedHarvestWindow", formatHarvestWindow(c.getSowingDate(), c.getExpectedHarvestDate(), stdCrop));
        m.put("growthStage", c.getGrowthStage());
        m.put("cropStatus", normalizeStatus(c.getCropStatus()));
        m.put("season", c.getSeason());
        m.put("irrigationMethod", c.getIrrigationMethod());
        m.put("expectedYield", c.getExpectedYield());
        m.put("yieldUnit", c.getYieldUnit());
        AgronomicCatalog.CropAgronomicProfile prof = AgronomicCatalog.getProfile(stdCrop);
        m.put("imagePath", (prof != null && hasText(prof.imageFile)) ? prof.imageFile : "assets/images/crop-prediction.png");
        return m;
    }

    private Map<String, Integer> buildExcludedCounts(int planned, int harvested, int cancelled) {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("plannedExcluded", planned);
        m.put("harvestedExcluded", harvested);
        m.put("cancelledExcluded", cancelled);
        return m;
    }

    private String formatHarvestWindow(LocalDate sow, LocalDate harv, String stdCrop) {
        LocalDate effectiveHarv = harv;
        if (effectiveHarv == null && sow != null) {
            effectiveHarv = sow.plusDays(AgronomicCatalog.getProfile(stdCrop).durationDays);
        }
        if (effectiveHarv == null) return "Expected window based on seasonal cycle";
        LocalDate winStart = effectiveHarv.minusDays(10);
        LocalDate winEnd = effectiveHarv.plusDays(15);
        return winStart.format(MONTH_YR_FMT) + " (" + winStart + " to " + winEnd + ")";
    }

    private String buildLocationLabel(String village, String taluka, String district) {
        List<String> parts = new ArrayList<>();
        if (hasText(village)) parts.add(village.trim());
        if (hasText(taluka)) parts.add(taluka.trim());
        if (hasText(district)) parts.add(district.trim());
        return parts.isEmpty() ? "Maharashtra" : String.join(", ", parts);
    }

    private String resolveCanonicalDistrict(String raw, String fallback) {
        String candidate = hasText(raw) ? raw.trim() : fallback;
        if (!hasText(candidate)) return "Pune";
        MaharashtraGeoCatalog.DistrictInfo info = MaharashtraGeoCatalog.findDistrict(candidate);
        return info != null ? info.canonicalName : MarketRecordIngestionService.normalizeDistrict(candidate);
    }

    private String normalizeStatus(String status) {
        return status == null ? "PLANNED" : status.trim().toUpperCase(Locale.ROOT);
    }

    private boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }
}
