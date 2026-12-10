package com.kisansetu.entity;

import javax.persistence.*;

@Entity
@Table(name = "mandi_master")
public class MandiMaster {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mandi_id")
    private Long mandiId;

    @Column(name = "mandi_name", nullable = false, length = 140)
    private String mandiName;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "district_id", nullable = false)
    private DistrictMaster district;

    @Column(name = "state_name", nullable = false, length = 80)
    private String stateName = "Maharashtra";

    @Column(name = "source_market_id", length = 80)
    private String sourceMarketId;

    @Column(name = "legacy_market_id")
    private Long legacyMarketId;

    public Long getMandiId() { return mandiId; }
    public void setMandiId(Long mandiId) { this.mandiId = mandiId; }
    public String getMandiName() { return mandiName; }
    public void setMandiName(String mandiName) { this.mandiName = mandiName; }
    public DistrictMaster getDistrict() { return district; }
    public void setDistrict(DistrictMaster district) { this.district = district; }
    public String getStateName() { return stateName; }
    public void setStateName(String stateName) { this.stateName = stateName; }
    public String getSourceMarketId() { return sourceMarketId; }
    public void setSourceMarketId(String sourceMarketId) { this.sourceMarketId = sourceMarketId; }
    public Long getLegacyMarketId() { return legacyMarketId; }
    public void setLegacyMarketId(Long legacyMarketId) { this.legacyMarketId = legacyMarketId; }
}

