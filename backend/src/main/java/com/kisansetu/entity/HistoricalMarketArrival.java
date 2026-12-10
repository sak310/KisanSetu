package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "historical_market_arrivals")
public class HistoricalMarketArrival {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "arrival_id")
    private Long arrivalId;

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

    @Column(name = "arrival_quantity", nullable = false)
    private Double arrivalQuantity;

    @Column(name = "arrival_unit", nullable = false, length = 40)
    private String arrivalUnit = "Quintal";

    @Column(name = "source", nullable = false, length = 80)
    private String source;

    @Column(name = "imported_at", insertable = false, updatable = false)
    private LocalDateTime importedAt;

    public Long getArrivalId() { return arrivalId; }
    public void setArrivalId(Long arrivalId) { this.arrivalId = arrivalId; }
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
    public Double getArrivalQuantity() { return arrivalQuantity; }
    public void setArrivalQuantity(Double arrivalQuantity) { this.arrivalQuantity = arrivalQuantity; }
    public String getArrivalUnit() { return arrivalUnit; }
    public void setArrivalUnit(String arrivalUnit) { this.arrivalUnit = arrivalUnit; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public LocalDateTime getImportedAt() { return importedAt; }
}

