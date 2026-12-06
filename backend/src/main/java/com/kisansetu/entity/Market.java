package com.kisansetu.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import javax.persistence.*;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "markets")
public class Market {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 80)
    private String district;

    @Column(nullable = false, length = 80)
    private String state = "Maharashtra";

    @Column(name = "apmc_code", length = 50)
    private String apmcCode;

    @Column(name = "is_active")
    private Boolean isActive = true;

    @JsonIgnore
    @OneToMany(mappedBy = "market", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    private List<MarketPrice> marketPrices = new ArrayList<>();

    public Market() {}

    public Market(String name, String district, String state, String apmcCode) {
        this.name = name;
        this.district = district;
        this.state = state;
        this.apmcCode = apmcCode;
        this.isActive = true;
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getDistrict() { return district; }
    public void setDistrict(String district) { this.district = district; }

    public String getState() { return state; }
    public void setState(String state) { this.state = state; }

    public String getApmcCode() { return apmcCode; }
    public void setApmcCode(String apmcCode) { this.apmcCode = apmcCode; }

    public Boolean getIsActive() { return isActive; }
    public void setIsActive(Boolean isActive) { this.isActive = isActive; }

    public List<MarketPrice> getMarketPrices() { return marketPrices; }
    public void setMarketPrices(List<MarketPrice> marketPrices) { this.marketPrices = marketPrices; }
}

