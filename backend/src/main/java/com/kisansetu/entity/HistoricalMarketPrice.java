package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "historical_market_prices")
public class HistoricalMarketPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "record_id")
    private Long recordId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crop_id", nullable = false)
    private CropMaster crop;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "mandi_id", nullable = false)
    private MandiMaster mandi;

    @Column(name = "arrival_date", nullable = false)
    private LocalDate arrivalDate;

    @Column(name = "data_year", nullable = false)
    private Integer dataYear;

    @Column(name = "is_current_year", nullable = false)
    private Boolean isCurrentYear = false;

    @Column(name = "variety", nullable = false, length = 100)
    private String variety = "Other";

    @Column(name = "grade", nullable = false, length = 60)
    private String grade = "FAQ";

    @Column(name = "min_price", nullable = false)
    private Double minPrice;

    @Column(name = "max_price", nullable = false)
    private Double maxPrice;

    @Column(name = "modal_price", nullable = false)
    private Double modalPrice;

    @Column(name = "price_unit", nullable = false, length = 40)
    private String priceUnit = "INR/Quintal";

    @Column(name = "source", nullable = false, length = 80)
    private String source;

    @Column(name = "source_record_id", length = 120)
    private String sourceRecordId;

    @Column(name = "imported_at", insertable = false, updatable = false)
    private LocalDateTime importedAt;

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long recordId) { this.recordId = recordId; }
    public CropMaster getCrop() { return crop; }
    public void setCrop(CropMaster crop) { this.crop = crop; }
    public MandiMaster getMandi() { return mandi; }
    public void setMandi(MandiMaster mandi) { this.mandi = mandi; }
    public LocalDate getArrivalDate() { return arrivalDate; }
    public void setArrivalDate(LocalDate arrivalDate) { this.arrivalDate = arrivalDate; }
    public Integer getDataYear() { return dataYear; }
    public void setDataYear(Integer dataYear) { this.dataYear = dataYear; }
    public Boolean getIsCurrentYear() { return isCurrentYear; }
    public void setIsCurrentYear(Boolean isCurrentYear) { this.isCurrentYear = isCurrentYear; }
    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = variety; }
    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }
    public Double getMinPrice() { return minPrice; }
    public void setMinPrice(Double minPrice) { this.minPrice = minPrice; }
    public Double getMaxPrice() { return maxPrice; }
    public void setMaxPrice(Double maxPrice) { this.maxPrice = maxPrice; }
    public Double getModalPrice() { return modalPrice; }
    public void setModalPrice(Double modalPrice) { this.modalPrice = modalPrice; }
    public String getPriceUnit() { return priceUnit; }
    public void setPriceUnit(String priceUnit) { this.priceUnit = priceUnit; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSourceRecordId() { return sourceRecordId; }
    public void setSourceRecordId(String sourceRecordId) { this.sourceRecordId = sourceRecordId; }
    public LocalDateTime getImportedAt() { return importedAt; }
    public void setImportedAt(LocalDateTime importedAt) { this.importedAt = importedAt; }
}

