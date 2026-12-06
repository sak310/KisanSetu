package com.kisansetu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.repository.MarketSyncStatusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
public class DataGovMarketSyncService {

    private static final Logger log = LoggerFactory.getLogger(DataGovMarketSyncService.class);
    private static final String DATA_GOV_BASE = "https://api.data.gov.in/resource/";

    @Value("${kisansetu.market.api-key:}")
    private String apiKey;

    @Value("${kisansetu.market.daily-resource-id:9ef84268-d588-465a-a308-a864a43d0070}")
    private String dailyResourceId;

    @Value("${kisansetu.market.default-state:Maharashtra}")
    private String defaultState;

    @Value("${kisansetu.market.sync.enabled:true}")
    private boolean syncEnabled;

    @Value("${kisansetu.market.sync.min-interval-minutes:15}")
    private long minIntervalMinutes;

    @Value("${kisansetu.market.sync.max-pages-per-run:5}")
    private int maxPagesPerRun;

    @Autowired
    private MarketRecordIngestionService ingestionService;

    @Autowired
    private MarketSyncStatusRepository syncStatusRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;

    public DataGovMarketSyncService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(20000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Scheduled(cron = "${kisansetu.market.sync.cron:0 30 7 * * *}")
    public void scheduledDailySync() {
        if (!syncEnabled) {
            return;
        }
        syncDailyPrices(false);
    }

    public MarketSyncStatus syncDailyPrices(boolean force) {
        LocalDateTime now = LocalDateTime.now();

        if (!force) {
            Optional<MarketSyncStatus> lastSuccess = syncStatusRepository.findTopByLastSuccessfulSyncAtIsNotNullOrderByLastSuccessfulSyncAtDesc();
            if (lastSuccess.isPresent() && "DATA_GOV_IN_DAILY".equals(lastSuccess.get().getSourceName())) {
                long minsSince = Duration.between(lastSuccess.get().getLastSuccessfulSyncAt(), now).toMinutes();
                if (minsSince < minIntervalMinutes) {
                    log.info("Skipping data.gov.in sync (cached {}m ago, cooldown {}m).", minsSince, minIntervalMinutes);
                    return lastSuccess.get();
                }
            }
        }

        MarketSyncStatus statusLog = new MarketSyncStatus();
        statusLog.setSourceName("DATA_GOV_IN_DAILY");
        statusLog.setResourceId(dailyResourceId);
        statusLog.setLastSyncAttemptAt(now);

        if (apiKey == null || apiKey.trim().isEmpty()) {
            statusLog.setStatus("FAILED");
            statusLog.setMessage("DATA_GOV_API_KEY is not configured. Retaining stored historical records.");
            return syncStatusRepository.save(statusLog);
        }

        List<MarketRecordIngestionService.RawMarketRecord> allFetched = new ArrayList<>();
        int offset = 0;
        int pageLimit = 100;
        boolean rateLimited = false;
        String failureReason = null;

        try {
            for (int page = 0; page < maxPagesPerRun; page++) {
                String url = UriComponentsBuilder.fromHttpUrl(DATA_GOV_BASE + dailyResourceId)
                        .queryParam("api-key", apiKey.trim())
                        .queryParam("format", "json")
                        .queryParam("limit", pageLimit)
                        .queryParam("offset", offset)
                        .queryParam("filters[state]", defaultState)
                        .build(false)
                        .toUriString();

                String body = restTemplate.getForObject(url, String.class);
                JsonNode root = objectMapper.readTree(body);
                JsonNode records = root.get("records");
                if (records == null || !records.isArray() || records.size() == 0) {
                    break;
                }

                for (JsonNode node : records) {
                    MarketRecordIngestionService.RawMarketRecord raw = new MarketRecordIngestionService.RawMarketRecord();
                    raw.state = textOrNull(node, "state");
                    raw.district = textOrNull(node, "district");
                    raw.marketName = textOrNull(node, "market");
                    raw.commodity = textOrNull(node, "commodity");
                    raw.variety = textOrNull(node, "variety");
                    raw.grade = textOrNull(node, "grade");
                    raw.arrivalDateStr = textOrNull(node, "arrival_date");
                    raw.minPrice = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "min_price"));
                    raw.maxPrice = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "max_price"));
                    raw.modalPrice = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "modal_price"));
                    raw.arrivalQuintals = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "arrivals"));
                    raw.dataSource = "DATA_GOV_IN_API";
                    allFetched.add(raw);
                }

                offset += records.size();
                int total = root.has("total") ? root.get("total").asInt(0) : 0;
                if (offset >= total || records.size() == 0) {
                    break;
                }
            }
        } catch (HttpClientErrorException.TooManyRequests e) {
            rateLimited = true;
            failureReason = "data.gov.in API rate limit exceeded (HTTP 429). Existing historical records preserved.";
            log.warn(failureReason);
        } catch (Exception e) {
            failureReason = "data.gov.in sync failed: " + e.getMessage() + ". Retaining stored historical records.";
            log.warn(failureReason);
        }

        if (!allFetched.isEmpty()) {
            MarketRecordIngestionService.IngestionResult result = ingestionService.ingestBatch(allFetched);
            statusLog.setRecordsFetched(result.fetched);
            statusLog.setRecordsInserted(result.inserted);
            statusLog.setRecordsSkippedDuplicate(result.skippedDuplicates);
            statusLog.setLatestReportingDate(result.latestReportingDate);
            statusLog.setLastSuccessfulSyncAt(LocalDateTime.now());
            statusLog.setStatus(rateLimited ? "PARTIAL" : "SUCCESS");
            statusLog.setMessage(rateLimited
                    ? "Partial sync before API rate limit. Saved " + result.inserted + " new AGMARKNET records."
                    : "Synced " + result.inserted + " new daily AGMARKNET records from data.gov.in.");
        } else {
            statusLog.setStatus(rateLimited ? "RATE_LIMITED" : "FAILED");
            statusLog.setMessage(failureReason != null ? failureReason : "No records returned by data.gov.in feed.");
        }

        return syncStatusRepository.save(statusLog);
    }

    public MarketSyncStatus getLatestSyncStatus() {
        return syncStatusRepository.findTopByOrderByLastSyncAttemptAtDesc().orElse(null);
    }

    public MarketSyncStatus getLastSuccessfulSyncStatus() {
        return syncStatusRepository.findTopByLastSuccessfulSyncAtIsNotNullOrderByLastSuccessfulSyncAtDesc().orElse(null);
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return null;
        String val = node.get(field).asText();
        return (val != null && !val.trim().isEmpty()) ? val.trim() : null;
    }
}

