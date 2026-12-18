package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.Crop;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketPrice;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class StatisticalForecastServiceTest {

    private final StatisticalForecastService service = new StatisticalForecastService();

    private List<MarketPrice> buildSeries(Crop crop, Market market, LocalDate start, int days, double basePrice, double dailySlope, double seasonalAmp) {
        List<MarketPrice> list = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = start.plusDays(i);
            double wave = seasonalAmp * Math.sin(2.0 * Math.PI * d.getMonthValue() / 12.0);
            double price = basePrice + (i * dailySlope) + wave;
            MarketPrice mp = new MarketPrice();
            mp.setCrop(crop);
            mp.setMarket(market);
            mp.setPriceDate(d);
            mp.setModalPrice(price);
            mp.setMinPrice(price * 0.85);
            mp.setMaxPrice(price * 1.15);
            mp.setVariety("Red");
            mp.setDataSource("TEST_VERIFIED_FIXTURE");
            list.add(mp);
        }
        return list;
    }

    @Test
    void computesMovingAveragesTrendsAndSeasonalMultiYearForecast() {
        Crop onion = new Crop("Onion", "कांदा", "प्याज", "Vegetable", 120);
        Market lasalgaon = new Market("APMC Lasalgaon", "Nashik", "Maharashtra", "MH-LSG");
        lasalgaon.setId(1L);

        // 750 days (~2.05 years) so multi-year seasonal analysis MUST activate cleanly
        LocalDate start = LocalDate.now().minusDays(750);
        List<MarketPrice> data = buildSeries(onion, lasalgaon, start, 751, 2000.0, 0.8, 350.0);

        MarketAnalysisDto res = service.analyzeAndForecast("Onion", "Nashik", null, 5, data, null);

        assertTrue(res.isDataAvailable());
        assertTrue(res.isForecastAvailable());
        assertTrue(res.isSeasonalAnalysisAvailable());
        assertEquals("DAMPED_WEIGHTED_MA_SEASONAL_TREND", res.getForecastMethod());
        assertNotNull(res.getMa7());
        assertNotNull(res.getMa30());
        assertNotNull(res.getMa60());
        assertNotNull(res.getMa90());
        assertNotNull(res.getCurrentMonthAverage());
        assertNotNull(res.getPreviousMonthAverage());
        assertNotNull(res.getHighestRecordedPrice());
        assertNotNull(res.getLowestRecordedPrice());
        assertNotNull(res.getPeakSeasonalMonth());
        assertNotNull(res.getLowSeasonalMonth());
        assertEquals(5, res.getForecastSeries().size());

        // Verify uncertainty bands are ordered properly: low <= expected <= high
        for (MarketAnalysisDto.ForecastPointDto fp : res.getForecastSeries()) {
            assertTrue(fp.getLowEstimate() <= fp.getExpectedPrice());
            assertTrue(fp.getExpectedPrice() <= fp.getHighEstimate());
        }
        // Verify historical series stays within 365 days
        assertTrue(res.getHistorySpanDays() <= 365);
    }

    @Test
    void disablesMultiYearSeasonalityWhenOnlyOneYearAvailable() {
        Crop tomato = new Crop("Tomato", "टोमॅटो", "टमाटर", "Vegetable", 90);
        Market pune = new Market("APMC Pune", "Pune", "Maharashtra", "MH-PUN");
        pune.setId(2L);

        // Only 120 days (< 2 years)
        List<MarketPrice> data = buildSeries(tomato, pune, LocalDate.now().minusDays(120), 121, 1800.0, 2.0, 0.0);

        MarketAnalysisDto res = service.analyzeAndForecast("Tomato", "Pune", null, 4, data, null);

        assertTrue(res.isDataAvailable());
        assertTrue(res.isForecastAvailable());
        assertFalse(res.isSeasonalAnalysisAvailable());
        assertEquals("SEASONAL_INSUFFICIENT_YEARS", res.getSeasonalLimitationCode());
        assertEquals("DAMPED_WEIGHTED_MA_TREND", res.getForecastMethod());
        assertNull(res.getPeakSeasonalMonth());
        assertNull(res.getLowSeasonalMonth());
        assertTrue(Boolean.TRUE.equals(res.getDemandIsEstimated()));
        // +4.5% move over 45 days lies inside configurable +-5% band -> MODERATE
        assertEquals("MODERATE", res.getDemandStatusCode());
        assertEquals("PRICE_TREND_STABLE", res.getDemandReasonCode());
    }

    @Test
    void classifiesPriceBasedDemandAcrossThresholdsAndInsufficientData() {
        Crop onion = new Crop("Onion", "कांदा", "प्याज", "Vegetable", 120);
        Market pune = new Market("APMC Pune", "Pune", "Maharashtra", "MH-PUN");
        pune.setId(20L);

        // Strong downward movement (<= -5%) -> LOW demand indicator
        List<MarketPrice> falling = buildSeries(onion, pune, LocalDate.now().minusDays(90), 91, 3000.0, -8.0, 0.0);
        MarketAnalysisDto lowRes = service.analyzeAndForecast("Onion", "Pune", null, 3, falling, null);
        assertEquals("LOW", lowRes.getDemandStatusCode());
        assertEquals("PRICE_TREND_DOWN", lowRes.getDemandReasonCode());
        assertTrue(lowRes.getDemandPriceChangePct() <= -5.0);

        // Only 2 days -> INSUFFICIENT_DATA (never fabricated!)
        List<MarketPrice> tooFew = buildSeries(onion, pune, LocalDate.now().minusDays(3), 2, 2200.0, 10.0, 0.0);
        MarketAnalysisDto insRes = service.analyzeAndForecast("Onion", "Pune", null, 3, tooFew, null);
        assertEquals("INSUFFICIENT_DATA", insRes.getDemandStatusCode());
        assertEquals("INSUFFICIENT_PRICE_HISTORY", insRes.getDemandReasonCode());
    }

    @Test
    void withholdsForecastWhenObservationsAreInsufficient() {
        Crop sugarcane = new Crop("Sugarcane", "ऊस", "गन्ना", "Cash Crop", 360);
        Market baramati = new Market("APMC Baramati", "Pune", "Maharashtra", "MH-BRM");
        baramati.setId(3L);

        // Only 5 trading days -> must NOT fabricate 5-month predictions
        List<MarketPrice> sparse = buildSeries(sugarcane, baramati, LocalDate.now().minusDays(10), 5, 3100.0, 5.0, 0.0);

        MarketAnalysisDto res = service.analyzeAndForecast("Sugarcane", "Pune", null, 5, sparse, null);

        assertTrue(res.isDataAvailable());
        assertFalse(res.isForecastAvailable());
        assertEquals("INSUFFICIENT_HISTORY_FOR_FORECAST", res.getForecastLimitationCode());
        assertTrue(res.getForecastSeries().isEmpty());
        assertNull(res.getAverageExpectedPrice());
    }

    @Test
    void keepsMarketsSeparateInsteadOfMixingPricesAcrossMandis() {
        Crop wheat = new Crop("Wheat", "गहू", "गेहूं", "Grain", 115);
        Market pune = new Market("APMC Pune", "Pune", "Maharashtra", "MH-PUN");
        pune.setId(10L);
        Market nagpur = new Market("APMC Nagpur", "Nagpur", "Maharashtra", "MH-NAG");
        nagpur.setId(11L);

        List<MarketPrice> combined = new ArrayList<>();
        combined.addAll(buildSeries(wheat, pune, LocalDate.now().minusDays(60), 61, 2400.0, 1.0, 0.0));
        // Nagpur has wildly different prices on exact same dates
        combined.addAll(buildSeries(wheat, nagpur, LocalDate.now().minusDays(60), 40, 9000.0, 0.0, 0.0));

        MarketAnalysisDto res = service.analyzeAndForecast("Wheat", "Pune", null, 3, combined, null);

        assertEquals("APMC Pune", res.getMarketName());
        assertTrue(res.getCurrentPrice() < 3000.0, "Should not mix Nagpur Rs.9000 prices into Pune series");
    }

    @Test
    void supportsStateMandiDateRangeFiltersAndReportsUnavailableArrivalsHonestly() {
        Crop onion = new Crop("Onion", "कांदा", "प्याज", "Vegetable", 120);
        Market moshi = new Market("Pune(Moshi)", "Pune", "Maharashtra", "MH-MSH");
        moshi.setId(31L);
        Market pimpri = new Market("Pune(Pimpri)", "Pune", "Maharashtra", "MH-PMP");
        pimpri.setId(32L);
        Market hubli = new Market("Hubli APMC", "Dharwad", "Karnataka", "KA-HBL");
        hubli.setId(33L);

        List<MarketPrice> combined = new ArrayList<>();
        combined.addAll(buildSeries(onion, moshi, LocalDate.now().minusDays(45), 46, 2000.0, 2.0, 0.0));
        combined.addAll(buildSeries(onion, pimpri, LocalDate.now().minusDays(45), 46, 4100.0, 1.0, 0.0));
        combined.addAll(buildSeries(onion, hubli, LocalDate.now().minusDays(45), 46, 2800.0, 1.0, 0.0));

        LocalDate from = LocalDate.now().minusDays(15);
        LocalDate to = LocalDate.now().minusDays(1);

        MarketAnalysisDto res = service.analyzeAndForecast(
                "Onion", "Maharashtra", "Pune", "Pune(Moshi)", null, from, to, 3, combined, null);

        assertTrue(res.isDataAvailable());
        assertEquals("Maharashtra", res.getStateName());
        assertEquals("Pune(Moshi)", res.getMarketName());
        assertEquals("HISTORICAL", res.getDataFreshnessStatus());
        assertFalse(Boolean.TRUE.equals(res.getArrivalsAvailable()));
        assertEquals("NOT_EXPOSED_BY_OGD_9EF84268", res.getArrivalLimitationCode());
        assertTrue(res.getMarketComparisons() != null && res.getMarketComparisons().size() == 2);
        assertFalse(res.getCurrentPriceDate().isBefore(from));
        assertFalse(res.getCurrentPriceDate().isAfter(to));
        assertTrue(res.getCurrentPrice() < 2500.0);

        MarketAnalysisDto kaRes = service.analyzeAndForecast(
                "Onion", "Karnataka", "Dharwad", null, null, null, null, 3, combined, null);
        assertTrue(kaRes.isDataAvailable());
        assertEquals("Karnataka", kaRes.getStateName());
        assertEquals("Hubli APMC", kaRes.getMarketName());
        assertEquals("LIVE_TODAY", kaRes.getDataFreshnessStatus());
    }
}

