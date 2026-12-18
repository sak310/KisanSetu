package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketPrice;
import com.kisansetu.entity.MarketSyncStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class StatisticalForecastService {

    private static final double TREND_DAMPING_PHI = 0.76;
    private static final double STABLE_THRESHOLD_PCT = 3.0;
    private static final double SHORT_TREND_THRESHOLD_PCT = 2.0;

    @Value("${kisansetu.market.demand.high-threshold-pct:5.0}")
    private double demandHighThresholdPct = 5.0;

    @Value("${kisansetu.market.demand.low-threshold-pct:-5.0}")
    private double demandLowThresholdPct = -5.0;

    private static class DailyPoint {
        LocalDate date;
        double modalPrice;
        double minPrice;
        double maxPrice;
        Double arrivalQuintals;
        String varietySummary;
        String demandLevel;
        String supplyLevel;
        String dataSource;
        LocalDateTime fetchedAt;
    }

    public MarketAnalysisDto analyzeAndForecast(
            String requestedCropName,
            String requestedDistrict,
            String requestedVariety,
            int monthsAhead,
            List<MarketPrice> allForCrop,
            MarketSyncStatus latestSync) {
        return analyzeAndForecast(requestedCropName, null, requestedDistrict, null, requestedVariety, null, null,
                monthsAhead, allForCrop, latestSync);
    }

    public MarketAnalysisDto analyzeAndForecast(
            String requestedCropName,
            String requestedState,
            String requestedDistrict,
            String requestedMandi,
            String requestedVariety,
            LocalDate fromDate,
            LocalDate toDate,
            int monthsAhead,
            List<MarketPrice> allForCrop,
            MarketSyncStatus latestSync) {

        int horizon = Math.max(1, Math.min(6, monthsAhead));
        String cleanState = (requestedState != null && !requestedState.trim().isEmpty()
                && !"ALL".equalsIgnoreCase(requestedState.trim()))
                        ? requestedState.trim()
                        : null;
        boolean allDistricts = requestedDistrict != null && "ALL".equalsIgnoreCase(requestedDistrict.trim());
        String cleanDistrict = (!allDistricts && requestedDistrict != null && !requestedDistrict.trim().isEmpty())
                ? MarketRecordIngestionService.normalizeDistrict(requestedDistrict.split(",")[0].trim())
                : (allDistricts ? "" : "Pune");
        String cleanMandi = (requestedMandi != null && !requestedMandi.trim().isEmpty()
                && !"ALL".equalsIgnoreCase(requestedMandi.trim()))
                        ? requestedMandi.trim()
                        : null;

        MarketAnalysisDto dto = new MarketAnalysisDto();
        dto.setCropName(requestedCropName != null ? requestedCropName.trim() : "Onion");
        dto.setStateName(cleanState != null ? cleanState : "Maharashtra");
        dto.setDistrict(cleanDistrict.isEmpty() ? "All Districts" : cleanDistrict);
        dto.setUnit("INR/Quintal");
        dto.setDataFreshnessStatus("UNAVAILABLE");

        if (latestSync != null) {
            dto.setLastSyncAt(latestSync.getLastSuccessfulSyncAt() != null ? latestSync.getLastSuccessfulSyncAt()
                    : latestSync.getLastSyncAttemptAt());
            dto.setSyncStatus(latestSync.getStatus());
        }

        if (allForCrop == null || allForCrop.isEmpty()) {
            return buildUnavailableDto(dto);
        }

        // 0. Optional State filter
        List<MarketPrice> statePool = allForCrop;
        if (cleanState != null) {
            List<MarketPrice> matchedState = allForCrop.stream()
                    .filter(mp -> mp.getMarket() != null && mp.getMarket().getState() != null
                            && cleanState.equalsIgnoreCase(mp.getMarket().getState().trim()))
                    .collect(Collectors.toList());
            if (matchedState.isEmpty()) {
                return buildUnavailableDto(dto);
            }
            statePool = matchedState;
        }

        // Optional date pre-filter (used for comparisons and primary mandi selection
        // when range specified)
        List<MarketPrice> rangeFilteredPool = statePool;
        if (fromDate != null || toDate != null) {
            rangeFilteredPool = statePool.stream()
                    .filter(mp -> mp.getPriceDate() != null)
                    .filter(mp -> fromDate == null || !mp.getPriceDate().isBefore(fromDate))
                    .filter(mp -> toDate == null || !mp.getPriceDate().isAfter(toDate))
                    .collect(Collectors.toList());
            if (rangeFilteredPool.isEmpty()) {
                return buildUnavailableDto(dto);
            }
        }

        // Filter optional variety BEFORE selecting/aggregating inside market
        List<MarketPrice> baseForVariety = (fromDate != null || toDate != null) ? rangeFilteredPool : statePool;
        List<MarketPrice> filteredByVariety = baseForVariety;
        boolean hasVarietyFilter = requestedVariety != null && !requestedVariety.trim().isEmpty()
                && !"ALL".equalsIgnoreCase(requestedVariety.trim());
        if (hasVarietyFilter) {
            List<MarketPrice> matchedVar = baseForVariety.stream()
                    .filter(mp -> mp.getVariety() != null
                            && requestedVariety.trim().equalsIgnoreCase(mp.getVariety().trim()))
                    .collect(Collectors.toList());
            if (!matchedVar.isEmpty()) {
                filteredByVariety = matchedVar;
                dto.setVariety(requestedVariety.trim());
            }
        }

        dto.setMarketComparisons(buildMarketComparisonRows(rangeFilteredPool, cleanDistrict));

        // 1. Select ONE single market cleanly (explicit mandi if specified, else
        // primary district/state mandi)
        List<MarketPrice> singleMarketRaw;
        if (cleanMandi != null) {
            singleMarketRaw = filteredByVariety.stream()
                    .filter(mp -> mp.getMarket() != null && mp.getMarket().getName() != null
                            && cleanMandi.equalsIgnoreCase(mp.getMarket().getName().trim()))
                    .filter(mp -> cleanDistrict.isEmpty() || (mp.getMarket().getDistrict() != null
                            && cleanDistrict.equalsIgnoreCase(mp.getMarket().getDistrict().trim())))
                    .collect(Collectors.toList());
            if (singleMarketRaw.isEmpty()) {
                singleMarketRaw = filteredByVariety.stream()
                        .filter(mp -> mp.getMarket() != null && mp.getMarket().getName() != null
                                && cleanMandi.equalsIgnoreCase(mp.getMarket().getName().trim()))
                        .collect(Collectors.toList());
            }
        } else {
            singleMarketRaw = selectPrimaryMarketEntries(filteredByVariety,
                    cleanDistrict.isEmpty() ? "Pune" : cleanDistrict);
        }

        if (singleMarketRaw.isEmpty()) {
            return buildUnavailableDto(dto);
        }

        Market chosenMarket = singleMarketRaw.get(0).getMarket();
        dto.setMarketName(chosenMarket != null ? chosenMarket.getName()
                : ((cleanDistrict.isEmpty() ? "Maharashtra" : cleanDistrict) + " APMC"));
        dto.setMarketDistrict(
                chosenMarket != null ? chosenMarket.getDistrict() : (cleanDistrict.isEmpty() ? "All" : cleanDistrict));
        if (chosenMarket != null && chosenMarket.getState() != null) {
            dto.setStateName(chosenMarket.getState());
        }

        // 2. Consolidate multiple varieties on the same day within that SINGLE market
        // explicitly (no gap interpolation)
        List<DailyPoint> fullDailySeries = consolidateDailySeriesWithinSingleMarket(singleMarketRaw);
        if (fullDailySeries.isEmpty()) {
            return buildUnavailableDto(dto);
        }

        List<DailyPoint> windowedSeries = fullDailySeries;
        if (fromDate != null || toDate != null) {
            windowedSeries = fullDailySeries.stream()
                    .filter(pt -> fromDate == null || !pt.date.isBefore(fromDate))
                    .filter(pt -> toDate == null || !pt.date.isAfter(toDate))
                    .collect(Collectors.toList());
            if (windowedSeries.isEmpty()) {
                return buildUnavailableDto(dto);
            }
        }

        DailyPoint latest = windowedSeries.get(windowedSeries.size() - 1);
        LocalDate latestDate = latest.date;
        LocalDate cutoff365 = latestDate.minusDays(365);

        List<DailyPoint> recent365 = (fromDate != null || toDate != null)
                ? windowedSeries
                : windowedSeries.stream().filter(pt -> !pt.date.isBefore(cutoff365)).collect(Collectors.toList());

        dto.setDataAvailable(true);
        dto.setDataSource(latest.dataSource != null ? latest.dataSource : "AGMARKNET");
        dto.setDataFreshnessStatus(LocalDate.now().equals(latestDate) ? "LIVE_TODAY" : "HISTORICAL");
        dto.setLastFetchedAt(latest.fetchedAt != null ? latest.fetchedAt : dto.getLastSyncAt());
        dto.setVariety(hasVarietyFilter ? dto.getVariety() : latest.varietySummary);
        dto.setCurrentPrice(round2(latest.modalPrice));
        dto.setLatestMinPrice(round2(latest.minPrice));
        dto.setLatestMaxPrice(round2(latest.maxPrice));
        dto.setCurrentPriceDate(latestDate);
        dto.setEarliestPriceDate(recent365.get(0).date);
        dto.setObservationCount(recent365.size());

        long spanDays = ChronoUnit.DAYS.between(recent365.get(0).date, latestDate);
        dto.setHistorySpanDays(spanDays);

        Set<Integer> distinctYears = fullDailySeries.stream()
                .map(pt -> pt.date.getYear())
                .collect(Collectors.toSet());
        dto.setDistinctYearsCount(distinctYears.size());

        // Real supply & demand analysis (NEVER treats missing arrivals as 0 or price
        // increases alone as demand)
        computeRealSupplyAndDemand(dto, recent365, latestDate, latest);
        boolean hasAnyArrival = recent365.stream().anyMatch(pt -> pt.arrivalQuintals != null && pt.arrivalQuintals > 0);
        dto.setArrivalsAvailable(hasAnyArrival);
        dto.setArrivalUnit(hasAnyArrival ? "Quintal" : null);
        dto.setArrivalLimitationCode(hasAnyArrival ? null : "NOT_EXPOSED_BY_OGD_9EF84268");

        // Populate actual 365-day historical series (retaining gaps cleanly)
        List<MarketAnalysisDto.PricePointDto> histDtos = new ArrayList<>();
        for (DailyPoint pt : recent365) {
            histDtos.add(new MarketAnalysisDto.PricePointDto(
                    pt.date, round2(pt.modalPrice), round2(pt.minPrice), round2(pt.maxPrice), pt.arrivalQuintals,
                    pt.varietySummary));
        }
        dto.setHistoricalSeries(histDtos);

        // 3. Moving Average Analysis (A)
        Double ma7 = windowAverage(recent365, latestDate.minusDays(6), latestDate, 2);
        Double prevMa7 = windowAverage(recent365, latestDate.minusDays(13), latestDate.minusDays(7), 2);
        Double ma30 = windowAverage(recent365, latestDate.minusDays(29), latestDate, 4);
        Double prevMa30 = windowAverage(recent365, latestDate.minusDays(59), latestDate.minusDays(30), 4);
        Double ma60 = windowAverage(recent365, latestDate.minusDays(59), latestDate, 6);
        Double prev60ExclToday = windowAverage(recent365, latestDate.minusDays(60), latestDate.minusDays(1), 2);
        Double ma90 = windowAverage(recent365, latestDate.minusDays(89), latestDate, 8);

        dto.setMa7(roundOrNull(ma7));
        dto.setMa30(roundOrNull(ma30));
        dto.setMa60(roundOrNull(ma60));
        dto.setMa90(roundOrNull(ma90));

        // 4. Price Trend Analysis & Percentage Changes (B)
        Double pct7d = computePctChange(latest.modalPrice, prevMa7);
        Double pct30d = computePctChange(latest.modalPrice, prevMa30);
        Double pct60d = computePctChange(latest.modalPrice, prev60ExclToday);

        dto.setPctChangeVs7d(round1OrNull(pct7d));
        dto.setPctChangeVs30d(round1OrNull(pct30d));
        dto.setPctChangeVs60d(round1OrNull(pct60d));

        Double primaryPct = pct60d != null ? pct60d : pct30d;
        dto.setPercentageChange(round1OrNull(primaryPct));

        if (primaryPct != null) {
            if (primaryPct >= STABLE_THRESHOLD_PCT)
                dto.setPriceStatusCode("INCREASING");
            else if (primaryPct <= -STABLE_THRESHOLD_PCT)
                dto.setPriceStatusCode("DECREASING");
            else
                dto.setPriceStatusCode("STABLE");
        } else {
            dto.setPriceStatusCode("UNAVAILABLE");
        }

        Double shortTrendDiff = (ma7 != null && prevMa7 != null) ? computePctChange(ma7, prevMa7) : pct7d;
        if (shortTrendDiff != null) {
            if (shortTrendDiff >= SHORT_TREND_THRESHOLD_PCT)
                dto.setRecentTrendCode("UPWARD");
            else if (shortTrendDiff <= -SHORT_TREND_THRESHOLD_PCT)
                dto.setRecentTrendCode("DOWNWARD");
            else
                dto.setRecentTrendCode("UNCHANGED");
        } else {
            dto.setRecentTrendCode("UNAVAILABLE");
        }

        // 5. Historical Monthly Analysis & 365-Day Extremes (C)
        YearMonth curYm = YearMonth.from(latestDate);
        YearMonth prevYm = curYm.minusMonths(1);
        Double curMonthAvg = calendarMonthAverage(recent365, curYm);
        Double prevMonthAvg = calendarMonthAverage(recent365, prevYm);

        dto.setCurrentMonthAverage(roundOrNull(curMonthAvg));
        dto.setPreviousMonthAverage(roundOrNull(prevMonthAvg));
        dto.setTwoMonthAverage(roundOrNull(prev60ExclToday));
        dto.setMonthOverMonthChangePct(round1OrNull(computePctChange(curMonthAvg, prevMonthAvg)));
        dto.setSufficientHistory(recent365.size() >= 6 && prev60ExclToday != null);

        // Shared Price-Based Demand Indicator across Supply Chain & Market Prediction
        computePriceBasedDemandIndicator(dto, recent365, latest, ma7, prevMa7, ma30, prevMa30, prevMonthAvg);

        DailyPoint highPt = recent365.get(0);
        DailyPoint lowPt = recent365.get(0);
        for (DailyPoint pt : recent365) {
            if (pt.modalPrice > highPt.modalPrice)
                highPt = pt;
            if (pt.modalPrice < lowPt.modalPrice)
                lowPt = pt;
        }
        dto.setHighestRecordedPrice(round2(highPt.modalPrice));
        dto.setHighestRecordedDate(highPt.date);
        dto.setLowestRecordedPrice(round2(lowPt.modalPrice));
        dto.setLowestRecordedDate(lowPt.date);

        // 6. Seasonal Multi-Year Analysis (D) — Strictly guarded against < 2 years
        Map<Integer, Double> seasonalIndices = computeMultiYearSeasonalIndices(fullDailySeries, dto,
                latestDate.getMonthValue());

        // 7. Non-ML Statistical Price Estimation for Next 1..6 Months (Part 4)
        computeStatisticalForecast(dto, recent365, latestDate, horizon, ma7, ma30, ma60, ma90, seasonalIndices);

        return dto;
    }

    public MarketAnalysisDto analyzeForHarvestWindow(
            String requestedCropName,
            String requestedDistrict,
            String requestedVariety,
            LocalDate expectedSowingDate,
            int cropDurationDays,
            Integer horizonOverride,
            List<MarketPrice> allForCrop,
            MarketSyncStatus latestSync) {
        return analyzeForHarvestWindow(requestedCropName, null, requestedDistrict, null, requestedVariety,
                expectedSowingDate, cropDurationDays, horizonOverride, null, null, allForCrop, latestSync);
    }

    public MarketAnalysisDto analyzeForHarvestWindow(
            String requestedCropName,
            String requestedState,
            String requestedDistrict,
            String requestedMandi,
            String requestedVariety,
            LocalDate expectedSowingDate,
            int cropDurationDays,
            Integer horizonOverride,
            LocalDate fromDate,
            LocalDate toDate,
            List<MarketPrice> allForCrop,
            MarketSyncStatus latestSync) {

        LocalDate sow = expectedSowingDate != null ? expectedSowingDate : LocalDate.now();
        int duration = cropDurationDays > 0 ? cropDurationDays : 120;
        LocalDate estHarvestDate = sow.plusDays(duration);
        int monthsUntilHarvest = (int) Math.max(1,
                Math.min(6, Math.round(ChronoUnit.DAYS.between(LocalDate.now(), estHarvestDate) / 30.0)));
        int horizon = (horizonOverride != null && horizonOverride >= 1 && horizonOverride <= 6) ? horizonOverride
                : monthsUntilHarvest;

        MarketAnalysisDto dto = analyzeAndForecast(
                requestedCropName, requestedState, requestedDistrict, requestedMandi, requestedVariety,
                fromDate, toDate, horizon, allForCrop, latestSync);
        dto.setHarvestDateEstimated(estHarvestDate);
        int targetMonth = estHarvestDate.getMonthValue();
        dto.setHarvestMonth(targetMonth);

        if (dto.isDataAvailable() && allForCrop != null && !allForCrop.isEmpty()) {
            // Compute actual historical prices & arrivals specifically for the target
            // harvest month
            List<MarketPrice> sameMonthRows = allForCrop.stream()
                    .filter(mp -> mp.getMarket() != null && (dto.getMarketName() == null
                            || dto.getMarketName().equalsIgnoreCase(mp.getMarket().getName())))
                    .filter(mp -> mp.getPriceDate() != null && mp.getPriceDate().getMonthValue() == targetMonth
                            && mp.getModalPrice() != null && mp.getModalPrice() > 0)
                    .collect(Collectors.toList());

            if (!sameMonthRows.isEmpty()) {
                double histMonthAvg = sameMonthRows.stream().mapToDouble(MarketPrice::getModalPrice).average()
                        .orElse(0.0);
                dto.setHarvestMonthHistoricalAvgPrice(roundOrNull(histMonthAvg > 0 ? histMonthAvg : null));
                List<Double> arrList = sameMonthRows.stream()
                        .map(MarketPrice::getArrivalQuintals)
                        .filter(a -> a != null && a > 0)
                        .collect(Collectors.toList());
                if (!arrList.isEmpty()) {
                    double histMonthArr = arrList.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                    dto.setHarvestMonthHistoricalArrivals(roundOrNull(histMonthArr));
                    Double overallArr = dto.getAvgArrival30d() != null ? dto.getAvgArrival30d()
                            : dto.getArrivalQuintals();
                    if (overallArr != null && overallArr > 0) {
                        if (histMonthArr >= overallArr * 1.15)
                            dto.setExpectedHarvestSupplyCode("HIGH_ARRIVALS");
                        else if (histMonthArr <= overallArr * 0.85)
                            dto.setExpectedHarvestSupplyCode("LOW_ARRIVALS");
                        else
                            dto.setExpectedHarvestSupplyCode("MODERATE_ARRIVALS");
                    } else {
                        dto.setExpectedHarvestSupplyCode("MODERATE_ARRIVALS");
                    }
                } else {
                    dto.setExpectedHarvestSupplyCode("INSUFFICIENT_DATA");
                }
            } else {
                dto.setExpectedHarvestSupplyCode("INSUFFICIENT_DATA");
            }

            if (dto.isForecastAvailable() && dto.getForecastSeries() != null && !dto.getForecastSeries().isEmpty()) {
                MarketAnalysisDto.ForecastPointDto match = dto.getForecastSeries().stream()
                        .filter(fp -> fp.getMonthNumber() != null && fp.getMonthNumber() == targetMonth)
                        .findFirst()
                        .orElse(dto.getForecastSeries().get(dto.getForecastSeries().size() - 1));
                dto.setHarvestMonthExpectedPrice(match.getExpectedPrice());
                dto.setHarvestMonthExpectedLow(match.getLowEstimate());
                dto.setHarvestMonthExpectedHigh(match.getHighEstimate());
            }
        } else {
            dto.setExpectedHarvestSupplyCode("INSUFFICIENT_DATA");
        }
        return dto;
    }

    private void computeRealSupplyAndDemand(MarketAnalysisDto dto, List<DailyPoint> recent365, LocalDate latestDate,
            DailyPoint latest) {
        dto.setSupplyLevel(latest.supplyLevel);
        dto.setArrivalQuintals(latest.arrivalQuintals);

        Double arr7 = windowArrivalAverage(recent365, latestDate.minusDays(6), latestDate, 2);
        Double arr30 = windowArrivalAverage(recent365, latestDate.minusDays(29), latestDate, 3);
        YearMonth prevYm = YearMonth.from(latestDate).minusMonths(1);
        Double prevMonthArr = calendarMonthArrivalAverage(recent365, prevYm);

        dto.setAvgArrival7d(roundOrNull(arr7));
        dto.setAvgArrival30d(roundOrNull(arr30));
        dto.setPrevMonthAvgArrival(roundOrNull(prevMonthArr));

        Double curArrRef = arr7 != null ? arr7 : (latest.arrivalQuintals != null ? latest.arrivalQuintals : arr30);
        Double prevArrRef = prevMonthArr != null ? prevMonthArr
                : windowArrivalAverage(recent365, latestDate.minusDays(59), latestDate.minusDays(30), 2);
        Double supplyChg = computePctChange(curArrRef, prevArrRef);
        dto.setSupplyChangePct(round1OrNull(supplyChg));

        if (supplyChg != null) {
            if (supplyChg >= 8.0)
                dto.setSupplyStatusCode("INCREASING");
            else if (supplyChg <= -8.0)
                dto.setSupplyStatusCode("DECREASING");
            else
                dto.setSupplyStatusCode("STABLE");
        } else if (curArrRef != null) {
            dto.setSupplyStatusCode("STABLE");
        } else {
            dto.setSupplyStatusCode("INSUFFICIENT_DATA");
        }
    }

    private void computePriceBasedDemandIndicator(
            MarketAnalysisDto dto,
            List<DailyPoint> recent365,
            DailyPoint latest,
            Double ma7,
            Double prevMa7,
            Double ma30,
            Double prevMa30,
            Double prevMonthAvg) {

        dto.setDemandIsEstimated(true);

        if (recent365 == null || recent365.size() < 4 || latest == null || latest.modalPrice <= 0) {
            dto.setDemandStatusCode("INSUFFICIENT_DATA");
            dto.setDemandReasonCode("INSUFFICIENT_PRICE_HISTORY");
            dto.setDemandPriceChangePct(null);
            dto.setDemandComparisonBasis("INSUFFICIENT_DATA");
            return;
        }

        // Compare latest modal / 7d price against historical baselines (30d / prev
        // month / prior 7d)
        Double baseline = null;
        String basis = "INSUFFICIENT_DATA";
        Double currentRef = (ma7 != null && ma7 > 0) ? ((latest.modalPrice + ma7) / 2.0) : latest.modalPrice;

        if (prevMa30 != null && prevMa30 > 0) {
            baseline = prevMa30;
            basis = "LATEST_VS_30D_AVG";
        } else if (prevMonthAvg != null && prevMonthAvg > 0) {
            baseline = prevMonthAvg;
            basis = "LATEST_VS_PREV_MONTH";
        } else if (ma30 != null && ma30 > 0) {
            baseline = ma30;
            basis = "LATEST_VS_30D_AVG";
        } else if (prevMa7 != null && prevMa7 > 0) {
            baseline = prevMa7;
            basis = "LATEST_VS_7D_AVG";
        }

        Double changePct = computePctChange(currentRef, baseline);
        dto.setDemandComparisonBasis(basis);
        if (changePct == null) {
            dto.setDemandStatusCode("INSUFFICIENT_DATA");
            dto.setDemandReasonCode("INSUFFICIENT_PRICE_HISTORY");
            dto.setDemandPriceChangePct(null);
            return;
        }

        dto.setDemandPriceChangePct(round1OrNull(changePct));
        if (changePct >= demandHighThresholdPct) {
            dto.setDemandStatusCode("HIGH");
            dto.setDemandReasonCode("PRICE_TREND_UP");
        } else if (changePct <= demandLowThresholdPct) {
            dto.setDemandStatusCode("LOW");
            dto.setDemandReasonCode("PRICE_TREND_DOWN");
        } else {
            dto.setDemandStatusCode("MODERATE");
            dto.setDemandReasonCode("PRICE_TREND_STABLE");
        }
    }

    private Double windowArrivalAverage(List<DailyPoint> series, LocalDate startIncl, LocalDate endIncl, int minObs) {
        double sum = 0.0;
        int cnt = 0;
        for (DailyPoint pt : series) {
            if (!pt.date.isBefore(startIncl) && !pt.date.isAfter(endIncl) && pt.arrivalQuintals != null
                    && pt.arrivalQuintals > 0) {
                sum += pt.arrivalQuintals;
                cnt++;
            }
        }
        return cnt >= minObs ? sum / cnt : null;
    }

    private Double calendarMonthArrivalAverage(List<DailyPoint> series, YearMonth ym) {
        double sum = 0.0;
        int cnt = 0;
        for (DailyPoint pt : series) {
            if (YearMonth.from(pt.date).equals(ym) && pt.arrivalQuintals != null && pt.arrivalQuintals > 0) {
                sum += pt.arrivalQuintals;
                cnt++;
            }
        }
        return cnt >= 1 ? sum / cnt : null;
    }

    private List<MarketPrice> selectPrimaryMarketEntries(List<MarketPrice> entries, String district) {
        LocalDate cutoff = LocalDate.now().minusDays(400);

        // Partition by exact district match first
        List<MarketPrice> inDistrict = entries.stream()
                .filter(mp -> mp.getMarket() != null && district.equalsIgnoreCase(mp.getMarket().getDistrict()))
                .collect(Collectors.toList());

        List<MarketPrice> chosenDistrictMarket = pickSingleBestMarket(inDistrict, cutoff);
        long districtRecentDays = countDistinctDates(chosenDistrictMarket, cutoff);
        if (districtRecentDays >= 3) {
            return chosenDistrictMarket;
        }

        // Fall back to the richest single Maharashtra APMC market for this crop
        List<MarketPrice> bestStateMarket = pickSingleBestMarket(entries, cutoff);
        return !bestStateMarket.isEmpty() ? bestStateMarket : chosenDistrictMarket;
    }

    private List<MarketPrice> pickSingleBestMarket(List<MarketPrice> pool, LocalDate cutoff) {
        if (pool == null || pool.isEmpty())
            return Collections.emptyList();
        Map<Long, List<MarketPrice>> byMarket = new LinkedHashMap<>();
        for (MarketPrice mp : pool) {
            Long id = mp.getMarket() != null ? mp.getMarket().getId() : -1L;
            byMarket.computeIfAbsent(id, k -> new ArrayList<>()).add(mp);
        }

        List<MarketPrice> winner = Collections.emptyList();
        boolean bestIsLiveRecent = false;
        long bestRecentDays = -1;
        LocalDate bestLatestDate = LocalDate.MIN;
        int bestTotalSize = -1;
        LocalDate liveRecencyCutoff = LocalDate.now().minusDays(14);

        for (List<MarketPrice> group : byMarket.values()) {
            long recentDays = countDistinctDates(group, cutoff);
            LocalDate groupLatest = group.stream()
                    .map(MarketPrice::getPriceDate)
                    .filter(Objects::nonNull)
                    .max(LocalDate::compareTo)
                    .orElse(LocalDate.MIN);
            boolean groupIsLiveRecent = !groupLatest.isBefore(liveRecencyCutoff) && recentDays >= 3;

            boolean isBetter = (groupIsLiveRecent && !bestIsLiveRecent)
                    || (groupIsLiveRecent == bestIsLiveRecent && (recentDays > bestRecentDays
                            || (recentDays == bestRecentDays && groupLatest.isAfter(bestLatestDate))
                            || (recentDays == bestRecentDays && groupLatest.equals(bestLatestDate)
                                    && group.size() > bestTotalSize)));

            if (isBetter) {
                bestIsLiveRecent = groupIsLiveRecent;
                bestRecentDays = recentDays;
                bestLatestDate = groupLatest;
                bestTotalSize = group.size();
                winner = group;
            }
        }
        return winner;
    }

    private List<DailyPoint> consolidateDailySeriesWithinSingleMarket(List<MarketPrice> singleMarketEntries) {
        TreeMap<LocalDate, List<MarketPrice>> byDate = new TreeMap<>();
        for (MarketPrice mp : singleMarketEntries) {
            if (mp.getPriceDate() == null || mp.getModalPrice() == null || mp.getModalPrice() <= 0)
                continue;
            byDate.computeIfAbsent(mp.getPriceDate(), k -> new ArrayList<>()).add(mp);
        }

        List<DailyPoint> series = new ArrayList<>();
        for (Map.Entry<LocalDate, List<MarketPrice>> e : byDate.entrySet()) {
            List<MarketPrice> dayRows = e.getValue();
            double sumModal = 0, minP = Double.MAX_VALUE, maxP = Double.MIN_VALUE;
            double sumArrivals = 0;
            int arrivalsCnt = 0;
            Set<String> varieties = new LinkedHashSet<>();
            String demand = null, supply = null, source = null;
            LocalDateTime fetchedAt = null;

            for (MarketPrice mp : dayRows) {
                sumModal += mp.getModalPrice();
                double rowMin = (mp.getMinPrice() != null && mp.getMinPrice() > 0) ? mp.getMinPrice()
                        : mp.getModalPrice();
                double rowMax = (mp.getMaxPrice() != null && mp.getMaxPrice() > 0) ? mp.getMaxPrice()
                        : mp.getModalPrice();
                if (rowMin < minP)
                    minP = rowMin;
                if (rowMax > maxP)
                    maxP = rowMax;
                if (mp.getArrivalQuintals() != null && mp.getArrivalQuintals() > 0) {
                    sumArrivals += mp.getArrivalQuintals();
                    arrivalsCnt++;
                }
                if (mp.getVariety() != null && !mp.getVariety().trim().isEmpty()) {
                    varieties.add(mp.getVariety().trim());
                }
                if (demand == null && mp.getDemandLevel() != null)
                    demand = mp.getDemandLevel();
                if (supply == null && mp.getSupplyLevel() != null)
                    supply = mp.getSupplyLevel();
                if (source == null && mp.getDataSource() != null)
                    source = mp.getDataSource();
                if (mp.getFetchedAt() != null && (fetchedAt == null || mp.getFetchedAt().isAfter(fetchedAt))) {
                    fetchedAt = mp.getFetchedAt();
                }
            }

            DailyPoint pt = new DailyPoint();
            pt.date = e.getKey();
            pt.modalPrice = sumModal / dayRows.size();
            pt.minPrice = minP == Double.MAX_VALUE ? pt.modalPrice : minP;
            pt.maxPrice = maxP == Double.MIN_VALUE ? pt.modalPrice : maxP;
            pt.arrivalQuintals = arrivalsCnt > 0 ? round2(sumArrivals) : null;
            pt.varietySummary = varieties.size() == 1 ? varieties.iterator().next() : "Multiple Varieties (Daily Avg)";
            pt.demandLevel = demand;
            pt.supplyLevel = supply;
            pt.dataSource = source;
            pt.fetchedAt = fetchedAt;
            series.add(pt);
        }
        return series;
    }

    private List<MarketAnalysisDto.MarketComparisonRowDto> buildMarketComparisonRows(List<MarketPrice> pool,
            String cleanDistrict) {
        if (pool == null || pool.isEmpty())
            return Collections.emptyList();
        List<MarketPrice> target = pool;
        if (cleanDistrict != null && !cleanDistrict.isEmpty()) {
            List<MarketPrice> inDist = pool.stream()
                    .filter(mp -> mp.getMarket() != null && mp.getMarket().getDistrict() != null
                            && cleanDistrict.equalsIgnoreCase(mp.getMarket().getDistrict().trim()))
                    .collect(Collectors.toList());
            if (!inDist.isEmpty())
                target = inDist;
        }
        Map<String, MarketPrice> latestByMandi = new LinkedHashMap<>();
        for (MarketPrice mp : target) {
            if (mp.getMarket() == null || mp.getPriceDate() == null || mp.getModalPrice() == null
                    || mp.getModalPrice() <= 0)
                continue;
            String key = (mp.getMarket().getDistrict() + "|" + mp.getMarket().getName()).toLowerCase();
            MarketPrice existing = latestByMandi.get(key);
            if (existing == null || mp.getPriceDate().isAfter(existing.getPriceDate())) {
                latestByMandi.put(key, mp);
            }
        }
        LocalDate today = LocalDate.now();
        return latestByMandi.values().stream()
                .sorted(Comparator.comparing(MarketPrice::getPriceDate, Comparator.nullsLast(Comparator.reverseOrder()))
                        .thenComparing(MarketPrice::getModalPrice, Comparator.nullsLast(Comparator.reverseOrder())))
                .limit(20)
                .map(mp -> {
                    MarketAnalysisDto.MarketComparisonRowDto r = new MarketAnalysisDto.MarketComparisonRowDto();
                    r.setState(mp.getMarket().getState());
                    r.setDistrict(mp.getMarket().getDistrict());
                    r.setMandiName(mp.getMarket().getName());
                    r.setVariety(mp.getVariety());
                    r.setGrade(mp.getGrade());
                    r.setArrivalDate(mp.getPriceDate());
                    r.setLiveToday(today.equals(mp.getPriceDate()));
                    r.setMinPrice(round2(mp.getMinPrice() != null ? mp.getMinPrice() : mp.getModalPrice()));
                    r.setMaxPrice(round2(mp.getMaxPrice() != null ? mp.getMaxPrice() : mp.getModalPrice()));
                    r.setModalPrice(round2(mp.getModalPrice()));
                    r.setPriceUnit("INR/Quintal");
                    r.setArrivalQuantity(mp.getArrivalQuintals());
                    r.setArrivalUnit(mp.getArrivalQuintals() != null ? "Quintal" : null);
                    r.setDataSource(mp.getDataSource());
                    r.setLastFetchedAt(mp.getFetchedAt());
                    return r;
                })
                .collect(Collectors.toList());
    }

    private Double windowAverage(List<DailyPoint> series, LocalDate startIncl, LocalDate endIncl, int minObs) {
        double sum = 0.0;
        int cnt = 0;
        for (DailyPoint pt : series) {
            if (!pt.date.isBefore(startIncl) && !pt.date.isAfter(endIncl)) {
                sum += pt.modalPrice;
                cnt++;
            }
        }
        return cnt >= minObs ? sum / cnt : null;
    }

    private Double calendarMonthAverage(List<DailyPoint> series, YearMonth ym) {
        double sum = 0.0;
        int cnt = 0;
        for (DailyPoint pt : series) {
            if (YearMonth.from(pt.date).equals(ym)) {
                sum += pt.modalPrice;
                cnt++;
            }
        }
        return cnt >= 1 ? sum / cnt : null;
    }

    private Map<Integer, Double> computeMultiYearSeasonalIndices(List<DailyPoint> fullSeries, MarketAnalysisDto dto,
            int currentCalMonth) {
        Map<Integer, List<DailyPoint>> byYear = fullSeries.stream()
                .collect(Collectors.groupingBy(pt -> pt.date.getYear()));
        Set<YearMonth> yearMonths = fullSeries.stream()
                .map(pt -> YearMonth.from(pt.date))
                .collect(Collectors.toSet());

        if (byYear.size() < 2 || yearMonths.size() < 16) {
            dto.setSeasonalAnalysisAvailable(false);
            dto.setSeasonalLimitationCode("SEASONAL_INSUFFICIENT_YEARS");
            return Collections.emptyMap();
        }

        // Normalize each year-month against its own calendar year's mean to isolate
        // pure recurring seasonality
        Map<Integer, Double> yearMeans = new HashMap<>();
        for (Map.Entry<Integer, List<DailyPoint>> ye : byYear.entrySet()) {
            double ym = ye.getValue().stream().mapToDouble(p -> p.modalPrice).average().orElse(0.0);
            if (ym > 0)
                yearMeans.put(ye.getKey(), ym);
        }

        Map<Integer, List<Double>> monthRatios = new HashMap<>();
        Map<Integer, List<Double>> monthRawAverages = new HashMap<>();
        for (YearMonth ym : yearMonths) {
            Double yearMean = yearMeans.get(ym.getYear());
            if (yearMean == null || yearMean <= 0)
                continue;
            Double mAvg = calendarMonthAverage(fullSeries, ym);
            if (mAvg == null)
                continue;
            monthRatios.computeIfAbsent(ym.getMonthValue(), k -> new ArrayList<>()).add(mAvg / yearMean);
            monthRawAverages.computeIfAbsent(ym.getMonthValue(), k -> new ArrayList<>()).add(mAvg);
        }

        Map<Integer, Double> seasonalIndices = new HashMap<>();
        int peakMonth = -1, lowMonth = -1;
        double maxIdx = Double.MIN_VALUE, minIdx = Double.MAX_VALUE;
        int multiYearMonthCount = 0;

        for (int m = 1; m <= 12; m++) {
            List<Double> ratios = monthRatios.get(m);
            if (ratios != null && ratios.size() >= 2) {
                multiYearMonthCount++;
                double avgIdx = ratios.stream().mapToDouble(Double::doubleValue).average().orElse(1.0);
                seasonalIndices.put(m, avgIdx);
                if (avgIdx > maxIdx) {
                    maxIdx = avgIdx;
                    peakMonth = m;
                }
                if (avgIdx < minIdx) {
                    minIdx = avgIdx;
                    lowMonth = m;
                }
            }
        }

        if (multiYearMonthCount < 6 || peakMonth < 0 || lowMonth < 0) {
            dto.setSeasonalAnalysisAvailable(false);
            dto.setSeasonalLimitationCode("SEASONAL_INSUFFICIENT_YEARS");
            return Collections.emptyMap();
        }

        dto.setSeasonalAnalysisAvailable(true);
        dto.setPeakSeasonalMonth(peakMonth);
        dto.setLowSeasonalMonth(lowMonth);

        List<Double> curMonthHistorical = monthRawAverages.get(currentCalMonth);
        if (curMonthHistorical != null && !curMonthHistorical.isEmpty()) {
            dto.setSameMonthMultiYearAvg(
                    round2(curMonthHistorical.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
        }
        return seasonalIndices;
    }

    private void computeStatisticalForecast(
            MarketAnalysisDto dto,
            List<DailyPoint> recent365,
            LocalDate latestDate,
            int horizon,
            Double ma7,
            Double ma30,
            Double ma60,
            Double ma90,
            Map<Integer, Double> seasonalIndices) {

        long spanDays = dto.getHistorySpanDays() != null ? dto.getHistorySpanDays() : 0L;
        int obs = recent365.size();

        if (obs < 10 || spanDays < 21) {
            dto.setForecastAvailable(false);
            dto.setForecastLimitationCode("INSUFFICIENT_HISTORY_FOR_FORECAST");
            dto.setForecastSeries(Collections.emptyList());
            return;
        }
        if (horizon > 3 && (obs < 15 || spanDays < 45)) {
            dto.setForecastAvailable(false);
            dto.setForecastLimitationCode("INSUFFICIENT_FOR_EXTENDED_HORIZON");
            dto.setForecastSeries(Collections.emptyList());
            return;
        }

        // 1. Weighted Moving Average Baseline L0
        double weightedSum = 0.0, weightTotal = 0.0;
        if (ma7 != null) {
            weightedSum += 0.50 * ma7;
            weightTotal += 0.50;
        }
        if (ma30 != null) {
            weightedSum += 0.35 * ma30;
            weightTotal += 0.35;
        }
        if (ma60 != null) {
            weightedSum += 0.15 * ma60;
            weightTotal += 0.15;
        }
        double anchorPrice = weightTotal > 0 ? (weightedSum / weightTotal) : dto.getCurrentPrice();

        // 2. Damped Statistical Trend Component (Zero Straight-Line Indefinite
        // Extension)
        double drift = 0.0, driftWeight = 0.0;
        if (ma7 != null && ma30 != null && ma30 > 0) {
            drift += 0.60 * ((ma7 - ma30) / ma30);
            driftWeight += 0.60;
        }
        if (ma30 != null && ma90 != null && ma90 > 0) {
            drift += 0.40 * (((ma30 - ma90) / ma90) / 2.0);
            driftWeight += 0.40;
        }
        double monthlyDrift = driftWeight > 0 ? (drift / driftWeight) : 0.0;
        monthlyDrift = Math.max(-0.10, Math.min(0.10, monthlyDrift));

        // 3. Empirical monthly volatility from historical monthly returns
        double empVol = computeMonthlyVolatility(recent365);

        boolean useSeasonal = dto.isSeasonalAnalysisAvailable() && !seasonalIndices.isEmpty();
        dto.setForecastAvailable(true);
        dto.setForecastMethod(useSeasonal ? "DAMPED_WEIGHTED_MA_SEASONAL_TREND" : "DAMPED_WEIGHTED_MA_TREND");

        int anchorMonth = latestDate.getMonthValue();
        double anchorSeasonIdx = seasonalIndices.getOrDefault(anchorMonth, 1.0);

        List<MarketAnalysisDto.ForecastPointDto> forecastSeries = new ArrayList<>();
        double cumDamped = 0.0;
        double maxExp = Double.MIN_VALUE, minExp = Double.MAX_VALUE, sumExp = 0.0;
        double maxHigh = Double.MIN_VALUE, minLow = Double.MAX_VALUE;
        int maxIdx = anchorMonth, minIdx = anchorMonth;

        for (int h = 1; h <= horizon; h++) {
            cumDamped += monthlyDrift * Math.pow(TREND_DAMPING_PHI, h);
            LocalDate targetDate = latestDate.plusMonths(h);
            int targetMonth = targetDate.getMonthValue();

            double seasonalRatio = 1.0;
            if (useSeasonal && seasonalIndices.containsKey(targetMonth) && anchorSeasonIdx > 0) {
                seasonalRatio = seasonalIndices.get(targetMonth) / anchorSeasonIdx;
                seasonalRatio = Math.max(0.75, Math.min(1.35, seasonalRatio));
            }

            double expected = round2(Math.max(50.0, anchorPrice * (1.0 + cumDamped) * seasonalRatio));
            double band = Math.min(0.40, empVol * Math.sqrt(h));
            double lowEst = round2(Math.max(50.0, expected * (1.0 - band)));
            double highEst = round2(expected * (1.0 + band));

            forecastSeries
                    .add(new MarketAnalysisDto.ForecastPointDto(h, targetMonth, targetDate, expected, lowEst, highEst));

            if (expected > maxExp) {
                maxExp = expected;
                maxIdx = targetMonth;
            }
            if (expected < minExp) {
                minExp = expected;
                minIdx = targetMonth;
            }
            if (lowEst < minLow)
                minLow = lowEst;
            if (highEst > maxHigh)
                maxHigh = highEst;
            sumExp += expected;
        }

        dto.setForecastSeries(forecastSeries);
        dto.setNextMonthExpectedPrice(forecastSeries.get(0).getExpectedPrice());
        dto.setHighestExpectedPrice(round2(maxExp));
        dto.setHighestMonthIndex(maxIdx);
        dto.setLowestExpectedPrice(round2(minExp));
        dto.setLowestMonthIndex(minIdx);
        dto.setAverageExpectedPrice(round2(sumExp / horizon));
        dto.setForecastLowBound(round2(minLow));
        dto.setForecastHighBound(round2(maxHigh));

        int score = 60;
        if ("INCREASING".equals(dto.getPriceStatusCode()))
            score += 12;
        else if ("DECREASING".equals(dto.getPriceStatusCode()))
            score -= 10;
        if ("UPWARD".equals(dto.getRecentTrendCode()))
            score += 8;
        else if ("DOWNWARD".equals(dto.getRecentTrendCode()))
            score -= 6;
        if ("HIGH".equals(dto.getDemandStatusCode()))
            score += 12;
        else if ("LOW".equals(dto.getDemandStatusCode()))
            score -= 8;
        dto.setOpportunityScore(Math.max(25, Math.min(95, score)));
    }

    private double computeMonthlyVolatility(List<DailyPoint> recent365) {
        TreeMap<YearMonth, List<Double>> byMonth = new TreeMap<>();
        for (DailyPoint pt : recent365) {
            byMonth.computeIfAbsent(YearMonth.from(pt.date), k -> new ArrayList<>()).add(pt.modalPrice);
        }
        List<Double> monthlyAvgs = byMonth.values().stream()
                .map(list -> list.stream().mapToDouble(Double::doubleValue).average().orElse(0.0))
                .filter(v -> v > 0)
                .collect(Collectors.toList());

        if (monthlyAvgs.size() >= 3) {
            List<Double> returns = new ArrayList<>();
            for (int i = 1; i < monthlyAvgs.size(); i++) {
                returns.add((monthlyAvgs.get(i) - monthlyAvgs.get(i - 1)) / monthlyAvgs.get(i - 1));
            }
            double mean = returns.stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
            double var = returns.stream().mapToDouble(r -> (r - mean) * (r - mean)).average().orElse(0.005);
            return Math.max(0.04, Math.min(0.25, Math.sqrt(var)));
        }
        return 0.08;
    }

    private long countDistinctDates(List<MarketPrice> entries, LocalDate cutoff) {
        if (entries == null || entries.isEmpty())
            return 0;
        return entries.stream()
                .map(MarketPrice::getPriceDate)
                .filter(d -> d != null && !d.isBefore(cutoff))
                .distinct()
                .count();
    }

    private String mapRealDemand(String raw) {
        if (raw == null || raw.trim().isEmpty())
            return "UNAVAILABLE";
        String u = raw.trim().toUpperCase();
        if (u.contains("HIGH"))
            return "HIGH";
        if (u.contains("MED"))
            return "MODERATE";
        if (u.contains("LOW"))
            return "LOW";
        return "UNAVAILABLE";
    }

    private MarketAnalysisDto buildUnavailableDto(MarketAnalysisDto dto) {
        dto.setDataAvailable(false);
        dto.setSufficientHistory(false);
        dto.setForecastAvailable(false);
        dto.setSeasonalAnalysisAvailable(false);
        dto.setForecastLimitationCode("NO_MARKET_RECORDS");
        dto.setSeasonalLimitationCode("SEASONAL_INSUFFICIENT_YEARS");
        dto.setPriceStatusCode("UNAVAILABLE");
        dto.setRecentTrendCode("UNAVAILABLE");
        dto.setDemandStatusCode("INSUFFICIENT_DATA");
        dto.setDemandIsEstimated(true);
        dto.setSupplyStatusCode("INSUFFICIENT_DATA");
        dto.setExpectedHarvestSupplyCode("INSUFFICIENT_DATA");
        dto.setDemandReasonCode("INSUFFICIENT_PRICE_HISTORY");
        dto.setDemandComparisonBasis("INSUFFICIENT_DATA");
        dto.setHistoricalSeries(Collections.emptyList());
        dto.setForecastSeries(Collections.emptyList());
        dto.setArrivalsAvailable(false);
        dto.setArrivalUnit(null);
        dto.setArrivalLimitationCode("NOT_EXPOSED_BY_OGD_9EF84268");
        if (dto.getMarketComparisons() == null)
            dto.setMarketComparisons(Collections.emptyList());
        return dto;
    }

    private Double computePctChange(Double cur, Double prev) {
        if (cur == null || prev == null || prev <= 0)
            return null;
        return ((cur - prev) / prev) * 100.0;
    }

    private Double roundOrNull(Double val) {
        return val != null ? round2(val) : null;
    }

    private Double round1OrNull(Double val) {
        return val != null ? Math.round(val * 10.0) / 10.0 : null;
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
