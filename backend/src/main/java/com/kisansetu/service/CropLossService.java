package com.kisansetu.service;

import com.kisansetu.dto.CropLossRequest;
import com.kisansetu.dto.CropLossResponse;
import com.kisansetu.entity.*;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import com.kisansetu.security.UserPrincipal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class CropLossService {

    private static final Logger log = LoggerFactory.getLogger(CropLossService.class);
    private static final long MAX_FILE_BYTES = 5L * 1024L * 1024L;
    private static final Set<String> ALLOWED_EXTENSIONS = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("jpg", "jpeg", "png", "webp", "pdf")
    ));
    private static final Set<String> ALLOWED_STATUSES = Collections.unmodifiableSet(new HashSet<>(
            Arrays.asList("SUBMITTED", "UNDER_REVIEW", "ADDITIONAL_INFO_REQUIRED",
                    "RECOMMENDED_SCHEME", "APPROVED", "REJECTED", "RESOLVED")
    ));

    @Value("${kisansetu.crop-loss.upload-dir:uploads/crop-loss-evidence}")
    private String uploadDir;

    @Autowired
    private CropLossApplicationRepository cropLossApplicationRepository;

    @Autowired
    private CropLossAttachmentRepository attachmentRepository;

    @Autowired
    private CropLossStatusHistoryRepository statusHistoryRepository;

    @Autowired
    private CropLossSchemeRecommendationRepository schemeRecommendationRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired
    private SchemeRepository schemeRepository;

    @Autowired
    private AdminAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private CommunicationService communicationService;

    public static class ProtectedAttachmentPayload {
        public final byte[] bytes;
        public final String contentType;
        public final String filename;

        public ProtectedAttachmentPayload(byte[] bytes, String contentType, String filename) {
            this.bytes = bytes;
            this.contentType = contentType;
            this.filename = filename;
        }
    }

    @Transactional
    public CropLossResponse submitApplication(Long userId, CropLossRequest request) {
        return submitApplicationWithFiles(userId, request, null, null);
    }

    @Transactional
    public CropLossResponse submitApplicationWithFiles(
            Long userId,
            CropLossRequest request,
            MultipartFile[] damagePhotos,
            MultipartFile[] supportingDocuments) {

        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        User farmerUser = farmer.getUser();
        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);

        if (request.getAffectedArea() == null || request.getAffectedArea() <= 0) {
            throw new BadRequestException("Affected area must be greater than zero.");
        }
        if (request.getLossPercentage() == null || request.getLossPercentage() < 1 || request.getLossPercentage() > 100) {
            throw new BadRequestException("Estimated loss percentage must be between 1 and 100.");
        }
        if (request.getTotalCropArea() != null && request.getTotalCropArea() > 0
                && request.getAffectedArea() > request.getTotalCropArea()) {
            throw new BadRequestException("Affected area cannot exceed total crop area.");
        }

        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
        String referenceNo = "KS-CLM-" + LocalDate.now().getYear() + "-" + uniqueSuffix;

        double baseRatePerAcre = 8500.0;
        double estimatedComp = request.getAffectedArea() * baseRatePerAcre * (request.getLossPercentage() / 100.0);

        CropLossApplication app = new CropLossApplication();
        app.setFarmer(farmer);
        app.setReferenceNo(referenceNo);
        app.setFarmerNameSnapshot(hasText(request.getFarmerName()) ? request.getFarmerName().trim()
                : (farmerUser != null ? farmerUser.getFullName() : "Farmer"));
        app.setMobileSnapshot(hasText(request.getMobile()) ? request.getMobile().trim()
                : (farmerUser != null ? farmerUser.getMobile() : null));
        app.setDistrict(hasText(request.getDistrict()) ? request.getDistrict().trim() : farmer.getDistrict());
        app.setTaluka(hasText(request.getTaluka()) ? request.getTaluka().trim() : farmer.getTaluka());
        app.setVillage(hasText(request.getVillage()) ? request.getVillage().trim() : farmer.getVillage());
        app.setCropName(request.getCropName().trim());
        app.setCropVariety(hasText(request.getCropVariety()) ? request.getCropVariety().trim() : null);
        app.setTotalCropArea(request.getTotalCropArea());
        app.setLandUnit(hasText(request.getLandUnit()) ? request.getLandUnit().trim().toUpperCase(Locale.ROOT)
                : (farm != null && hasText(farm.getLandUnit()) ? farm.getLandUnit() : "ACRE"));
        app.setCropStage(hasText(request.getCropStage()) ? request.getCropStage().trim() : null);
        app.setSowingDate(request.getSowingDate());
        app.setCauseOfLoss(request.getCauseOfLoss().trim());
        app.setCalamityDate(request.getCalamityDate());
        app.setAffectedArea(request.getAffectedArea());
        app.setLossPercentage(request.getLossPercentage());
        app.setExpectedCompensation(request.getExpectedCompensation() != null
                ? request.getExpectedCompensation() : Math.round(estimatedComp * 100.0) / 100.0);
        app.setStatus("SUBMITTED");
        app.setPhotoUrl(request.getPhotoUrl());

        String desc = hasText(request.getLossDescription()) ? request.getLossDescription().trim()
                : (hasText(request.getRemarks()) ? request.getRemarks().trim() : "Crop loss reported via KisanSetu Farmer Portal.");
        app.setLossDescription(desc);
        app.setRemarks(hasText(request.getRemarks()) ? request.getRemarks().trim() : desc);

        CropLossApplication saved = cropLossApplicationRepository.save(app);

        storeFiles(saved, damagePhotos, "DAMAGE_PHOTO", userId, "FARMER");
        storeFiles(saved, supportingDocuments, "SUPPORTING_DOCUMENT", userId, "FARMER");

        recordHistory(saved, null, "SUBMITTED", userId,
                farmerUser != null ? farmerUser.getUsername() : "farmer", "FARMER",
                "Application submitted for " + saved.getCropName() + " (" + saved.getCauseOfLoss() + ", "
                        + saved.getLossPercentage() + "% estimated damage).");

        if (communicationService != null) {
            String fName = saved.getFarmerNameSnapshot() != null ? saved.getFarmerNameSnapshot() : "Farmer";
            communicationService.notifyAdmins(
                    "CROP_LOSS_SUBMITTED",
                    "CL_SUBMIT_" + saved.getId(),
                    "New Crop Loss Claim: " + saved.getReferenceNo(),
                    "नवीन पीक नुकसान अर्ज: " + saved.getReferenceNo(),
                    "नया फसल नुकसान आवेदन: " + saved.getReferenceNo(),
                    fName + " (" + safe(saved.getDistrict()) + ") reported " + saved.getLossPercentage()
                            + "% loss in " + saved.getCropName() + " (" + saved.getCauseOfLoss() + ").",
                    fName + " (" + safe(saved.getDistrict()) + ") यांनी " + saved.getCropName()
                            + " पिकाचे " + saved.getLossPercentage() + "% नुकसान नोंदवले.",
                    fName + " (" + safe(saved.getDistrict()) + ") ने " + saved.getCropName()
                            + " में " + saved.getLossPercentage() + "% नुकसान दर्ज किया।",
                    "crop-loss.html?appId=" + saved.getId(),
                    saved.getId()
            );
            if (farmerUser != null) {
                communicationService.createUniqueNotification(
                        farmerUser,
                        "FARMER",
                        "CROP_LOSS_SUBMITTED",
                        "CL_FARMER_ACK_" + saved.getId(),
                        "Crop Loss Application Submitted: " + saved.getReferenceNo(),
                        "पीक नुकसान अर्ज दाखल झाला: " + saved.getReferenceNo(),
                        "फसल नुकसान आवेदन दर्ज हुआ: " + saved.getReferenceNo(),
                        "Your " + saved.getCropName() + " claim is submitted and queued for agricultural verification.",
                        "तुमचा " + saved.getCropName() + " नुकसान अर्ज तपासणीसाठी पाठवला आहे.",
                        "आपका " + saved.getCropName() + " नुकसान आवेदन जांच के लिए भेजा गया है।",
                        "crop-loss-application.html?appId=" + saved.getId(),
                        saved.getId()
                );
            }
        }

        return mapToResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<CropLossResponse> getMyApplications(Long userId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        return cropLossApplicationRepository.findByFarmerIdOrderByCreatedAtDesc(farmer.getId()).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public CropLossResponse getMyApplicationDetail(Long userId, Long applicationId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        CropLossApplication app = cropLossApplicationRepository.findByIdAndFarmerId(applicationId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));
        return mapToResponse(app);
    }

    @Transactional
    public CropLossResponse uploadFarmerAttachments(
            Long userId,
            Long applicationId,
            MultipartFile[] files,
            String attachmentTypeRaw) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        CropLossApplication app = cropLossApplicationRepository.findByIdAndFarmerId(applicationId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));
        String attachmentType = normalizeAttachmentType(attachmentTypeRaw, "FARMER_FOLLOWUP");
        int savedCount = storeFiles(app, files, attachmentType, userId, "FARMER");
        if (savedCount == 0) {
            throw new BadRequestException("Please select at least one valid JPG, PNG, WEBP, or PDF file (max 5 MB).");
        }
        String uname = farmer.getUser() != null ? farmer.getUser().getUsername() : "farmer";
        recordHistory(app, app.getStatus(), app.getStatus(), userId, uname, "FARMER",
                "Farmer uploaded " + savedCount + " follow-up evidence file(s) (" + attachmentType + ").");

        if (communicationService != null) {
            communicationService.notifyAdmins(
                    "CROP_LOSS_FOLLOWUP",
                    "CL_ATT_" + app.getId() + "_" + System.currentTimeMillis(),
                    "Crop Loss Evidence Uploaded: " + app.getReferenceNo(),
                    "पीक नुकसान पुरावा अपलोड: " + app.getReferenceNo(),
                    "फसल नुकसान प्रमाण अपलोड: " + app.getReferenceNo(),
                    "Farmer uploaded additional evidence for " + app.getReferenceNo(),
                    "शेतकऱ्याने " + app.getReferenceNo() + " साठी अतिरिक्त पुरावा अपलोड केला.",
                    "किसान ने " + app.getReferenceNo() + " के लिए अतिरिक्त प्रमाण अपलोड किया।",
                    "crop-loss.html?appId=" + app.getId(),
                    app.getId()
            );
        }
        return mapToResponse(app);
    }

    @Transactional
    public CropLossResponse respondToAdditionalInfoRequest(
            Long userId,
            Long applicationId,
            String messageRaw,
            MultipartFile[] files) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        CropLossApplication app = cropLossApplicationRepository.findByIdAndFarmerId(applicationId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));
        String msg = hasText(messageRaw) ? messageRaw.trim() : "";
        int savedFiles = storeFiles(app, files, "FARMER_FOLLOWUP", userId, "FARMER");
        if (msg.isEmpty() && savedFiles == 0) {
            throw new BadRequestException("Please provide additional details or upload supporting evidence.");
        }

        String prevStatus = app.getStatus();
        if (!msg.isEmpty()) {
            String prevNote = hasText(app.getFarmerAdditionalInfo()) ? (app.getFarmerAdditionalInfo() + "\n---\n") : "";
            app.setFarmerAdditionalInfo(prevNote + msg);
        }
        if ("ADDITIONAL_INFO_REQUIRED".equalsIgnoreCase(prevStatus)) {
            app.setStatus("UNDER_REVIEW");
        }
        cropLossApplicationRepository.save(app);

        String uname = farmer.getUser() != null ? farmer.getUser().getUsername() : "farmer";
        recordHistory(app, prevStatus, app.getStatus(), userId, uname, "FARMER",
                "Farmer submitted requested clarification" + (savedFiles > 0 ? (" with " + savedFiles + " file(s)") : "")
                        + (msg.isEmpty() ? "." : ": " + truncate(msg, 240)));

        if (communicationService != null) {
            communicationService.notifyAdmins(
                    "CROP_LOSS_FOLLOWUP",
                    "CL_RESP_" + app.getId() + "_" + System.currentTimeMillis(),
                    "Farmer Replied to Info Request: " + app.getReferenceNo(),
                    "शेतकऱ्याने अतिरिक्त माहिती दिली: " + app.getReferenceNo(),
                    "किसान ने अतिरिक्त जानकारी दी: " + app.getReferenceNo(),
                    "Clarification submitted for claim " + app.getReferenceNo() + ".",
                    app.getReferenceNo() + " या अर्जासाठी शेतकऱ्याने माहिती पाठवली आहे.",
                    app.getReferenceNo() + " आवेदन के लिए किसान ने जानकारी भेजी है।",
                    "crop-loss.html?appId=" + app.getId(),
                    app.getId()
            );
        }
        return mapToResponse(app);
    }

    @Transactional(readOnly = true)
    public ProtectedAttachmentPayload loadFarmerAttachment(Long userId, Long applicationId, Long attachmentId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        cropLossApplicationRepository.findByIdAndFarmerId(applicationId, farmer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));
        return readProtectedAttachmentBytes(applicationId, attachmentId);
    }

    @Transactional(readOnly = true)
    public ProtectedAttachmentPayload loadAdminAttachment(Long applicationId, Long attachmentId) {
        cropLossApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));
        return readProtectedAttachmentBytes(applicationId, attachmentId);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listApplicationsForAdmin(
            String search,
            String district,
            String crop,
            String status,
            String sortBy,
            String sortDir,
            int page,
            int size) {

        List<CropLossApplication> all = cropLossApplicationRepository.findAllWithFarmerOrderByCreatedAtDesc();

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (String st : ALLOWED_STATUSES) {
            statusCounts.put(st, 0L);
        }
        Set<String> districts = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        Set<String> crops = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);

        for (CropLossApplication a : all) {
            String st = normalizeStatus(a.getStatus(), "SUBMITTED");
            statusCounts.put(st, statusCounts.getOrDefault(st, 0L) + 1L);
            if (hasText(a.getDistrict())) districts.add(a.getDistrict().trim());
            else if (a.getFarmer() != null && hasText(a.getFarmer().getDistrict())) districts.add(a.getFarmer().getDistrict().trim());
            if (hasText(a.getCropName())) crops.add(a.getCropName().trim());
        }

        String q = hasText(search) ? search.trim().toLowerCase(Locale.ROOT) : "";
        String dFilter = hasText(district) && !"ALL".equalsIgnoreCase(district) ? district.trim().toLowerCase(Locale.ROOT) : "";
        String cFilter = hasText(crop) && !"ALL".equalsIgnoreCase(crop) ? crop.trim().toLowerCase(Locale.ROOT) : "";
        String sFilter = hasText(status) && !"ALL".equalsIgnoreCase(status) ? status.trim().toUpperCase(Locale.ROOT) : "";

        List<CropLossApplication> filtered = all.stream().filter(a -> {
            String effDist = hasText(a.getDistrict()) ? a.getDistrict() : (a.getFarmer() != null ? a.getFarmer().getDistrict() : "");
            if (!dFilter.isEmpty() && !effDist.toLowerCase(Locale.ROOT).equals(dFilter)) return false;
            if (!cFilter.isEmpty() && !safe(a.getCropName()).toLowerCase(Locale.ROOT).contains(cFilter)) return false;
            if (!sFilter.isEmpty() && !normalizeStatus(a.getStatus(), "SUBMITTED").equals(sFilter)) return false;
            if (!q.isEmpty()) {
                Farmer f = a.getFarmer();
                User u = f != null ? f.getUser() : null;
                String hay = (safe(a.getReferenceNo()) + " " + safe(a.getFarmerNameSnapshot()) + " "
                        + (u != null ? safe(u.getFullName()) + " " + safe(u.getUsername()) : "") + " "
                        + safe(a.getCropName()) + " " + effDist + " " + safe(a.getCauseOfLoss())).toLowerCase(Locale.ROOT);
                return hay.contains(q);
            }
            return true;
        }).collect(Collectors.toList());

        boolean asc = "asc".equalsIgnoreCase(sortDir);
        Comparator<CropLossApplication> comp;
        if ("lossPercentage".equalsIgnoreCase(sortBy)) {
            comp = Comparator.comparingInt(a -> a.getLossPercentage() != null ? a.getLossPercentage() : 0);
        } else if ("affectedArea".equalsIgnoreCase(sortBy)) {
            comp = Comparator.comparingDouble(a -> a.getAffectedArea() != null ? a.getAffectedArea() : 0.0);
        } else if ("status".equalsIgnoreCase(sortBy)) {
            comp = Comparator.comparing(a -> safe(a.getStatus()));
        } else {
            comp = Comparator.comparing(a -> a.getCreatedAt() != null ? a.getCreatedAt() : LocalDateTime.MIN);
        }
        filtered.sort(asc ? comp : comp.reversed());

        int safePage = Math.max(0, page);
        int safeSize = Math.max(1, Math.min(size, 100));
        int from = Math.min(safePage * safeSize, filtered.size());
        int to = Math.min(from + safeSize, filtered.size());

        List<CropLossResponse> content = filtered.subList(from, to).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", content);
        out.put("totalElements", filtered.size());
        out.put("totalPages", (int) Math.ceil(filtered.size() / (double) safeSize));
        out.put("page", safePage);
        out.put("size", safeSize);
        out.put("summaryCounts", statusCounts);
        out.put("totalAllApplications", all.size());
        out.put("availableDistricts", new ArrayList<>(districts));
        out.put("availableCrops", new ArrayList<>(crops));
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminApplicationDetail(Long applicationId) {
        CropLossApplication app = cropLossApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));
        Farmer farmer = app.getFarmer();
        User u = farmer != null ? farmer.getUser() : null;
        Farm farm = farmer != null ? farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null) : null;
        List<FarmerCurrentCrop> curCrops = farmer != null
                ? currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId())
                : Collections.emptyList();

        Map<String, Object> farmerCtx = new LinkedHashMap<>();
        if (farmer != null) {
            farmerCtx.put("farmerId", farmer.getId());
            farmerCtx.put("username", u != null ? u.getUsername() : null);
            farmerCtx.put("fullName", u != null ? u.getFullName() : app.getFarmerNameSnapshot());
            farmerCtx.put("mobile", u != null ? u.getMobile() : app.getMobileSnapshot());
            farmerCtx.put("state", farmer.getState());
            farmerCtx.put("district", farmer.getDistrict());
            farmerCtx.put("taluka", farmer.getTaluka());
            farmerCtx.put("village", farmer.getVillage());
            farmerCtx.put("accountType", Boolean.TRUE.equals(farmer.getIsDemo()) ? "DEMO" : "GENUINE");
        }
        Map<String, Object> farmCtx = new LinkedHashMap<>();
        if (farm != null) {
            farmCtx.put("farmName", farm.getFarmName());
            farmCtx.put("totalArea", farm.getTotalArea());
            farmCtx.put("landUnit", farm.getLandUnit());
            farmCtx.put("irrigatedArea", farm.getIrrigatedArea());
            farmCtx.put("rainfedArea", farm.getRainfedArea());
            farmCtx.put("soilType", farm.getSoilType());
            farmCtx.put("irrigationType", farm.getIrrigationType());
            farmCtx.put("farmingMethod", farm.getFarmingMethod());
        }

        List<Map<String, Object>> schemeCatalog = buildSelectableSchemeCatalog();

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("application", mapToResponse(app));
        out.put("farmerContext", farmerCtx);
        out.put("farmContext", farmCtx);
        out.put("farmerCurrentCrops", curCrops.stream().map(c -> {
            Map<String, Object> cm = new LinkedHashMap<>();
            cm.put("id", c.getId());
            cm.put("cropName", c.getCropName());
            cm.put("variety", c.getVariety());
            cm.put("cultivatedArea", c.getCultivatedArea());
            cm.put("areaUnit", c.getAreaUnit());
            cm.put("cropStatus", c.getCropStatus());
            cm.put("sowingDate", c.getSowingDate());
            return cm;
        }).collect(Collectors.toList()));
        out.put("availableSchemes", schemeCatalog);
        return out;
    }

    @Transactional
    public CropLossResponse reviewApplicationAsAdmin(
            Long applicationId,
            String statusRaw,
            String adminRemarks,
            String additionalInfoRequested,
            UserPrincipal admin,
            String ipAddress) {

        CropLossApplication app = cropLossApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));

        String prevStatus = normalizeStatus(app.getStatus(), "SUBMITTED");
        String nextStatus = hasText(statusRaw) ? normalizeStrictStatus(statusRaw) : prevStatus;

        if ("ADDITIONAL_INFO_REQUIRED".equals(nextStatus) && !hasText(additionalInfoRequested) && !hasText(adminRemarks)) {
            throw new BadRequestException("Please specify what additional information or documents are required from the farmer.");
        }

        app.setStatus(nextStatus);
        if (hasText(adminRemarks)) {
            app.setAdminRemarks(adminRemarks.trim());
        }
        if (hasText(additionalInfoRequested)) {
            app.setAdditionalInfoRequested(additionalInfoRequested.trim());
        }
        app.setReviewedByAdminId(admin.getId());
        app.setReviewedByAdminUsername(admin.getUsername());
        app.setReviewedAt(LocalDateTime.now());
        CropLossApplication saved = cropLossApplicationRepository.save(app);

        String histNote = "Status updated to " + nextStatus
                + (hasText(adminRemarks) ? " | Remarks: " + truncate(adminRemarks.trim(), 240) : "")
                + (hasText(additionalInfoRequested) ? " | Requested Info: " + truncate(additionalInfoRequested.trim(), 240) : "");
        recordHistory(saved, prevStatus, nextStatus, admin.getId(), admin.getUsername(), "ADMIN", histNote);
        recordAudit(admin, "REVIEW_CROP_LOSS", "CROP_LOSS_APPLICATION", String.valueOf(saved.getId()),
                saved.getReferenceNo() + " -> " + nextStatus, ipAddress);

        if (communicationService != null && saved.getFarmer() != null && saved.getFarmer().getUser() != null) {
            User farmerUser = saved.getFarmer().getUser();
            String msgEn = "Status for " + saved.getReferenceNo() + " (" + saved.getCropName() + ") changed to " + nextStatus
                    + (hasText(additionalInfoRequested) ? ". Info requested: " + truncate(additionalInfoRequested, 160)
                    : (hasText(adminRemarks) ? ". Admin remarks: " + truncate(adminRemarks, 160) : "."));
            String msgMr = saved.getReferenceNo() + " (" + saved.getCropName() + ") अर्जाची स्थिती '" + statusMr(nextStatus) + "' झाली."
                    + (hasText(additionalInfoRequested) ? " मागितलेली माहिती: " + truncate(additionalInfoRequested, 140) : "");
            String msgHi = saved.getReferenceNo() + " (" + saved.getCropName() + ") आवेदन की स्थिति '" + statusHi(nextStatus) + "' हो गई।"
                    + (hasText(additionalInfoRequested) ? " मांगी गई जानकारी: " + truncate(additionalInfoRequested, 140) : "");

            communicationService.createUniqueNotification(
                    farmerUser,
                    "FARMER",
                    "ADDITIONAL_INFO_REQUIRED".equals(nextStatus) ? "CROP_LOSS_INFO_REQUESTED" : "CROP_LOSS_STATUS_UPDATE",
                    "CL_REV_" + saved.getId() + "_" + System.currentTimeMillis(),
                    "Crop Loss Claim Update: " + saved.getReferenceNo(),
                    "पीक नुकसान अर्ज अद्यतन: " + saved.getReferenceNo(),
                    "फसल नुकसान आवेदन अपडेट: " + saved.getReferenceNo(),
                    msgEn, msgMr, msgHi,
                    "crop-loss-application.html?appId=" + saved.getId(),
                    saved.getId()
            );
        }

        return mapToResponse(saved);
    }

    @Transactional
    public CropLossResponse recommendSchemeAsAdmin(
            Long applicationId,
            Long schemeId,
            String customSchemeKey,
            String eligibilityStatusRaw,
            String adminNote,
            String applicationInstructions,
            Boolean markRecommendedStatus,
            UserPrincipal admin,
            String ipAddress) {

        CropLossApplication app = cropLossApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("CropLossApplication", "id", applicationId));

        Scheme matchedScheme = null;
        String title;
        String category;
        String portalUrl;
        String defaultDocs;
        String defaultInstructions;

        if (schemeId != null && schemeId > 0) {
            matchedScheme = schemeRepository.findById(schemeId)
                    .orElseThrow(() -> new ResourceNotFoundException("Scheme", "id", schemeId));
            title = matchedScheme.getTitle();
            category = matchedScheme.getCategory();
            portalUrl = hasText(matchedScheme.getApplicationLink()) ? matchedScheme.getApplicationLink() : "https://pmfby.gov.in";
            defaultDocs = "Aadhaar Card, 7/12 Land Extract (Satbara Utara), Bank Passbook, Crop Sowing Receipt, Geotagged Damage Photos";
            defaultInstructions = "Submit supporting loss claim details at " + portalUrl + " or your nearest Krishi Sahayak / CSC centre.";
        } else if (hasText(customSchemeKey)) {
            VerifiedReliefSchemePreset preset = VERIFIED_PRESETS.get(customSchemeKey.trim().toUpperCase(Locale.ROOT));
            if (preset == null) {
                throw new BadRequestException("Select a valid government scheme from the verified catalog.");
            }
            title = preset.title;
            category = preset.category;
            portalUrl = preset.portalUrl;
            defaultDocs = preset.requiredDocuments;
            defaultInstructions = preset.instructions;
        } else {
            throw new BadRequestException("Please select a government scheme to recommend.");
        }

        // Honest automated pre-check — never guarantee payout
        List<CropLossAttachment> atts = attachmentRepository.findByApplicationIdOrderByCreatedAtAscIdAsc(app.getId());
        String derivedEligibility = hasText(eligibilityStatusRaw)
                ? eligibilityStatusRaw.trim().toUpperCase(Locale.ROOT)
                : assessConservativeEligibility(app, title, atts);
        String eligibilityNote = buildEligibilityNote(app, title, derivedEligibility, atts);

        CropLossSchemeRecommendation rec = new CropLossSchemeRecommendation();
        rec.setApplication(app);
        rec.setScheme(matchedScheme);
        rec.setSchemeTitle(title);
        rec.setSchemeCategory(category);
        rec.setOfficialPortalUrl(portalUrl);
        rec.setEligibilityStatus(derivedEligibility);
        rec.setEligibilityNote(eligibilityNote);
        rec.setApplicationInstructions(hasText(applicationInstructions) ? applicationInstructions.trim() : defaultInstructions);
        rec.setRequiredDocuments(defaultDocs);
        rec.setAdminNote(hasText(adminNote) ? adminNote.trim() : null);
        rec.setRecommendedByAdminId(admin.getId());
        rec.setRecommendedByUsername(admin.getUsername());
        schemeRecommendationRepository.save(rec);

        String prevStatus = normalizeStatus(app.getStatus(), "SUBMITTED");
        if (!Boolean.FALSE.equals(markRecommendedStatus)) {
            if (!"APPROVED".equals(prevStatus) && !"RESOLVED".equals(prevStatus)) {
                app.setStatus("RECOMMENDED_SCHEME");
            }
        }
        if (hasText(adminNote) && !hasText(app.getAdminRemarks())) {
            app.setAdminRemarks(adminNote.trim());
        }
        app.setReviewedByAdminId(admin.getId());
        app.setReviewedByAdminUsername(admin.getUsername());
        app.setReviewedAt(LocalDateTime.now());
        CropLossApplication saved = cropLossApplicationRepository.save(app);

        recordHistory(saved, prevStatus, saved.getStatus(), admin.getId(), admin.getUsername(), "ADMIN",
                "Recommended government scheme: " + title + " (" + derivedEligibility + ")"
                        + (hasText(adminNote) ? " — " + truncate(adminNote.trim(), 200) : ""));
        recordAudit(admin, "RECOMMEND_SCHEME_FOR_LOSS", "CROP_LOSS_APPLICATION", String.valueOf(saved.getId()),
                saved.getReferenceNo() + " -> " + title, ipAddress);

        if (communicationService != null && saved.getFarmer() != null && saved.getFarmer().getUser() != null) {
            User farmerUser = saved.getFarmer().getUser();
            communicationService.createUniqueNotification(
                    farmerUser,
                    "FARMER",
                    "CROP_LOSS_SCHEME_RECOMMENDED",
                    "CL_SCH_" + saved.getId() + "_" + rec.getId(),
                    "Government Scheme Recommended: " + saved.getReferenceNo(),
                    "सरकारी योजना शिफारस: " + saved.getReferenceNo(),
                    "सरकारी योजना की सिफारिश: " + saved.getReferenceNo(),
                    "Admin recommended '" + title + "' for your " + saved.getCropName()
                            + " crop loss claim. Check eligibility & official link.",
                    "अ‍ॅडमिनने तुमच्या " + saved.getCropName() + " नुकसान अर्जासाठी '" + title + "' योजना सुचवली आहे.",
                    "एडमिन ने आपके " + saved.getCropName() + " नुकसान आवेदन के लिए '" + title + "' योजना सुझाई है।",
                    "crop-loss-application.html?appId=" + saved.getId(),
                    saved.getId()
            );
        }

        return mapToResponse(saved);
    }

    private List<Map<String, Object>> buildSelectableSchemeCatalog() {
        List<Map<String, Object>> out = new ArrayList<>();
        List<Scheme> dbSchemes = schemeRepository.findByIsActiveTrue();
        for (Scheme s : dbSchemes) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("schemeId", s.getId());
            m.put("customSchemeKey", null);
            m.put("title", s.getTitle());
            m.put("category", s.getCategory());
            m.put("officialPortalUrl", s.getApplicationLink());
            m.put("benefits", s.getBenefits());
            m.put("eligibility", s.getEligibility());
            out.add(m);
        }
        for (Map.Entry<String, VerifiedReliefSchemePreset> e : VERIFIED_PRESETS.entrySet()) {
            VerifiedReliefSchemePreset p = e.getValue();
            boolean alreadyInDb = dbSchemes.stream().anyMatch(s ->
                    s.getTitle() != null && s.getTitle().toLowerCase(Locale.ROOT).contains(p.matchKeyword));
            if (!alreadyInDb) {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("schemeId", null);
                m.put("customSchemeKey", e.getKey());
                m.put("title", p.title);
                m.put("category", p.category);
                m.put("officialPortalUrl", p.portalUrl);
                m.put("benefits", p.benefits);
                m.put("eligibility", p.eligibilityNote);
                out.add(m);
            }
        }
        return out;
    }

    private String assessConservativeEligibility(CropLossApplication app, String schemeTitle, List<CropLossAttachment> atts) {
        String low = safe(schemeTitle).toLowerCase(Locale.ROOT);
        if (low.contains("pmfby") || low.contains("fasal bima")) {
            return "POTENTIALLY_RELEVANT_VERIFY_ENROLLMENT";
        }
        boolean hasPhotoOrDoc = (atts != null && !atts.isEmpty()) || hasText(app.getPhotoUrl());
        if (app.getLossPercentage() != null && app.getLossPercentage() >= 33 && hasPhotoOrDoc) {
            return "ELIGIBLE_LIKELY_VERIFY_RECORDS";
        }
        return "POTENTIALLY_RELEVANT_VERIFY";
    }

    private String buildEligibilityNote(CropLossApplication app, String title, String status, List<CropLossAttachment> atts) {
        boolean hasEvidence = (atts != null && !atts.isEmpty()) || hasText(app.getPhotoUrl());
        if ("POTENTIALLY_RELEVANT_VERIFY_ENROLLMENT".equals(status)) {
            return "Potentially relevant for " + safe(app.getCauseOfLoss()) + " (" + app.getLossPercentage()
                    + "% reported loss) — active PMFBY seasonal policy enrollment and 72-hour intimation/panchnama verification required by authorities.";
        }
        if ("ELIGIBLE_LIKELY_VERIFY_RECORDS".equals(status)) {
            return "Reported loss (" + app.getLossPercentage() + "% over " + app.getAffectedArea() + " "
                    + safe(app.getLandUnit()) + ") with uploaded evidence meets primary screening criteria; final approval depends on official field inspection & revenue records.";
        }
        return "Potentially relevant scheme — eligibility verification required"
                + (!hasEvidence ? " (damage photo / 7/12 document upload recommended for faster verification)." : ".");
    }

    private CropLossResponse mapToResponse(CropLossApplication app) {
        CropLossResponse res = new CropLossResponse();
        res.setId(app.getId());
        res.setReferenceNo(app.getReferenceNo());
        Farmer f = app.getFarmer();
        User u = f != null ? f.getUser() : null;
        res.setFarmerName(hasText(app.getFarmerNameSnapshot()) ? app.getFarmerNameSnapshot() : (u != null ? u.getFullName() : null));
        res.setMobile(hasText(app.getMobileSnapshot()) ? app.getMobileSnapshot() : (u != null ? u.getMobile() : null));
        res.setDistrict(hasText(app.getDistrict()) ? app.getDistrict() : (f != null ? f.getDistrict() : null));
        res.setTaluka(hasText(app.getTaluka()) ? app.getTaluka() : (f != null ? f.getTaluka() : null));
        res.setVillage(hasText(app.getVillage()) ? app.getVillage() : (f != null ? f.getVillage() : null));
        res.setCropName(app.getCropName());
        res.setCropVariety(app.getCropVariety());
        res.setTotalCropArea(app.getTotalCropArea());
        res.setLandUnit(app.getLandUnit());
        res.setCropStage(app.getCropStage());
        res.setSowingDate(app.getSowingDate());
        res.setCauseOfLoss(app.getCauseOfLoss());
        res.setCalamityDate(app.getCalamityDate());
        res.setAffectedArea(app.getAffectedArea());
        res.setLossPercentage(app.getLossPercentage());
        res.setExpectedCompensation(app.getExpectedCompensation());
        res.setStatus(normalizeStatus(app.getStatus(), "SUBMITTED"));
        res.setRemarks(app.getRemarks());
        res.setLossDescription(hasText(app.getLossDescription()) ? app.getLossDescription() : app.getRemarks());
        res.setFarmerAdditionalInfo(app.getFarmerAdditionalInfo());
        res.setAdminRemarks(app.getAdminRemarks());
        res.setAdditionalInfoRequested(app.getAdditionalInfoRequested());
        res.setReviewedByUsername(app.getReviewedByAdminUsername());
        res.setReviewedAt(app.getReviewedAt());
        res.setCreatedAt(app.getCreatedAt());
        res.setUpdatedAt(app.getUpdatedAt());

        List<CropLossAttachment> atts = attachmentRepository.findByApplicationIdOrderByCreatedAtAscIdAsc(app.getId());
        res.setAttachments(atts.stream().map(a -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", a.getId());
            m.put("attachmentType", a.getAttachmentType());
            m.put("originalFilename", a.getOriginalFilename());
            m.put("contentType", a.getContentType());
            m.put("fileSizeBytes", a.getFileSizeBytes());
            m.put("uploadedByRole", a.getUploadedByRole());
            m.put("createdAt", a.getCreatedAt());
            return m;
        }).collect(Collectors.toList()));

        List<CropLossStatusHistory> history = statusHistoryRepository.findByApplicationIdOrderByCreatedAtAscIdAsc(app.getId());
        res.setStatusHistory(history.stream().map(h -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", h.getId());
            m.put("previousStatus", h.getPreviousStatus());
            m.put("newStatus", h.getNewStatus());
            m.put("actorUsername", h.getActorUsername());
            m.put("actorRole", h.getActorRole());
            m.put("note", h.getNote());
            m.put("createdAt", h.getCreatedAt());
            return m;
        }).collect(Collectors.toList()));

        List<CropLossSchemeRecommendation> recs = schemeRecommendationRepository.findByApplicationIdOrderByCreatedAtDescIdDesc(app.getId());
        res.setSchemeRecommendations(recs.stream().map(r -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("id", r.getId());
            m.put("schemeId", r.getScheme() != null ? r.getScheme().getId() : null);
            m.put("schemeTitle", r.getSchemeTitle());
            m.put("schemeCategory", r.getSchemeCategory());
            m.put("officialPortalUrl", r.getOfficialPortalUrl());
            m.put("eligibilityStatus", r.getEligibilityStatus());
            m.put("eligibilityNote", r.getEligibilityNote());
            m.put("applicationInstructions", r.getApplicationInstructions());
            m.put("requiredDocuments", r.getRequiredDocuments());
            m.put("adminNote", r.getAdminNote());
            m.put("recommendedByUsername", r.getRecommendedByUsername());
            m.put("createdAt", r.getCreatedAt());
            return m;
        }).collect(Collectors.toList()));

        return res;
    }

    private int storeFiles(
            CropLossApplication app,
            MultipartFile[] files,
            String attachmentType,
            Long userId,
            String role) {
        if (files == null || files.length == 0) return 0;
        Path basePath = Paths.get(uploadDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(basePath);
        } catch (IOException e) {
            throw new BadRequestException("Unable to initialize secure evidence storage directory.");
        }

        int stored = 0;
        for (MultipartFile mf : files) {
            if (mf == null || mf.isEmpty()) continue;
            if (mf.getSize() > MAX_FILE_BYTES) {
                throw new BadRequestException("Evidence file '" + safe(mf.getOriginalFilename()) + "' exceeds 5 MB limit.");
            }
            String orig = mf.getOriginalFilename() != null ? Paths.get(mf.getOriginalFilename()).getFileName().toString() : "evidence.bin";
            String ext = extractExt(orig);
            if (!ALLOWED_EXTENSIONS.contains(ext)) {
                throw new BadRequestException("Unsupported file format for '" + orig + "'. Allowed: JPG, PNG, WEBP, PDF.");
            }
            byte[] bytes;
            try {
                bytes = mf.getBytes();
            } catch (IOException e) {
                throw new BadRequestException("Failed to read uploaded file '" + orig + "'.");
            }
            if (!matchesMagicBytes(ext, bytes)) {
                throw new BadRequestException("File content does not match declared file format for '" + orig + "'.");
            }

            String safeStored = "cl_" + app.getId() + "_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12) + "." + ext;
            Path target = basePath.resolve(safeStored).normalize();
            if (!target.startsWith(basePath)) {
                throw new BadRequestException("Invalid storage path.");
            }
            try {
                Files.write(target, bytes);
            } catch (IOException e) {
                log.error("Failed writing crop loss evidence {}: {}", target, e.getMessage());
                throw new BadRequestException("Unable to persist evidence file securely.");
            }

            CropLossAttachment att = new CropLossAttachment();
            att.setApplication(app);
            att.setAttachmentType(attachmentType);
            att.setOriginalFilename(orig.length() > 200 ? orig.substring(0, 200) : orig);
            att.setStoredFilename(safeStored);
            att.setContentType(resolveMime(ext, mf.getContentType()));
            att.setFileSizeBytes((long) bytes.length);
            att.setUploadedByUserId(userId);
            att.setUploadedByRole(role);
            attachmentRepository.save(att);

            if ("DAMAGE_PHOTO".equals(attachmentType) && !hasText(app.getPhotoUrl())) {
                app.setPhotoUrl("attachment:" + att.getId());
                cropLossApplicationRepository.save(app);
            }
            stored++;
        }
        return stored;
    }

    private ProtectedAttachmentPayload readProtectedAttachmentBytes(Long applicationId, Long attachmentId) {
        CropLossAttachment att = attachmentRepository.findByIdAndApplicationId(attachmentId, applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("CropLossAttachment", "id", attachmentId));
        Path basePath = Paths.get(uploadDir).toAbsolutePath().normalize();
        Path filePath = basePath.resolve(att.getStoredFilename()).normalize();
        if (!filePath.startsWith(basePath) || !Files.exists(filePath)) {
            throw new ResourceNotFoundException("CropLossAttachmentFile", "id", attachmentId);
        }
        try {
            byte[] bytes = Files.readAllBytes(filePath);
            return new ProtectedAttachmentPayload(bytes, att.getContentType(), att.getOriginalFilename());
        } catch (IOException e) {
            throw new BadRequestException("Failed to read stored evidence file.");
        }
    }

    private void recordHistory(
            CropLossApplication app,
            String prev,
            String next,
            Long actorId,
            String actorUsername,
            String actorRole,
            String note) {
        CropLossStatusHistory h = new CropLossStatusHistory();
        h.setApplication(app);
        h.setPreviousStatus(prev);
        h.setNewStatus(next);
        h.setActorUserId(actorId);
        h.setActorUsername(actorUsername);
        h.setActorRole(actorRole);
        h.setNote(note);
        statusHistoryRepository.save(h);
    }

    private void recordAudit(UserPrincipal admin, String action, String targetType, String targetId, String details, String ip) {
        AdminAuditLog entry = new AdminAuditLog();
        entry.setAdminUserId(admin != null ? admin.getId() : 0L);
        entry.setAdminUsername(admin != null ? admin.getUsername() : "system");
        entry.setActionType(action);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetails(details);
        entry.setIpAddress(ip);
        auditLogRepository.save(entry);
    }

    private boolean matchesMagicBytes(String ext, byte[] bytes) {
        if (bytes == null || bytes.length < 4) return false;
        if ("pdf".equals(ext)) {
            return bytes[0] == 0x25 && bytes[1] == 0x50 && bytes[2] == 0x44 && bytes[3] == 0x46; // %PDF
        }
        if ("png".equals(ext)) {
            return (bytes[0] & 0xFF) == 0x89 && bytes[1] == 0x50 && bytes[2] == 0x4E && bytes[3] == 0x47;
        }
        if ("jpg".equals(ext) || "jpeg".equals(ext)) {
            return (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8;
        }
        if ("webp".equals(ext)) {
            return bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I' && bytes[2] == 'F' && bytes[3] == 'F';
        }
        return false;
    }

    private String resolveMime(String ext, String rawMime) {
        if ("pdf".equals(ext)) return "application/pdf";
        if ("png".equals(ext)) return "image/png";
        if ("webp".equals(ext)) return "image/webp";
        if ("jpg".equals(ext) || "jpeg".equals(ext)) return "image/jpeg";
        return hasText(rawMime) ? rawMime : "application/octet-stream";
    }

    private String extractExt(String filename) {
        int idx = filename.lastIndexOf('.');
        if (idx < 0 || idx >= filename.length() - 1) return "";
        return filename.substring(idx + 1).trim().toLowerCase(Locale.ROOT);
    }

    private String normalizeAttachmentType(String raw, String def) {
        String clean = hasText(raw) ? raw.trim().toUpperCase(Locale.ROOT) : def;
        if ("DAMAGE_PHOTO".equals(clean) || "SUPPORTING_DOCUMENT".equals(clean) || "FARMER_FOLLOWUP".equals(clean)) {
            return clean;
        }
        return def;
    }

    private String normalizeStrictStatus(String raw) {
        String clean = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        if (!ALLOWED_STATUSES.contains(clean)) {
            throw new BadRequestException("Invalid status. Allowed: " + String.join(", ", ALLOWED_STATUSES));
        }
        return clean;
    }

    private String normalizeStatus(String raw, String def) {
        if (!hasText(raw)) return def;
        String clean = raw.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
        return ALLOWED_STATUSES.contains(clean) ? clean : def;
    }

    private String statusMr(String st) {
        if ("UNDER_REVIEW".equals(st)) return "तपासणी सुरू";
        if ("ADDITIONAL_INFO_REQUIRED".equals(st)) return "अतिरिक्त माहिती आवश्यक";
        if ("RECOMMENDED_SCHEME".equals(st)) return "योजना शिफारस";
        if ("APPROVED".equals(st)) return "मंजूर";
        if ("REJECTED".equals(st)) return "नाकारले";
        if ("RESOLVED".equals(st)) return "निकाली";
        return "दाखल";
    }

    private String statusHi(String st) {
        if ("UNDER_REVIEW".equals(st)) return "समीक्षाधीन";
        if ("ADDITIONAL_INFO_REQUIRED".equals(st)) return "अतिरिक्त जानकारी आवश्यक";
        if ("RECOMMENDED_SCHEME".equals(st)) return "योजना सुझाई गई";
        if ("APPROVED".equals(st)) return "स्वीकृत";
        if ("REJECTED".equals(st)) return "अस्वीकृत";
        if ("RESOLVED".equals(st)) return "निस्तारित";
        return "दर्ज";
    }

    private boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }
    private String safe(String s) { return s != null ? s : ""; }
    private String truncate(String s, int max) {
        if (s == null) return "";
        String t = s.trim().replaceAll("\\s+", " ");
        return t.length() > max ? t.substring(0, max - 3) + "..." : t;
    }

    private static class VerifiedReliefSchemePreset {
        final String matchKeyword;
        final String title;
        final String category;
        final String portalUrl;
        final String benefits;
        final String eligibilityNote;
        final String requiredDocuments;
        final String instructions;

        VerifiedReliefSchemePreset(String matchKeyword, String title, String category, String portalUrl,
                                   String benefits, String eligibilityNote, String requiredDocuments, String instructions) {
            this.matchKeyword = matchKeyword;
            this.title = title;
            this.category = category;
            this.portalUrl = portalUrl;
            this.benefits = benefits;
            this.eligibilityNote = eligibilityNote;
            this.requiredDocuments = requiredDocuments;
            this.instructions = instructions;
        }
    }

    private static final Map<String, VerifiedReliefSchemePreset> VERIFIED_PRESETS = new LinkedHashMap<>();
    static {
        VERIFIED_PRESETS.put("MAHA_SDRF_RELIEF", new VerifiedReliefSchemePreset(
                "sdrf",
                "Maharashtra State Disaster Crop Loss Relief (SDRF / NDRF Panchnama Assistance)",
                "Calamity Relief",
                "https://rfd.maharashtra.gov.in",
                "State/National Disaster Response Fund relief input subsidy per hectare when >=33% crop loss occurs in notified natural calamities.",
                "Subject to revenue panchnama & ≥33% damage verification by Talathi / Circle Officer.",
                "7/12 Extract (Satbara), 8-A Extract, Aadhaar, Bank Passbook, Geotagged Damage Photo, Panchnama Copy",
                "Report calamity loss to local Talathi / Krishi Sevak for official panchnama entry under Maharashtra Relief & Rehabilitation guidelines."
        ));
        VERIFIED_PRESETS.put("MAHA_MAHADBT_RECOVERY", new VerifiedReliefSchemePreset(
                "mahadbt",
                "MahaDBT Farmer Assistance & Input Subsidy Portal",
                "State Assistance",
                "https://mahadbt.maharashtra.gov.in/Farmer/Login/Login",
                "Direct Benefit Transfer subsidies for seeds, micro-irrigation recovery, and horticulture restoration.",
                "Registered Maharashtra farmers with Aadhaar-seeded bank account and Agristack/7-12 verification.",
                "Aadhaar Card, 7/12 & 8-A Extract, Aadhaar-linked Bank Account",
                "Log in with Aadhaar/Farmer ID on mahadbt.maharashtra.gov.in to apply under eligible input/irrigation recovery schemes."
        ));
    }
}
