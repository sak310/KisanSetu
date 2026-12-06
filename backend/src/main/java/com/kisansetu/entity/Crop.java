package com.kisansetu.entity;

import javax.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "crops")
public class Crop {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String name;

    @Column(name = "local_name_mr", length = 100)
    private String localNameMr;

    @Column(name = "local_name_hi", length = 100)
    private String localNameHi;

    @Column(length = 60)
    private String category;

    @Column(name = "duration_days")
    private Integer durationDays;

    @Column(name = "ideal_soil", length = 100)
    private String idealSoil;

    @Column(length = 50)
    private String season;

    @Column(name = "image_url", length = 255)
    private String imageUrl;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    public Crop() {}

    public Crop(String name, String localNameMr, String localNameHi, String category, Integer durationDays) {
        this.name = name;
        this.localNameMr = localNameMr;
        this.localNameHi = localNameHi;
        this.category = category;
        this.durationDays = durationDays;
    }

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
    }

    // Getters and Setters
    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getLocalNameMr() { return localNameMr; }
    public void setLocalNameMr(String localNameMr) { this.localNameMr = localNameMr; }

    public String getLocalNameHi() { return localNameHi; }
    public void setLocalNameHi(String localNameHi) { this.localNameHi = localNameHi; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public Integer getDurationDays() { return durationDays; }
    public void setDurationDays(Integer durationDays) { this.durationDays = durationDays; }

    public String getIdealSoil() { return idealSoil; }
    public void setIdealSoil(String idealSoil) { this.idealSoil = idealSoil; }

    public String getSeason() { return season; }
    public void setSeason(String season) { this.season = season; }

    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}

