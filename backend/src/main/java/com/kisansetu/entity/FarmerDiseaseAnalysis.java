package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "farmer_disease_analyses")
public class FarmerDiseaseAnalysis {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farmer_id", nullable = false)
    private Farmer farmer;

    @Column(name = "current_crop_id")
    private Long currentCropId;

    @Column(name = "selected_crop", length = 80)
    private String selectedCrop;

    @Column(name = "identified_crop", length = 80)
    private String identifiedCrop;

    @Column(name = "predicted_disease", nullable = false, length = 160)
    private String predictedDisease;

    @Column(name = "disease_key", length = 120)
    private String diseaseKey;

    @Column(name = "confidence_pct")
    private Double confidencePct;

    @Column(name = "is_healthy")
    private Boolean isHealthy = false;

    @Column
    private Boolean reliable = false;

    @Column(name = "model_architecture", length = 80)
    private String modelArchitecture;

    @JsonIgnore
    @Column(name = "image_path", nullable = false, length = 500)
    private String imagePath;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "precautions_summary", columnDefinition = "TEXT")
    private String precautionsSummary;

    @Column(name = "farmer_feedback", length = 500)
    private String farmerFeedback;

    @Column(name = "analysis_date", updatable = false)
    private LocalDateTime analysisDate;

    @PrePersist
    protected void onCreate() {
        this.analysisDate = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Farmer getFarmer() { return farmer; }
    public void setFarmer(Farmer farmer) { this.farmer = farmer; }
    public Long getCurrentCropId() { return currentCropId; }
    public void setCurrentCropId(Long currentCropId) { this.currentCropId = currentCropId; }
    public String getSelectedCrop() { return selectedCrop; }
    public void setSelectedCrop(String selectedCrop) { this.selectedCrop = selectedCrop; }
    public String getIdentifiedCrop() { return identifiedCrop; }
    public void setIdentifiedCrop(String identifiedCrop) { this.identifiedCrop = identifiedCrop; }
    public String getPredictedDisease() { return predictedDisease; }
    public void setPredictedDisease(String predictedDisease) { this.predictedDisease = predictedDisease; }
    public String getDiseaseKey() { return diseaseKey; }
    public void setDiseaseKey(String diseaseKey) { this.diseaseKey = diseaseKey; }
    public Double getConfidencePct() { return confidencePct; }
    public void setConfidencePct(Double confidencePct) { this.confidencePct = confidencePct; }
    public Boolean getIsHealthy() { return isHealthy; }
    public void setIsHealthy(Boolean isHealthy) { this.isHealthy = isHealthy; }
    public Boolean getReliable() { return reliable; }
    public void setReliable(Boolean reliable) { this.reliable = reliable; }
    public String getModelArchitecture() { return modelArchitecture; }
    public void setModelArchitecture(String modelArchitecture) { this.modelArchitecture = modelArchitecture; }
    public String getImagePath() { return imagePath; }
    public void setImagePath(String imagePath) { this.imagePath = imagePath; }
    public String getOriginalFilename() { return originalFilename; }
    public void setOriginalFilename(String originalFilename) { this.originalFilename = originalFilename; }
    public String getPrecautionsSummary() { return precautionsSummary; }
    public void setPrecautionsSummary(String precautionsSummary) { this.precautionsSummary = precautionsSummary; }
    public String getFarmerFeedback() { return farmerFeedback; }
    public void setFarmerFeedback(String farmerFeedback) { this.farmerFeedback = farmerFeedback; }
    public LocalDateTime getAnalysisDate() { return analysisDate; }
    public void setAnalysisDate(LocalDateTime analysisDate) { this.analysisDate = analysisDate; }
}
