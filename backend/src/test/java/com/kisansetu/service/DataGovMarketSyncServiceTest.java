package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.repository.HistoricalMarketArrivalRepository;
import com.kisansetu.repository.HistoricalMarketPriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class DataGovMarketSyncServiceTest {

    @Autowired
    private DataGovMarketSyncService syncService;

    @Autowired
    private HistoricalMarketPriceRepository historicalPriceRepo;

    @Autowired
    private HistoricalMarketArrivalRepository historicalArrivalRepo;

    @Autowired
    private MarketService marketService;

    private MockRestServiceServer mockServer;

    @BeforeEach
    void setup() {
        syncService.setApiKey("test-ogd-key");
        syncService.setRetryDelaysForTest(0L, 0L);
        mockServer = MockRestServiceServer.createServer(syncService.getRestTemplate());
    }

    @Test
    void paginatesDeduplicatesPreservesHistoryAndKeepsArrivalsUnavailable() {
        long basePrices = historicalPriceRepo.count();
        long baseArrivals = historicalArrivalRepo.count();

        String page1 = "{"
                + "\"total\": 2,"
                + "\"count\": 1,"
                + "\"records\": ["
                + "  {\"state\":\"Maharashtra\",\"district\":\"Pune\",\"market\":\"Pune(Moshi) \",\"commodity\":\"Onion\",\"variety\":\"Local\",\"grade\":\"Local\",\"arrival_date\":\"13/12/2026\",\"min_price\":1000,\"max_price\":4000,\"modal_price\":2500}"
                + "]"
                + "}";
        String page2 = "{"
                + "\"total\": 2,"
                + "\"count\": 1,"
                + "\"records\": ["
                + "  {\"state\":\"Maharashtra\",\"district\":\"Pune\",\"market\":\"Pune(Moshi) \",\"commodity\":\"Onion Green\",\"variety\":\"Other\",\"grade\":\"Local\",\"arrival_date\":\"13/12/2026\",\"min_price\":10,\"max_price\":15,\"modal_price\":13}"
                + "]"
                + "}";

        mockServer.expect(requestTo(containsString("offset=0")))
                .andExpect(requestTo(containsString("filters%5Barrival_date%5D=13/12/2026")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(page1, MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(containsString("offset=1")))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(page2, MediaType.APPLICATION_JSON));

        MarketSyncStatus first = syncService.syncDailyPrices(true, "Maharashtra", "Pune", null, "Onion", null, "2026-12-13");
        mockServer.verify();

        assertEquals("SUCCESS", first.getStatus());
        assertEquals(2, first.getRecordsFetched());
        assertEquals(2, first.getRecordsInserted());
        assertEquals(basePrices + 2, historicalPriceRepo.count());
        assertEquals(baseArrivals, historicalArrivalRepo.count(), "OGD omits arrivals; zero fake arrival records allowed");

        // Verify Onion Green (Rs.13) did NOT pollute bulb Onion (Rs.2500)
        MarketAnalysisDto onionMoshi = marketService.analyzeCropMarket("Onion", "Maharashtra", "Pune", "Pune(Moshi)", null, null, null, 3);
        assertEquals(2500.0, onionMoshi.getCurrentPrice(), 0.1);
        assertFalse(Boolean.TRUE.equals(onionMoshi.getArrivalsAvailable()));

        // Re-sync identical records -> duplicate prevention skips both & inserts 0!
        mockServer.reset();
        mockServer.expect(requestTo(containsString("offset=0"))).andRespond(withSuccess(page1, MediaType.APPLICATION_JSON));
        mockServer.expect(requestTo(containsString("offset=1"))).andRespond(withSuccess(page2, MediaType.APPLICATION_JSON));

        MarketSyncStatus second = syncService.syncDailyPrices(true, "Maharashtra", "Pune", null, "Onion", null, "2026-12-13");
        mockServer.verify();

        assertEquals(2, second.getRecordsFetched());
        assertEquals(0, second.getRecordsInserted());
        assertEquals(2, second.getRecordsSkippedDuplicate());
        assertEquals(basePrices + 2, historicalPriceRepo.count());
    }

    @Test
    void retriesTransient5xxAndPreservesExistingDataOnFailureOrRateLimit() {
        long basePrices = historicalPriceRepo.count();

        // Simulate persistent 500 across 3 retry attempts
        mockServer.expect(times(3), requestTo(containsString("9ef84268-d588-465a-a308-a864a43d0070")))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        MarketSyncStatus failed = syncService.syncDailyPrices(true, "Maharashtra", "Nashik", null, "Tomato", null, null);
        mockServer.verify();

        assertEquals("FAILED", failed.getStatus());
        assertEquals(basePrices, historicalPriceRepo.count(), "Failure must never delete historical records");

        // Simulate page 1 success then HTTP 429 rate limit on page 2 (including 1 retry) -> PARTIAL saves page 1 safely
        mockServer.reset();
        String p1 = "{\"total\": 5, \"count\": 1, \"records\": [{\"state\":\"Maharashtra\",\"district\":\"Solapur\",\"market\":\"APMC Mohol\",\"commodity\":\"Maize\",\"variety\":\"Hybrid\",\"grade\":\"FAQ\",\"arrival_date\":\"13/12/2026\",\"min_price\":2100,\"max_price\":2300,\"modal_price\":2200}]}";
        mockServer.expect(requestTo(containsString("offset=0"))).andRespond(withSuccess(p1, MediaType.APPLICATION_JSON));
        mockServer.expect(times(2), requestTo(containsString("offset=1"))).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS));

        MarketSyncStatus partial = syncService.syncDailyPrices(true, "Maharashtra", "Solapur", null, "Maize", null, null);
        mockServer.verify();

        assertEquals("PARTIAL", partial.getStatus());
        assertEquals(1, partial.getRecordsInserted());
        assertEquals(basePrices + 1, historicalPriceRepo.count());
    }
}
