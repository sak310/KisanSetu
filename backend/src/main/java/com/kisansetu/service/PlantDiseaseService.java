package com.kisansetu.service;

import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.FarmerCropAlert;
import com.kisansetu.entity.FarmerCurrentCrop;
import com.kisansetu.entity.FarmerDiseaseAnalysis;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.FarmerCropAlertRepository;
import com.kisansetu.repository.FarmerCurrentCropRepository;
import com.kisansetu.repository.FarmerDiseaseAnalysisRepository;
import com.kisansetu.repository.FarmerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.*;
import java.time.LocalDate;
import java.util.*;

@Service
public class PlantDiseaseService {

    private static final long MAX_BYTES = 8L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXT = new HashSet<>(Arrays.asList("jpg", "jpeg", "png"));

    @Value("${kisansetu.disease.upload-dir:uploads/disease-images}")
    private String uploadDir;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private FarmerDiseaseAnalysisRepository diseaseAnalysisRepository;

    @Autowired
    private FarmerCropAlertRepository cropAlertRepository;

    @Autowired
    private PythonMlClientService pythonMlClientService;

    private Farmer requireFarmer(Long userId) {
        return farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
    }

    @Transactional
    public Map<String, Object> analyzeUploadedImage(
            Long userId,
            MultipartFile file,
            Long currentCropId,
            String selectedCrop) {
        Farmer farmer = requireFarmer(userId);
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please upload a JPG, JPEG, or PNG plant image.");
        }
        if (file.getSize() > MAX_BYTES) {
            throw new BadRequestException("Uploaded image exceeds maximum allowed size of 8 MB.");
        }

        String origName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "crop-photo.jpg";
        String ext = extractSafeExtension(origName, file.getContentType());
        if (!ALLOWED_EXT.contains(ext)) {
            throw new BadRequestException("Unsupported file format. Only JPG, JPEG, and PNG images are supported.");
        }

        byte[] bytes;
        try {
            bytes = file.getBytes();
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(bytes));
            if (img == null || img.getWidth() < 48 || img.getHeight() < 48) {
                throw new BadRequestException("Image could not be read or resolution is too small (<48px). Please upload a clearer photo.");
            }
        } catch (BadRequestException bre) {
            throw bre;
        } catch (IOException ioe) {
            throw new BadRequestException("Unable to read uploaded image file.");
        }

        String resolvedCrop = (selectedCrop != null && !selectedCrop.trim().isEmpty())
                ? CropTaxonomyCatalog.standardizeCropName(selectedCrop.trim()) : null;
        if (currentCropId != null) {
            FarmerCurrentCrop cc = currentCropRepository.findByIdAndFarmerId(currentCropId, farmer.getId())
                    .orElseThrow(() -> new BadRequestException("Selected crop does not belong to authenticated farmer."));
            if (resolvedCrop == null) {
                resolvedCrop = cc.getCropName();
            }
        }

        // Save image inside farmer-scoped private directory (never directly web-served)
        Path farmerDir = Paths.get(uploadDir, String.valueOf(farmer.getId())).toAbsolutePath().normalize();
        String safeFile = UUID.randomUUID() + "." + ext;
        Path destPath = farmerDir.resolve(safeFile);
        try {
            Files.createDirectories(farmerDir);
            Files.write(destPath, bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new RuntimeException("Failed saving uploaded image securely: " + e.getMessage());
        }

        // Call Python PyTorch CNN inference
        Map<String, Object> mlResp = pythonMlClientService.predictPlantDisease(bytes, safeFile, resolvedCrop);
        boolean mlAvailable = Boolean.TRUE.equals(mlResp.get("available"));
        boolean reliable = Boolean.TRUE.equals(mlResp.get("reliable"));
        String classKey = mlResp.get("classKey") != null ? String.valueOf(mlResp.get("classKey")) : "UNKNOWN";
        String identifiedCrop = mlResp.get("identifiedCrop") != null
                ? String.valueOf(mlResp.get("identifiedCrop"))
                : (resolvedCrop != null ? resolvedCrop : "Unknown");
        Double confPct = mlResp.get("confidencePct") instanceof Number
                ? ((Number) mlResp.get("confidencePct")).doubleValue() : null;
        boolean isHealthy = Boolean.TRUE.equals(mlResp.get("isHealthy"));
        String arch = mlResp.get("architecture") != null ? String.valueOf(mlResp.get("architecture")) : "Unavailable";

        PlantDiseaseKnowledgeBase.DiseaseInfo kb = reliable ? PlantDiseaseKnowledgeBase.lookup(classKey) : null;

        String predictedLabel;
        String precautionsSummary;
        if (!mlAvailable) {
            predictedLabel = "ML Service Unavailable";
            precautionsSummary = String.valueOf(mlResp.getOrDefault("reason", "Plant disease ML service is currently offline."));
        } else if (!reliable || kb == null) {
            predictedLabel = "Unable to identify the disease reliably. Please upload a clearer image or consult an agricultural expert.";
            precautionsSummary = mlResp.get("reason") != null
                    ? String.valueOf(mlResp.get("reason"))
                    : "Low confidence or unsupported crop class; upload a bright, close-up single-leaf photograph or consult local KVK.";
        } else {
            predictedLabel = kb.nameEn;
            precautionsSummary = kb.preventiveMeasuresEn + " | " + kb.treatmentGuidanceEn;
        }

        FarmerDiseaseAnalysis saved = new FarmerDiseaseAnalysis();
        saved.setFarmer(farmer);
        saved.setCurrentCropId(currentCropId);
        saved.setSelectedCrop(resolvedCrop);
        saved.setIdentifiedCrop(identifiedCrop);
        saved.setPredictedDisease(predictedLabel);
        saved.setDiseaseKey(reliable ? classKey : "UNRELIABLE");
        saved.setConfidencePct(confPct);
        saved.setIsHealthy(reliable && isHealthy);
        saved.setReliable(reliable && kb != null);
        saved.setModelArchitecture(arch);
        saved.setImagePath(destPath.toString());
        saved.setOriginalFilename(origName);
        saved.setPrecautionsSummary(precautionsSummary);
        saved = diseaseAnalysisRepository.save(saved);

        if (reliable && kb != null && !isHealthy) {
            FarmerCropAlert alert = new FarmerCropAlert();
            alert.setFarmer(farmer);
            alert.setCurrentCropId(currentCropId);
            alert.setCropName(identifiedCrop);
            alert.setAlertType("DISEASE");
            alert.setSeverity("HIGH");
            alert.setTitleEn("Disease Detected: " + kb.nameEn);
            alert.setTitleMr("रोग आढळला: " + kb.nameMr);
            alert.setTitleHi("रोग पहचाना गया: " + kb.nameHi);
            alert.setReasonEn(String.format(Locale.US, "ML (%s, %.1f%% confidence): %s. Review precautions & consult KVK if spreading.", arch, confPct != null ? confPct : 0.0, kb.preventiveMeasuresEn));
            alert.setReasonMr(String.format(Locale.US, "ML (%s, %.1f%% विश्वासार्हता): %s", arch, confPct != null ? confPct : 0.0, kb.preventiveMeasuresMr));
            alert.setReasonHi(String.format(Locale.US, "ML (%s, %.1f%% विश्वास): %s", arch, confPct != null ? confPct : 0.0, kb.preventiveMeasuresHi));
            alert.setAlertDate(LocalDate.now());
            alert.setResolved(false);
            cropAlertRepository.save(alert);
        }

        return buildRichResult(saved, kb, mlResp);
    }

    @Transactional(readOnly = true)
    public List<Map<String, Object>> getDiseaseHistory(Long userId) {
        Farmer farmer = requireFarmer(userId);
        List<FarmerDiseaseAnalysis> list = diseaseAnalysisRepository.findByFarmerIdOrderByAnalysisDateDesc(farmer.getId());
        List<Map<String, Object>> out = new ArrayList<>();
        for (FarmerDiseaseAnalysis a : list) {
            PlantDiseaseKnowledgeBase.DiseaseInfo kb = Boolean.TRUE.equals(a.getReliable())
                    ? PlantDiseaseKnowledgeBase.lookup(a.getDiseaseKey()) : null;
            out.add(buildRichResult(a, kb, Collections.emptyMap()));
        }
        return out;
    }

    @Transactional
    public FarmerDiseaseAnalysis saveFeedback(Long userId, Long analysisId, String feedback) {
        Farmer farmer = requireFarmer(userId);
        FarmerDiseaseAnalysis a = diseaseAnalysisRepository.findByIdAndFarmerId(analysisId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("DiseaseAnalysis", "id", analysisId));
        a.setFarmerFeedback(feedback != null ? feedback.trim() : null);
        return diseaseAnalysisRepository.save(a);
    }

    @Transactional(readOnly = true)
    public ProtectedImagePayload getProtectedImage(Long userId, Long analysisId) {
        Farmer farmer = requireFarmer(userId);
        return getProtectedImageForFarmerId(farmer.getId(), analysisId);
    }

    @Transactional(readOnly = true)
    public ProtectedImagePayload getProtectedImageForFarmerId(Long farmerId, Long analysisId) {
        FarmerDiseaseAnalysis a = diseaseAnalysisRepository.findByIdAndFarmerId(analysisId, farmerId)
                .orElseThrow(() -> new ResourceNotFoundException("DiseaseAnalysis", "id", analysisId));
        Path p = Paths.get(a.getImagePath()).toAbsolutePath().normalize();
        if (!Files.exists(p) || !Files.isRegularFile(p)) {
            throw new ResourceNotFoundException("DiseaseImage", "id", analysisId);
        }
        try {
            byte[] data = Files.readAllBytes(p);
            String lower = p.getFileName().toString().toLowerCase();
            String mime = lower.endsWith(".png") ? "image/png" : "image/jpeg";
            return new ProtectedImagePayload(data, mime);
        } catch (IOException e) {
            throw new RuntimeException("Could not read protected disease image.");
        }
    }

    public Map<String, Object> getModelMetadataAndMetrics() {
        Map<String, Object> metrics = new LinkedHashMap<>(pythonMlClientService.getDiseaseModelMetrics());
        metrics.put("knowledgeBaseClasses", PlantDiseaseKnowledgeBase.size());
        metrics.put("supportedCrops", PlantDiseaseKnowledgeBase.getSupportedCrops());
        return metrics;
    }

    private Map<String, Object> buildRichResult(
            FarmerDiseaseAnalysis a,
            PlantDiseaseKnowledgeBase.DiseaseInfo kb,
            Map<String, Object> mlResp) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", a.getId());
        m.put("currentCropId", a.getCurrentCropId());
        m.put("selectedCrop", a.getSelectedCrop());
        m.put("identifiedCrop", a.getIdentifiedCrop());
        m.put("predictedDisease", a.getPredictedDisease());
        m.put("diseaseKey", a.getDiseaseKey());
        m.put("confidencePct", a.getConfidencePct());
        m.put("isHealthy", Boolean.TRUE.equals(a.getIsHealthy()));
        m.put("reliable", Boolean.TRUE.equals(a.getReliable()));
        m.put("modelArchitecture", a.getModelArchitecture());
        m.put("imageApiUrl", "/api/v1/farmer/diseases/image/" + a.getId());
        m.put("originalFilename", a.getOriginalFilename());
        m.put("farmerFeedback", a.getFarmerFeedback());
        m.put("analysisDate", a.getAnalysisDate());
        m.put("supportedCrops", PlantDiseaseKnowledgeBase.getSupportedCrops());
        if (mlResp != null && mlResp.containsKey("top3Predictions")) {
            m.put("top3Predictions", mlResp.get("top3Predictions"));
        }
        if (kb != null) {
            m.put("diseaseNameMr", kb.nameMr);
            m.put("diseaseNameHi", kb.nameHi);
            m.put("pathogenType", kb.pathogenType);
            m.put("symptomsEn", kb.symptomsEn);
            m.put("symptomsMr", kb.symptomsMr);
            m.put("symptomsHi", kb.symptomsHi);
            m.put("likelyConditionsEn", kb.contributingConditionsEn);
            m.put("preventiveMeasuresEn", kb.preventiveMeasuresEn);
            m.put("preventiveMeasuresMr", kb.preventiveMeasuresMr);
            m.put("preventiveMeasuresHi", kb.preventiveMeasuresHi);
            m.put("treatmentGuidanceEn", kb.treatmentGuidanceEn);
            m.put("treatmentGuidanceMr", kb.treatmentGuidanceMr);
            m.put("treatmentGuidanceHi", kb.treatmentGuidanceHi);
            m.put("nutrientGuidanceEn", kb.nutrientNoteEn);
            m.put("whenToConsultExpertEn", kb.consultExpertEn);
            m.put("knowledgeSource", kb.sourceCitation);
        } else {
            m.put("fallbackMessageEn", "Unable to identify the disease reliably. Please upload a clearer image or consult an agricultural expert.");
            m.put("fallbackMessageMr", "रोगाची खात्रीशीर ओळख होऊ शकली नाही. कृपया स्पष्ट फोटो अपलोड करा किंवा कृषी तज्ञांचा सल्ला घ्या.");
            m.put("fallbackMessageHi", "रोग की विश्वसनीय पहचान नहीं हो सकी। कृपया स्पष्ट फोटो अपलोड करें या कृषि विशेषज्ञ से सलाह लें।");
            m.put("precautionsSummary", a.getPrecautionsSummary());
        }
        return m;
    }

    private String extractSafeExtension(String origName, String contentType) {
        int dot = origName.lastIndexOf('.');
        String ext = (dot >= 0 && dot < origName.length() - 1) ? origName.substring(dot + 1).toLowerCase() : "";
        if (ALLOWED_EXT.contains(ext)) return ext;
        if ("image/png".equalsIgnoreCase(contentType)) return "png";
        if ("image/jpeg".equalsIgnoreCase(contentType) || "image/jpg".equalsIgnoreCase(contentType)) return "jpg";
        return "";
    }

    public static class ProtectedImagePayload {
        public final byte[] bytes;
        public final String contentType;
        public ProtectedImagePayload(byte[] bytes, String contentType) {
            this.bytes = bytes;
            this.contentType = contentType;
        }
    }
}
