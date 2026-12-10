package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.MarketPriceDto;
import com.kisansetu.entity.*;
import com.kisansetu.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class MarketService {

    private static final ConcurrentHashMap<String, MarketAnalysisDto> ANALYSIS_CACHE = new ConcurrentHashMap<>();

    public static void invalidateAnalysisCache() {
        ANALYSIS_CACHE.clear();
    }

    @Autowired
    private MarketRepository marketRepository;

    @Autowired
    private MarketPriceRepository marketPriceRepository;

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private CropMasterRepository cropMasterRepository;

    @Autowired
    private HistoricalMarketPriceRepository historicalMarketPriceRepository;

    @Autowired
    private HistoricalMarketArrivalRepository historicalMarketArrivalRepository;

    @Autowired
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    @Autowired
    private StatisticalForecastService statisticalForecastService;

    @Autowired
    private DataGovMarketSyncService dataGovMarketSyncService;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Transactional(readOnly = true)
    public List<Market> getAllMarkets() {
        return marketRepository.findByIsActiveTrue();
    }

    @Transactional(readOnly = true)
    public List<Market> getMarketsByDistrict(String district) {
        return marketRepository.findByDistrictIgnoreCase(MarketRecordIngestionService.normalizeDistrict(district));
    }

    @Transactional(readOnly = true)
    public List<MarketPriceDto> getRecentMarketPrices() {
        return marketPriceRepository.findRecentPrices().stream()
                .limit(200)
                .map(this::mapPriceToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MarketPriceDto> getPricesByCrop(Long cropId) {
        return marketPriceRepository.findByCropIdOrderByPriceDateDesc(cropId).stream()
                .limit(400)
                .map(this::mapPriceToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CropMaster> getAllWarehouseCrops() {
        return cropMasterRepository.findByActiveStatusTrueOrderByStandardizedNameAsc();
    }

    @Transactional(readOnly = true)
    public List<HistoricalCropProduction> getDistrictProduction(String district, String crop) {
        String cleanDist = MarketRecordIngestionService.normalizeDistrict(district);
        if (crop != null && !crop.trim().isEmpty()) {
            String stdCrop = CropTaxonomyCatalog.standardizeCropName(crop);
            return historicalCropProductionRepository.findByDistrictAndCropOrderByYearDesc(cleanDist, stdCrop);
        }
        return historicalCropProductionRepository.findByDistrictNameOrderByYearDesc(cleanDist);
    }

    @Transactional(readOnly = true)
    public MarketAnalysisDto analyzeCropMarket(String cropName, String district, int monthsAhead) {
        return analyzeCropMarket(cropName, district, null, monthsAhead);
    }

    @Transactional(readOnly = true)
    public MarketAnalysisDto analyzeCropMarket(String cropName, String district, String variety, int monthsAhead) {
        String rawName = cropName != null ? cropName.trim() : "Onion";
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(rawName);
        String normDist = district != null ? MarketRecordIngestionService.normalizeDistrict(district.split(",")[0].trim()) : "Pune";
        String cacheKey = stdCrop.toLowerCase() + "|" + normDist.toLowerCase() + "|" + (variety != null ? variety.toLowerCase() : "") + "||" + monthsAhead;
        MarketAnalysisDto cached = ANALYSIS_CACHE.get(cacheKey);
        if (cached != null) return cached;

        MarketSyncStatus latestSync = dataGovMarketSyncService.getLatestSyncStatus();
        List<HistoricalMarketPrice> warehousePrices = loadWarehousePricesFast(stdCrop);
        List<HistoricalMarketArrival> warehouseArrivals = loadWarehouseArrivalsFast(stdCrop);
        List<MarketPrice> unifiedEntries = loadUnifiedEntries(stdCrop, rawName, warehousePrices, warehouseArrivals);

        MarketAnalysisDto dto = statisticalForecastService.analyzeAndForecast(
                rawName, district, variety, monthsAhead, unifiedEntries, latestSync);
        enrichWithWarehouseAnalytics(dto, stdCrop, district, monthsAhead, warehousePrices, warehouseArrivals);
        if (dto != null && dto.isDataAvailable()) {
            ANALYSIS_CACHE.put(cacheKey, dto);
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public MarketAnalysisDto analyzeCropMarketForHarvest(
            String cropName,
            String district,
            String variety,
            LocalDate expectedSowingDate,
            int durationDays,
            Integer horizonOverride) {
        String rawName = cropName != null ? cropName.trim() : "Onion";
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(rawName);
        String normDist = district != null ? MarketRecordIngestionService.normalizeDistrict(district.split(",")[0].trim()) : "Pune";
        String cacheKey = "H|" + stdCrop.toLowerCase() + "|" + normDist.toLowerCase() + "|"
                + (variety != null ? variety.toLowerCase() : "") + "|"
                + (expectedSowingDate != null ? expectedSowingDate.toString() : "") + "|" + durationDays + "|"
                + (horizonOverride != null ? horizonOverride : 5);
        MarketAnalysisDto cached = ANALYSIS_CACHE.get(cacheKey);
        if (cached != null) return cached;

        MarketSyncStatus latestSync = dataGovMarketSyncService.getLatestSyncStatus();
        List<HistoricalMarketPrice> warehousePrices = loadWarehousePricesFast(stdCrop);
        List<HistoricalMarketArrival> warehouseArrivals = loadWarehouseArrivalsFast(stdCrop);
        List<MarketPrice> unifiedEntries = loadUnifiedEntries(stdCrop, rawName, warehousePrices, warehouseArrivals);

        MarketAnalysisDto dto = statisticalForecastService.analyzeForHarvestWindow(
                rawName, district, variety, expectedSowingDate, durationDays, horizonOverride, unifiedEntries, latestSync);
        int effMonths = horizonOverride != null ? horizonOverride : 5;
        enrichWithWarehouseAnalytics(dto, stdCrop, district, effMonths, warehousePrices, warehouseArrivals);
        if (dto != null && dto.isDataAvailable()) {
            ANALYSIS_CACHE.put(cacheKey, dto);
        }
        return dto;
    }

    private List<HistoricalMarketPrice> loadWarehousePricesFast(String stdCrop) {
        if (jdbcTemplate == null) {
            return historicalMarketPriceRepository.findAllByCropNameDesc(stdCrop);
        }
        Optional<CropMaster> cropOpt = cropMasterRepository.findByStandardizedNameIgnoreCase(stdCrop);
        if (!cropOpt.isPresent()) {
            return Collections.emptyList();
        }
        Long cropId = cropOpt.get().getCropId();
        Map<Long, MandiMaster> mandiCache = new HashMap<>();
        Map<String, DistrictMaster> distCache = new HashMap<>();
        return jdbcTemplate.query(
                "SELECT h.record_id, h.arrival_date, h.data_year, h.is_current_year, h.variety, h.grade, " +
                "h.min_price, h.max_price, h.modal_price, h.source, m.mandi_id, m.mandi_name, m.state_name, d.district_id, d.district_name " +
                "FROM historical_market_prices h " +
                "INNER JOIN mandi_master m ON h.mandi_id = m.mandi_id " +
                "INNER JOIN district_master d ON m.district_id = d.district_id " +
                "WHERE h.crop_id = ? ORDER BY h.arrival_date DESC",
                ps -> ps.setLong(1, cropId),
                (rs, idx) -> {
                    long mandiId = rs.getLong("mandi_id");
                    String dName = rs.getString("district_name");
                    long dId = rs.getLong("district_id");
                    String mName = rs.getString("mandi_name");
                    String mState = rs.getString("state_name");
                    DistrictMaster dm = distCache.computeIfAbsent(dName, k -> {
                        DistrictMaster d = new DistrictMaster();
                        d.setDistrictId(dId);
                        d.setDistrictName(dName);
                        d.setStateName(mState);
                        return d;
                    });
                    MandiMaster mm = mandiCache.computeIfAbsent(mandiId, id -> {
                        MandiMaster m = new MandiMaster();
                        m.setMandiId(id);
                        m.setMandiName(mName);
                        m.setStateName(mState);
                        m.setDistrict(dm);
                        return m;
                    });
                    HistoricalMarketPrice p = new HistoricalMarketPrice();
                    p.setRecordId(rs.getLong("record_id"));
                    p.setArrivalDate(rs.getDate("arrival_date").toLocalDate());
                    p.setDataYear(rs.getInt("data_year"));
                    p.setIsCurrentYear(rs.getBoolean("is_current_year"));
                    p.setVariety(rs.getString("variety"));
                    p.setGrade(rs.getString("grade"));
                    p.setMinPrice(rs.getDouble("min_price"));
                    p.setMaxPrice(rs.getDouble("max_price"));
                    p.setModalPrice(rs.getDouble("modal_price"));
                    p.setSource(rs.getString("source"));
                    p.setMandi(mm);
                    return p;
                });
    }

    private List<HistoricalMarketArrival> loadWarehouseArrivalsFast(String stdCrop) {
        if (jdbcTemplate == null) {
            return historicalMarketArrivalRepository.findAllByCropNameDesc(stdCrop);
        }
        Optional<CropMaster> cropOpt = cropMasterRepository.findByStandardizedNameIgnoreCase(stdCrop);
        if (!cropOpt.isPresent()) {
            return Collections.emptyList();
        }
        Long cropId = cropOpt.get().getCropId();
        return jdbcTemplate.query(
                "SELECT a.arrival_id, a.mandi_id, a.arrival_date, a.data_year, a.is_current_year, a.arrival_quantity, a.arrival_unit, a.source " +
                "FROM historical_market_arrivals a WHERE a.crop_id = ? ORDER BY a.arrival_date DESC",
                ps -> ps.setLong(1, cropId),
                (rs, idx) -> {
                    MandiMaster mm = new MandiMaster();
                    mm.setMandiId(rs.getLong("mandi_id"));
                    HistoricalMarketArrival a = new HistoricalMarketArrival();
                    a.setArrivalId(rs.getLong("arrival_id"));
                    a.setMandi(mm);
                    a.setArrivalDate(rs.getDate("arrival_date").toLocalDate());
                    a.setDataYear(rs.getInt("data_year"));
                    a.setIsCurrentYear(rs.getBoolean("is_current_year"));
                    a.setArrivalQuantity(rs.getDouble("arrival_quantity"));
                    a.setArrivalUnit(rs.getString("arrival_unit"));
                    a.setSource(rs.getString("source"));
                    return a;
                });
    }

    private List<MarketPrice> loadUnifiedEntries(
            String stdCrop,
            String rawName,
            List<HistoricalMarketPrice> warehousePrices,
            List<HistoricalMarketArrival> warehouseArrivals) {
        if (warehousePrices != null && !warehousePrices.isEmpty()) {
            Map<String, Double> arrivalMap = new HashMap<>();
            if (warehouseArrivals != null) {
                for (HistoricalMarketArrival arr : warehouseArrivals) {
                    if (arr.getMandi() != null && arr.getArrivalDate() != null && arr.getArrivalQuantity() != null) {
                        arrivalMap.put(arr.getMandi().getMandiId() + "|" + arr.getArrivalDate(), arr.getArrivalQuantity());
                    }
                }
            }
            Crop virtualCrop = new Crop();
            virtualCrop.setName(stdCrop);
            Map<Long, Market> mktCache = new HashMap<>();
            List<MarketPrice> mapped = new ArrayList<>(warehousePrices.size());
            for (HistoricalMarketPrice hp : warehousePrices) {
                MandiMaster mm = hp.getMandi();
                Market vm = mktCache.computeIfAbsent(mm.getMandiId(), id -> {
                    Market m = new Market();
                    m.setId(id);
                    m.setName(mm.getMandiName());
                    m.setDistrict(mm.getDistrict() != null ? mm.getDistrict().getDistrictName() : "Pune");
                    m.setState(mm.getStateName());
                    return m;
                });
                MarketPrice mp = new MarketPrice();
                mp.setId(hp.getRecordId());
                mp.setCrop(virtualCrop);
                mp.setMarket(vm);
                mp.setModalPrice(hp.getModalPrice());
                mp.setMinPrice(hp.getMinPrice());
                mp.setMaxPrice(hp.getMaxPrice());
                mp.setPriceDate(hp.getArrivalDate());
                mp.setVariety(hp.getVariety());
                mp.setGrade(hp.getGrade());
                mp.setDataSource(hp.getSource());
                mp.setIsEstimated(false);
                mp.setArrivalQuintals(arrivalMap.get(mm.getMandiId() + "|" + hp.getArrivalDate()));
                mapped.add(mp);
            }
            return mapped;
        }

        String normalizedCrop = MarketRecordIngestionService.normalizeCropName(rawName);
        Optional<Crop> cropOpt = cropRepository.findByNameIgnoreCase(normalizedCrop);
        return cropOpt.isPresent()
                ? marketPriceRepository.findByCropIdOrderByPriceDateDesc(cropOpt.get().getId())
                : Collections.emptyList();
    }

    private void enrichWithWarehouseAnalytics(
            MarketAnalysisDto dto,
            String stdCrop,
            String district,
            int horizonMonths,
            List<HistoricalMarketPrice> warehousePrices,
            List<HistoricalMarketArrival> warehouseArrivals) {
        // 1. District DES Historical Crop Production Context (Phase 8/9)
        String cleanDist = MarketRecordIngestionService.normalizeDistrict(
                district != null && !district.trim().isEmpty() ? district.split(",")[0].trim() : "Pune");
        List<HistoricalCropProduction> prodList = historicalCropProductionRepository
                .findByDistrictAndCropOrderByYearDesc(cleanDist, stdCrop);
        if (prodList != null && !prodList.isEmpty()) {
            HistoricalCropProduction latest = prodList.get(0);
            dto.setDistrictLatestProductionTonnes(latest.getProductionQuantity());
            dto.setDistrictProductionYear(latest.getAgriculturalYear());
            dto.setDistrictProductionSource(latest.getSource());
            double avgYield = prodList.stream()
                    .filter(p -> p.getYieldPerHectare() != null && p.getYieldPerHectare() > 0)
                    .mapToDouble(HistoricalCropProduction::getYieldPerHectare)
                    .average().orElse(0.0);
            if (avgYield > 0) {
                dto.setDistrictAvgYieldKgHa(round2(avgYield));
            }
        }

        // 2. 5-Year & Separate 2026 Summaries + YoY + Price Volatility
        List<MarketAnalysisDto.YearlySummaryDto> yearSummaries = buildYearSummaries(warehousePrices, warehouseArrivals, dto);
        dto.setYearSummaries(yearSummaries);

        if (warehousePrices != null && !warehousePrices.isEmpty()) {
            int minY = warehousePrices.stream().mapToInt(HistoricalMarketPrice::getDataYear).min().orElse(2026);
            int maxY = warehousePrices.stream().mapToInt(HistoricalMarketPrice::getDataYear).max().orElse(2026);
            dto.setHistoricalYearRange(minY + " - " + maxY);
            int currCount = (int) warehousePrices.stream().filter(p -> Boolean.TRUE.equals(p.getIsCurrentYear())).count();
            dto.setCurrentYearRecordCount(currCount);
        }

        computeVolatilityAndYoY(dto, yearSummaries);

        // 3. Genuine Chronological Train/Validation Backtest Evaluation (MAE, RMSE, MAPE - Phase 10)
        computeChronologicalEvaluation(dto, cleanDist, warehousePrices);

        // 4. Genuine Historical Arrivals Supply Forecast (Phase 6 - NO fabricated arrivals!)
        computeSupplyForecast(dto, warehouseArrivals, Math.max(1, Math.min(6, horizonMonths)));
    }

    private List<MarketAnalysisDto.YearlySummaryDto> buildYearSummaries(
            List<HistoricalMarketPrice> prices,
            List<HistoricalMarketArrival> arrivals,
            MarketAnalysisDto dto) {
        Map<Integer, List<Double>> yearModalMap = new TreeMap<>();
        Map<Integer, Set<Integer>> yearMonthsMap = new HashMap<>();

        if (prices != null && !prices.isEmpty()) {
            for (HistoricalMarketPrice p : prices) {
                if (p.getModalPrice() == null || p.getModalPrice() <= 0 || p.getArrivalDate() == null) continue;
                int y = p.getArrivalDate().getYear();
                yearModalMap.computeIfAbsent(y, k -> new ArrayList<>()).add(p.getModalPrice());
                yearMonthsMap.computeIfAbsent(y, k -> new HashSet<>()).add(p.getArrivalDate().getMonthValue());
            }
        } else if (dto.getHistoricalSeries() != null) {
            for (MarketAnalysisDto.PricePointDto pt : dto.getHistoricalSeries()) {
                if (pt.getDate() == null || pt.getModalPrice() == null || pt.getModalPrice() <= 0) continue;
                int y = pt.getDate().getYear();
                yearModalMap.computeIfAbsent(y, k -> new ArrayList<>()).add(pt.getModalPrice());
                yearMonthsMap.computeIfAbsent(y, k -> new HashSet<>()).add(pt.getDate().getMonthValue());
            }
        }

        Map<Integer, List<Double>> yearArrivalsMap = new HashMap<>();
        if (arrivals != null) {
            for (HistoricalMarketArrival a : arrivals) {
                if (a.getArrivalQuantity() != null && a.getArrivalQuantity() > 0 && a.getArrivalDate() != null) {
                    yearArrivalsMap.computeIfAbsent(a.getArrivalDate().getYear(), k -> new ArrayList<>())
                            .add(a.getArrivalQuantity());
                }
            }
        }

        List<MarketAnalysisDto.YearlySummaryDto> out = new ArrayList<>();
        for (Map.Entry<Integer, List<Double>> e : yearModalMap.entrySet()) {
            int y = e.getKey();
            List<Double> vals = e.getValue();
            MarketAnalysisDto.YearlySummaryDto ys = new MarketAnalysisDto.YearlySummaryDto();
            ys.setYear(y);
            ys.setCurrentYear(y >= HistoricalDataWarehouseService.CURRENT_YEAR);
            ys.setRecordCount(vals.size());
            ys.setAvgModalPrice(round2(vals.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
            ys.setMinModalPrice(round2(vals.stream().mapToDouble(Double::doubleValue).min().orElse(0.0)));
            ys.setMaxModalPrice(round2(vals.stream().mapToDouble(Double::doubleValue).max().orElse(0.0)));

            List<Double> arrs = yearArrivalsMap.get(y);
            if (arrs != null && !arrs.isEmpty()) {
                ys.setAvgArrivalQuintals(round2(arrs.stream().mapToDouble(Double::doubleValue).average().orElse(0.0)));
            }

            Set<Integer> repMonths = yearMonthsMap.getOrDefault(y, Collections.emptySet());
            ys.setReportedMonthsCount(repMonths.size());
            List<Integer> missing = new ArrayList<>();
            for (int m = 1; m <= 12; m++) {
                if (!repMonths.contains(m)) missing.add(m);
            }
            ys.setMissingMonths(missing);
            out.add(ys);
        }
        return out;
    }

    private void computeVolatilityAndYoY(MarketAnalysisDto dto, List<MarketAnalysisDto.YearlySummaryDto> yearSummaries) {
        if (dto.getHistoricalSeries() != null && dto.getHistoricalSeries().size() >= 3) {
            double[] vals = dto.getHistoricalSeries().stream()
                    .filter(p -> p.getModalPrice() != null && p.getModalPrice() > 0)
                    .mapToDouble(MarketAnalysisDto.PricePointDto::getModalPrice)
                    .toArray();
            if (vals.length >= 3) {
                double mean = Arrays.stream(vals).average().orElse(0.0);
                double var = 0.0;
                for (double v : vals) var += (v - mean) * (v - mean);
                double std = Math.sqrt(var / vals.length);
                if (mean > 0) {
                    dto.setPriceVolatilityPct(round2((std / mean) * 100.0));
                }
            }
        }
        if (yearSummaries != null && yearSummaries.size() >= 2) {
            MarketAnalysisDto.YearlySummaryDto latest = yearSummaries.get(yearSummaries.size() - 1);
            MarketAnalysisDto.YearlySummaryDto prev = yearSummaries.get(yearSummaries.size() - 2);
            if (latest.getAvgModalPrice() != null && prev.getAvgModalPrice() != null && prev.getAvgModalPrice() > 0) {
                dto.setYoyPriceChangePct(round2(((latest.getAvgModalPrice() - prev.getAvgModalPrice()) / prev.getAvgModalPrice()) * 100.0));
            }
        }
    }

    /**
     * Phase 10: Chronological walk-forward backtest (no random split, zero future data leakage).
     * Evaluates Holt-smoothed statistical predictor over the final ~25% of chronological observations
     * across the full multi-year (2021-2026) district/mandi history.
     */
    private void computeChronologicalEvaluation(
            MarketAnalysisDto dto,
            String cleanDist,
            List<HistoricalMarketPrice> warehousePrices) {
        List<MarketAnalysisDto.PricePointDto> sorted;
        if (warehousePrices != null && !warehousePrices.isEmpty()) {
            // Prefer selected market or selected district observations, sorted ascending chronologically
            String mktName = dto.getMarketName();
            TreeMap<LocalDate, List<Double>> byDate = new TreeMap<>();
            for (HistoricalMarketPrice p : warehousePrices) {
                if (p.getArrivalDate() == null || p.getModalPrice() == null || p.getModalPrice() <= 0) continue;
                boolean matchesMarket = mktName != null && p.getMandi() != null
                        && mktName.equalsIgnoreCase(p.getMandi().getMandiName());
                if (matchesMarket) {
                    byDate.computeIfAbsent(p.getArrivalDate(), k -> new ArrayList<>()).add(p.getModalPrice());
                }
            }
            if (byDate.size() < 12 && cleanDist != null && !cleanDist.isEmpty()) {
                byDate.clear();
                for (HistoricalMarketPrice p : warehousePrices) {
                    if (p.getArrivalDate() == null || p.getModalPrice() == null || p.getModalPrice() <= 0) continue;
                    boolean matchesDist = p.getMandi() != null && p.getMandi().getDistrict() != null
                            && cleanDist.equalsIgnoreCase(p.getMandi().getDistrict().getDistrictName());
                    if (matchesDist) {
                        byDate.computeIfAbsent(p.getArrivalDate(), k -> new ArrayList<>()).add(p.getModalPrice());
                    }
                }
            }
            if (byDate.size() < 12) {
                byDate.clear();
                for (HistoricalMarketPrice p : warehousePrices) {
                    if (p.getArrivalDate() == null || p.getModalPrice() == null || p.getModalPrice() <= 0) continue;
                    byDate.computeIfAbsent(p.getArrivalDate(), k -> new ArrayList<>()).add(p.getModalPrice());
                }
            }
            sorted = new ArrayList<>(byDate.size());
            for (Map.Entry<LocalDate, List<Double>> e : byDate.entrySet()) {
                double avg = e.getValue().stream().mapToDouble(Double::doubleValue).average().orElse(0.0);
                if (avg > 0) {
                    sorted.add(new MarketAnalysisDto.PricePointDto(e.getKey(), round2(avg), null, null, null, null));
                }
            }
        } else {
            List<MarketAnalysisDto.PricePointDto> series = dto.getHistoricalSeries();
            if (series == null || series.size() < 12) {
                dto.setEvaluationAvailable(false);
                return;
            }
            sorted = series.stream()
                    .filter(p -> p.getDate() != null && p.getModalPrice() != null && p.getModalPrice() > 0)
                    .sorted(Comparator.comparing(MarketAnalysisDto.PricePointDto::getDate))
                    .collect(Collectors.toList());
        }
        if (sorted.size() < 12) {
            dto.setEvaluationAvailable(false);
            return;
        }

        int splitIdx = Math.max(8, (int) Math.floor(sorted.size() * 0.75));
        if (sorted.size() - splitIdx < 3) {
            dto.setEvaluationAvailable(false);
            return;
        }

        double level = sorted.get(0).getModalPrice();
        double trend = sorted.get(1).getModalPrice() - sorted.get(0).getModalPrice();
        double alpha = 0.35;
        double beta = 0.15;

        // Warm-up strictly on chronological train partition [0 .. splitIdx - 1]
        for (int i = 1; i < splitIdx; i++) {
            double y = sorted.get(i).getModalPrice();
            double prevLevel = level;
            level = alpha * y + (1.0 - alpha) * (level + trend);
            trend = beta * (level - prevLevel) + (1.0 - beta) * trend;
        }

        double absErrSum = 0.0;
        double sqErrSum = 0.0;
        double apeSum = 0.0;
        int mapeCount = 0;
        int evalCount = 0;

        // Walk-forward one-step prediction across strictly future validation partition [splitIdx .. N-1]
        for (int i = splitIdx; i < sorted.size(); i++) {
            double pred = Math.max(1.0, level + trend);
            double actual = sorted.get(i).getModalPrice();
            double err = actual - pred;
            absErrSum += Math.abs(err);
            sqErrSum += err * err;
            if (actual >= 10.0) { // Prevent division-by-zero distortion on near-zero actuals
                apeSum += (Math.abs(err) / actual) * 100.0;
                mapeCount++;
            }
            evalCount++;

            // Reveal actual observation only AFTER prediction error recorded
            double prevLevel = level;
            level = alpha * actual + (1.0 - alpha) * (level + trend);
            trend = beta * (level - prevLevel) + (1.0 - beta) * trend;
        }

        if (evalCount > 0) {
            dto.setEvaluationAvailable(true);
            dto.setEvaluationSampleCount(evalCount);
            dto.setEvaluationSplitDescription("Chronological 75% train (" + splitIdx + " pts) / 25% holdout (" + evalCount + " pts)");
            dto.setEvaluationMae(round2(absErrSum / evalCount));
            dto.setEvaluationRmse(round2(Math.sqrt(sqErrSum / evalCount)));
            if (mapeCount > 0) {
                dto.setEvaluationMapePct(round2(apeSum / mapeCount));
            }
        }
    }

    private void computeSupplyForecast(
            MarketAnalysisDto dto,
            List<HistoricalMarketArrival> arrivals,
            int horizonMonths) {
        if (arrivals == null || arrivals.size() < 10) {
            dto.setSupplyForecastAvailable(false);
            dto.setSupplyForecastSeries(Collections.emptyList());
            return;
        }
        List<HistoricalMarketArrival> sorted = arrivals.stream()
                .filter(a -> a.getArrivalQuantity() != null && a.getArrivalQuantity() > 0 && a.getArrivalDate() != null)
                .sorted(Comparator.comparing(HistoricalMarketArrival::getArrivalDate))
                .collect(Collectors.toList());
        if (sorted.size() < 10) {
            dto.setSupplyForecastAvailable(false);
            dto.setSupplyForecastSeries(Collections.emptyList());
            return;
        }

        LocalDate first = sorted.get(0).getArrivalDate();
        LocalDate last = sorted.get(sorted.size() - 1).getArrivalDate();
        long spanDays = java.time.temporal.ChronoUnit.DAYS.between(first, last);
        if (spanDays < 30) {
            dto.setSupplyForecastAvailable(false);
            dto.setSupplyForecastSeries(Collections.emptyList());
            return;
        }

        Map<Integer, List<Double>> monthArr = new HashMap<>();
        double totalSum = 0.0;
        for (HistoricalMarketArrival a : sorted) {
            monthArr.computeIfAbsent(a.getArrivalDate().getMonthValue(), k -> new ArrayList<>())
                    .add(a.getArrivalQuantity());
            totalSum += a.getArrivalQuantity();
        }
        double overallMean = totalSum / sorted.size();
        double recentMean = sorted.subList(Math.max(0, sorted.size() - 15), sorted.size())
                .stream().mapToDouble(HistoricalMarketArrival::getArrivalQuantity).average().orElse(overallMean);

        List<MarketAnalysisDto.SupplyForecastPointDto> pts = new ArrayList<>();
        for (int m = 1; m <= horizonMonths; m++) {
            LocalDate fDate = last.plusMonths(m);
            List<Double> mVals = monthArr.get(fDate.getMonthValue());
            double seasonalRatio = (mVals != null && !mVals.isEmpty() && overallMean > 0)
                    ? (mVals.stream().mapToDouble(Double::doubleValue).average().orElse(overallMean) / overallMean)
                    : 1.0;
            seasonalRatio = Math.max(0.6, Math.min(1.5, seasonalRatio));
            double expected = round2(Math.max(1.0, recentMean * seasonalRatio));
            MarketAnalysisDto.SupplyForecastPointDto sp = new MarketAnalysisDto.SupplyForecastPointDto();
            sp.setMonthOffset(m);
            sp.setMonthNumber(fDate.getMonthValue());
            sp.setDate(fDate);
            sp.setExpectedArrivalQuintals(expected);
            sp.setLowArrivalQuintals(round2(expected * 0.85));
            sp.setHighArrivalQuintals(round2(expected * 1.15));
            sp.setUnit("Quintal");
            pts.add(sp);
        }
        dto.setSupplyForecastAvailable(true);
        dto.setSupplyForecastMethod("Historical Arrivals Seasonal + Moving Average");
        dto.setSupplyConfidenceCode(sorted.size() >= 30 && spanDays >= 180 ? "MEDIUM" : "LOW");
        dto.setSupplyForecastSeries(pts);
    }

    private double round2(double v) {
        return Math.round(v * 100.0) / 100.0;
    }

    private MarketPriceDto mapPriceToDto(MarketPrice mp) {
        MarketPriceDto dto = new MarketPriceDto();
        dto.setId(mp.getId());
        dto.setCropId(mp.getCrop().getId());
        dto.setCropName(mp.getCrop().getName());
        dto.setMarketId(mp.getMarket().getId());
        dto.setMarketName(mp.getMarket().getName());
        dto.setDistrict(mp.getMarket().getDistrict());
        dto.setModalPrice(mp.getModalPrice());
        dto.setMinPrice(mp.getMinPrice());
        dto.setMaxPrice(mp.getMaxPrice());
        dto.setPriceDate(mp.getPriceDate());
        dto.setTrend(mp.getTrend());
        dto.setDemandLevel(mp.getDemandLevel());
        dto.setSupplyLevel(mp.getSupplyLevel());
        dto.setArrivalQuintals(mp.getArrivalQuintals());
        dto.setVariety(mp.getVariety());
        dto.setGrade(mp.getGrade());
        dto.setDataSource(mp.getDataSource());
        return dto;
    }
}
