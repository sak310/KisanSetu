package com.kisansetu.service;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.dto.FarmPredictionBundleDto;
import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.Crop;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketPrice;
import com.kisansetu.repository.HistoricalCropProductionRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CropRecommendationEngineServiceTest {

    @Mock
    private MarketService marketService;

    @Mock
    private WeatherService weatherService;

    @Mock
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    @InjectMocks
    private CropRecommendationEngineService engine;

    @Test
    void convertsHectaresToAcresAccurately() {
        Farm farm = new Farm();
        farm.setLandUnit("HECTARE");
        farm.setTotalArea(2.0);
        farm.setCultivatedArea(1.5);
        farm.setIrrigatedArea(1.0);

        assertEquals(4.94, farm.getTotalAreaInAcres(), 0.01);
        assertEquals(3.71, farm.getCultivatedAreaInAcres(), 0.01);
        assertEquals(2.47, farm.getIrrigatedAreaInAcres(), 0.01);

        farm.setLandUnit("ACRE");
        assertEquals(2.0, farm.getTotalAreaInAcres(), 0.001);
    }

    @Test
    void unsuitableHighPriceCropCannotBeatSuitableCropUnderDrySandyConditions() {
        FarmDto farm = new FarmDto();
        farm.setDistrict("Solapur");
        farm.setSoilType("Sandy");
        farm.setSoilFertility("Low");
        farm.setIrrigationType("Rain-fed");
        farm.setWaterAvailability("Low");
        farm.setSowingSeason("Rabi");
        farm.setCultivatedAreaAcres(4.0);
        farm.setExpectedSowingDate(LocalDate.of(2026, 10, 15));
        farm.setCurrentCrops("Gram");

        WeatherService.DistrictWeather w = new WeatherService.DistrictWeather();
        w.setDistrict("Solapur");
        w.setAnnualRainfallBaselineMm(540.0);
        w.setLiveAvailable(false);
        when(weatherService.getWeatherForDistrict(anyString())).thenReturn(w);

        when(marketService.analyzeCropMarketForHarvest(anyString(), anyString(), any(), any(), anyInt(), any()))
                .thenAnswer(inv -> {
                    String crop = inv.getArgument(0);
                    MarketAnalysisDto ma = new MarketAnalysisDto();
                    ma.setCropName(crop);
                    ma.setDataAvailable(true);
                    ma.setForecastAvailable(true);
                    ma.setPriceStatusCode("INCREASING");
                    ma.setSupplyStatusCode("INSUFFICIENT_DATA");
                    ma.setDemandStatusCode("UNAVAILABLE");
                    // Give water-intensive Sugarcane an artificially huge price to test agronomic gating
                    if ("Sugarcane".equalsIgnoreCase(crop) || "Rice".equalsIgnoreCase(crop)) {
                        ma.setCurrentPrice(9500.0);
                        ma.setHarvestMonthExpectedPrice(10200.0);
                    } else {
                        ma.setCurrentPrice(4800.0);
                        ma.setHarvestMonthExpectedPrice(5100.0);
                    }
                    ma.setHarvestMonthExpectedLow(ma.getHarvestMonthExpectedPrice() * 0.9);
                    ma.setHarvestMonthExpectedHigh(ma.getHarvestMonthExpectedPrice() * 1.1);
                    return ma;
                });

        FarmPredictionBundleDto bundle = engine.buildPredictionBundle(
                farm, null, null, null, null, null, null, 4);

        assertNotNull(bundle);
        assertFalse(bundle.getRecommendations().isEmpty());

        FarmPredictionBundleDto.CropSuitabilityItem sugarcane = bundle.getRecommendations().stream()
                .filter(c -> "Sugarcane".equalsIgnoreCase(c.getCropName()))
                .findFirst().orElseThrow(AssertionError::new);
        FarmPredictionBundleDto.CropSuitabilityItem gram = bundle.getRecommendations().stream()
                .filter(c -> "Gram".equalsIgnoreCase(c.getCropName()))
                .findFirst().orElseThrow(AssertionError::new);

        assertTrue(gram.getSuitabilityScore() > sugarcane.getSuitabilityScore());
        assertTrue(gram.getCombinedRankScore() > sugarcane.getCombinedRankScore());
        assertEquals("NOT_SUITABLE", sugarcane.getSuitabilityStatus());
        assertFalse(bundle.getMissingDataNotices().contains("MISSING_SOIL_PH"));
        assertTrue(bundle.getMissingDataNotices().contains("INSUFFICIENT_ARRIVAL_DATA"));
    }

    @Test
    void harvestWindowAlignmentAndStrictSupplyDemandCheck() {
        StatisticalForecastService sfs = new StatisticalForecastService();
        Crop onion = new Crop("Onion", "कांदा", "प्याज", "Vegetable", 120);
        Market lasalgaon = new Market("APMC Lasalgaon", "Nashik", "Maharashtra", "MH-LSG");
        lasalgaon.setId(5L);

        List<MarketPrice> rows = new ArrayList<>();
        LocalDate start = LocalDate.now().minusDays(200);
        for (int i = 0; i <= 200; i++) {
            MarketPrice mp = new MarketPrice();
            mp.setCrop(onion);
            mp.setMarket(lasalgaon);
            mp.setPriceDate(start.plusDays(i));
            mp.setModalPrice(1800.0 + (i * 4.0));
            mp.setMinPrice(1600.0);
            mp.setMaxPrice(2700.0);
            // Arrival intentionally omitted (null) -> Supply/Demand MUST remain insufficient/unavailable
            mp.setArrivalQuintals(null);
            mp.setDataSource("TEST_VERIFIED_FIXTURE");
            rows.add(mp);
        }

        LocalDate sowDate = LocalDate.now().plusDays(10);
        MarketAnalysisDto res = sfs.analyzeForHarvestWindow(
                "Onion", "Nashik", null, sowDate, 120, null, rows, null);

        assertEquals(sowDate.plusDays(120), res.getHarvestDateEstimated());
        assertEquals(sowDate.plusDays(120).getMonthValue(), res.getHarvestMonth());
        assertEquals("INCREASING", res.getPriceStatusCode());
        assertEquals("INSUFFICIENT_DATA", res.getSupplyStatusCode());
        assertEquals("HIGH", res.getDemandStatusCode());
        assertTrue(Boolean.TRUE.equals(res.getDemandIsEstimated()));
    }

    @Test
    void canonicalMaharashtraGeoCatalogSupportsAll36DistrictsAndAliases() {
        assertEquals(36, MaharashtraGeoCatalog.getDistrictCount());
        assertEquals("Osmanabad", MaharashtraGeoCatalog.normalizeDistrict("Dharashiv(Usmanabad)"));
        assertEquals("Osmanabad", MaharashtraGeoCatalog.normalizeDistrict("Murum"));
        assertEquals("Solapur", MaharashtraGeoCatalog.normalizeDistrict("Sholapur"));
        assertEquals("Jalna", MaharashtraGeoCatalog.normalizeDistrict("Jalana"));
        assertEquals("Gondia", MaharashtraGeoCatalog.normalizeDistrict("Gondiya"));
        assertEquals("Washim", MaharashtraGeoCatalog.normalizeDistrict("Vashim"));
        assertEquals("Aurangabad", MaharashtraGeoCatalog.normalizeDistrict("Chhatrapati Sambhajinagar"));
        assertEquals("Ahmednagar", MaharashtraGeoCatalog.normalizeDistrict("Ahilyanagar"));
        assertTrue(MaharashtraGeoCatalog.findDistrict("Pune").talukas.contains("Baramati"));
    }
}

