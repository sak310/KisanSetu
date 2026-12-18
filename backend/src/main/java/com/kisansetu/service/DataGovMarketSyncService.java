package com.kisansetu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.repository.MarketSyncStatusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import javax.annotation.PreDestroy;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

@Service
public class DataGovMarketSyncService {

    private static final Logger log = LoggerFactory.getLogger(DataGovMarketSyncService.class);
    private static final String DATA_GOV_BASE = "https://api.data.gov.in/resource/";
    private static final String SOURCE_NAME = "DATA_GOV_IN_DAILY";
    private static final int MAX_RETRIES_PER_PAGE = 3;
    private long politePageDelayMs = 1250L;
    private long rateLimitRetryDelayMs = 4500L;
    private long transientRetryBaseDelayMs = 800L;

    @Value("${kisansetu.market.api-key:}")
    private String apiKey;

    @Value("${kisansetu.market.daily-resource-id:9ef84268-d588-465a-a308-a864a43d0070}")
    private String dailyResourceId;

    @Value("${kisansetu.market.default-state:Maharashtra}")
    private String defaultState;

    @Value("${kisansetu.market.sync.enabled:true}")
    private boolean syncEnabled;

    @Value("${kisansetu.market.sync.startup-enabled:true}")
    private boolean startupSyncEnabled;

    @Value("${kisansetu.market.sync.min-interval-minutes:15}")
    private long minIntervalMinutes;

    @Value("${kisansetu.market.sync.max-pages-per-run:30}")
    private int maxPagesPerRun;

    @Autowired
    private MarketRecordIngestionService ingestionService;

    @Autowired
    private HistoricalDataWarehouseService warehouseService;

    @Autowired
    private MarketSyncStatusRepository syncStatusRepository;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;
    private final ExecutorService startupSyncExecutor = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "ogd-startup-sync");
        t.setDaemon(true);
        return t;
    });
    private volatile boolean shuttingDown = false;
    private volatile boolean syncInProgress = false;

    public DataGovMarketSyncService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(10000);
        factory.setReadTimeout(25000);
        this.restTemplate = new RestTemplate(factory);
    }

    @PreDestroy
    public void onShutdown() {
        shuttingDown = true;
        log.info("Shutting down OGD AGMARKNET sync executor (syncInProgress={})...", syncInProgress);
        startupSyncExecutor.shutdownNow();
        try {
            if (!startupSyncExecutor.awaitTermination(3, TimeUnit.SECONDS)) {
                log.debug("OGD sync executor still winding down after 3s timeout.");
            }
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }

    public boolean isSyncInProgress() {
        return syncInProgress;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void onApplicationReady() {
        if (!syncEnabled || !startupSyncEnabled || isRunningUnderTestHarness() || shuttingDown) {
            return;
        }
        startupSyncExecutor.submit(() -> {
            long startMs = System.currentTimeMillis();
            try {
                Thread.sleep(5000L);
                if (shuttingDown || Thread.currentThread().isInterrupted()) return;
                log.info("Starting non-blocking official OGD AGMARKNET initial sync for state={}...", defaultState);
                MarketSyncStatus res = syncDailyPrices(true, defaultState, null, null, null, null);
                long durMs = System.currentTimeMillis() - startMs;
                log.info("Startup OGD AGMARKNET sync finished in {}ms (status={}, fetched={}, inserted={}, duplicates={}, latestDate={}).",
                        durMs, res != null ? res.getStatus() : "NULL",
                        res != null ? res.getRecordsFetched() : 0,
                        res != null ? res.getRecordsInserted() : 0,
                        res != null ? res.getRecordsSkippedDuplicate() : 0,
                        res != null ? res.getLatestReportingDate() : null);
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                log.info("Startup OGD AGMARKNET sync interrupted during application shutdown.");
            } catch (Throwable t) {
                log.warn("Startup OGD AGMARKNET sync terminated safely without affecting server: {}", t.getMessage());
            }
        });
    }

    @Scheduled(cron = "${kisansetu.market.sync.cron:0 30 7 * * *}")
    public void scheduledDailySync() {
        if (!syncEnabled || shuttingDown) {
            return;
        }
        long startMs = System.currentTimeMillis();
        try {
            log.info("Starting scheduled daily OGD AGMARKNET sync for state={}...", defaultState);
            MarketSyncStatus res = syncDailyPrices(false);
            log.info("Scheduled OGD AGMARKNET sync completed in {}ms (status={}).",
                    System.currentTimeMillis() - startMs, res != null ? res.getStatus() : "NULL");
        } catch (Throwable t) {
            log.warn("Scheduled OGD AGMARKNET sync handled safely without crashing scheduler: {}", t.getMessage());
        }
    }

    public MarketSyncStatus syncDailyPrices(boolean force) {
        return syncDailyPrices(force, defaultState, null, null, null, null, null);
    }

    public MarketSyncStatus syncDailyPrices(
            boolean force,
            String state,
            String district,
            String market,
            String commodity,
            String variety) {
        return syncDailyPrices(force, state, district, market, commodity, variety, null);
    }

    public synchronized MarketSyncStatus syncDailyPrices(
            boolean force,
            String state,
            String district,
            String market,
            String commodity,
            String variety,
            String arrivalDate) {
        LocalDateTime now = LocalDateTime.now();
        String effState = (state != null && !state.trim().isEmpty()) ? state.trim() : defaultState;
        boolean isTargetedQuery = hasText(district) || hasText(market) || hasText(commodity)
                || hasText(variety) || hasText(arrivalDate) || !effState.equalsIgnoreCase(defaultState);

        if (!force && !isTargetedQuery) {
            Optional<MarketSyncStatus> lastSuccess = syncStatusRepository.findTopByLastSuccessfulSyncAtIsNotNullOrderByLastSuccessfulSyncAtDesc();
            if (lastSuccess.isPresent() && SOURCE_NAME.equals(lastSuccess.get().getSourceName())) {
                long minsSince = Duration.between(lastSuccess.get().getLastSuccessfulSyncAt(), now).toMinutes();
                if (minsSince < minIntervalMinutes) {
                    log.info("Skipping data.gov.in sync (cached {}m ago, cooldown {}m).", minsSince, minIntervalMinutes);
                    return lastSuccess.get();
                }
            }
        }

        MarketSyncStatus statusLog = new MarketSyncStatus();
        statusLog.setSourceName(SOURCE_NAME);
        statusLog.setResourceId(dailyResourceId);
        statusLog.setLastSyncAttemptAt(now);

        if (apiKey == null || apiKey.trim().isEmpty()) {
            statusLog.setStatus("FAILED");
            statusLog.setMessage("DATA_GOV_API_KEY is not configured. Retaining stored historical records.");
            return syncStatusRepository.save(statusLog);
        }

        syncInProgress = true;
        List<MarketRecordIngestionService.RawMarketRecord> allFetched = new ArrayList<>();
        int offset = 0;
        int pageLimit = 100;
        boolean rateLimited = false;
        String failureReason = null;
        int pagesCap = isTargetedQuery ? Math.max(10, maxPagesPerRun) : Math.max(1, maxPagesPerRun);

        try {
            for (int page = 0; page < pagesCap; page++) {
                if (shuttingDown || Thread.currentThread().isInterrupted()) {
                    failureReason = "OGD sync interrupted cleanly due to shutdown.";
                    break;
                }
                UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(DATA_GOV_BASE + dailyResourceId)
                        .queryParam("api-key", apiKey.trim())
                        .queryParam("format", "json")
                        .queryParam("limit", pageLimit)
                        .queryParam("offset", offset);

                if (hasText(effState) && !"ALL".equalsIgnoreCase(effState)) {
                    builder.queryParam("filters[state.keyword]", effState);
                }
                if (hasText(district) && !"ALL".equalsIgnoreCase(district)) {
                    builder.queryParam("filters[district]", district.trim());
                }
                if (hasText(market) && !"ALL".equalsIgnoreCase(market)) {
                    builder.queryParam("filters[market]", market.trim());
                }
                if (hasText(commodity) && !"ALL".equalsIgnoreCase(commodity)) {
                    builder.queryParam("filters[commodity]", commodity.trim());
                }
                if (hasText(variety) && !"ALL".equalsIgnoreCase(variety)) {
                    builder.queryParam("filters[variety]", variety.trim());
                }
                if (hasText(arrivalDate)) {
                    LocalDate parsedDt = MarketRecordIngestionService.parseDate(arrivalDate.trim());
                    String ogdDateStr = parsedDt != null
                            ? parsedDt.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                            : arrivalDate.trim();
                    builder.queryParam("filters[arrival_date]", ogdDateStr);
                }

                String url = builder.build(false).toUriString();
                String body = fetchWithRetry(url);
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
                    raw.priceUnit = "INR/Quintal";
                    // Official OGD 9ef84268 schema returns min/max/modal prices only; check arrival fields safely without fabricating
                    Double arrivals = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "arrivals"));
                    if (arrivals == null) {
                        arrivals = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "arrival_quantity"));
                    }
                    if (arrivals == null) {
                        arrivals = MarketRecordIngestionService.parsePositiveDouble(textOrNull(node, "arrival_qty"));
                    }
                    raw.arrivalQuintals = arrivals;
                    raw.arrivalUnit = arrivals != null ? nonBlankOrDefault(textOrNull(node, "arrival_unit"), "Quintal") : null;
                    raw.dataSource = "OGD_AGMARKNET_API";
                    raw.sourceRecordId = buildSourceRecordId(dailyResourceId, raw);
                    allFetched.add(raw);
                }

                offset += records.size();
                int total = root.has("total") ? root.get("total").asInt(0) : 0;
                if (offset >= total || records.size() == 0) {
                    break;
                }
                if (politePageDelayMs > 0) {
                    Thread.sleep(politePageDelayMs);
                }
            }
        } catch (HttpClientErrorException.TooManyRequests e) {
            rateLimited = true;
            failureReason = "data.gov.in API rate limit exceeded (HTTP 429). Existing historical records preserved.";
            log.warn(failureReason);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
            failureReason = "OGD sync interrupted cleanly. Existing historical records preserved.";
            log.info(failureReason);
        } catch (Exception e) {
            failureReason = "data.gov.in sync failed: " + e.getMessage() + ". Retaining stored historical records.";
            log.warn(failureReason);
        } finally {
            syncInProgress = false;
        }

        if (!allFetched.isEmpty()) {
            LocalDateTime fetchedAt = LocalDateTime.now();
            HistoricalDataWarehouseService.WarehouseImportStats whStats = warehouseService.ingestApiRecords(
                    allFetched, "api.data.gov.in/" + dailyResourceId, "OGD_AGMARKNET_API", fetchedAt);
            MarketRecordIngestionService.IngestionResult legacyResult = ingestionService.ingestBatch(allFetched);

            int totalInserted = whStats.importedPrices > 0 ? whStats.importedPrices : legacyResult.inserted;
            int totalDuplicates = whStats.skippedDuplicates > 0 ? whStats.skippedDuplicates : legacyResult.skippedDuplicates;
            int totalRejected = whStats.rejectedInvalid + legacyResult.rejectedInvalid;
            LocalDate latestRepDate = whStats.maxDate != null ? whStats.maxDate : legacyResult.latestReportingDate;

            log.info("OGD AGMARKNET daily sync summary: fetched={}, inserted={}, duplicates={}, rejected={}, latestReportingDate={}",
                    allFetched.size(), totalInserted, totalDuplicates, totalRejected, latestRepDate);

            statusLog.setRecordsFetched(allFetched.size());
            statusLog.setRecordsInserted(totalInserted);
            statusLog.setRecordsSkippedDuplicate(totalDuplicates);
            statusLog.setLatestReportingDate(latestRepDate);
            statusLog.setLastSuccessfulSyncAt(fetchedAt);
            statusLog.setStatus(rateLimited ? "PARTIAL" : "SUCCESS");
            String msg = rateLimited
                    ? "Partial sync before API rate limit. Fetched " + allFetched.size() + ", inserted " + totalInserted + " new OGD AGMARKNET records."
                    : "Synced " + allFetched.size() + " daily OGD AGMARKNET records (" + totalInserted + " new, " + totalDuplicates + " existing, " + totalRejected + " rejected) for " + effState + ".";
            statusLog.setMessage(msg.length() > 495 ? msg.substring(0, 495) : msg);
        } else {
            statusLog.setStatus(rateLimited ? "RATE_LIMITED" : "FAILED");
            String msg = failureReason != null ? failureReason : "No records returned by official data.gov.in feed for " + effState + ".";
            statusLog.setMessage(msg.length() > 495 ? msg.substring(0, 495) : msg);
        }

        return syncStatusRepository.save(statusLog);
    }

    private String fetchWithRetry(String url) throws Exception {
        Exception lastErr = null;
        boolean retriedRateLimit = false;
        for (int attempt = 1; attempt <= MAX_RETRIES_PER_PAGE; attempt++) {
            try {
                return restTemplate.getForObject(url, String.class);
            } catch (HttpClientErrorException.TooManyRequests e) {
                if (!retriedRateLimit) {
                    retriedRateLimit = true;
                    long waitMs = rateLimitRetryDelayMs;
                    if (waitMs > 0 && e.getResponseHeaders() != null) {
                        String ra = e.getResponseHeaders().getFirst("Retry-After");
                        if (ra != null) {
                            try {
                                long sec = Long.parseLong(ra.trim());
                                if (sec > 0 && sec <= 15) waitMs = sec * 1000L;
                            } catch (NumberFormatException ignored) {}
                        }
                    }
                    log.warn("OGD API rate limit (HTTP 429); backing off {}ms before one retry...", waitMs);
                    if (waitMs > 0) Thread.sleep(waitMs);
                    continue;
                }
                throw e;
            } catch (ResourceAccessException | HttpServerErrorException e) {
                lastErr = e;
                log.warn("Transient OGD API error (attempt {}/{}): {}", attempt, MAX_RETRIES_PER_PAGE, e.getMessage());
                if (attempt < MAX_RETRIES_PER_PAGE && transientRetryBaseDelayMs > 0) {
                    Thread.sleep(transientRetryBaseDelayMs * attempt);
                }
            }
        }
        throw lastErr != null ? lastErr : new RuntimeException("OGD API request failed after retries");
    }

    RestTemplate getRestTemplate() {
        return restTemplate;
    }

    void setApiKey(String apiKey) {
        this.apiKey = apiKey;
    }

    void setRetryDelaysForTest(long transientBaseMs, long rateLimitMs) {
        this.transientRetryBaseDelayMs = transientBaseMs;
        this.rateLimitRetryDelayMs = rateLimitMs;
        this.politePageDelayMs = 0L;
    }

    public MarketSyncStatus getLatestSyncStatus() {
        return syncStatusRepository.findTopBySourceNameOrderByLastSyncAttemptAtDesc(SOURCE_NAME)
                .orElseGet(() -> syncStatusRepository.findTopByOrderByLastSyncAttemptAtDesc().orElse(null));
    }

    public MarketSyncStatus getLastSuccessfulSyncStatus() {
        return syncStatusRepository.findTopByLastSuccessfulSyncAtIsNotNullOrderByLastSuccessfulSyncAtDesc().orElse(null);
    }

    private boolean isRunningUnderTestHarness() {
        for (StackTraceElement el : Thread.currentThread().getStackTrace()) {
            String cn = el.getClassName();
            if (cn.contains("org.junit.") || cn.contains("org.apache.maven.surefire")) {
                return true;
            }
        }
        return false;
    }

    private String buildSourceRecordId(String resourceId, MarketRecordIngestionService.RawMarketRecord r) {
        return (resourceId + "|" + safePart(r.state) + "|" + safePart(r.district) + "|" + safePart(r.marketName)
                + "|" + safePart(r.commodity) + "|" + safePart(r.variety) + "|" + safePart(r.arrivalDateStr));
    }

    private String safePart(String s) {
        return s == null ? "" : s.trim();
    }

    private boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }

    private String nonBlankOrDefault(String s, String def) {
        return hasText(s) ? s.trim() : def;
    }

    private String textOrNull(JsonNode node, String field) {
        if (node == null || !node.has(field) || node.get(field).isNull()) return null;
        String val = node.get(field).asText();
        return (val != null && !val.trim().isEmpty()) ? val.trim() : null;
    }
}
