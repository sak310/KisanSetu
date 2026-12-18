package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "market_prices")
public class MarketPrice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "crop_id", nullable = false)
    private Crop crop;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "market_id", nullable = false)
    private Market market;

    @Column(name = "modal_price", nullable = false)
    private Double modalPrice;

    @Column(name = "min_price", nullable = false)
    private Double minPrice;

    @Column(name = "max_price", nullable = false)
    private Double maxPrice;

    @Column(name = "price_date", nullable = false)
    private LocalDate priceDate;

    @Column(length = 20)
    private String trend = "UP";

    @Column(name = "demand_level", length = 20)
    private String demandLevel;

    @Column(name = "supply_level", length = 20)
    private String supplyLevel;

    @Column(name = "arrival_quintals")
    private Double arrivalQuintals;

    @Column(length = 80)
    private String variety = "Other";

    @Column(length = 50)
    private String grade;

    @Column(name = "commodity_code", length = 30)
    private String commodityCode;

    @Column(name = "data_source", length = 60)
    private String dataSource;

    @Column(name = "is_estimated")
    private Boolean isEstimated = false;

    @Transient
    private LocalDateTime fetchedAt;

    public MarketPrice() {}

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Crop getCrop() { return crop; }
    public void setCrop(Crop crop) { this.crop = crop; }

    public Market getMarket() { return market; }
    public void setMarket(Market market) { this.market = market; }

    public Double getModalPrice() { return modalPrice; }
    public void setModalPrice(Double modalPrice) { this.modalPrice = modalPrice; }

    public Double getMinPrice() { return minPrice; }
    public void setMinPrice(Double minPrice) { this.minPrice = minPrice; }

    public Double getMaxPrice() { return maxPrice; }
    public void setMaxPrice(Double maxPrice) { this.maxPrice = maxPrice; }

    public LocalDate getPriceDate() { return priceDate; }
    public void setPriceDate(LocalDate priceDate) { this.priceDate = priceDate; }

    public String getTrend() { return trend; }
    public void setTrend(String trend) { this.trend = trend; }

    public String getDemandLevel() { return demandLevel; }
    public void setDemandLevel(String demandLevel) { this.demandLevel = demandLevel; }

    public String getSupplyLevel() { return supplyLevel; }
    public void setSupplyLevel(String supplyLevel) { this.supplyLevel = supplyLevel; }

    public Double getArrivalQuintals() { return arrivalQuintals; }
    public void setArrivalQuintals(Double arrivalQuintals) { this.arrivalQuintals = arrivalQuintals; }

    public String getVariety() { return variety; }
    public void setVariety(String variety) { this.variety = (variety != null && !variety.trim().isEmpty()) ? variety.trim() : "Other"; }

    public String getGrade() { return grade; }
    public void setGrade(String grade) { this.grade = grade; }

    public String getCommodityCode() { return commodityCode; }
    public void setCommodityCode(String commodityCode) { this.commodityCode = commodityCode; }

    public String getDataSource() { return dataSource; }
    public void setDataSource(String dataSource) { this.dataSource = dataSource; }

    public Boolean getIsEstimated() { return isEstimated; }
    public void setIsEstimated(Boolean isEstimated) { this.isEstimated = isEstimated; }

    public LocalDateTime getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(LocalDateTime fetchedAt) { this.fetchedAt = fetchedAt; }
}

