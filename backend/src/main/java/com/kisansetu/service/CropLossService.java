package com.kisansetu.service;

import com.kisansetu.dto.CropLossRequest;
import com.kisansetu.dto.CropLossResponse;
import com.kisansetu.entity.CropLossApplication;
import com.kisansetu.entity.Farmer;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.CropLossApplicationRepository;
import com.kisansetu.repository.FarmerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class CropLossService {

    @Autowired
    private CropLossApplicationRepository cropLossApplicationRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Transactional
    public CropLossResponse submitApplication(Long userId, CropLossRequest request) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        // Generate unique reference number KS-CLM-2026-XXXX
        String uniqueSuffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String referenceNo = "KS-CLM-2026-" + uniqueSuffix;

        // Estimated government SDRF/NDRF standard base rate: ~₹13,500/hectare (₹5,400/acre) for rainfed, ₹27,000/hectare (₹10,800/acre) for irrigated
        double baseRatePerAcre = 8500.0;
        double estimatedCompensation = request.getAffectedArea() * baseRatePerAcre * (request.getLossPercentage() / 100.0);

        CropLossApplication app = new CropLossApplication();
        app.setFarmer(farmer);
        app.setReferenceNo(referenceNo);
        app.setCropName(request.getCropName());
        app.setCauseOfLoss(request.getCauseOfLoss());
        app.setCalamityDate(request.getCalamityDate());
        app.setAffectedArea(request.getAffectedArea());
        app.setLossPercentage(request.getLossPercentage());
        app.setExpectedCompensation(request.getExpectedCompensation() != null ? request.getExpectedCompensation() : Math.round(estimatedCompensation * 100.0) / 100.0);
        app.setStatus("UNDER_REVIEW");
        app.setPhotoUrl(request.getPhotoUrl());
        app.setRemarks(request.getRemarks() != null ? request.getRemarks() : "Application submitted online via KisanSetu Portal.");

        CropLossApplication saved = cropLossApplicationRepository.save(app);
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

    private CropLossResponse mapToResponse(CropLossApplication app) {
        CropLossResponse res = new CropLossResponse();
        res.setId(app.getId());
        res.setReferenceNo(app.getReferenceNo());
        res.setCropName(app.getCropName());
        res.setCauseOfLoss(app.getCauseOfLoss());
        res.setCalamityDate(app.getCalamityDate());
        res.setAffectedArea(app.getAffectedArea());
        res.setLossPercentage(app.getLossPercentage());
        res.setExpectedCompensation(app.getExpectedCompensation());
        res.setStatus(app.getStatus());
        res.setRemarks(app.getRemarks());
        res.setCreatedAt(app.getCreatedAt());
        return res;
    }
}

