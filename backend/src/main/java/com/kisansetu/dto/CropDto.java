package com.kisansetu.dto;

public class CropDto {

    private Long id;
    private String name;
    private String localNameMr;
    private String localNameHi;
    private String category;
    private Integer durationDays;
    private String idealSoil;
    private String season;
    private String imageUrl;

    public CropDto() {}

    public CropDto(Long id, String name, String localNameMr, String localNameHi, String category, Integer durationDays, String idealSoil, String season, String imageUrl) {
        this.id = id;
        this.name = name;
        this.localNameMr = localNameMr;
        this.localNameHi = localNameHi;
        this.category = category;
        this.durationDays = durationDays;
        this.idealSoil = idealSoil;
        this.season = season;
        this.imageUrl = imageUrl;
    }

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
}

