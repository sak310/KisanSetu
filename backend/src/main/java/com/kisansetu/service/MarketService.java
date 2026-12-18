package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.MarketPriceDto;
import com.kisansetu.entity.*;
import com.kisansetu.repository.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class MarketService {

    private static final int MAX_ANALYSIS_CACHE_ENTRIES = 48;
    private static final Map<String, MarketAnalysisDto> ANALYSIS_CACHE = Collections.synchronizedMap(
            new LinkedHashMap<String, MarketAnalysisDto>(64, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, MarketAnalysisDto> eldest) {
                    return size() > MAX_ANALYSIS_CACHE_ENTRIES;
                }
            });

    public static void invalidateAnalysisCache() {
        ANALYSIS_CACHE.clear();
    }

    public static int getAnalysisCacheSize() {
        return ANALYSIS_CACHE.size();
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

    @Autowired(required = false)
    private PythonMlClientService pythonMlClientService;

    @Autowired(required = false)
    private FarmPlanAggregationService farmPlanAggregationService;

    @Autowired(required = false)
    private WeatherService weatherService;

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

    public MarketAnalysisDto analyzeCropMarket(String cropName, String district, int monthsAhead) {
        return analyzeCropMarket(cropName, null, district, null, null, null, null, monthsAhead);
    }

    public MarketAnalysisDto analyzeCropMarket(String cropName, String district, String variety, int monthsAhead) {
        return analyzeCropMarket(cropName, null, district, null, variety, null, null, monthsAhead);
    }

    // No outer @Transactional here: cache hits take 0 DB connections, and CPU/Weather/ML HTTP calls
    // never hold a Hikari JDBC connection open while running.
    public MarketAnalysisDto analyzeCropMarket(
            String cropName,
            String state,
            String district,
            String mandi,
            String variety,
            LocalDate fromDate,
            LocalDate toDate,
            int monthsAhead) {
        String rawName = cropName != null ? cropName.trim() : "Onion";
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(rawName);
        String cleanState = (state != null && !state.trim().isEmpty() && !"ALL".equalsIgnoreCase(state.trim())) ? state.trim() : "";
        String normDist = (district != null && !"ALL".equalsIgnoreCase(district.trim()))
                ? MarketRecordIngestionService.normalizeDistrict(district.split(",")[0].trim()) : "ALL";
        String cleanMandi = (mandi != null && !mandi.trim().isEmpty() && !"ALL".equalsIgnoreCase(mandi.trim())) ? mandi.trim() : "";
        String cacheKey = stdCrop.toLowerCase() + "|" + cleanState.toLowerCase() + "|" + normDist.toLowerCase() + "|"
                + cleanMandi.toLowerCase() + "|" + (variety != null ? variety.toLowerCase() : "") + "|"
                + (fromDate != null ? fromDate.toString() : "") + "|" + (toDate != null ? toDate.toString() : "") + "|" + monthsAhead;
        MarketAnalysisDto cached = ANALYSIS_CACHE.get(cacheKey);
        if (cached != null) return cached;

        MarketSyncStatus latestAttempt = dataGovMarketSyncService.getLatestSyncStatus();
        MarketSyncStatus lastSuccessful = dataGovMarketSyncService.getLastSuccessfulSyncStatus();
        MarketSyncStatus latestSync = (latestAttempt != null && latestAttempt.getLastSuccessfulSyncAt() != null)
                ? latestAttempt
                : (lastSuccessful != null ? lastSuccessful : latestAttempt);
        List<HistoricalMarketPrice> warehousePrices = loadWarehousePricesFast(stdCrop);
        List<HistoricalMarketArrival> warehouseArrivals = loadWarehouseArrivalsFast(stdCrop);
        List<MarketPrice> unifiedEntries = loadUnifiedEntries(stdCrop, rawName, warehousePrices, warehouseArrivals);

        MarketAnalysisDto dto = statisticalForecastService.analyzeAndForecast(
                rawName, state, district, mandi, variety, fromDate, toDate, monthsAhead, unifiedEntries, latestSync);
        enrichWithWarehouseAnalytics(dto, stdCrop, district, monthsAhead, warehousePrices, warehouseArrivals);
        if (dto != null && dto.isDataAvailable()) {
            ANALYSIS_CACHE.put(cacheKey, dto);
        }
        return dto;
    }

    public MarketAnalysisDto analyzeCropMarketForHarvest(
            String cropName,
            String district,
            String variety,
            LocalDate expectedSowingDate,
            int durationDays,
            Integer horizonOverride) {
        return analyzeCropMarketForHarvest(cropName, null, district, null, variety,
                expectedSowingDate, durationDays, horizonOverride, null, null);
    }

    public MarketAnalysisDto analyzeCropMarketForHarvest(
            String cropName,
            String state,
            String district,
            String mandi,
            String variety,
            LocalDate expectedSowingDate,
            int durationDays,
            Integer horizonOverride,
            LocalDate fromDate,
            LocalDate toDate) {
        String rawName = cropName != null ? cropName.trim() : "Onion";
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(rawName);
        String cleanState = (state != null && !state.trim().isEmpty() && !"ALL".equalsIgnoreCase(state.trim())) ? state.trim() : "";
        String normDist = (district != null && !"ALL".equalsIgnoreCase(district.trim()))
                ? MarketRecordIngestionService.normalizeDistrict(district.split(",")[0].trim()) : "ALL";
        String cleanMandi = (mandi != null && !mandi.trim().isEmpty() && !"ALL".equalsIgnoreCase(mandi.trim())) ? mandi.trim() : "";
        String cacheKey = "H|" + stdCrop.toLowerCase() + "|" + cleanState.toLowerCase() + "|" + normDist.toLowerCase() + "|"
                + cleanMandi.toLowerCase() + "|" + (variety != null ? variety.toLowerCase() : "") + "|"
                + (expectedSowingDate != null ? expectedSowingDate.toString() : "") + "|" + durationDays + "|"
                + (fromDate != null ? fromDate.toString() : "") + "|" + (toDate != null ? toDate.toString() : "") + "|"
                + (horizonOverride != null ? horizonOverride : 5);
        MarketAnalysisDto cached = ANALYSIS_CACHE.get(cacheKey);
        if (cached != null) return cached;

        MarketSyncStatus latestAttempt = dataGovMarketSyncService.getLatestSyncStatus();
        MarketSyncStatus lastSuccessful = dataGovMarketSyncService.getLastSuccessfulSyncStatus();
        MarketSyncStatus latestSync = (latestAttempt != null && latestAttempt.getLastSuccessfulSyncAt() != null)
                ? latestAttempt
                : (lastSuccessful != null ? lastSuccessful : latestAttempt);
        List<HistoricalMarketPrice> warehousePrices = loadWarehousePricesFast(stdCrop);
        List<HistoricalMarketArrival> warehouseArrivals = loadWarehouseArrivalsFast(stdCrop);
        List<MarketPrice> unifiedEntries = loadUnifiedEntries(stdCrop, rawName, warehousePrices, warehouseArrivals);

        MarketAnalysisDto dto = statisticalForecastService.analyzeForHarvestWindow(
                rawName, state, district, mandi, variety, expectedSowingDate, durationDays, horizonOverride, fromDate, toDate, unifiedEntries, latestSync);
        int effMonths = horizonOverride != null ? horizonOverride : 5;
        enrichWithWarehouseAnalytics(dto, stdCrop, district, effMonths, warehousePrices, warehouseArrivals);
        if (dto != null && dto.isDataAvailable()) {
            ANALYSIS_CACHE.put(cacheKey, dto);
        }
        return dto;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getFilterMetadata(String state, String district, String crop) {
        Map<String, Object> out = new LinkedHashMap<>();
        if (jdbcTemplate == null) {
            out.put("states", Collections.singletonList("Maharashtra"));
            out.put("districts", Collections.emptyList());
            out.put("mandis", Collections.emptyList());
            out.put("varieties", Collections.emptyList());
            return out;
        }
        List<String> states = jdbcTemplate.queryForList(
                "SELECT DISTINCT state_name FROM district_master ORDER BY state_name ASC", String.class);
        out.put("states", states);

        String effState = (state != null && !state.trim().isEmpty() && !"ALL".equalsIgnoreCase(state.trim())) ? state.trim() : null;
        List<String> districts = effState != null
                ? jdbcTemplate.queryForList("SELECT DISTINCT district_name FROM district_master WHERE LOWER(state_name) = LOWER(?) ORDER BY district_name ASC", String.class, effState)
                : jdbcTemplate.queryForList("SELECT DISTINCT district_name FROM district_master ORDER BY district_name ASC", String.class);
        out.put("districts", districts);

        String effDist = (district != null && !district.trim().isEmpty() && !"ALL".equalsIgnoreCase(district.trim()))
                ? MarketRecordIngestionService.normalizeDistrict(district.trim()) : null;
        List<String> mandis;
        if (effDist != null && effState != null) {
            mandis = jdbcTemplate.queryForList(
                    "SELECT DISTINCT m.mandi_name FROM mandi_master m INNER JOIN district_master d ON m.district_id = d.district_id " +
                    "WHERE LOWER(m.state_name) = LOWER(?) AND LOWER(d.district_name) = LOWER(?) ORDER BY m.mandi_name ASC",
                    String.class, effState, effDist);
        } else if (effDist != null) {
            mandis = jdbcTemplate.queryForList(
                    "SELECT DISTINCT m.mandi_name FROM mandi_master m INNER JOIN district_master d ON m.district_id = d.district_id " +
                    "WHERE LOWER(d.district_name) = LOWER(?) ORDER BY m.mandi_name ASC",
                    String.class, effDist);
        } else if (effState != null) {
            mandis = jdbcTemplate.queryForList(
                    "SELECT DISTINCT mandi_name FROM mandi_master WHERE LOWER(state_name) = LOWER(?) ORDER BY mandi_name ASC",
                    String.class, effState);
        } else {
            mandis = jdbcTemplate.queryForList("SELECT DISTINCT mandi_name FROM mandi_master ORDER BY mandi_name ASC", String.class);
        }
        out.put("mandis", mandis);

        if (crop != null && !crop.trim().isEmpty() && !"ALL".equalsIgnoreCase(crop.trim())) {
            String stdCrop = CropTaxonomyCatalog.standardizeCropName(crop.trim());
            List<String> varieties = jdbcTemplate.queryForList(
                    "SELECT DISTINCT h.variety FROM historical_market_prices h INNER JOIN crop_master c ON h.crop_id = c.crop_id " +
                    "WHERE LOWER(c.standardized_name) = LOWER(?) ORDER BY h.variety ASC",
                    String.class, stdCrop);
            out.put("varieties", varieties);
        } else {
            out.put("varieties", Collections.emptyList());
        }

        List<Map<String, Object>> rangeRows = jdbcTemplate.queryForList(
                "SELECT MIN(arrival_date) AS min_date, MAX(arrival_date) AS max_date FROM historical_market_prices");
        if (!rangeRows.isEmpty()) {
            out.put("minDate", rangeRows.get(0).get("min_date"));
            out.put("maxDate", rangeRows.get(0).get("max_date"));
        }
        out.put("lastSync", dataGovMarketSyncService.getLatestSyncStatus());
        return out;
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getFilteredMarketRecords(
            String crop,
            String state,
            String district,
            String mandi,
            String variety,
            LocalDate fromDate,
            LocalDate toDate,
            int limit) {
        if (jdbcTemplate == null) return Collections.emptyList();
        int safeLimit = Math.max(1, Math.min(500, limit));
        StringBuilder sql = new StringBuilder(
                "SELECT h.record_id, c.standardized_name AS crop, m.state_name AS state, d.district_name AS district, " +
                "m.mandi_name AS mandi, h.variety, h.grade, h.arrival_date, h.min_price, h.max_price, h.modal_price, " +
                "h.price_unit, h.source AS data_source, h.source_record_id, h.imported_at AS last_fetched_at, " +
                "a.arrival_quantity, a.arrival_unit " +
                "FROM historical_market_prices h " +
                "INNER JOIN crop_master c ON h.crop_id = c.crop_id " +
                "INNER JOIN mandi_master m ON h.mandi_id = m.mandi_id " +
                "INNER JOIN district_master d ON m.district_id = d.district_id " +
                "LEFT JOIN historical_market_arrivals a ON a.crop_id = h.crop_id AND a.mandi_id = h.mandi_id AND a.arrival_date = h.arrival_date " +
                "WHERE 1=1 ");
        List<Object> params = new ArrayList<>();
        if (crop != null && !crop.trim().isEmpty() && !"ALL".equalsIgnoreCase(crop.trim())) {
            sql.append(" AND LOWER(c.standardized_name) = LOWER(?) ");
            params.add(CropTaxonomyCatalog.standardizeCropName(crop.trim()));
        }
        if (state != null && !state.trim().isEmpty() && !"ALL".equalsIgnoreCase(state.trim())) {
            sql.append(" AND LOWER(m.state_name) = LOWER(?) ");
            params.add(state.trim());
        }
        if (district != null && !district.trim().isEmpty() && !"ALL".equalsIgnoreCase(district.trim())) {
            sql.append(" AND LOWER(d.district_name) = LOWER(?) ");
            params.add(MarketRecordIngestionService.normalizeDistrict(district.trim()));
        }
        if (mandi != null && !mandi.trim().isEmpty() && !"ALL".equalsIgnoreCase(mandi.trim())) {
            sql.append(" AND LOWER(m.mandi_name) = LOWER(?) ");
            params.add(mandi.trim());
        }
        if (variety != null && !variety.trim().isEmpty() && !"ALL".equalsIgnoreCase(variety.trim())) {
            sql.append(" AND LOWER(h.variety) = LOWER(?) ");
            params.add(variety.trim());
        }
        if (fromDate != null) {
            sql.append(" AND h.arrival_date >= ? ");
            params.add(java.sql.Date.valueOf(fromDate));
        }
        if (toDate != null) {
            sql.append(" AND h.arrival_date <= ? ");
            params.add(java.sql.Date.valueOf(toDate));
        }
        sql.append(" ORDER BY h.arrival_date DESC, h.record_id DESC LIMIT ? ");
        params.add(safeLimit);

        LocalDate today = LocalDate.now();
        return jdbcTemplate.query(sql.toString(), params.toArray(), (rs, idx) -> {
            Map<String, Object> row = new LinkedHashMap<>();
            LocalDate arrDt = rs.getDate("arrival_date").toLocalDate();
            row.put("recordId", rs.getLong("record_id"));
            row.put("crop", rs.getString("crop"));
            row.put("state", rs.getString("state"));
            row.put("district", rs.getString("district"));
            row.put("mandi", rs.getString("mandi"));
            row.put("variety", rs.getString("variety"));
            row.put("grade", rs.getString("grade"));
            row.put("arrivalDate", arrDt);
            row.put("liveToday", today.equals(arrDt));
            row.put("minPrice", round2(rs.getDouble("min_price")));
            row.put("maxPrice", round2(rs.getDouble("max_price")));
            row.put("modalPrice", round2(rs.getDouble("modal_price")));
            row.put("priceUnit", rs.getString("price_unit"));
            Object aq = rs.getObject("arrival_quantity");
            row.put("arrivalQuantity", aq instanceof Number ? round2(((Number) aq).doubleValue()) : null);
            row.put("arrivalUnit", aq != null ? rs.getString("arrival_unit") : null);
            row.put("dataSource", rs.getString("data_source"));
            row.put("sourceRecordId", rs.getString("source_record_id"));
            Timestamp ts = rs.getTimestamp("last_fetched_at");
            row.put("lastFetchedAt", ts != null ? ts.toLocalDateTime() : null);
            return row;
        });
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
                "h.min_price, h.max_price, h.modal_price, h.source, h.imported_at, m.mandi_id, m.mandi_name, m.state_name, d.district_id, d.district_name " +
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
                    Timestamp impTs = rs.getTimestamp("imported_at");
                    if (impTs != null) p.setImportedAt(impTs.toLocalDateTime());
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
                mp.setFetchedAt(hp.getImportedAt());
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

        // 5. Privacy-Preserving Confirmed Farmer Crop-Plan Aggregation + Multi-Factor Python ML Forecast
        integratePythonMlAndConfirmedPlans(dto, stdCrop, cleanDist, Math.max(1, Math.min(6, horizonMonths)), prodList);
    }

    @SuppressWarnings("unchecked")
    private void integratePythonMlAndConfirmedPlans(
            MarketAnalysisDto dto,
            String stdCrop,
            String cleanDist,
            int horizonMonths,
            List<HistoricalCropProduction> prodList) {
        if (dto == null) return;

        double confirmedAcres = 0.0;
        int confirmedCount = 0;
        if (farmPlanAggregationService != null) {
            try {
                FarmPlanAggregationService.ConfirmedPlanAggregate agg =
                        farmPlanAggregationService.getConfirmedDistrictCropPlan(stdCrop, cleanDist, null);
                confirmedCount = agg.getConfirmedFarmCount();
                confirmedAcres = agg.getTotalConfirmedAcres();
                dto.setConfirmedFarmerPlanCount(confirmedCount);
                dto.setConfirmedFarmerPlanAcres(confirmedAcres);
            } catch (Exception ignored) {
                dto.setConfirmedFarmerPlanCount(0);
                dto.setConfirmedFarmerPlanAcres(0.0);
            }
        }

        if (pythonMlClientService == null || !pythonMlClientService.isMlEnabled()) {
            dto.setMlUsed(false);
            return;
        }

        Double desAreaHa = null;
        Double prevYearYield = null;
        Double prevYearArea = null;
        Double prev3YrYield = null;
        if (prodList != null && !prodList.isEmpty()) {
            HistoricalCropProduction latest = prodList.get(0);
            desAreaHa = latest.getCultivatedArea();
            prevYearYield = latest.getYieldPerHectare();
            prevYearArea = latest.getCultivatedArea();
            double sum3 = 0.0;
            int cnt3 = 0;
            for (int i = 0; i < Math.min(3, prodList.size()); i++) {
                Double yv = prodList.get(i).getYieldPerHectare();
                if (yv != null && yv > 0) {
                    sum3 += yv;
                    cnt3++;
                }
            }
            if (cnt3 > 0) prev3YrYield = round2(sum3 / cnt3);
        }

        Double liveTemp = null;
        Integer liveHum = null;
        Double livePrecip = null;
        if (weatherService != null) {
            try {
                WeatherService.DistrictWeather w = weatherService.getWeatherForDistrict(cleanDist);
                if (w != null && w.isLiveAvailable()) {
                    liveTemp = w.getTemperatureC();
                    liveHum = w.getHumidityPct();
                    livePrecip = w.getPrecipitationMm();
                }
            } catch (Exception ignored) {}
        }

        // Price ML inference (Models A)
        List<MarketAnalysisDto.PricePointDto> hist = dto.getHistoricalSeries();
        if (hist != null && hist.size() >= 5) {
            List<MarketAnalysisDto.PricePointDto> sortedHist = hist.stream()
                    .filter(p -> p.getDate() != null && p.getModalPrice() != null && p.getModalPrice() > 0)
                    .sorted(Comparator.comparing(MarketAnalysisDto.PricePointDto::getDate))
                    .collect(Collectors.toList());
            int start = Math.max(0, sortedHist.size() - 45);
            List<Map<String, Object>> recentList = new ArrayList<>();
            for (int i = start; i < sortedHist.size(); i++) {
                MarketAnalysisDto.PricePointDto pt = sortedHist.get(i);
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("date", pt.getDate().toString());
                m.put("modalPrice", pt.getModalPrice());
                m.put("minPrice", pt.getMinPrice() != null ? pt.getMinPrice() : pt.getModalPrice());
                m.put("maxPrice", pt.getMaxPrice() != null ? pt.getMaxPrice() : pt.getModalPrice());
                recentList.add(m);
            }

            Map<String, Object> mlPrice = pythonMlClientService.predictPrice(
                    stdCrop, cleanDist, dto.getMarketName(), horizonMonths, recentList,
                    liveTemp, liveHum, livePrecip,
                    dto.getDistrictAvgYieldKgHa(), desAreaHa, confirmedAcres);

            if (Boolean.TRUE.equals(mlPrice.get("available"))) {
                dto.setMlUsed(true);
                dto.setMlModelName(asString(mlPrice.get("modelName")));
                dto.setMlModelScope(asString(mlPrice.get("modelScope")));
                dto.setMlModelVersion(asString(mlPrice.get("modelVersion")));
                dto.setMlDatasetVersion(asString(mlPrice.get("datasetVersion")));
                dto.setMlR2(asDouble(mlPrice.get("testR2")));
                dto.setMlTestMae(asDouble(mlPrice.get("testMae")));
                dto.setMlTestRmse(asDouble(mlPrice.get("testRmse")));
                dto.setMlConfidenceScore(asDouble(mlPrice.get("confidenceScore")));
                dto.setMlExplanation(asString(mlPrice.get("explanation")));

                Object seriesObj = mlPrice.get("predictedSeries");
                if (seriesObj instanceof List) {
                    List<Map<String, Object>> rawPts = (List<Map<String, Object>>) seriesObj;
                    if (!rawPts.isEmpty()) {
                        LocalDate baseDt = dto.getCurrentPriceDate() != null ? dto.getCurrentPriceDate() : LocalDate.now();
                        List<MarketAnalysisDto.ForecastPointDto> mlForecast = new ArrayList<>();
                        double sumExp = 0.0;
                        double minLow = Double.MAX_VALUE;
                        double maxHigh = 0.0;
                        double bestExp = -1.0;
                        int bestIdx = 1;
                        double worstExp = Double.MAX_VALUE;
                        int worstIdx = 1;

                        for (Map<String, Object> rp : rawPts) {
                            int idx = rp.get("monthIndex") instanceof Number ? ((Number) rp.get("monthIndex")).intValue() : (mlForecast.size() + 1);
                            int mNum = rp.get("monthNumber") instanceof Number ? ((Number) rp.get("monthNumber")).intValue() : baseDt.plusMonths(idx).getMonthValue();
                            Double expP = asDouble(rp.get("expectedPrice"));
                            Double lowP = asDouble(rp.get("lowEstimate"));
                            Double highP = asDouble(rp.get("highEstimate"));
                            if (expP == null) continue;
                            LocalDate fDt = baseDt.plusMonths(idx);
                            MarketAnalysisDto.ForecastPointDto fp = new MarketAnalysisDto.ForecastPointDto(
                                    idx, mNum, fDt, expP,
                                    lowP != null ? lowP : round2(expP * 0.88),
                                    highP != null ? highP : round2(expP * 1.12));
                            mlForecast.add(fp);

                            sumExp += expP;
                            if (fp.getLowEstimate() < minLow) minLow = fp.getLowEstimate();
                            if (fp.getHighEstimate() > maxHigh) maxHigh = fp.getHighEstimate();
                            if (expP > bestExp) { bestExp = expP; bestIdx = idx; }
                            if (expP < worstExp) { worstExp = expP; worstIdx = idx; }
                        }

                        if (!mlForecast.isEmpty()) {
                            dto.setForecastSeries(mlForecast);
                            dto.setForecastAvailable(true);
                            dto.setForecastMethod("ML: " + dto.getMlModelName() + " (" + dto.getMlModelScope() + ")");
                            dto.setNextMonthExpectedPrice(mlForecast.get(0).getExpectedPrice());
                            dto.setAverageExpectedPrice(round2(sumExp / mlForecast.size()));
                            dto.setHighestExpectedPrice(bestExp);
                            dto.setHighestMonthIndex(bestIdx);
                            dto.setLowestExpectedPrice(worstExp);
                            dto.setLowestMonthIndex(worstIdx);
                            if (minLow < Double.MAX_VALUE) dto.setForecastLowBound(round2(minLow));
                            if (maxHigh > 0) dto.setForecastHighBound(round2(maxHigh));

                            if (dto.getHarvestMonth() != null) {
                                for (MarketAnalysisDto.ForecastPointDto fp : mlForecast) {
                                    if (Objects.equals(fp.getMonthNumber(), dto.getHarvestMonth())) {
                                        dto.setHarvestMonthExpectedPrice(fp.getExpectedPrice());
                                        dto.setHarvestMonthExpectedLow(fp.getLowEstimate());
                                        dto.setHarvestMonthExpectedHigh(fp.getHighEstimate());
                                        break;
                                    }
                                }
                                if (dto.getHarvestMonthExpectedPrice() == null) {
                                    MarketAnalysisDto.ForecastPointDto lastFp = mlForecast.get(mlForecast.size() - 1);
                                    dto.setHarvestMonthExpectedPrice(lastFp.getExpectedPrice());
                                    dto.setHarvestMonthExpectedLow(lastFp.getLowEstimate());
                                    dto.setHarvestMonthExpectedHigh(lastFp.getHighEstimate());
                                }
                            }
                        }
                    }
                }
            } else {
                dto.setMlUsed(false);
            }
        }

        // District Supply & Yield + Weather + Confirmed Farmer Plans ML inference (Models C & D)
        String inferSeason = LocalDate.now().getMonthValue() >= 6 && LocalDate.now().getMonthValue() <= 10 ? "Kharif" : "Rabi";
        Map<String, Object> mlSupply = pythonMlClientService.predictSupply(
                stdCrop, cleanDist, inferSeason,
                desAreaHa, prevYearYield, prev3YrYield, prevYearArea,
                confirmedAcres,
                livePrecip != null ? livePrecip * 10.0 : null,
                liveTemp, liveTemp != null ? liveTemp + 5.0 : null, null);
        if (Boolean.TRUE.equals(mlSupply.get("available"))) {
            dto.setEstimatedDistrictYieldKgHa(asDouble(mlSupply.get("estimatedYieldKgHa")));
            dto.setEstimatedDistrictSupplyTonnes(asDouble(mlSupply.get("estimatedDistrictProductionTonnes")));
            dto.setExpectedSupplySignal(asString(mlSupply.get("expectedSupplySignal")));
            dto.setWeatherRainfallDeviationPct(asDouble(mlSupply.get("weatherRainfallDeviationPct")));
            dto.setConfirmedFarmerPlanTonnes(asDouble(mlSupply.get("confirmedFarmerPlanTonnes")));
            // Keep arrival unavailability transparent and never fake actual arrivals
            if (!Boolean.TRUE.equals(dto.getArrivalsAvailable())) {
                dto.setExpectedHarvestSupplyCode(asString(mlSupply.get("expectedSupplySignal")));
            }
        }
    }

    private Double asDouble(Object o) {
        return o instanceof Number ? round2(((Number) o).doubleValue()) : null;
    }

    private String asString(Object o) {
        return o != null ? String.valueOf(o) : null;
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
        double actualSum = 0.0;
        List<Double> actualVals = new ArrayList<>(sorted.size() - splitIdx);

        // Walk-forward one-step prediction across strictly future validation partition [splitIdx .. N-1]
        for (int i = splitIdx; i < sorted.size(); i++) {
            double pred = Math.max(1.0, level + trend);
            double actual = sorted.get(i).getModalPrice();
            double err = actual - pred;
            absErrSum += Math.abs(err);
            sqErrSum += err * err;
            actualSum += actual;
            actualVals.add(actual);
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
            if (evalCount >= 3) {
                double actualMean = actualSum / evalCount;
                double sst = 0.0;
                for (double av : actualVals) {
                    double d = av - actualMean;
                    sst += d * d;
                }
                if (sst > 1e-6) {
                    double r2 = 1.0 - (sqErrSum / sst);
                    dto.setEvaluationR2(Math.round(Math.max(-1.0, Math.min(0.999, r2)) * 1000.0) / 1000.0);
                }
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
