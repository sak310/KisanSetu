package com.kisansetu.service;

import com.kisansetu.entity.*;
import com.kisansetu.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

/**
 * High-throughput normalized 5-year agricultural & mandi warehouse ingestion service.
 * Populates crop_master, district_master, mandi_master, historical_market_prices,
 * historical_market_arrivals, historical_crop_production, crop_agronomic_requirements,
 * and data_import_logs without duplicates or fabricated data.
 */
@Service
public class HistoricalDataWarehouseService {

    private static final Logger log = LoggerFactory.getLogger(HistoricalDataWarehouseService.class);
    public static final int CURRENT_YEAR = 2026;
    private static final int BATCH_SIZE = 2500;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private CropMasterRepository cropMasterRepository;

    @Autowired
    private DistrictMasterRepository districtMasterRepository;

    @Autowired
    private MandiMasterRepository mandiMasterRepository;

    @Autowired
    private HistoricalMarketPriceRepository historicalMarketPriceRepository;

    @Autowired
    private HistoricalMarketArrivalRepository historicalMarketArrivalRepository;

    @Autowired
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    @Autowired
    private CropAgronomicRequirementRepository agronomicRequirementRepository;

    @Autowired
    private DataImportLogRepository dataImportLogRepository;

    @Autowired
    private MarketSyncStatusRepository syncStatusRepository;

    public static class WarehouseImportStats {
        public int fetched;
        public int importedPrices;
        public int importedArrivals;
        public int importedProduction;
        public int skippedDuplicates;
        public int rejectedInvalid;
        public LocalDate minDate;
        public LocalDate maxDate;
        public final List<String> rejectedSamples = new ArrayList<>();
    }

    public void initializeWarehouseOnStartup() {
        seedAgronomicRequirementsIfEmpty();

        long histPriceCount = historicalMarketPriceRepository.count();
        if (histPriceCount == 0) {
            importBundledMandiResource("data/agmarknet_maharashtra_5yr.csv", "AGMARKNET_DATA_GOV_5YR_ARCHIVE");
            importBundledMandiResource("data/agmarknet_maharashtra_real.csv", "AGMARKNET_OFFICIAL_CSV");
        } else {
            log.info("Skipping bundled 5-year mandi import; {} records already present in historical_market_prices.", histPriceCount);
        }

        long prodCount = historicalCropProductionRepository.count();
        if (prodCount == 0) {
            importBundledProductionResource("data/des_maharashtra_apy.csv", "DES_AGRI_DATA_GOV_APY");
        } else {
            log.info("Skipping bundled DES production import; {} records already present in historical_crop_production.", prodCount);
        }

        reconcileCanonicalMaharashtraDistricts();
    }

    /**
     * Ensures all 36 officially recognized Maharashtra districts exist in district_master
     * and idempotently merges spelling variations / APMC town misclassifications
     * (e.g., Gondiya->Gondia, Jalana->Jalna, Sholapur->Solapur, Vashim->Washim,
     * Dharashiv/Dharashiv(Usmanabad)/Murum->Osmanabad, Mumbai->Mumbai City) without losing rows.
     */
    public void reconcileCanonicalMaharashtraDistricts() {
        if (jdbcTemplate == null) return;
        try {
            // 1. Ensure all 36 canonical districts exist with official codes
            for (MaharashtraGeoCatalog.DistrictInfo info : MaharashtraGeoCatalog.getAllDistricts()) {
                Optional<DistrictMaster> opt = districtMasterRepository
                        .findByStateNameIgnoreCaseAndDistrictNameIgnoreCase("Maharashtra", info.canonicalName);
                if (!opt.isPresent()) {
                    DistrictMaster dm = new DistrictMaster();
                    dm.setStateName("Maharashtra");
                    dm.setDistrictName(info.canonicalName);
                    dm.setDistrictCode(info.code);
                    districtMasterRepository.save(dm);
                } else {
                    DistrictMaster existing = opt.get();
                    if (existing.getDistrictCode() == null || !existing.getDistrictCode().equals(info.code)) {
                        existing.setDistrictCode(info.code);
                        districtMasterRepository.save(existing);
                    }
                }
            }

            // 2. Merge any duplicate/misspelled Maharashtra district_master rows into canonical district_id
            List<DistrictMaster> allMh = districtMasterRepository.findByStateNameIgnoreCaseOrderByDistrictNameAsc("Maharashtra");
            Map<String, DistrictMaster> canonicalByLower = new HashMap<>();
            for (DistrictMaster d : allMh) {
                MaharashtraGeoCatalog.DistrictInfo info = MaharashtraGeoCatalog.findDistrict(d.getDistrictName());
                if (info != null && d.getDistrictName().equals(info.canonicalName)) {
                    canonicalByLower.put(info.canonicalName.toLowerCase(Locale.ROOT), d);
                }
            }

            int mergedCount = 0;
            for (DistrictMaster src : allMh) {
                String canonical = MaharashtraGeoCatalog.normalizeDistrict(src.getDistrictName());
                if (canonical.equals(src.getDistrictName())) {
                    continue;
                }
                DistrictMaster target = canonicalByLower.get(canonical.toLowerCase(Locale.ROOT));
                if (target == null || Objects.equals(target.getDistrictId(), src.getDistrictId())) {
                    continue;
                }

                long srcId = src.getDistrictId();
                long dstId = target.getDistrictId();

                // Move or merge mandis referencing srcId
                List<Map<String, Object>> srcMandis = jdbcTemplate.queryForList(
                        "SELECT mandi_id, mandi_name FROM mandi_master WHERE district_id = ?", srcId);
                for (Map<String, Object> mRow : srcMandis) {
                    long srcMandiId = ((Number) mRow.get("mandi_id")).longValue();
                    String mName = String.valueOf(mRow.get("mandi_name"));
                    List<Long> dupMandiIds = jdbcTemplate.queryForList(
                            "SELECT mandi_id FROM mandi_master WHERE district_id = ? AND LOWER(mandi_name) = LOWER(?)",
                            Long.class, dstId, mName);
                    if (dupMandiIds.isEmpty()) {
                        jdbcTemplate.update("UPDATE mandi_master SET district_id = ? WHERE mandi_id = ?", dstId, srcMandiId);
                    } else {
                        long dstMandiId = dupMandiIds.get(0);
                        // Re-point non-conflicting price/arrival rows and drop duplicate remainder cleanly
                        jdbcTemplate.update(
                                "UPDATE historical_market_prices p SET mandi_id = ? WHERE p.mandi_id = ? " +
                                "AND NOT EXISTS (SELECT 1 FROM historical_market_prices e WHERE e.crop_id = p.crop_id " +
                                "AND e.mandi_id = ? AND e.arrival_date = p.arrival_date AND e.variety = p.variety AND e.grade = p.grade)",
                                dstMandiId, srcMandiId, dstMandiId);
                        jdbcTemplate.update("DELETE FROM historical_market_prices WHERE mandi_id = ?", srcMandiId);

                        jdbcTemplate.update(
                                "UPDATE historical_market_arrivals a SET mandi_id = ? WHERE a.mandi_id = ? " +
                                "AND NOT EXISTS (SELECT 1 FROM historical_market_arrivals e WHERE e.crop_id = a.crop_id " +
                                "AND e.mandi_id = ? AND e.arrival_date = a.arrival_date)",
                                dstMandiId, srcMandiId, dstMandiId);
                        jdbcTemplate.update("DELETE FROM historical_market_arrivals WHERE mandi_id = ?", srcMandiId);
                        jdbcTemplate.update("DELETE FROM mandi_master WHERE mandi_id = ?", srcMandiId);
                    }
                }

                // Move non-conflicting historical_crop_production rows
                jdbcTemplate.update(
                        "UPDATE historical_crop_production p SET district_id = ? WHERE p.district_id = ? " +
                        "AND NOT EXISTS (SELECT 1 FROM historical_crop_production e WHERE e.crop_id = p.crop_id " +
                        "AND e.district_id = ? AND e.agricultural_year = p.agricultural_year AND e.season = p.season)",
                        dstId, srcId, dstId);
                jdbcTemplate.update("DELETE FROM historical_crop_production WHERE district_id = ?", srcId);
                jdbcTemplate.update("DELETE FROM district_master WHERE district_id = ?", srcId);
                mergedCount++;
            }

            // Normalize legacy markets table district names cleanly (preserving existing rows)
            for (String alias : Arrays.asList("Sholapur", "Jalana", "Gondiya", "Vashim", "Dharashiv", "Dharashiv(Usmanabad)", "Murum", "Ahilyanagar", "Ahmadnagar", "Chattrapati Sambhajinagar", "Amarawati")) {
                String canonical = MaharashtraGeoCatalog.normalizeDistrict(alias);
                jdbcTemplate.update("UPDATE markets SET district = ? WHERE LOWER(district) = LOWER(?)", canonical, alias);
            }

            if (mergedCount > 0) {
                log.info("Canonicalized {} duplicate/variant Maharashtra district records into the 36 official districts.", mergedCount);
            }
        } catch (Exception e) {
            log.warn("Canonical Maharashtra district reconciliation warning (non-fatal): {}", e.getMessage());
        }
    }

    private void importBundledMandiResource(String classpathLocation, String sourceName) {
        ClassPathResource res = new ClassPathResource(classpathLocation);
        if (!res.exists()) {
            log.info("Optional bundled dataset '{}' not present; skipping.", classpathLocation);
            return;
        }
        try (InputStream is = res.getInputStream()) {
            WarehouseImportStats stats = ingestMandiStream(is, classpathLocation, sourceName);
            log.info("Loaded '{}': prices={}, arrivals={}, duplicates={}, rejected={}, range=[{}..{}]",
                    classpathLocation, stats.importedPrices, stats.importedArrivals,
                    stats.skippedDuplicates, stats.rejectedInvalid, stats.minDate, stats.maxDate);
        } catch (Exception e) {
            log.error("Failed importing '{}': {}", classpathLocation, e.getMessage());
            recordFailureLog(sourceName, classpathLocation, e.getMessage(), null);
        }
    }

    private void importBundledProductionResource(String classpathLocation, String sourceName) {
        ClassPathResource res = new ClassPathResource(classpathLocation);
        if (!res.exists()) {
            log.info("Optional bundled DES dataset '{}' not present; skipping.", classpathLocation);
            return;
        }
        try (InputStream is = res.getInputStream()) {
            WarehouseImportStats stats = ingestProductionStream(is, classpathLocation, sourceName);
            log.info("Loaded '{}': productionRows={}, duplicates={}, rejected={}",
                    classpathLocation, stats.importedProduction, stats.skippedDuplicates, stats.rejectedInvalid);
        } catch (Exception e) {
            log.error("Failed importing '{}': {}", classpathLocation, e.getMessage());
            recordFailureLog(sourceName, classpathLocation, e.getMessage(), null);
        }
    }

    public WarehouseImportStats ingestMandiStream(InputStream is, String datasetName, String sourceName) throws Exception {
        WarehouseImportStats stats = new WarehouseImportStats();

        Map<String, CropMaster> cropCache = loadCropCache();
        Map<String, DistrictMaster> distCache = loadDistrictCache();
        Map<String, MandiMaster> mandiCache = loadMandiCache();

        Set<String> existingPriceKeys = historicalMarketPriceRepository.count() == 0
                ? new HashSet<>()
                : new HashSet<>(jdbcTemplate.query(
                        "SELECT crop_id, mandi_id, arrival_date, variety, grade FROM historical_market_prices",
                        (rs, i) -> rs.getLong(1) + "|" + rs.getLong(2) + "|" + rs.getDate(3).toLocalDate()
                                + "|" + safeLower(rs.getString(4)) + "|" + safeLower(rs.getString(5))));

        Set<String> existingArrivalKeys = historicalMarketArrivalRepository.count() == 0
                ? new HashSet<>()
                : new HashSet<>(jdbcTemplate.query(
                        "SELECT crop_id, mandi_id, arrival_date FROM historical_market_arrivals",
                        (rs, i) -> rs.getLong(1) + "|" + rs.getLong(2) + "|" + rs.getDate(3).toLocalDate()));

        List<Object[]> priceBatch = new ArrayList<>(BATCH_SIZE);
        List<Object[]> arrivalBatch = new ArrayList<>(BATCH_SIZE);
        Timestamp nowTs = Timestamp.valueOf(LocalDateTime.now());
        LocalDate maxAllowedDate = LocalDate.now().plusDays(1);
        final Map<String, Integer>[] idxHolder = new Map[]{ null };
        final int[] rowIdx = new int[]{ 0 };

        TabularFileParser.streamTable(is, datasetName, cols -> {
            int r = rowIdx[0]++;
            if (r == 0) {
                idxHolder[0] = indexHeaders(cols);
                return;
            }
            Map<String, Integer> idx = idxHolder[0];
            stats.fetched++;

            String stateRaw = pickCol(cols, idx, "state", "state_name", "statename");
            String distRaw = pickCol(cols, idx, "district", "district_name", "districtname");
            String mktRaw = pickCol(cols, idx, "market", "market_name", "marketname", "apmc", "mandi", "mandi_name");
            String commRaw = pickCol(cols, idx, "commodity", "crop", "commodity_name", "crop_name");
            String commCode = pickCol(cols, idx, "commodity_code", "commoditycode");
            String varietyRaw = pickCol(cols, idx, "variety");
            String gradeRaw = pickCol(cols, idx, "grade");
            String dateRaw = pickCol(cols, idx, "arrival_date", "arrivaldate", "price_date", "pricedate", "date");

            Double minP = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "min_price", "minprice", "min_price_rs_quintal"));
            Double maxP = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "max_price", "maxprice", "max_price_rs_quintal"));
            Double modP = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "modal_price", "modalprice", "modal_price_rs_quintal"));
            Double arrQ = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "arrivals", "arrival_quantity", "arrival_quintals", "arrivals_in_qtl"));
            Double arrTonnes = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "arrivals_tonnes", "arrival_tonnes"));
            if (arrQ == null && arrTonnes != null) {
                arrQ = round2(arrTonnes * 10.0);
            }

            if (commRaw == null || distRaw == null || mktRaw == null || modP == null || modP > 500000) {
                stats.rejectedInvalid++;
                if (stats.rejectedSamples.size() < 15) stats.rejectedSamples.add("Row " + r + ": missing fields or invalid modal price");
                return;
            }
            LocalDate arrDate = MarketRecordIngestionService.parseDate(dateRaw);
            if (arrDate == null || arrDate.getYear() < 2000 || arrDate.isAfter(maxAllowedDate)) {
                stats.rejectedInvalid++;
                if (stats.rejectedSamples.size() < 15) stats.rejectedSamples.add("Row " + r + ": invalid date '" + dateRaw + "'");
                return;
            }

            String state = nonBlank(stateRaw, "Maharashtra");
            if (!"Maharashtra".equalsIgnoreCase(state)) {
                return;
            }
            String district = normalizeDistrictName(distRaw);
            String mandiName = MarketRecordIngestionService.normalizeMarketName(mktRaw);
            if (district.isEmpty() || mandiName.isEmpty()) {
                stats.rejectedInvalid++;
                return;
            }

            CropMaster crop = getOrCreateCropMaster(commRaw, cropCache);
            DistrictMaster dist = getOrCreateDistrictMaster("Maharashtra", district, distCache);
            MandiMaster mandi = getOrCreateMandiMaster(dist, mandiName, mandiCache);

            double min = (minP != null && minP > 0) ? minP : modP;
            double max = (maxP != null && maxP > 0) ? maxP : modP;
            if (min > max) { double tmp = min; min = max; max = tmp; }

            String variety = limitLen(nonBlank(varietyRaw, "Other"), 100);
            String grade = limitLen(nonBlank(gradeRaw, "FAQ"), 60);
            int year = arrDate.getYear();
            boolean isCurrent = year >= CURRENT_YEAR;

            String pKey = crop.getCropId() + "|" + mandi.getMandiId() + "|" + arrDate + "|" + variety.toLowerCase() + "|" + grade.toLowerCase();
            if (existingPriceKeys.add(pKey)) {
                priceBatch.add(new Object[]{
                        crop.getCropId(), mandi.getMandiId(), Date.valueOf(arrDate),
                        year, isCurrent, variety, grade,
                        round2(min), round2(max), round2(modP), "INR/Quintal",
                        sourceName, commCode, nowTs
                });
                stats.importedPrices++;
                if (stats.minDate == null || arrDate.isBefore(stats.minDate)) stats.minDate = arrDate;
                if (stats.maxDate == null || arrDate.isAfter(stats.maxDate)) stats.maxDate = arrDate;
                if (priceBatch.size() >= BATCH_SIZE) {
                    flushPriceBatch(priceBatch);
                }
            } else {
                stats.skippedDuplicates++;
            }

            if (arrQ != null && arrQ > 0) {
                String aKey = crop.getCropId() + "|" + mandi.getMandiId() + "|" + arrDate;
                if (existingArrivalKeys.add(aKey)) {
                    arrivalBatch.add(new Object[]{
                            crop.getCropId(), mandi.getMandiId(), Date.valueOf(arrDate),
                            year, isCurrent, round2(arrQ), "Quintal", sourceName, nowTs
                    });
                    stats.importedArrivals++;
                    if (arrivalBatch.size() >= BATCH_SIZE) {
                        flushArrivalBatch(arrivalBatch);
                    }
                }
            }
        });

        if (rowIdx[0] <= 1) {
            recordImportLog(sourceName, datasetName, stats, "SUCCESS_EMPTY", "No rows to import.");
            return stats;
        }

        if (!priceBatch.isEmpty()) flushPriceBatch(priceBatch);
        if (!arrivalBatch.isEmpty()) flushArrivalBatch(arrivalBatch);
        MarketService.invalidateAnalysisCache();

        recordImportLog(sourceName, datasetName, stats, "SUCCESS",
                String.format("Imported %d prices, %d arrivals across range %s to %s",
                        stats.importedPrices, stats.importedArrivals, stats.minDate, stats.maxDate));

        MarketSyncStatus syncLog = new MarketSyncStatus();
        syncLog.setSourceName(sourceName);
        syncLog.setResourceId("35985678-0d79-46b4-9ed6-6f13308a1d24");
        syncLog.setLastSyncAttemptAt(LocalDateTime.now());
        syncLog.setLastSuccessfulSyncAt(LocalDateTime.now());
        syncLog.setLatestReportingDate(stats.maxDate);
        syncLog.setRecordsFetched(stats.fetched);
        syncLog.setRecordsInserted(stats.importedPrices);
        syncLog.setRecordsSkippedDuplicate(stats.skippedDuplicates);
        syncLog.setStatus("WAREHOUSE_SYNCED");
        syncLog.setMessage("Warehouse historical import completed cleanly.");
        syncStatusRepository.save(syncLog);

        return stats;
    }

    public WarehouseImportStats ingestApiRecords(
            List<MarketRecordIngestionService.RawMarketRecord> records,
            String datasetName,
            String sourceName,
            LocalDateTime fetchedAt) {
        WarehouseImportStats stats = new WarehouseImportStats();
        if (records == null || records.isEmpty()) {
            return stats;
        }
        Map<String, CropMaster> cropCache = loadCropCache();
        Map<String, DistrictMaster> distCache = loadDistrictCache();
        Map<String, MandiMaster> mandiCache = loadMandiCache();

        LocalDate batchMinDate = null;
        LocalDate batchMaxDate = null;
        for (MarketRecordIngestionService.RawMarketRecord r : records) {
            if (r == null) continue;
            LocalDate dt = MarketRecordIngestionService.parseDate(r.arrivalDateStr);
            if (dt != null) {
                if (batchMinDate == null || dt.isBefore(batchMinDate)) batchMinDate = dt;
                if (batchMaxDate == null || dt.isAfter(batchMaxDate)) batchMaxDate = dt;
            }
        }

        Set<String> existingPriceKeys;
        Set<String> existingArrivalKeys;
        if (historicalMarketPriceRepository.count() == 0 || batchMinDate == null) {
            existingPriceKeys = new HashSet<>();
            existingArrivalKeys = new HashSet<>();
        } else {
            Date sqlMin = Date.valueOf(batchMinDate.minusDays(1));
            Date sqlMax = Date.valueOf(batchMaxDate.plusDays(1));
            existingPriceKeys = new HashSet<>(jdbcTemplate.query(
                    "SELECT crop_id, mandi_id, arrival_date, variety, grade FROM historical_market_prices WHERE arrival_date BETWEEN ? AND ?",
                    ps -> { ps.setDate(1, sqlMin); ps.setDate(2, sqlMax); },
                    (rs, i) -> rs.getLong(1) + "|" + rs.getLong(2) + "|" + rs.getDate(3).toLocalDate()
                            + "|" + safeLower(rs.getString(4)) + "|" + safeLower(rs.getString(5))));
            existingArrivalKeys = historicalMarketArrivalRepository.count() == 0
                    ? new HashSet<>()
                    : new HashSet<>(jdbcTemplate.query(
                            "SELECT crop_id, mandi_id, arrival_date FROM historical_market_arrivals WHERE arrival_date BETWEEN ? AND ?",
                            ps -> { ps.setDate(1, sqlMin); ps.setDate(2, sqlMax); },
                            (rs, i) -> rs.getLong(1) + "|" + rs.getLong(2) + "|" + rs.getDate(3).toLocalDate()));
        }

        List<Object[]> priceBatch = new ArrayList<>(BATCH_SIZE);
        List<Object[]> arrivalBatch = new ArrayList<>(BATCH_SIZE);
        Timestamp fetchTs = Timestamp.valueOf(fetchedAt != null ? fetchedAt : LocalDateTime.now());
        LocalDate maxAllowedDate = LocalDate.now().plusDays(1);

        for (MarketRecordIngestionService.RawMarketRecord raw : records) {
            if (raw == null) continue;
            stats.fetched++;

            String commRaw = nonBlank(raw.commodity, null);
            String distRaw = nonBlank(raw.district, null);
            String mktRaw = nonBlank(raw.marketName, null);
            Double modP = raw.modalPrice;
            if (commRaw == null || distRaw == null || mktRaw == null || modP == null || modP <= 0 || modP > 500000) {
                stats.rejectedInvalid++;
                continue;
            }
            LocalDate arrDate = MarketRecordIngestionService.parseDate(raw.arrivalDateStr);
            if (arrDate == null || arrDate.getYear() < 2000 || arrDate.isAfter(maxAllowedDate)) {
                stats.rejectedInvalid++;
                continue;
            }

            String state = normalizeStateName(nonBlank(raw.state, "Maharashtra"));
            String district = normalizeDistrictName(distRaw);
            String mandiName = MarketRecordIngestionService.normalizeMarketName(mktRaw);
            if (state.isEmpty() || district.isEmpty() || mandiName.isEmpty()) {
                stats.rejectedInvalid++;
                continue;
            }

            CropMaster crop = getOrCreateCropMaster(commRaw, cropCache);
            DistrictMaster dist = getOrCreateDistrictMaster(state, district, distCache);
            MandiMaster mandi = getOrCreateMandiMaster(dist, mandiName, mandiCache);

            double min = (raw.minPrice != null && raw.minPrice > 0) ? raw.minPrice : modP;
            double max = (raw.maxPrice != null && raw.maxPrice > 0) ? raw.maxPrice : modP;
            if (min > max) { double tmp = min; min = max; max = tmp; }

            String variety = limitLen(nonBlank(raw.variety, "Other"), 100);
            String grade = limitLen(nonBlank(raw.grade, "FAQ"), 60);
            String priceUnit = limitLen(nonBlank(raw.priceUnit, "INR/Quintal"), 40);
            String src = limitLen(nonBlank(raw.dataSource, sourceName), 80);
            String srcRecId = raw.sourceRecordId != null ? limitLen(raw.sourceRecordId, 120) : limitLen(nonBlank(raw.commodityCode, null), 120);
            int year = arrDate.getYear();
            boolean isCurrent = year >= CURRENT_YEAR;

            String pKey = crop.getCropId() + "|" + mandi.getMandiId() + "|" + arrDate + "|" + variety.toLowerCase() + "|" + grade.toLowerCase();
            if (existingPriceKeys.add(pKey)) {
                priceBatch.add(new Object[]{
                        crop.getCropId(), mandi.getMandiId(), Date.valueOf(arrDate),
                        year, isCurrent, variety, grade,
                        round2(min), round2(max), round2(modP), priceUnit,
                        src, srcRecId, fetchTs
                });
                stats.importedPrices++;
                if (stats.minDate == null || arrDate.isBefore(stats.minDate)) stats.minDate = arrDate;
                if (stats.maxDate == null || arrDate.isAfter(stats.maxDate)) stats.maxDate = arrDate;
                if (priceBatch.size() >= BATCH_SIZE) {
                    flushPriceBatch(priceBatch);
                }
            } else {
                stats.skippedDuplicates++;
            }

            if (raw.arrivalQuintals != null && raw.arrivalQuintals > 0) {
                String aKey = crop.getCropId() + "|" + mandi.getMandiId() + "|" + arrDate;
                if (existingArrivalKeys.add(aKey)) {
                    String aUnit = limitLen(nonBlank(raw.arrivalUnit, "Quintal"), 40);
                    arrivalBatch.add(new Object[]{
                            crop.getCropId(), mandi.getMandiId(), Date.valueOf(arrDate),
                            year, isCurrent, round2(raw.arrivalQuintals), aUnit, src, fetchTs
                    });
                    stats.importedArrivals++;
                    if (arrivalBatch.size() >= BATCH_SIZE) {
                        flushArrivalBatch(arrivalBatch);
                    }
                }
            }
        }

        if (!priceBatch.isEmpty()) flushPriceBatch(priceBatch);
        if (!arrivalBatch.isEmpty()) flushArrivalBatch(arrivalBatch);
        if (stats.importedPrices > 0 || stats.importedArrivals > 0) {
            MarketService.invalidateAnalysisCache();
        }
        recordImportLog(sourceName, datasetName, stats,
                stats.importedPrices > 0 ? "SUCCESS" : "SUCCESS_NO_NEW",
                String.format("OGD API batch: fetched=%d, inserted=%d, arrivals=%d, duplicates=%d, range=[%s..%s]",
                        stats.fetched, stats.importedPrices, stats.importedArrivals, stats.skippedDuplicates, stats.minDate, stats.maxDate));
        return stats;
    }

    private static String normalizeStateName(String raw) {
        if (raw == null) return "Maharashtra";
        String s = raw.trim().replaceAll("\\s+", " ");
        if (s.isEmpty()) return "Maharashtra";
        String[] words = s.toLowerCase(Locale.ROOT).split("\\s+");
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }

    public WarehouseImportStats ingestProductionStream(InputStream is, String datasetName, String sourceName) throws Exception {
        List<List<String>> table = TabularFileParser.parseTable(is, datasetName);
        WarehouseImportStats stats = new WarehouseImportStats();
        if (table.size() <= 1) {
            recordImportLog(sourceName, datasetName, stats, "SUCCESS_EMPTY", "No production rows.");
            return stats;
        }

        Map<String, Integer> idx = indexHeaders(table.get(0));
        Map<String, CropMaster> cropCache = loadCropCache();
        Map<String, DistrictMaster> distCache = loadDistrictCache();

        Set<String> existingProdKeys = new HashSet<>(jdbcTemplate.query(
                "SELECT crop_id, district_id, agricultural_year, season FROM historical_crop_production",
                (rs, i) -> rs.getLong(1) + "|" + rs.getLong(2) + "|" + safeLower(rs.getString(3)) + "|" + safeLower(rs.getString(4))));

        List<Object[]> prodBatch = new ArrayList<>(BATCH_SIZE);
        Timestamp nowTs = Timestamp.valueOf(LocalDateTime.now());

        for (int r = 1; r < table.size(); r++) {
            List<String> cols = table.get(r);
            stats.fetched++;

            String state = nonBlank(pickCol(cols, idx, "state_name", "state"), "Maharashtra");
            if (!"Maharashtra".equalsIgnoreCase(state)) continue;

            String distRaw = pickCol(cols, idx, "district_name", "district", "district_as_per_lgd", "district_as_per_source");
            String yearRaw = pickCol(cols, idx, "crop_year", "agricultural_year", "fiscal_year", "year");
            String seasonRaw = pickCol(cols, idx, "season");
            String cropRaw = pickCol(cols, idx, "crop", "crop_name", "commodity");
            Double area = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "area", "cultivated_area"));
            Double prod = parseNonNegativeDouble(pickCol(cols, idx, "production", "production_quantity"));
            Double yieldExplicit = MarketRecordIngestionService.parsePositiveDouble(pickCol(cols, idx, "yield", "crop_yield", "yield_per_hectare"));
            String unitExplicit = nonBlank(pickCol(cols, idx, "unit"), "Tonnes / Ha");

            if (distRaw == null || yearRaw == null || cropRaw == null || (area == null && prod == null && yieldExplicit == null)) {
                stats.rejectedInvalid++;
                continue;
            }

            Integer yearStart = parseYearStart(yearRaw);
            if (yearStart == null || yearStart < 1990) {
                stats.rejectedInvalid++;
                continue;
            }

            String district = normalizeDistrictName(distRaw);
            String season = nonBlank(seasonRaw, "Whole Year");
            CropMaster crop = getOrCreateCropMaster(cropRaw, cropCache);
            DistrictMaster dist = getOrCreateDistrictMaster("Maharashtra", district, distCache);

            Double yieldKgPerHa = yieldExplicit;
            if (yieldKgPerHa == null && area != null && area > 0 && prod != null) {
                // Cotton in official APY uses 170-kg bales while others use tonnes (1000 kg)
                double kgMultiplier = crop.getStandardizedName().equalsIgnoreCase("Cotton") ? 170.0 : 1000.0;
                yieldKgPerHa = round2((prod * kgMultiplier) / area);
            }

            String key = crop.getCropId() + "|" + dist.getDistrictId() + "|" + yearRaw.trim().toLowerCase() + "|" + season.trim().toLowerCase();
            if (existingProdKeys.add(key)) {
                prodBatch.add(new Object[]{
                        crop.getCropId(), dist.getDistrictId(), yearRaw.trim(), yearStart, season.trim(),
                        area != null ? round2(area) : null,
                        prod != null ? round2(prod) : null,
                        yieldKgPerHa != null ? round2(yieldKgPerHa) : null,
                        crop.getStandardizedName().equalsIgnoreCase("Cotton") ? "Bales(170kg) / Ha" : unitExplicit,
                        sourceName, yearRaw.trim(), "VERIFIED", nowTs
                });
                stats.importedProduction++;
                if (prodBatch.size() >= BATCH_SIZE) {
                    flushProdBatch(prodBatch);
                }
            } else {
                stats.skippedDuplicates++;
            }
        }

        if (!prodBatch.isEmpty()) flushProdBatch(prodBatch);
        MarketService.invalidateAnalysisCache();

        recordImportLog(sourceName, datasetName, stats, "SUCCESS",
                String.format("Imported %d DES crop production rows.", stats.importedProduction));
        return stats;
    }

    public WarehouseImportStats syncRecentFromDataGov(String apiKey, String historicalResId, int maxPages) {
        WarehouseImportStats stats = new WarehouseImportStats();
        try {
            org.springframework.web.client.RestTemplate rt = new org.springframework.web.client.RestTemplate();
            Map<String, CropMaster> cropCache = loadCropCache();
            Map<String, DistrictMaster> distCache = loadDistrictCache();
            Map<String, MandiMaster> mandiCache = loadMandiCache();
            Set<String> existingKeys = new HashSet<>(jdbcTemplate.query(
                    "SELECT crop_id, mandi_id, arrival_date, variety, grade FROM historical_market_prices WHERE is_current_year = TRUE",
                    (rs, i) -> rs.getLong(1) + "|" + rs.getLong(2) + "|" + rs.getDate(3).toLocalDate()
                            + "|" + safeLower(rs.getString(4)) + "|" + safeLower(rs.getString(5))));
            List<Object[]> priceBatch = new ArrayList<>();
            Timestamp nowTs = Timestamp.valueOf(LocalDateTime.now());

            for (int page = 0; page < Math.max(1, maxPages); page++) {
                int offset = page * 100;
                String url = "https://api.data.gov.in/resource/" + historicalResId
                        + "?api-key=" + apiKey + "&format=json&limit=100&offset=" + offset
                        + "&filters[State]=Maharashtra&sort[Arrival_Date]=desc";
                @SuppressWarnings("unchecked")
                Map<String, Object> resp = rt.getForObject(url, Map.class);
                if (resp == null || !(resp.get("records") instanceof List)) break;
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> recs = (List<Map<String, Object>>) resp.get("records");
                if (recs.isEmpty()) break;
                for (Map<String, Object> r : recs) {
                    stats.fetched++;
                    String comm = str(r.get("Commodity"));
                    String dist = normalizeDistrictName(str(r.get("District")));
                    String mkt = MarketRecordIngestionService.normalizeMarketName(str(r.get("Market")));
                    LocalDate dt = MarketRecordIngestionService.parseDate(str(r.get("Arrival_Date")));
                    Double modP = MarketRecordIngestionService.parsePositiveDouble(r.get("Modal_Price"));
                    if (comm.isEmpty() || dist.isEmpty() || mkt.isEmpty() || dt == null || modP == null) {
                        stats.rejectedInvalid++;
                        continue;
                    }
                    Double minP = MarketRecordIngestionService.parsePositiveDouble(r.get("Min_Price"));
                    Double maxP = MarketRecordIngestionService.parsePositiveDouble(r.get("Max_Price"));
                    double min = minP != null ? minP : modP;
                    double max = maxP != null ? maxP : modP;
                    if (min > max) { double tmp = min; min = max; max = tmp; }
                    String variety = limitLen(nonBlank(str(r.get("Variety")), "Other"), 100);
                    String grade = limitLen(nonBlank(str(r.get("Grade")), "FAQ"), 60);
                    CropMaster crop = getOrCreateCropMaster(comm, cropCache);
                    DistrictMaster dm = getOrCreateDistrictMaster("Maharashtra", dist, distCache);
                    MandiMaster mm = getOrCreateMandiMaster(dm, mkt, mandiCache);
                    String key = crop.getCropId() + "|" + mm.getMandiId() + "|" + dt + "|" + variety.toLowerCase() + "|" + grade.toLowerCase();
                    if (existingKeys.add(key)) {
                        priceBatch.add(new Object[]{
                                crop.getCropId(), mm.getMandiId(), Date.valueOf(dt),
                                dt.getYear(), dt.getYear() >= CURRENT_YEAR, variety, grade,
                                round2(min), round2(max), round2(modP), "INR/Quintal",
                                "DATA_GOV_IN_AGMARKNET", str(r.get("Commodity_Code")), nowTs
                        });
                        stats.importedPrices++;
                        if (stats.minDate == null || dt.isBefore(stats.minDate)) stats.minDate = dt;
                        if (stats.maxDate == null || dt.isAfter(stats.maxDate)) stats.maxDate = dt;
                    } else {
                        stats.skippedDuplicates++;
                    }
                }
            }
            if (!priceBatch.isEmpty()) {
                flushPriceBatch(priceBatch);
                MarketService.invalidateAnalysisCache();
            }
            recordImportLog("DATA_GOV_IN_AGMARKNET", "api.data.gov.in/" + historicalResId, stats, "SUCCESS",
                    "Incremental sync added " + stats.importedPrices + " records.");
        } catch (Exception e) {
            recordFailureLog("DATA_GOV_IN_AGMARKNET", "api.data.gov.in/" + historicalResId, e.getMessage(), "offset=0");
        }
        return stats;
    }

    public void seedAgronomicRequirementsIfEmpty() {
        if (agronomicRequirementRepository.count() > 0) return;
        Map<String, CropMaster> cache = loadCropCache();
        for (AgronomicCatalog.CropAgronomicProfile prof : AgronomicCatalog.getAllProfiles()) {
            CropMaster crop = getOrCreateCropMaster(prof.name, cache);
            if (agronomicRequirementRepository.findByCropCropId(crop.getCropId()).isPresent()) continue;
            CropAgronomicRequirement req = new CropAgronomicRequirement();
            req.setCrop(crop);
            req.setSuitableSoilTypes(String.join(", ", prof.idealSoils));
            req.setWaterRequirement(prof.waterNeed);
            req.setSuitableSeasons(String.join(", ", prof.seasons));
            req.setTemperatureRange(prof.minTempC + "C - " + prof.maxTempC + "C");
            req.setRainfallRequirement(prof.minRainfallMm + "mm - " + prof.maxRainfallMm + "mm");
            req.setCropDurationDays(prof.durationDays);
            req.setSource("ICAR / KisanSetu Agronomic Reference");
            req.setReliabilityStatus("VERIFIED");
            agronomicRequirementRepository.save(req);
        }
    }

    private void flushPriceBatch(List<Object[]> batch) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO historical_market_prices " +
                "(crop_id, mandi_id, arrival_date, data_year, is_current_year, variety, grade, min_price, max_price, modal_price, price_unit, source, source_record_id, imported_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushArrivalBatch(List<Object[]> batch) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO historical_market_arrivals " +
                "(crop_id, mandi_id, arrival_date, data_year, is_current_year, arrival_quantity, arrival_unit, source, imported_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private void flushProdBatch(List<Object[]> batch) {
        jdbcTemplate.batchUpdate(
                "INSERT INTO historical_crop_production " +
                "(crop_id, district_id, agricultural_year, year_start, season, cultivated_area, production_quantity, yield_per_hectare, unit, source, publication_year, quality_status, imported_at) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)",
                batch);
        batch.clear();
    }

    private synchronized CropMaster getOrCreateCropMaster(String rawName, Map<String, CropMaster> cache) {
        CropTaxonomyCatalog.TaxonomyEntry tax = CropTaxonomyCatalog.resolveTaxonomy(rawName);
        String key = tax.standardizedName.toLowerCase();
        CropMaster existing = cache.get(key);
        if (existing != null) return existing;
        Optional<CropMaster> dbOpt = cropMasterRepository.findByStandardizedNameIgnoreCase(tax.standardizedName);
        if (dbOpt.isPresent()) {
            cache.put(key, dbOpt.get());
            return dbOpt.get();
        }
        CropMaster created = new CropMaster();
        created.setCropName(limitLen(rawName.trim(), 100));
        created.setStandardizedName(limitLen(tax.standardizedName, 100));
        created.setCropCategory(tax.category);
        created.setCropScientificName(tax.scientificName);
        created.setCropDurationDays(tax.durationDays);
        created.setDefaultPriceUnit("INR/Quintal");
        created.setActiveStatus(true);
        created = cropMasterRepository.save(created);
        cache.put(key, created);
        return created;
    }

    private synchronized DistrictMaster getOrCreateDistrictMaster(String state, String district, Map<String, DistrictMaster> cache) {
        String key = (state + "|" + district).toLowerCase();
        DistrictMaster existing = cache.get(key);
        if (existing != null) return existing;
        Optional<DistrictMaster> dbOpt = districtMasterRepository.findByStateNameIgnoreCaseAndDistrictNameIgnoreCase(state, district);
        if (dbOpt.isPresent()) {
            cache.put(key, dbOpt.get());
            return dbOpt.get();
        }
        DistrictMaster created = new DistrictMaster();
        created.setStateName(state);
        created.setDistrictName(limitLen(district, 100));
        created = districtMasterRepository.save(created);
        cache.put(key, created);
        return created;
    }

    private synchronized MandiMaster getOrCreateMandiMaster(DistrictMaster dist, String mandiName, Map<String, MandiMaster> cache) {
        String key = dist.getDistrictId() + "|" + mandiName.toLowerCase();
        MandiMaster existing = cache.get(key);
        if (existing != null) return existing;
        Optional<MandiMaster> dbOpt = mandiMasterRepository.findByDistrictDistrictIdAndMandiNameIgnoreCase(dist.getDistrictId(), mandiName);
        if (dbOpt.isPresent()) {
            cache.put(key, dbOpt.get());
            return dbOpt.get();
        }
        MandiMaster created = new MandiMaster();
        created.setDistrict(dist);
        created.setStateName(dist.getStateName());
        created.setMandiName(limitLen(mandiName, 140));
        created = mandiMasterRepository.save(created);
        cache.put(key, created);
        return created;
    }

    private Map<String, CropMaster> loadCropCache() {
        Map<String, CropMaster> map = new HashMap<>();
        for (CropMaster c : cropMasterRepository.findAll()) {
            map.put(c.getStandardizedName().toLowerCase(), c);
        }
        return map;
    }

    private Map<String, DistrictMaster> loadDistrictCache() {
        Map<String, DistrictMaster> map = new HashMap<>();
        for (DistrictMaster d : districtMasterRepository.findAll()) {
            map.put((d.getStateName() + "|" + d.getDistrictName()).toLowerCase(), d);
        }
        return map;
    }

    private Map<String, MandiMaster> loadMandiCache() {
        Map<String, MandiMaster> map = new HashMap<>();
        for (MandiMaster m : mandiMasterRepository.findAll()) {
            map.put(m.getDistrict().getDistrictId() + "|" + m.getMandiName().toLowerCase(), m);
        }
        return map;
    }

    private void recordImportLog(String sourceName, String datasetName, WarehouseImportStats stats, String status, String msg) {
        DataImportLog entry = new DataImportLog();
        entry.setSourceName(sourceName);
        entry.setDatasetName(datasetName);
        entry.setStartDate(stats.minDate);
        entry.setEndDate(stats.maxDate);
        entry.setRecordsImported(stats.importedPrices + stats.importedArrivals + stats.importedProduction);
        entry.setRecordsRejected(stats.rejectedInvalid);
        entry.setRecordsSkippedDuplicate(stats.skippedDuplicates);
        entry.setImportStatus(status);
        entry.setErrorMessage(limitLen(msg, 950));
        dataImportLogRepository.save(entry);
    }

    private void recordFailureLog(String sourceName, String datasetName, String errorMessage, String cursor) {
        DataImportLog entry = new DataImportLog();
        entry.setSourceName(sourceName);
        entry.setDatasetName(datasetName);
        entry.setImportStatus("FAILED");
        entry.setResumeCursor(cursor);
        entry.setErrorMessage(limitLen(errorMessage, 950));
        dataImportLogRepository.save(entry);
    }

    private static Map<String, Integer> indexHeaders(List<String> headers) {
        Map<String, Integer> map = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            String norm = headers.get(i).trim().toLowerCase()
                    .replaceAll("\\([^)]*\\)", "")
                    .replaceAll("[^a-z0-9]+", "_")
                    .replaceAll("^_+|_+$", "");
            map.put(norm, i);
        }
        return map;
    }

    private static String pickCol(List<String> cols, Map<String, Integer> idx, String... candidates) {
        for (String c : candidates) {
            Integer i = idx.get(c);
            if (i != null && i < cols.size()) {
                String v = cols.get(i);
                if (v != null && !v.trim().isEmpty()) return v.trim();
            }
        }
        return null;
    }

    private static String normalizeDistrictName(String raw) {
        String base = MarketRecordIngestionService.normalizeDistrict(raw);
        if (base.isEmpty()) return "";
        // Fix ALL-CAPS strings like AHMEDNAGAR -> Ahmednagar
        if (base.equals(base.toUpperCase(Locale.ROOT))) {
            String[] words = base.toLowerCase(Locale.ROOT).split("\\s+");
            StringBuilder sb = new StringBuilder();
            for (String w : words) {
                if (w.isEmpty()) continue;
                if (sb.length() > 0) sb.append(' ');
                sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
            return MarketRecordIngestionService.normalizeDistrict(sb.toString());
        }
        return base;
    }

    private static Double parseNonNegativeDouble(String s) {
        if (s == null || s.trim().isEmpty()) return null;
        try {
            double v = Double.parseDouble(s.replace(",", "").trim());
            return Double.isFinite(v) && v >= 0 ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Integer parseYearStart(String raw) {
        if (raw == null) return null;
        String clean = raw.trim();
        if (clean.length() >= 4) {
            try { return Integer.parseInt(clean.substring(0, 4)); } catch (NumberFormatException ignored) {}
        }
        return null;
    }

    private static String nonBlank(String s, String def) { return (s != null && !s.trim().isEmpty()) ? s.trim() : def; }
    private static String str(Object o) { return o == null ? "" : String.valueOf(o).trim(); }
    private static String safeLower(String s) { return s == null ? "" : s.trim().toLowerCase(); }
    private static String limitLen(String s, int max) { return (s == null || s.length() <= max) ? s : s.substring(0, max); }
    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}

