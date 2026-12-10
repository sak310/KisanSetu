package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class HistoricalDataWarehouseServiceTest {

    @Autowired
    private HistoricalDataWarehouseService warehouseService;

    @Autowired
    private CropMasterRepository cropMasterRepository;

    @Autowired
    private MarketService marketService;

    @Autowired
    private DataImportLogRepository dataImportLogRepository;

    @Test
    void ingests5YrAnd2026WithoutDuplicatesAndDetectsMissingArrivals() throws Exception {
        StringBuilder csv = new StringBuilder();
        csv.append("State,District,Market,Commodity,Commodity_Code,Variety,Grade,Arrival_Date,Min_Price,Max_Price,Modal_Price\n");
        String[] dates = {
                "10/01/2021", "10/06/2021", "10/11/2021",
                "10/01/2022", "10/06/2022", "10/11/2022",
                "10/01/2023", "10/06/2023", "10/11/2023",
                "10/01/2024", "10/06/2024", "10/11/2024",
                "10/01/2025", "10/06/2025", "10/11/2025",
                "10/01/2026", "10/06/2026", "05/12/2026"
        };
        double price = 1900;
        for (int i = 0; i < dates.length; i++) {
            price += (i % 3 == 0 ? 120 : 40);
            csv.append(String.format("Maharashtra,Satara,APMC Karad,Pomegranate,99,Bhagwa,FAQ,%s,%.1f,%.1f,%.1f\n",
                    dates[i], price - 200, price + 200, price));
        }
        // Duplicate last row intentionally
        csv.append("Maharashtra,Satara,APMC Karad,Pomegranate,99,Bhagwa,FAQ,05/12/2026,2500,2900,2700\n");

        ByteArrayInputStream bais = new ByteArrayInputStream(csv.toString().getBytes(StandardCharsets.UTF_8));
        HistoricalDataWarehouseService.WarehouseImportStats stats =
                warehouseService.ingestMandiStream(bais, "test_pomegranate.csv", "TEST_AGMARKNET");

        assertEquals(18, stats.importedPrices);
        assertEquals(1, stats.skippedDuplicates);
        assertEquals(0, stats.importedArrivals); // No arrivals column -> 0 arrival rows, never fabricated!
        assertTrue(cropMasterRepository.findByStandardizedNameIgnoreCase("Pomegranate").isPresent());
        assertFalse(dataImportLogRepository.findTop50ByOrderByImportedAtDesc().isEmpty());

        MarketAnalysisDto analysis = marketService.analyzeCropMarket("Pomegranate", "Satara", 3);
        assertTrue(analysis.isDataAvailable());
        assertFalse(Boolean.TRUE.equals(analysis.getSupplyForecastAvailable()));
        assertEquals("INSUFFICIENT_DATA", analysis.getSupplyStatusCode());
        assertTrue(analysis.getYearSummaries() != null && analysis.getYearSummaries().size() >= 6);
        assertTrue(Boolean.TRUE.equals(analysis.getEvaluationAvailable()));
        assertNotNull(analysis.getEvaluationMae());
        assertNotNull(analysis.getEvaluationRmse());
    }

    @Test
    void ingestsDesProductionRecordsAndComputesYieldPerHectare() throws Exception {
        String desCsv = "State_Name,District_Name,Crop_Year,Season,Crop,Area,Production\n" +
                "Maharashtra,KOLHAPUR,2022-23,Whole Year,Jowar,52000,78000\n";
        ByteArrayInputStream bais = new ByteArrayInputStream(desCsv.getBytes(StandardCharsets.UTF_8));
        HistoricalDataWarehouseService.WarehouseImportStats stats =
                warehouseService.ingestProductionStream(bais, "test_des.csv", "TEST_DES");

        assertEquals(1, stats.importedProduction);
        assertFalse(marketService.getDistrictProduction("Kolhapur", "Jowar").isEmpty());
        assertEquals(1500.0, marketService.getDistrictProduction("Kolhapur", "Jowar").get(0).getYieldPerHectare(), 0.1);
    }
}

