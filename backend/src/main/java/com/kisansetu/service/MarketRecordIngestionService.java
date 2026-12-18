package com.kisansetu.service;

import com.kisansetu.entity.Crop;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketPrice;
import com.kisansetu.repository.CropRepository;
import com.kisansetu.repository.MarketPriceRepository;
import com.kisansetu.repository.MarketRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

@Service
public class MarketRecordIngestionService {

    private static final Logger log = LoggerFactory.getLogger(MarketRecordIngestionService.class);

    private static final List<DateTimeFormatter> DATE_FORMATTERS = Arrays.asList(
            DateTimeFormatter.ofPattern("dd/MM/yyyy"),
            DateTimeFormatter.ofPattern("d/M/yyyy"),
            DateTimeFormatter.ofPattern("yyyy-MM-dd"),
            DateTimeFormatter.ofPattern("dd-MM-yyyy"),
            DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.ENGLISH)
    );

    private static final Map<String, String> COMMODITY_ALIASES = new LinkedHashMap<>();
    static {
        COMMODITY_ALIASES.put("onion", "Onion");
        COMMODITY_ALIASES.put("tomato", "Tomato");
        COMMODITY_ALIASES.put("wheat", "Wheat");
        COMMODITY_ALIASES.put("soyabean", "Soybean");
        COMMODITY_ALIASES.put("soybean", "Soybean");
        COMMODITY_ALIASES.put("potato", "Potato");
        COMMODITY_ALIASES.put("garlic", "Garlic");
        COMMODITY_ALIASES.put("maize", "Maize");
        COMMODITY_ALIASES.put("turmeric", "Turmeric");
        COMMODITY_ALIASES.put("cotton", "Cotton");
        COMMODITY_ALIASES.put("groundnut", "Groundnut");
        COMMODITY_ALIASES.put("sugarcane", "Sugarcane");
        COMMODITY_ALIASES.put("rice", "Rice");
        COMMODITY_ALIASES.put("paddy(dhan)(common)", "Rice");
        COMMODITY_ALIASES.put("paddy(fine/superfine/grade a)", "Rice");
        COMMODITY_ALIASES.put("chilli", "Chili");
        COMMODITY_ALIASES.put("chili", "Chili");
        COMMODITY_ALIASES.put("green chilli", "Chili");
        COMMODITY_ALIASES.put("chili red", "Chili");
        COMMODITY_ALIASES.put("dry chillies", "Chili");
        COMMODITY_ALIASES.put("gram", "Gram");
        COMMODITY_ALIASES.put("bengal gram(gram)(whole)", "Gram");
        COMMODITY_ALIASES.put("bengal gram (gram)(whole)", "Gram");
    }

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private MarketRepository marketRepository;

    @Autowired
    private MarketPriceRepository marketPriceRepository;

    public static class RawMarketRecord {
        public String state;
        public String district;
        public String marketName;
        public String commodity;
        public String commodityCode;
        public String variety;
        public String grade;
        public String arrivalDateStr;
        public Double minPrice;
        public Double maxPrice;
        public Double modalPrice;
        public String priceUnit;
        public Double arrivalQuintals;
        public String arrivalUnit;
        public String demandLevel;
        public String supplyLevel;
        public String dataSource;
        public String sourceRecordId;
    }

    public static class IngestionResult {
        public int fetched;
        public int inserted;
        public int skippedDuplicates;
        public int rejectedInvalid;
        public LocalDate latestReportingDate;
    }

    @Transactional
    public IngestionResult ingestBatch(List<RawMarketRecord> records) {
        IngestionResult result = new IngestionResult();
        if (records == null || records.isEmpty()) {
            return result;
        }
        result.fetched = records.size();

        Map<String, Crop> cropCache = new HashMap<>();
        for (Crop c : cropRepository.findAll()) {
            cropCache.put(c.getName().trim().toLowerCase(), c);
        }

        Map<String, Market> marketCache = new HashMap<>();
        for (Market m : marketRepository.findAll()) {
            marketCache.put(buildMarketCacheKey(m.getName(), m.getDistrict()), m);
        }

        LocalDate minBatchDate = null;
        LocalDate maxBatchDate = null;
        for (RawMarketRecord raw : records) {
            if (raw == null) continue;
            LocalDate d = parseDate(raw.arrivalDateStr);
            if (d != null) {
                if (minBatchDate == null || d.isBefore(minBatchDate)) minBatchDate = d;
                if (maxBatchDate == null || d.isAfter(maxBatchDate)) maxBatchDate = d;
            }
        }

        Set<String> existingKeys = new HashSet<>();
        if (minBatchDate != null && maxBatchDate != null) {
            for (Object[] tuple : marketPriceRepository.findDedupTuplesBetween(minBatchDate.minusDays(1), maxBatchDate.plusDays(1))) {
                if (tuple != null && tuple.length >= 4 && tuple[0] != null && tuple[1] != null && tuple[2] != null) {
                    existingKeys.add(buildPriceDedupKey(
                            ((Number) tuple[0]).longValue(),
                            ((Number) tuple[1]).longValue(),
                            (LocalDate) tuple[2],
                            String.valueOf(tuple[3])
                    ));
                }
            }
        }

        List<MarketPrice> toPersist = new ArrayList<>();
        LocalDate maxAllowedDate = LocalDate.now().plusDays(1);

        for (RawMarketRecord raw : records) {
            if (raw == null || raw.commodity == null || raw.marketName == null || raw.district == null) {
                result.rejectedInvalid++;
                continue;
            }

            String canonicalCrop = normalizeCropName(raw.commodity);
            Crop crop = cropCache.get(canonicalCrop.toLowerCase());
            if (crop == null) {
                // Skip non-catalog minor commodities safely rather than polluting UI catalog
                continue;
            }

            LocalDate priceDate = parseDate(raw.arrivalDateStr);
            if (priceDate == null || priceDate.isAfter(maxAllowedDate) || priceDate.getYear() < 2000) {
                result.rejectedInvalid++;
                continue;
            }

            Double modal = raw.modalPrice;
            if (modal == null || modal <= 0 || modal > 500000) {
                result.rejectedInvalid++;
                continue;
            }
            Double min = (raw.minPrice != null && raw.minPrice > 0) ? raw.minPrice : modal;
            Double max = (raw.maxPrice != null && raw.maxPrice > 0) ? raw.maxPrice : modal;
            if (min > max) {
                double swap = min;
                min = max;
                max = swap;
            }

            String cleanDistrict = normalizeDistrict(raw.district);
            String cleanMarket = normalizeMarketName(raw.marketName);
            String cleanState = (raw.state != null && !raw.state.trim().isEmpty()) ? raw.state.trim() : "Maharashtra";
            if (cleanDistrict.isEmpty() || cleanMarket.isEmpty()) {
                result.rejectedInvalid++;
                continue;
            }

            String marketKey = buildMarketCacheKey(cleanMarket, cleanDistrict);
            Market market = marketCache.get(marketKey);
            if (market == null) {
                market = new Market(cleanMarket, cleanDistrict, cleanState, null);
                market = marketRepository.save(market);
                marketCache.put(marketKey, market);
            }

            String variety = (raw.variety != null && !raw.variety.trim().isEmpty()) ? raw.variety.trim() : "Other";
            String dedupKey = buildPriceDedupKey(crop.getId(), market.getId(), priceDate, variety);
            if (existingKeys.contains(dedupKey)) {
                result.skippedDuplicates++;
                continue;
            }

            MarketPrice mp = new MarketPrice();
            mp.setCrop(crop);
            mp.setMarket(market);
            mp.setModalPrice(round2(modal));
            mp.setMinPrice(round2(min));
            mp.setMaxPrice(round2(max));
            mp.setPriceDate(priceDate);
            mp.setVariety(variety);
            mp.setGrade(raw.grade != null && !raw.grade.trim().isEmpty() ? raw.grade.trim() : "FAQ");
            mp.setCommodityCode(raw.commodityCode);
            mp.setDataSource(raw.dataSource != null ? raw.dataSource : "AGMARKNET");
            mp.setIsEstimated(false);
            mp.setDemandLevel(raw.demandLevel);
            mp.setSupplyLevel(raw.supplyLevel);
            mp.setArrivalQuintals(raw.arrivalQuintals != null && raw.arrivalQuintals > 0 ? raw.arrivalQuintals : null);
            mp.setTrend(null);

            toPersist.add(mp);
            existingKeys.add(dedupKey);
            if (result.latestReportingDate == null || priceDate.isAfter(result.latestReportingDate)) {
                result.latestReportingDate = priceDate;
            }
        }

        if (!toPersist.isEmpty()) {
            marketPriceRepository.saveAll(toPersist);
            MarketService.invalidateAnalysisCache();
        }
        result.inserted = toPersist.size();
        log.info("Ingested market batch: fetched={}, inserted={}, duplicates={}, rejected={}",
                result.fetched, result.inserted, result.skippedDuplicates, result.rejectedInvalid);
        return result;
    }

    public static String normalizeCropName(String raw) {
        if (raw == null) return "";
        String trimmed = raw.trim();
        if (trimmed.isEmpty()) return "";
        String taxonomyMapped = CropTaxonomyCatalog.standardizeCropName(trimmed);
        if (taxonomyMapped != null && !taxonomyMapped.equalsIgnoreCase(trimmed)) {
            return taxonomyMapped;
        }
        String mapped = COMMODITY_ALIASES.get(trimmed.toLowerCase());
        if (mapped != null) return mapped;
        String lower = trimmed.toLowerCase();
        if (lower.startsWith("paddy(") || lower.startsWith("rice(")) return "Rice";
        if (lower.contains("bengal gram")) return "Gram";
        if (lower.contains("chilli")) return "Chili";
        if (lower.startsWith("bajra(")) return "Bajra";
        if (lower.startsWith("jowar(")) return "Jowar";
        return taxonomyMapped != null ? taxonomyMapped : trimmed;
    }

    public static String normalizeDistrict(String raw) {
        return MaharashtraGeoCatalog.normalizeDistrict(raw);
    }

    public static String normalizeMarketName(String raw) {
        if (raw == null) return "";
        return raw.trim().replaceAll("\\s+", " ");
    }

    public static LocalDate parseDate(String str) {
        if (str == null || str.trim().isEmpty()) return null;
        String clean = str.trim();
        for (DateTimeFormatter fmt : DATE_FORMATTERS) {
            try {
                return LocalDate.parse(clean, fmt);
            } catch (DateTimeParseException ignored) {
            }
        }
        return null;
    }

    public static Double parsePositiveDouble(Object obj) {
        if (obj == null) return null;
        String s = String.valueOf(obj).replace(",", "").trim();
        if (s.isEmpty() || s.equalsIgnoreCase("NR") || s.equalsIgnoreCase("NA") || s.equals("-")) {
            return null;
        }
        try {
            double v = Double.parseDouble(s);
            return (Double.isFinite(v) && v > 0) ? v : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private String buildMarketCacheKey(String name, String district) {
        String core = normalizeMarketName(name).toLowerCase()
                .replaceAll("^apmc\\s+", "")
                .replaceAll("\\s+apmc$", "")
                .replaceAll("\\s+market\\s+committee$", "")
                .trim();
        return core + "|" + normalizeDistrict(district).toLowerCase();
    }

    private String buildPriceDedupKey(Long cropId, Long marketId, LocalDate date, String variety) {
        String v = (variety != null && !variety.trim().isEmpty()) ? variety.trim().toLowerCase() : "other";
        return cropId + "|" + marketId + "|" + date + "|" + v;
    }

    private double round2(double val) {
        return Math.round(val * 100.0) / 100.0;
    }
}
