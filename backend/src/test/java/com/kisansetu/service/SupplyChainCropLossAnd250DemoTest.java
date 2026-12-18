package com.kisansetu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kisansetu.entity.*;
import com.kisansetu.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.*;
import java.util.List;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:sc_cl_250_test;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "kisansetu.admin.username=sccladmin",
        "kisansetu.admin.password=ScClAdmin@2026",
        "kisansetu.market.sync.startup-enabled=false",
        "kisansetu.market.sync.enabled=false",
        "kisansetu.crop-loss.upload-dir=target/test-crop-loss-evidence"
})
@AutoConfigureMockMvc
class SupplyChainCropLossAnd250DemoTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private FarmerPreviousCropRepository previousCropRepository;

    @Autowired
    private DemoFarmerSeederService demoFarmerSeederService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockBean
    private HistoricalDataWarehouseService historicalDataWarehouseService;

    @MockBean
    private AgmarknetCsvImportService agmarknetCsvImportService;

    @MockBean
    private DataGovMarketSyncService dataGovMarketSyncService;

    private String loginUser(String url, String username, String password) throws Exception {
        String body = objectMapper.writeValueAsString(new HashMap<String, String>() {{
            put("username", username);
            put("password", password);
        }});
        MvcResult res = mockMvc.perform(post(url)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        JsonNode root = objectMapper.readTree(res.getResponse().getContentAsString());
        return root.get("token").asText();
    }

    private byte[] makePngBytes() throws Exception {
        BufferedImage img = new BufferedImage(12, 12, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.GREEN);
        g.fillRect(0, 0, 12, 12);
        g.dispose();
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", bos);
        return bos.toByteArray();
    }

    @Test
    void demo550FarmersAreUniqueIdempotentAndCanAuthenticate() throws Exception {
        Set<String> uniqueNames = new HashSet<>();
        long demoUserCount = 0;
        long demoCurrentCropCount = 0;
        long demoPreviousCropCount = 0;
        Map<String, Integer> batch3CropFarmerCounts = new LinkedHashMap<>();

        for (int i = 1; i <= 550; i++) {
            String uname = String.format("farmer%03d", i);
            User u = userRepository.findByUsername(uname)
                    .orElseThrow(() -> new AssertionError("Missing seeded demo user: " + uname));
            assertTrue(Boolean.TRUE.equals(u.getIsDemo()), "Demo flag must be true for " + uname);
            assertNotNull(u.getPassword(), "Password hash must exist for " + uname);
            if (i <= 3 || i == 150 || i == 151 || i == 250 || i == 251 || i == 400 || i == 550) {
                assertTrue(passwordEncoder.matches("farmer123", u.getPassword()), "Password mismatch for " + uname);
            }
            String cleanName = u.getFullName().trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
            assertFalse(cleanName.contains("ramesh"), "Name must not contain 'ramesh': " + u.getFullName());
            assertTrue(uniqueNames.add(cleanName), "Duplicate fullName detected: " + u.getFullName());
            demoUserCount++;

            Farmer f = farmerRepository.findByUserId(u.getId()).orElseThrow(AssertionError::new);
            List<FarmerCurrentCrop> cur = currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(f.getId());
            List<FarmerPreviousCrop> prev = previousCropRepository.findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(f.getId());
            assertEquals(2, cur.size(), "Expected exactly 2 current crops for " + uname);
            assertTrue(prev.size() == 3 || prev.size() == 4, "Expected 3 or 4 previous crops for " + uname);
            demoCurrentCropCount += cur.size();
            demoPreviousCropCount += prev.size();

            if (i >= 251) {
                for (FarmerCurrentCrop c : cur) {
                    batch3CropFarmerCounts.put(c.getCropName(), batch3CropFarmerCounts.getOrDefault(c.getCropName(), 0) + 1);
                }
            }
        }

        assertEquals(550L, demoUserCount);
        assertEquals(550, uniqueNames.size());
        assertEquals(1100L, demoCurrentCropCount);
        assertTrue(demoPreviousCropCount >= 1900L);

        // Verify ALL 15 specified crops appear repeatedly across farmer251..farmer550
        List<String> expected15 = Arrays.asList("Onion", "Soybean", "Cotton", "Tomato", "Sugarcane",
                "Wheat", "Rice", "Maize", "Gram", "Tur / Arhar", "Groundnut", "Jowar", "Bajra", "Potato", "Chili");
        for (String ec : expected15) {
            int cnt = batch3CropFarmerCounts.getOrDefault(ec, 0);
            assertTrue(cnt >= 20, "Expected repeated farmers for crop " + ec + " across farmer251..550, found " + cnt);
        }

        // Idempotent re-run must not duplicate accounts or crops
        demoFarmerSeederService.seedDemoFarmersIfNeeded();
        Farmer f550 = farmerRepository.findByUserId(userRepository.findByUsername("farmer550").get().getId()).get();
        assertEquals(2, currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(f550.getId()).size());

        // Login works via real auth endpoint for farmer151, farmer251 & farmer550
        String tok151 = loginUser("/api/v1/auth/login", "farmer151", "farmer123");
        String tok251 = loginUser("/api/v1/auth/login", "farmer251", "farmer123");
        String tok550 = loginUser("/api/v1/auth/login", "farmer550", "farmer123");
        assertNotNull(tok151);
        assertNotNull(tok251);
        assertNotNull(tok550);

        // Verify Farmer 251 sees only their own 2 current crops via Supply Chain & Crop Stats distinct counting works
        mockMvc.perform(get("/api/v1/supply-chain/my-current-crops")
                        .header("Authorization", "Bearer " + tok251))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentCrops", hasSize(2)))
                .andExpect(jsonPath("$.currentCrops[0].cropName", anyOf(equalTo("Onion"), equalTo("Soybean"))));

        mockMvc.perform(get("/api/v1/farmer/crop-statistics?crop=Onion&includeDemo=true")
                        .header("Authorization", "Bearer " + tok251))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmersGrowingCount", greaterThanOrEqualTo(60)));
    }

    @Test
    void supplyChainConnectsOnlyActiveGrowingCropsAndExcludesPlanned() throws Exception {
        String farmerToken = loginUser("/api/v1/auth/login", "farmer", "password123");
        String adminToken = loginUser("/api/v1/auth/admin/login", "sccladmin", "ScClAdmin@2026");

        // Add one active GROWING crop and one PLANNED crop
        String activePayload = "{\"cropName\":\"Onion\",\"variety\":\"Bhima Super\",\"cultivatedArea\":2.5,"
                + "\"areaUnit\":\"ACRE\",\"district\":\"Pune\",\"cropStatus\":\"GROWING\",\"growthStage\":\"GROWING\","
                + "\"sowingDate\":\"" + LocalDate.now().minusDays(25) + "\"}";
        MvcResult addRes = mockMvc.perform(post("/api/v1/farmer/crops/current")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(activePayload))
                .andExpect(status().isOk())
                .andReturn();
        Long activeCropId = objectMapper.readTree(addRes.getResponse().getContentAsString()).get("id").asLong();

        String plannedPayload = "{\"cropName\":\"Wheat\",\"variety\":\"Lokwan\",\"cultivatedArea\":1.5,"
                + "\"areaUnit\":\"ACRE\",\"district\":\"Pune\",\"cropStatus\":\"PLANNED\",\"growthStage\":\"PLANNED\"}";
        mockMvc.perform(post("/api/v1/farmer/crops/current")
                        .header("Authorization", "Bearer " + farmerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(plannedPayload))
                .andExpect(status().isOk());

        // Supply Chain must return GROWING Onion and exclude PLANNED Wheat
        MvcResult listRes = mockMvc.perform(get("/api/v1/supply-chain/my-current-crops")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentCrops[*].cropName", hasItem("Onion")))
                .andExpect(jsonPath("$.currentCrops[*].cropName", not(hasItem("Wheat"))))
                .andExpect(jsonPath("$.excludedCounts.plannedExcluded", greaterThanOrEqualTo(1)))
                .andReturn();
        assertNotNull(listRes.getResponse().getContentAsString());

        // Overview + modular endpoints succeed with transparent price-derived demand label
        mockMvc.perform(get("/api/v1/supply-chain/crop/" + activeCropId + "/overview")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.selectedFromFarmerCrop").value(true))
                .andExpect(jsonPath("$.cropInfo.cropName").value("Onion"))
                .andExpect(jsonPath("$.demandAnalysis.demandIsEstimated").value(true))
                .andExpect(jsonPath("$.demandAnalysis.demandSignalType").value("PRICE_DERIVED_DEMAND_SIGNAL"))
                .andExpect(jsonPath("$.supplyAnalysis.desHistoricalProduction").exists())
                .andExpect(jsonPath("$.supplyAnalysis.mandiArrivals").exists())
                .andExpect(jsonPath("$.supplyAnalysis.communityCultivation").exists());

        mockMvc.perform(get("/api/v1/supply-chain/crop/" + activeCropId + "/price-trend")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/supply-chain/crop/" + activeCropId + "/demand-analysis")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/supply-chain/crop/" + activeCropId + "/supply-analysis")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/v1/supply-chain/crop/" + activeCropId + "/district-analysis")
                        .header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isOk());

        // Role security: Admin cannot invoke farmer supply chain endpoint
        mockMvc.perform(get("/api/v1/supply-chain/my-current-crops")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void fullCropLossAdminReviewAndSchemeRecommendationWorkflow() throws Exception {
        String farmerAToken = loginUser("/api/v1/auth/login", "farmer", "password123");
        String farmerBToken = loginUser("/api/v1/auth/login", "farmer151", "farmer123");
        String adminToken = loginUser("/api/v1/auth/admin/login", "sccladmin", "ScClAdmin@2026");

        String appJson = "{\"farmerName\":\"Ramesh Patil\",\"mobile\":\"9876543210\","
                + "\"district\":\"Pune\",\"taluka\":\"Haveli\",\"village\":\"Manchar\","
                + "\"cropName\":\"Onion\",\"cropVariety\":\"Bhima Super\",\"totalCropArea\":4.0,\"landUnit\":\"ACRE\","
                + "\"affectedArea\":2.5,\"calamityDate\":\"2026-10-12\",\"cropStage\":\"Flowering\","
                + "\"causeOfLoss\":\"Hailstorm\",\"lossPercentage\":65,\"lossDescription\":\"Severe hailstorm damaged bulbs\"}";

        MockMultipartFile appPart = new MockMultipartFile("application", "", MediaType.APPLICATION_JSON_VALUE, appJson.getBytes("UTF-8"));
        MockMultipartFile photoPart = new MockMultipartFile("damagePhotos", "damage.png", MediaType.IMAGE_PNG_VALUE, makePngBytes());

        MvcResult submitRes = mockMvc.perform(multipart("/api/v1/crop-loss/apply-multipart")
                        .file(appPart)
                        .file(photoPart)
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.referenceNo", startsWith("KS-CLM-")))
                .andExpect(jsonPath("$.status").value("SUBMITTED"))
                .andExpect(jsonPath("$.attachments", hasSize(1)))
                .andReturn();

        JsonNode created = objectMapper.readTree(submitRes.getResponse().getContentAsString());
        long appId = created.get("id").asLong();
        long attId = created.get("attachments").get(0).get("id").asLong();

        // Ownership guard: Farmer B cannot read Farmer A's claim or attachment
        mockMvc.perform(get("/api/v1/crop-loss/my-applications/" + appId)
                        .header("Authorization", "Bearer " + farmerBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/v1/crop-loss/my-applications/" + appId + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + farmerBToken))
                .andExpect(status().isNotFound());

        // Role guard: Farmer cannot hit Admin crop-loss API
        mockMvc.perform(get("/api/v1/admin/crop-loss")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isForbidden());

        // Admin views application & downloads protected image
        mockMvc.perform(get("/api/v1/admin/crop-loss?search=KS-CLM-")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(appId));

        mockMvc.perform(get("/api/v1/admin/crop-loss/" + appId + "/attachments/" + attId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.IMAGE_PNG));

        // Admin requests additional info
        String reviewBody = "{\"status\":\"ADDITIONAL_INFO_REQUIRED\",\"adminRemarks\":\"Initial photo blurred\",\"additionalInfoRequested\":\"Please clarify sowing date\"}";
        mockMvc.perform(patch("/api/v1/admin/crop-loss/" + appId + "/review")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reviewBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ADDITIONAL_INFO_REQUIRED"));

        // Farmer responds with clarification
        mockMvc.perform(post("/api/v1/crop-loss/my-applications/" + appId + "/respond")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Sown on 15 Aug, uploading clear survey photo tomorrow\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UNDER_REVIEW"))
                .andExpect(jsonPath("$.farmerAdditionalInfo", containsString("Sown on 15 Aug")));

        // Admin recommends verified government scheme (SDRF relief preset)
        String recBody = "{\"customSchemeKey\":\"MAHA_SDRF_RELIEF\",\"adminNote\":\"Verify panchnama with Talathi\",\"markRecommendedStatus\":true}";
        mockMvc.perform(post("/api/v1/admin/crop-loss/" + appId + "/recommend-scheme")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECOMMENDED_SCHEME"))
                .andExpect(jsonPath("$.schemeRecommendations", hasSize(1)))
                .andExpect(jsonPath("$.statusHistory", hasSize(4)));

        // Farmer receives notifications & sees scheme recommendation on my-applications
        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications[*].type", hasItem("CROP_LOSS_SCHEME_RECOMMENDED")));
    }

    @Test
    void adminPortalUpgradeDashboardFarmersCropStatsSupplyChainAndRegistrationNotifs() throws Exception {
        String adminToken = loginUser("/api/v1/auth/admin/login", "sccladmin", "ScClAdmin@2026");

        // 1. Register a brand-new genuine farmer & confirm Admin receives notification
        String regBody = "{\"username\":\"newgenuine1\",\"password\":\"pass1234\",\"fullName\":\"Kiran Deshmane\","
                + "\"mobile\":\"9111222333\",\"district\":\"Satara\",\"taluka\":\"Karad\",\"village\":\"Karad\"}";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(regBody))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.notifications[*].type", hasItem("NEW_FARMER_REGISTERED")));

        // 2. Dashboard KPIs & charts (ALL, GENUINE, DEMO separation)
        mockMvc.perform(get("/api/v1/admin/dashboard?accountScope=ALL")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFarmers", greaterThanOrEqualTo(551)))
                .andExpect(jsonPath("$.demoFarmersCount").value(550))
                .andExpect(jsonPath("$.farmersCurrentlyGrowingCrops", greaterThanOrEqualTo(550)))
                .andExpect(jsonPath("$.totalCurrentCropRecords", greaterThanOrEqualTo(1100)))
                .andExpect(jsonPath("$.cropCultivationStats").isArray())
                .andExpect(jsonPath("$.currentCropDistribution").isArray())
                .andExpect(jsonPath("$.previousCropDistribution").isArray());

        mockMvc.perform(get("/api/v1/admin/dashboard?accountScope=GENUINE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demoFarmersCount").value(0));

        // 3. Paginated Farmer Management with Crop + AccountType filters & zero password exposure
        mockMvc.perform(get("/api/v1/admin/farmers?crop=Onion&accountType=DEMO&page=0&size=12")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(60)))
                .andExpect(jsonPath("$.content[0].isDemo").value(true))
                .andExpect(jsonPath("$.content[0].password").doesNotExist());

        // 4. Admin Crop Statistics (distinct farmer counting & growth stages)
        mockMvc.perform(get("/api/v1/admin/crop-statistics?crop=Onion&accountScope=ALL")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.distinctFarmersGrowing", greaterThanOrEqualTo(60)))
                .andExpect(jsonPath("$.districtWiseCultivation").isArray())
                .andExpect(jsonPath("$.growthStageDistribution").isArray());

        // 5. Admin Supply Chain Monitoring (GENUINE default scope vs ALL)
        mockMvc.perform(get("/api/v1/admin/supply-chain/overview?crop=Onion&district=Pune&accountScope=GENUINE")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accountScope").value("GENUINE"))
                .andExpect(jsonPath("$.farmerCultivation").exists())
                .andExpect(jsonPath("$.demandSignalDisclaimer", containsString("not prove buyer demand")));
    }
}
