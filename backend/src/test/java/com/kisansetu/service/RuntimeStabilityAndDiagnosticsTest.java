package com.kisansetu.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.repository.MarketSyncStatusRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "kisansetu.admin.username=diagadmin",
        "kisansetu.admin.password=DiagAdminTest@2026",
        "kisansetu.market.sync.startup-enabled=false",
        "kisansetu.market.sync.enabled=false"
})
@AutoConfigureMockMvc
class RuntimeStabilityAndDiagnosticsTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private HistoricalDataWarehouseService historicalDataWarehouseService;

    @MockBean
    private AgmarknetCsvImportService agmarknetCsvImportService;

    @MockBean
    private DataGovMarketSyncService dataGovMarketSyncService;

    @Test
    void securesActuatorAndRuntimeDiagnosticsWhileKeepingHealthPublic() throws Exception {
        mockMvc.perform(get("/api/v1/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.databaseStatus").value("UP"))
                .andExpect(jsonPath("$.connectionPool.poolName").value("HikariPool-KisanSetu"))
                .andExpect(jsonPath("$.connectionPool.maximumPoolSize").value(20));

        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));

        mockMvc.perform(get("/actuator/metrics")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/admin/diagnostics/runtime")).andExpect(status().isUnauthorized());

        MvcResult adminRes = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"diagadmin\",\"password\":\"DiagAdminTest@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String adminJwt = objectMapper.readTree(adminRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/v1/admin/diagnostics/runtime")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.databaseStatus").value("UP"))
                .andExpect(jsonPath("$.connectionPool.activeConnections").isNumber())
                .andExpect(jsonPath("$.connectionPool.idleConnections").isNumber())
                .andExpect(jsonPath("$.connectionPool.pendingConnections").isNumber())
                .andExpect(jsonPath("$.heapMaxMb").isNumber());

        mockMvc.perform(get("/actuator/metrics")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.names").isArray());

        mockMvc.perform(get("/api/v1/locations/districts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalDistricts").value(36));
    }

    @Test
    void analysisCacheRemainsBoundedWithoutOomGrowth() {
        assertTrue(MarketService.getAnalysisCacheSize() <= 48);
    }
}
