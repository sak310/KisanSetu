package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "crop_history")
public class CropHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "farm_id", nullable = false)
    private Farm farm;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "crop_id", nullable = false)
    private Crop crop;

    @Column(nullable = false, length = 50)
    private String season;

    @Column(name = "harvest_year", nullable = false)
    private Integer harvestYear;

    @Column(name = "yield_quintals")
    private Double yieldQuintals;

    @Column(name = "market_price_received")
    private Double marketPriceReceived;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public CropHistory() {}

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Farm getFarm() { return farm; }
    public void setFarm(Farm farm) { this.farm = farm; }

    public Crop getCrop() { return crop; }
    public void setCrop(Crop crop) { this.crop = crop; }

    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }

    public Integer getHarvestYear() { return harvestYear; }
    public void setHarvestYear(Integer harvestYear) { this.harvestYear = harvestYear; }

    public Double getYieldQuintals() { return yieldQuintals; }
    public void setYieldQuintals(Double yieldQuintals) { this.yieldQuintals = yieldQuintals; }

    public Double getMarketPriceReceived() { return marketPriceReceived; }
    public void setMarketPriceReceived(Double marketPriceReceived) { this.marketPriceReceived = marketPriceReceived; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

