package com.kisansetu.service;

import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.repository.MarketPriceRepository;
import com.kisansetu.repository.MarketSyncStatusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class AgmarknetCsvImportService {

    private static final Logger log = LoggerFactory.getLogger(AgmarknetCsvImportService.class);
    private static final String BUNDLED_DATASET_PATH = "data/agmarknet_maharashtra_real.csv";

    @Autowired
    private MarketRecordIngestionService ingestionService;

    @Autowired
    private MarketPriceRepository marketPriceRepository;

    @Autowired
    private MarketSyncStatusRepository syncStatusRepository;

    public void importBundledDatasetIfNeeded() {
        long existingCount = marketPriceRepository.count();
        long distinctCrops = marketPriceRepository.countDistinctCrops();
        if (existingCount > 0 && distinctCrops >= 10) {
            log.info("Skipping bundled AGMARKNET CSV import; {} market price records across {} crops already present.",
                    existingCount, distinctCrops);
            return;
        }
        if (existingCount > 0) {
            log.info("Existing database has {} records across only {} crops; running idempotent CSV backfill.",
                    existingCount, distinctCrops);
        }

        ClassPathResource resource = new ClassPathResource(BUNDLED_DATASET_PATH);
        if (!resource.exists()) {
            log.warn("Bundled AGMARKNET CSV resource '{}' not found.", BUNDLED_DATASET_PATH);
            return;
        }

        try (InputStream is = resource.getInputStream()) {
            MarketRecordIngestionService.IngestionResult res = importCsvStream(is, "AGMARKNET_OFFICIAL_CSV");
            log.info("Imported {} real historical AGMARKNET records from bundled dataset.", res.inserted);
        } catch (Exception e) {
            log.error("Failed to import bundled AGMARKNET dataset: {}", e.getMessage());
        }
    }

    public MarketRecordIngestionService.IngestionResult importCsvStream(InputStream inputStream, String dataSource) throws Exception {
        List<MarketRecordIngestionService.RawMarketRecord> parsed = new ArrayList<>();

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8))) {
            String headerLine = reader.readLine();
            if (headerLine == null) {
                return new MarketRecordIngestionService.IngestionResult();
            }
            if (!headerLine.isEmpty() && headerLine.charAt(0) == '\uFEFF') {
                headerLine = headerLine.substring(1);
            }
            List<String> headers = parseCsvLine(headerLine);
            Map<String, Integer> idx = new HashMap<>();
            for (int i = 0; i < headers.size(); i++) {
                idx.put(normalizeHeader(headers.get(i)), i);
            }

            String line;
            while ((line = reader.readLine()) != null) {
                if (line.trim().isEmpty()) continue;
                List<String> cols = parseCsvLine(line);
                MarketRecordIngestionService.RawMarketRecord rec = new MarketRecordIngestionService.RawMarketRecord();
                rec.state = pickCol(cols, idx, "state", "state_name", "statename");
                rec.district = pickCol(cols, idx, "district", "district_name", "districtname");
                rec.marketName = pickCol(cols, idx, "market", "market_name", "marketname", "apmc");
                rec.commodity = pickCol(cols, idx, "commodity", "crop", "commodity_name");
                rec.commodityCode = pickCol(cols, idx, "commodity_code", "commoditycode");
                rec.variety = pickCol(cols, idx, "variety");
                rec.grade = pickCol(cols, idx, "grade");
                rec.arrivalDateStr = pickCol(cols, idx, "arrival_date", "arrivaldate", "price_date", "pricedate", "date");
                rec.minPrice = MarketRecordIngestionService.parsePositiveDouble(
                        pickCol(cols, idx, "min_price", "minprice", "min_price_rs_quintal"));
                rec.maxPrice = MarketRecordIngestionService.parsePositiveDouble(
                        pickCol(cols, idx, "max_price", "maxprice", "max_price_rs_quintal"));
                rec.modalPrice = MarketRecordIngestionService.parsePositiveDouble(
                        pickCol(cols, idx, "modal_price", "modalprice", "modal_price_rs_quintal"));
                rec.arrivalQuintals = MarketRecordIngestionService.parsePositiveDouble(
                        pickCol(cols, idx, "arrivals", "arrival_quintals", "arrivals_in_qtl", "arrivals_tonnes"));
                rec.dataSource = dataSource;
                parsed.add(rec);
            }
        }

        MarketRecordIngestionService.IngestionResult result = ingestionService.ingestBatch(parsed);

        MarketSyncStatus syncLog = new MarketSyncStatus();
        syncLog.setSourceName(dataSource);
        syncLog.setResourceId("35985678-0d79-46b4-9ed6-6f13308a1d24 / official-csv");
        syncLog.setLastSyncAttemptAt(LocalDateTime.now());
        syncLog.setLastSuccessfulSyncAt(LocalDateTime.now());
        syncLog.setLatestReportingDate(result.latestReportingDate);
        syncLog.setRecordsFetched(result.fetched);
        syncLog.setRecordsInserted(result.inserted);
        syncLog.setRecordsSkippedDuplicate(result.skippedDuplicates);
        syncLog.setStatus("SEEDED_FROM_DATASET");
        syncLog.setMessage("Loaded verified historical AGMARKNET dataset records.");
        syncStatusRepository.save(syncLog);

        return result;
    }

    private String normalizeHeader(String h) {
        if (h == null) return "";
        return h.trim().toLowerCase()
                .replaceAll("\\([^)]*\\)", "")
                .replaceAll("[^a-z0-9]+", "_")
                .replaceAll("^_+|_+$", "");
    }

    private String pickCol(List<String> cols, Map<String, Integer> idx, String... candidates) {
        for (String key : candidates) {
            Integer colIdx = idx.get(key);
            if (colIdx != null && colIdx >= 0 && colIdx < cols.size()) {
                return cols.get(colIdx);
            }
        }
        return null;
    }

    private List<String> parseCsvLine(String line) {
        List<String> values = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '"') {
                if (inQuotes && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    sb.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                values.add(sb.toString());
                sb.setLength(0);
            } else {
                sb.append(c);
            }
        }
        values.add(sb.toString());
        return values;
    }
}

