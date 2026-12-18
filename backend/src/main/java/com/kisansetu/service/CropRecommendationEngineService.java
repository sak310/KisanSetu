package com.kisansetu.service;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.dto.FarmPredictionBundleDto;
import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.HistoricalCropProduction;
import com.kisansetu.repository.HistoricalCropProductionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class CropRecommendationEngineService {

    @Autowired
    private MarketService marketService;

    @Autowired
    private WeatherService weatherService;

    @Autowired
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    public FarmPredictionBundleDto buildPredictionBundle(
            FarmDto farm,
            String cropOverride,
            String soilOverride,
            String districtOverride,
            String seasonOverride,
            Double areaAcresOverride,
            String waterOverride,
            Integer horizonOverride) {

        String district = nonBlank(districtOverride, farm != null ? farm.getDistrict() : null, "Pune");
        String cleanDistrict = MarketRecordIngestionService.normalizeDistrict(district.split(",")[0].trim());
        MaharashtraGeoCatalog.DistrictInfo districtMeta = MaharashtraGeoCatalog.findDistrict(cleanDistrict);
        if (districtMeta != null) {
            cleanDistrict = districtMeta.canonicalName;
        }
        String soilRaw = nonBlank(soilOverride, farm != null ? farm.getSoilType() : null, "Black");
        String soilNorm = normalizeSoil(soilRaw);
        String fertility = nonBlank(farm != null ? farm.getSoilFertility() : null, null, "Medium");
        Double soilPh = farm != null ? farm.getSoilPh() : null;
        String irrigationType = nonBlank(farm != null ? farm.getIrrigationType() : null, null, "Drip");
        String waterAvail = nonBlank(waterOverride, farm != null ? farm.getWaterAvailability() : null, "Medium");
        String seasonRaw = nonBlank(seasonOverride, farm != null ? farm.getSowingSeason() : null, inferCurrentSeason());
        String seasonNorm = normalizeSeason(seasonRaw);
        LocalDate sowingDate = (farm != null && farm.getExpectedSowingDate() != null) ? farm.getExpectedSowingDate() : LocalDate.now();

        double acres = (areaAcresOverride != null && areaAcresOverride > 0)
                ? areaAcresOverride
                : (farm != null && farm.getCultivatedAreaAcres() != null && farm.getCultivatedAreaAcres() > 0
                    ? farm.getCultivatedAreaAcres() : 4.5);

        String activeCrop = nonBlank(cropOverride,
                farm != null && farm.getCurrentCrops() != null && !farm.getCurrentCrops().trim().isEmpty()
                        ? farm.getCurrentCrops().split(",")[0].trim() : null,
                "Onion");

        WeatherService.DistrictWeather weather = weatherService.getWeatherForDistrict(cleanDistrict);

        FarmPredictionBundleDto bundle = new FarmPredictionBundleDto();
        bundle.setFarmProfile(farm);
        bundle.setWeather(weather);
        bundle.setCalculatedAt(LocalDateTime.now());
        if (farm != null) {
            bundle.setChangedParameters(farm.getChangedParameters());
            bundle.setAffectedModules(farm.getAffectedModules());
        }

        // Exact parameters used audit object (Phase 8 transparency)
        Map<String, Object> used = new LinkedHashMap<>();
        used.put("district", cleanDistrict);
        used.put("taluka", farm != null ? farm.getTaluka() : null);
        used.put("soilType", soilRaw);
        used.put("soilFertility", fertility);
        used.put("soilPh", soilPh);
        used.put("irrigationType", irrigationType);
        used.put("waterAvailability", waterAvail);
        used.put("cultivatedAreaAcres", round2(acres));
        used.put("landUnit", farm != null ? farm.getLandUnit() : "ACRE");
        used.put("sowingSeason", seasonNorm);
        used.put("expectedSowingDate", sowingDate.toString());
        used.put("farmingMethod", farm != null ? farm.getFarmingMethod() : "Modern");
        used.put("previousCrops", farm != null ? farm.getPreviousCrops() : null);
        used.put("preferredCrops", farm != null ? farm.getPreferredCrops() : null);
        used.put("cropPlanConfirmed", farm != null && Boolean.TRUE.equals(farm.getCropPlanConfirmed()));
        used.put("activeCrop", activeCrop);
        bundle.setParametersUsed(used);

        List<String> missingNotices = new ArrayList<>();
        if (farm == null || farm.getIrrigationCycles() == null || farm.getIrrigationCycles().trim().isEmpty()) {
            missingNotices.add("MISSING_IRRIGATION_CYCLES");
        }
        if (farm == null || farm.getPreviousCrops() == null || farm.getPreviousCrops().trim().isEmpty()) {
            missingNotices.add("MISSING_CROP_HISTORY");
        }

        Set<String> prevList = parseCsvLower(farm != null ? farm.getPreviousCrops() : null);
        Set<String> prefList = parseCsvLower(farm != null ? farm.getPreferredCrops() : null);

        List<FarmPredictionBundleDto.CropSuitabilityItem> evaluated = new ArrayList<>();
        MarketAnalysisDto activeCropMarket = null;
        FarmPredictionBundleDto.CropSuitabilityItem activeAssessment = null;

        boolean anyMarketMissingArrivals = false;
        boolean anyDistrictPriceMatched = false;
        boolean anyDistrictProdMatched = false;

        for (AgronomicCatalog.CropAgronomicProfile prof : AgronomicCatalog.getAllProfiles()) {
            MarketAnalysisDto ma = marketService.analyzeCropMarketForHarvest(
                    prof.name, cleanDistrict, null, sowingDate, prof.durationDays, horizonOverride);

            if (ma != null && "INSUFFICIENT_DATA".equals(ma.getSupplyStatusCode())) {
                anyMarketMissingArrivals = true;
            }
            if (ma != null && ma.isDataAvailable() && ma.getMarketDistrict() != null
                    && cleanDistrict.equalsIgnoreCase(MarketRecordIngestionService.normalizeDistrict(ma.getMarketDistrict()))) {
                anyDistrictPriceMatched = true;
            }

            List<HistoricalCropProduction> distProd = historicalCropProductionRepository != null
                    ? historicalCropProductionRepository.findByDistrictAndCropOrderByYearDesc(cleanDistrict, prof.name)
                    : Collections.emptyList();
            if (distProd != null && !distProd.isEmpty()) {
                anyDistrictProdMatched = true;
            }

            FarmPredictionBundleDto.CropSuitabilityItem item = scoreCropForFarm(
                    prof, cleanDistrict, farm, soilNorm, fertility, soilPh, irrigationType, waterAvail,
                    seasonNorm, sowingDate, acres, weather, prevList, prefList, ma, distProd);

            evaluated.add(item);

            if (prof.name.equalsIgnoreCase(MarketRecordIngestionService.normalizeCropName(activeCrop))) {
                activeCropMarket = ma;
                activeAssessment = item;
            }
        }

        if (anyMarketMissingArrivals) {
            missingNotices.add("INSUFFICIENT_ARRIVAL_DATA");
        }
        if (!anyDistrictPriceMatched) {
            missingNotices.add("SPARSE_DISTRICT_MARKET_DATA");
        }
        if (!anyDistrictProdMatched && historicalCropProductionRepository != null) {
            missingNotices.add("SPARSE_DISTRICT_PRODUCTION_DATA");
        }
        used.put("districtMarketDataAvailable", anyDistrictPriceMatched);
        used.put("districtProductionDataAvailable", anyDistrictProdMatched);
        bundle.setMissingDataNotices(missingNotices);

        // Sort strictly by agricultural suitability gate first, then combined agronomic+economic score
        evaluated.sort((a, b) -> {
            boolean aSuit = a.getSuitabilityScore() >= 55.0;
            boolean bSuit = b.getSuitabilityScore() >= 55.0;
            if (aSuit != bSuit) return aSuit ? -1 : 1;
            return Double.compare(b.getCombinedRankScore(), a.getCombinedRankScore());
        });

        bundle.setRecommendations(evaluated);
        bundle.setCurrentCropAssessment(activeAssessment);
        bundle.setCurrentCropMarketAnalysis(activeCropMarket);
        bundle.setFarmProfileImpacts(buildFarmImpactItems(soilRaw, soilNorm, soilPh, irrigationType, waterAvail, seasonNorm, acres, activeAssessment, weather));

        return bundle;
    }

    private FarmPredictionBundleDto.CropSuitabilityItem scoreCropForFarm(
            AgronomicCatalog.CropAgronomicProfile prof,
            String selectedDistrict,
            FarmDto farm,
            String soilNorm,
            String fertility,
            Double soilPh,
            String irrigationType,
            String waterAvail,
            String seasonNorm,
            LocalDate sowingDate,
            double acres,
            WeatherService.DistrictWeather weather,
            Set<String> prevCrops,
            Set<String> prefCrops,
            MarketAnalysisDto ma,
            List<HistoricalCropProduction> distProd) {

        // 1. Soil Compatibility (0..35) - handles "Unknown" gracefully and incorporates optional soil pH when provided
        double soilScore;
        String soilCompat, soilReason;
        if ("unknown".equals(soilNorm) || "other".equals(soilNorm)) {
            soilScore = 24.0;
            soilCompat = "MODERATE";
            soilReason = "SOIL_GENERAL_MATCH";
        } else if (prof.idealSoils.contains(soilNorm)) {
            soilScore = 30.0;
            soilCompat = "HIGH";
            soilReason = "SOIL_IDEAL";
        } else if (prof.tolerableSoils.contains(soilNorm)) {
            soilScore = 22.0;
            soilCompat = "MODERATE";
            soilReason = "SOIL_TOLERABLE";
        } else {
            soilScore = 10.0;
            soilCompat = "LOW";
            soilReason = "SOIL_MISMATCH";
        }
        if (soilPh != null && soilPh > 0) {
            if (soilPh >= prof.minPh && soilPh <= prof.maxPh) {
                soilScore += 3.0;
            } else {
                soilScore = Math.max(8.0, soilScore - 3.5);
                if ("HIGH".equals(soilCompat)) soilCompat = "MODERATE";
            }
        } else {
            soilScore += 2.5;
        }

        // 2. Water & Irrigation Compatibility (0..35) - incorporates irrigated vs rain-fed area share when saved
        String wUpper = waterAvail.toUpperCase();
        String irrLower = irrigationType.toLowerCase();
        boolean hasDrip = irrLower.contains("drip") || (farm != null && Boolean.TRUE.equals(farm.getDripAvailable()));
        Double irrShareAcres = farm != null ? farm.getIrrigatedAreaAcres() : null;
        boolean hasIrrigatedRatioLow = (irrShareAcres != null && acres > 0 && (irrShareAcres / acres) < 0.25 && irrShareAcres >= 0);
        boolean isRainfedOnly = irrLower.contains("rain") || (hasIrrigatedRatioLow && "LOW".equals(wUpper));

        double waterScore;
        String waterCompat, waterReason;
        if ("HIGH".equals(prof.waterNeed)) {
            if ("LOW".equals(wUpper) || isRainfedOnly) {
                waterScore = 5.0;
                waterCompat = "LOW";
                waterReason = "WATER_INSUFFICIENT_FOR_HIGH_DEMAND";
            } else if ("MEDIUM".equals(wUpper)) {
                waterScore = hasDrip ? 24.0 : 16.0;
                waterCompat = hasDrip ? "MODERATE" : "LOW";
                waterReason = hasDrip ? "DRIP_SUPPORTS_MODERATE_WATER" : "WATER_INTENSIVE_RISK";
            } else {
                waterScore = 35.0;
                waterCompat = "HIGH";
                waterReason = "WATER_ADEQUATE";
            }
        } else if ("MEDIUM".equals(prof.waterNeed)) {
            if ("LOW".equals(wUpper) && !hasDrip) {
                waterScore = 15.0;
                waterCompat = "LOW";
                waterReason = "WATER_LOW_NO_DRIP";
            } else if ("LOW".equals(wUpper) && hasDrip) {
                waterScore = 25.0;
                waterCompat = "MODERATE";
                waterReason = "DRIP_CONSERVES_LIMITED_WATER";
            } else {
                waterScore = hasDrip && prof.dripFriendly ? 35.0 : 30.0;
                waterCompat = "HIGH";
                waterReason = hasDrip && prof.dripFriendly ? "DRIP_OPTIMAL_MATCH" : "WATER_ADEQUATE";
            }
        } else {
            // LOW water crop
            waterScore = ("LOW".equals(wUpper) || isRainfedOnly) ? 35.0 : 31.0;
            waterCompat = "HIGH";
            waterReason = "DROUGHT_RESILIENT_MATCH";
        }

        // 3. Climate & Season Compatibility (0..30)
        double climateScore = prof.seasons.contains(seasonNorm) ? 22.0 : 8.0;
        String climateCompat = prof.seasons.contains(seasonNorm) ? "HIGH" : "LOW";
        String climateReason = prof.seasons.contains(seasonNorm) ? "SEASON_MATCH" : "OFF_SEASON_RISK";

        if (weather != null) {
            double rainBase = weather.getAnnualRainfallBaselineMm() != null ? weather.getAnnualRainfallBaselineMm() : 720.0;
            if (rainBase >= prof.minRainfallMm && rainBase <= prof.maxRainfallMm) {
                climateScore += 8.0;
            } else if (rainBase < prof.minRainfallMm && ("HIGH".equals(wUpper) || hasDrip)) {
                climateScore += 4.0;
            } else {
                climateScore = Math.max(5.0, climateScore - 3.0);
                if ("HIGH".equals(climateCompat)) {
                    climateCompat = "MODERATE";
                    climateReason = "RAINFALL_SUPPLEMENT_NEEDED";
                }
            }
            if (weather.isLiveAvailable() && weather.getTemperatureC() != null) {
                double tC = weather.getTemperatureC();
                if (tC < prof.minTempC - 4 || tC > prof.maxTempC + 4) {
                    climateScore = Math.max(5.0, climateScore - 5.0);
                    climateCompat = "LOW".equals(climateCompat) ? "LOW" : "MODERATE";
                    climateReason = "TEMPERATURE_STRESS_RISK";
                }
            }
        }

        // 4. Rotation bonus / penalty
        String rotationCode = "ROTATION_NEUTRAL";
        double rotDelta = 0.0;
        String normLower = prof.name.toLowerCase();
        if (prevCrops.contains(normLower)) {
            rotDelta = -6.0;
            rotationCode = "ROTATION_REPEAT_CAUTION";
        } else if ("LEGUME".equals(prof.rotationFamily) && !prevCrops.isEmpty()) {
            rotDelta = 5.0;
            rotationCode = "ROTATION_NITROGEN_BENEFIT";
        }

        boolean isPreferred = prefCrops.contains(normLower);
        double histProdBonus = 0.0;
        Double histAvgYieldKgHa = null;
        Double histProdTonnes = null;
        Double histAreaHa = null;
        String histProdYear = null;
        String histProdSource = null;
        if (distProd != null && !distProd.isEmpty()) {
            HistoricalCropProduction latestProd = distProd.get(0);
            histProdTonnes = latestProd.getProductionQuantity();
            histAreaHa = latestProd.getCultivatedArea();
            histProdYear = latestProd.getAgriculturalYear();
            histProdSource = latestProd.getSource();
            double avgKg = distProd.stream()
                    .filter(p -> p.getYieldPerHectare() != null && p.getYieldPerHectare() > 0)
                    .mapToDouble(HistoricalCropProduction::getYieldPerHectare)
                    .average().orElse(0.0);
            if (avgKg > 0) {
                histAvgYieldKgHa = round2(avgKg);
            }
            // Established multi-year district crop gives small tie-break after soil+water+climate suitability
            if (soilCompat.equals("HIGH") || soilCompat.equals("MODERATE")) {
                histProdBonus = distProd.size() >= 3 ? 2.5 : 1.0;
            }
        }

        double suitability = Math.max(10.0, Math.min(99.0, soilScore + waterScore + climateScore + rotDelta + histProdBonus));

        String suitStatus;
        if (suitability >= 82.0) suitStatus = "BEST_MATCH";
        else if (suitability >= 68.0) suitStatus = "HIGHLY_SUITABLE";
        else if (suitability >= 52.0) suitStatus = "MODERATELY_SUITABLE";
        else suitStatus = "NOT_SUITABLE";

        // 5. Realistic Yield & Cost adjusted by soil fertility, irrigation, machinery & organic/fertilizer inputs
        double yieldFactor = 1.0;
        if ("HIGH".equalsIgnoreCase(fertility)) yieldFactor += 0.12;
        else if ("LOW".equalsIgnoreCase(fertility)) yieldFactor -= 0.14;
        if (hasDrip && prof.dripFriendly) yieldFactor += 0.10;
        if (soilCompat.equals("LOW")) yieldFactor -= 0.22;
        if (waterCompat.equals("LOW")) yieldFactor -= 0.25;
        if (farm != null && "LIMITED".equalsIgnoreCase(farm.getFertilizerAvailability())) yieldFactor -= 0.08;
        if (farm != null && "NONE".equalsIgnoreCase(farm.getFertilizerAvailability())) yieldFactor -= 0.15;

        double baseMinQ = prof.minYieldQPerAcre;
        double baseMaxQ = prof.maxYieldQPerAcre;
        if (histAvgYieldKgHa != null && histAvgYieldKgHa > 100.0 && !"Onion".equals(prof.name) && !"Tomato".equals(prof.name)) {
            // Convert district verified kg/ha to quintals/acre (1 ha = 2.47105 acres, 1 quintal = 100 kg)
            double distQPerAcre = (histAvgYieldKgHa / 100.0) / 2.47105;
            if (distQPerAcre >= 1.5 && distQPerAcre <= 250.0) {
                // Blend verified historical district baseline with crop potential
                double blendedMid = ((baseMinQ + baseMaxQ) / 2.0) * 0.55 + distQPerAcre * 0.45;
                baseMinQ = Math.max(1.0, blendedMid * 0.82);
                baseMaxQ = Math.max(baseMinQ + 1.0, blendedMid * 1.18);
            }
        }
        double yMinAcre = round2(Math.max(1.0, baseMinQ * yieldFactor));
        double yMaxAcre = round2(Math.max(yMinAcre + 1.0, baseMaxQ * yieldFactor));
        double totalYMin = round2(yMinAcre * acres);
        double totalYMax = round2(yMaxAcre * acres);

        double costFactor = 1.0;
        if (farm != null && Boolean.TRUE.equals(farm.getTractorAvailable())) costFactor -= 0.06;
        if (hasDrip && prof.dripFriendly) costFactor -= 0.05;
        if (farm != null && Boolean.TRUE.equals(farm.getOrganicManureAvailable())) costFactor -= 0.04;
        double costPerAcre = round2(prof.baseCostPerAcre * costFactor);
        double totalCost = round2(costPerAcre * acres);

        LocalDate harvestDate = sowingDate.plusDays(prof.durationDays);

        FarmPredictionBundleDto.CropSuitabilityItem item = new FarmPredictionBundleDto.CropSuitabilityItem();
        item.setCropName(prof.name);
        item.setLocalNameMr(prof.localNameMr);
        item.setLocalNameHi(prof.localNameHi);
        item.setImageFile(prof.imageFile);
        item.setSuitabilityScore(Math.round(suitability * 10.0) / 10.0);
        item.setSuitabilityStatus(suitStatus);
        item.setSoilCompatibility(soilCompat);
        item.setSoilReasonCode(soilReason);
        item.setWaterCompatibility(waterCompat);
        item.setWaterReasonCode(waterReason);
        item.setClimateCompatibility(climateCompat);
        item.setClimateReasonCode(climateReason);
        item.setRotationAdviceCode(rotationCode);
        item.setPreferredCrop(isPreferred);

        item.setCultivationDurationDays(prof.durationDays);
        item.setCultivationDurationMonths(Math.round((prof.durationDays / 30.0) * 10.0) / 10.0);
        item.setWaterRequirementLevel(prof.waterNeed);
        item.setSowingPeriodLabel(seasonNorm + " (" + sowingDate.toString() + ")");
        item.setExpectedYieldPerAcreMin(yMinAcre);
        item.setExpectedYieldPerAcreMax(yMaxAcre);
        item.setExpectedTotalYieldMin(totalYMin);
        item.setExpectedTotalYieldMax(totalYMax);
        item.setEstimatedCostPerAcre(costPerAcre);
        item.setEstimatedTotalCost(totalCost);
        item.setExpectedHarvestDate(harvestDate);
        item.setExpectedHarvestMonth(harvestDate.getMonthValue());

        // 6. Connect Real Market Analysis & Profit Range (NEVER fake market prices!)
        boolean hasPrice = ma != null && ma.isDataAvailable() && ma.getCurrentPrice() != null;
        item.setPriceDataAvailable(hasPrice);
        item.setForecastAvailable(ma != null && ma.isForecastAvailable());
        item.setMarketName(ma != null ? ma.getMarketName() : null);
        item.setMarketDataDate(ma != null ? ma.getCurrentPriceDate() : null);
        item.setPriceTrendCode(ma != null ? ma.getPriceStatusCode() : "UNAVAILABLE");
        item.setSupplyStatusCode(ma != null ? ma.getSupplyStatusCode() : "INSUFFICIENT_DATA");
        item.setDemandStatusCode(ma != null ? ma.getDemandStatusCode() : "UNAVAILABLE");

        double econScore = 0.0;
        if (hasPrice) {
            double pLow, pHigh, pModal;
            if (ma.isForecastAvailable() && ma.getHarvestMonthExpectedPrice() != null) {
                pModal = ma.getHarvestMonthExpectedPrice();
                pLow = ma.getHarvestMonthExpectedLow() != null ? ma.getHarvestMonthExpectedLow() : pModal * 0.88;
                pHigh = ma.getHarvestMonthExpectedHigh() != null ? ma.getHarvestMonthExpectedHigh() : pModal * 1.12;
            } else {
                pModal = ma.getCurrentPrice();
                pLow = ma.getLowestRecordedPrice() != null ? ma.getLowestRecordedPrice() : pModal * 0.9;
                pHigh = ma.getHighestRecordedPrice() != null ? ma.getHighestRecordedPrice() : pModal * 1.1;
            }
            item.setExpectedModalPrice(round2(pModal));
            item.setExpectedPriceLow(round2(pLow));
            item.setExpectedPriceHigh(round2(pHigh));

            double revMin = round2(totalYMin * pLow);
            double revMax = round2(totalYMax * pHigh);
            double profMin = round2(revMin - totalCost);
            double profMax = round2(revMax - totalCost);
            double profMid = round2((profMin + profMax) / 2.0);

            item.setEstimatedGrossRevenueMin(revMin);
            item.setEstimatedGrossRevenueMax(revMax);
            item.setEstimatedNetProfitMin(profMin);
            item.setEstimatedNetProfitMax(profMax);
            item.setEstimatedNetProfitMid(profMid);

            boolean unfavorable = "DECREASING".equals(ma.getPriceStatusCode()) || profMid < 0;
            item.setUnfavorableMarket(unfavorable);
            item.setMarketWarningCode(profMid < 0 ? "MARKET_NEGATIVE_MARGIN" : (unfavorable ? "MARKET_DOWNWARD_TREND" : null));

            double roiPct = totalCost > 0 ? (profMid / totalCost) * 100.0 : 0.0;
            econScore = Math.max(0.0, Math.min(100.0, 45.0 + (roiPct * 0.25)));
            if ("INCREASING".equals(ma.getPriceStatusCode())) econScore = Math.min(100.0, econScore + 10.0);
            else if ("DECREASING".equals(ma.getPriceStatusCode())) econScore = Math.max(0.0, econScore - 10.0);
            if ("TIGHT_SUPPLY".equals(ma.getExpectedSupplySignal())) econScore = Math.min(100.0, econScore + 5.0);
            else if ("HIGH_SUPPLY".equals(ma.getExpectedSupplySignal())) econScore = Math.max(0.0, econScore - 5.0);
        } else {
            item.setUnfavorableMarket(false);
            item.setMarketWarningCode("MARKET_DATA_UNAVAILABLE");
            econScore = 30.0; // Lower economic certainty score when no verified market price exists
        }

        if (ma != null) {
            item.setLatestMandiPrice(ma.getCurrentPrice() != null ? round2(ma.getCurrentPrice()) : null);
            item.setLatestMandiDate(ma.getCurrentPriceDate());
            boolean distMatched = ma.isDataAvailable() && ma.getMarketDistrict() != null && selectedDistrict != null
                    && selectedDistrict.equalsIgnoreCase(MarketRecordIngestionService.normalizeDistrict(ma.getMarketDistrict()));
            item.setDistrictDataAvailable(distMatched);
            item.setMlModelName(ma.getMlModelName());
            item.setMlR2(ma.getMlR2());
            item.setMlConfidenceScore(ma.getMlConfidenceScore());
            item.setExpectedSupplySignal(ma.getExpectedSupplySignal());
            item.setEstimatedDistrictSupplyTonnes(ma.getEstimatedDistrictSupplyTonnes());
            item.setConfirmedFarmerPlanCount(ma.getConfirmedFarmerPlanCount());
            item.setConfirmedFarmerPlanAcres(ma.getConfirmedFarmerPlanAcres());
            item.setWeatherRainfallDeviationPct(ma.getWeatherRainfallDeviationPct());
            item.setDataFreshnessLabel(ma.getDataFreshnessStatus() != null ? ma.getDataFreshnessStatus() : "HISTORICAL");

            Double evalMae = Boolean.TRUE.equals(ma.getMlUsed()) && ma.getMlTestMae() != null ? ma.getMlTestMae() : ma.getEvaluationMae();
            Double evalRmse = Boolean.TRUE.equals(ma.getMlUsed()) && ma.getMlTestRmse() != null ? ma.getMlTestRmse() : ma.getEvaluationRmse();
            Double evalR2 = Boolean.TRUE.equals(ma.getMlUsed()) && ma.getMlR2() != null ? ma.getMlR2() : ma.getEvaluationR2();
            item.setEvaluationMae(evalMae);
            item.setEvaluationRmse(evalRmse);
            item.setEvaluationR2(evalR2);
            item.setEvaluationSampleCount(ma.getEvaluationSampleCount());

            boolean r2Positive = evalR2 == null || evalR2 > 0.0;
            boolean validatedForecast = ma.isForecastAvailable() && ma.getHarvestMonthExpectedPrice() != null
                    && ((Boolean.TRUE.equals(ma.getMlUsed()) && (ma.getMlR2() == null || ma.getMlR2() > 0.0))
                        || (!Boolean.TRUE.equals(ma.getMlUsed()) && r2Positive));
            item.setPredictedPriceValidated(validatedForecast);

            String supplySrc = Boolean.TRUE.equals(ma.getArrivalsAvailable())
                    ? "AGMARKNET Verified Arrivals"
                    : (ma.getExpectedSupplySignal() != null ? "DES Historical + Confirmed Farm Plans" : "Insufficient Arrival Data");
            item.setSupplySource(supplySrc);

            Double conf = ma.getMlConfidenceScore();
            item.setConfidenceLabel(conf != null ? (conf >= 80 ? "HIGH (" + Math.round(conf) + "%)"
                    : (conf >= 60 ? "MODERATE (" + Math.round(conf) + "%)" : "LOW (" + Math.round(conf) + "%)"))
                    : (hasPrice ? (validatedForecast ? "STATISTICAL" : "LATEST_PRICE_ONLY") : "INSUFFICIENT_DATA"));

            if (!hasPrice) {
                item.setLimitationNotice("No verified mandi price history available for this crop; showing agronomic suitability only.");
            } else if (!distMatched) {
                item.setLimitationNotice("Selected district (" + selectedDistrict + ") lacks crop-specific market records; referencing nearest statewide APMC (" + (ma.getMarketDistrict() != null ? ma.getMarketDistrict() : "Maharashtra") + ").");
            } else if (!validatedForecast) {
                if (evalR2 != null && evalR2 <= 0.0) {
                    item.setLimitationNotice("Chronological holdout validation R\u00B2 (" + evalR2 + ") is below validation threshold; forward price projection withheld (showing latest verified mandi price).");
                } else {
                    item.setLimitationNotice("Historical sample count insufficient for validated forward price forecast; showing latest reported mandi price.");
                }
            }
        } else {
            item.setDistrictDataAvailable(false);
            item.setPredictedPriceValidated(false);
            item.setDataFreshnessLabel("UNAVAILABLE");
            item.setConfidenceLabel("INSUFFICIENT_DATA");
            item.setSupplySource("Insufficient Data");
            item.setLimitationNotice("Market data unavailable; ranked by verified ICAR agronomic rules.");
        }
        item.setRecommendedSeason(String.join(" / ", prof.seasons));

        List<String> advList = new ArrayList<>();
        List<String> riskList = new ArrayList<>();
        if ("HIGH".equals(soilCompat)) advList.add("Ideal match for " + soilNorm + " soil");
        else if ("LOW".equals(soilCompat)) riskList.add("Soil mismatch (" + soilNorm + " is suboptimal)");
        if ("HIGH".equals(waterCompat)) advList.add("Irrigation & water availability well matched (" + prof.waterNeed + " demand)");
        else if ("LOW".equals(waterCompat)) riskList.add("High water stress risk (" + prof.waterNeed + " need vs " + waterAvail + " supply)");
        if (hasDrip && prof.dripFriendly) advList.add("Responsive to drip irrigation (+yield efficiency)");
        if ("HIGH".equals(climateCompat)) advList.add("Fits " + seasonNorm + " sowing window & district rainfall");
        else if ("LOW".equals(climateCompat)) riskList.add("Off-season planting window risk for " + seasonNorm);
        if ("LEGUME".equals(prof.rotationFamily) && !prevCrops.isEmpty() && !prevCrops.contains(normLower)) {
            advList.add("Legume nitrogen-fixation benefit in crop rotation");
        } else if (prevCrops.contains(normLower)) {
            riskList.add("Continuous repeat cropping risk (same crop as previous season)");
        }
        if (hasPrice && ma != null) {
            if ("INCREASING".equals(ma.getPriceStatusCode())) advList.add("Upward modal price trend in AGMARKNET series");
            else if ("DECREASING".equals(ma.getPriceStatusCode())) riskList.add("Recent downward market price pressure");
        }
        if (histAvgYieldKgHa != null) advList.add("Verified DES district yield benchmark available");
        else riskList.add("District DES crop yield history not reported (using agronomic range)");
        if (Boolean.TRUE.equals(item.getPredictedPriceValidated()) && item.getEstimatedNetProfitMid() != null && item.getEstimatedNetProfitMid() < 0) {
            riskList.add("Projected harvest revenue may not cover estimated cultivation cost");
        }
        item.setAdvantages(advList);
        item.setRisks(riskList);
        StringBuilder exp = new StringBuilder();
        exp.append("Soil: ").append(soilCompat).append(", Water: ").append(waterCompat)
                .append(", Climate: ").append(climateCompat).append(".");
        if ("LEGUME".equals(prof.rotationFamily) && !prevCrops.isEmpty() && !prevCrops.contains(normLower)) {
            exp.append(" Fits crop rotation after ").append(String.join(", ", prevCrops)).append(".");
        }
        if (ma != null && ma.getExpectedSupplySignal() != null) {
            exp.append(" Regional supply outlook: ").append(ma.getExpectedSupplySignal());
            if (ma.getConfirmedFarmerPlanAcres() != null && ma.getConfirmedFarmerPlanAcres() > 0) {
                exp.append(" (").append(ma.getConfirmedFarmerPlanAcres()).append(" ac confirmed in district)");
            }
            exp.append(".");
        }
        item.setExplanationSummary(exp.toString());

        double prefBonus = isPreferred ? 4.0 : 0.0;
        double rankScore = (suitability * 0.65) + (econScore * 0.35) + prefBonus;
        // Strict agronomic gate: unsuitable crops cannot climb above well-matched crops
        if (suitability < 52.0) {
            rankScore = Math.min(rankScore, 45.0);
        }
        item.setCombinedRankScore(Math.round(rankScore * 10.0) / 10.0);
        item.setHistoricalDistrictProductionTonnes(histProdTonnes);
        item.setHistoricalDistrictAvgYieldKgHa(histAvgYieldKgHa);
        item.setHistoricalDistrictAreaHa(histAreaHa);
        item.setHistoricalProductionYear(histProdYear);
        item.setHistoricalProductionSource(histProdSource);

        return item;
    }

    private List<FarmPredictionBundleDto.FarmImpactItem> buildFarmImpactItems(
            String soilRaw, String soilNorm, Double soilPh,
            String irrigationType, String waterAvail,
            String seasonNorm, double acres,
            FarmPredictionBundleDto.CropSuitabilityItem activeAssessment,
            WeatherService.DistrictWeather weather) {

        List<FarmPredictionBundleDto.FarmImpactItem> list = new ArrayList<>();

        Map<String, Object> soilParams = new LinkedHashMap<>();
        soilParams.put("soil", soilRaw);
        soilParams.put("crop", activeAssessment != null ? activeAssessment.getCropName() : "Onion");
        String soilStatus = activeAssessment != null && "HIGH".equals(activeAssessment.getSoilCompatibility())
                ? "POSITIVE" : (activeAssessment != null && "LOW".equals(activeAssessment.getSoilCompatibility()) ? "LIMITING" : "CAUTION");
        list.add(new FarmPredictionBundleDto.FarmImpactItem("soilType", soilStatus, "impactSoilSummary", soilParams));

        Map<String, Object> waterParams = new LinkedHashMap<>();
        waterParams.put("irrigation", irrigationType);
        waterParams.put("water", waterAvail);
        String waterStatus = ("LOW".equalsIgnoreCase(waterAvail) || irrigationType.toLowerCase().contains("rain"))
                ? "LIMITING" : (irrigationType.toLowerCase().contains("drip") ? "POSITIVE" : "INFO");
        list.add(new FarmPredictionBundleDto.FarmImpactItem("waterAvailability", waterStatus, "impactWaterSummary", waterParams));

        Map<String, Object> areaParams = new LinkedHashMap<>();
        areaParams.put("acres", round2(acres));
        list.add(new FarmPredictionBundleDto.FarmImpactItem("landArea", "INFO", "impactAreaSummary", areaParams));

        if (activeAssessment != null && activeAssessment.getExpectedHarvestDate() != null) {
            Map<String, Object> harvParams = new LinkedHashMap<>();
            harvParams.put("crop", activeAssessment.getCropName());
            harvParams.put("harvestDate", activeAssessment.getExpectedHarvestDate().toString());
            harvParams.put("harvestMonth", activeAssessment.getExpectedHarvestMonth());
            list.add(new FarmPredictionBundleDto.FarmImpactItem("harvestWindow", "INFO", "impactHarvestSummary", harvParams));
        }

        if (weather != null && weather.isLiveAvailable()) {
            Map<String, Object> wParams = new LinkedHashMap<>();
            wParams.put("district", weather.getDistrict());
            wParams.put("temp", weather.getTemperatureC());
            wParams.put("humidity", weather.getHumidityPct());
            list.add(new FarmPredictionBundleDto.FarmImpactItem("weather", "INFO", "impactWeatherLive", wParams));
        }
        return list;
    }

    private String normalizeSoil(String raw) {
        String s = raw == null ? "unknown" : raw.toLowerCase();
        if (s.contains("unknown") || s.contains("don")) return "unknown";
        if (s.contains("black")) return "black";
        if (s.contains("red")) return "red";
        if (s.contains("alluvial") || s.contains("loam")) return "alluvial";
        if (s.contains("sandy")) return "sandy";
        if (s.contains("clay")) return "clay";
        return "other";
    }

    private String normalizeSeason(String raw) {
        String s = raw == null ? "RABI" : raw.toUpperCase();
        if (s.contains("KHARIF")) return "KHARIF";
        if (s.contains("ZAID") || s.contains("SUMMER")) return "ZAID";
        return "RABI";
    }

    private String inferCurrentSeason() {
        int m = LocalDate.now().getMonthValue();
        if (m >= 6 && m <= 9) return "KHARIF";
        if (m >= 3 && m <= 5) return "ZAID";
        return "RABI";
    }

    private Set<String> parseCsvLower(String csv) {
        Set<String> set = new HashSet<>();
        if (csv == null || csv.trim().isEmpty()) return set;
        for (String p : csv.split(",")) {
            String t = MarketRecordIngestionService.normalizeCropName(p.trim()).toLowerCase();
            if (!t.isEmpty()) set.add(t);
        }
        return set;
    }

    private String nonBlank(String first, String second, String fallback) {
        if (first != null && !first.trim().isEmpty()) return first.trim();
        if (second != null && !second.trim().isEmpty()) return second.trim();
        return fallback;
    }

    private double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}

