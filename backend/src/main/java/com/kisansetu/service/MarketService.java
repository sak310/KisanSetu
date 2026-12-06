package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.MarketPriceDto;
import com.kisansetu.entity.Crop;
import com.kisansetu.entity.Market;
import com.kisansetu.entity.MarketPrice;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.repository.CropRepository;
import com.kisansetu.repository.MarketPriceRepository;
import com.kisansetu.repository.MarketRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class MarketService {

    @Autowired
    private MarketRepository marketRepository;

    @Autowired
    private MarketPriceRepository marketPriceRepository;

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private StatisticalForecastService statisticalForecastService;

    @Autowired
    private DataGovMarketSyncService dataGovMarketSyncService;

    @Transactional(readOnly = true)
    public List<Market> getAllMarkets() {
        return marketRepository.findByIsActiveTrue();
    }

    @Transactional(readOnly = true)
    public List<Market> getMarketsByDistrict(String district) {
        return marketRepository.findByDistrictIgnoreCase(MarketRecordIngestionService.normalizeDistrict(district));
    }

    @Transactional(readOnly = true)
    public List<MarketPriceDto> getRecentMarketPrices() {
        return marketPriceRepository.findRecentPrices().stream()
                .limit(200)
                .map(this::mapPriceToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<MarketPriceDto> getPricesByCrop(Long cropId) {
        return marketPriceRepository.findByCropIdOrderByPriceDateDesc(cropId).stream()
                .limit(400)
                .map(this::mapPriceToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public MarketAnalysisDto analyzeCropMarket(String cropName, String district, int monthsAhead) {
        return analyzeCropMarket(cropName, district, null, monthsAhead);
    }

    @Transactional(readOnly = true)
    public MarketAnalysisDto analyzeCropMarket(String cropName, String district, String variety, int monthsAhead) {
        String normalizedCrop = MarketRecordIngestionService.normalizeCropName(cropName != null ? cropName : "Onion");
        Optional<Crop> cropOpt = cropRepository.findByNameIgnoreCase(normalizedCrop);
        MarketSyncStatus latestSync = dataGovMarketSyncService.getLatestSyncStatus();

        List<MarketPrice> entries = cropOpt.isPresent()
                ? marketPriceRepository.findByCropIdOrderByPriceDateDesc(cropOpt.get().getId())
                : Collections.emptyList();

        return statisticalForecastService.analyzeAndForecast(
                cropName != null ? cropName.trim() : normalizedCrop,
                district,
                variety,
                monthsAhead,
                entries,
                latestSync
        );
    }

    private MarketPriceDto mapPriceToDto(MarketPrice mp) {
        MarketPriceDto dto = new MarketPriceDto();
        dto.setId(mp.getId());
        dto.setCropId(mp.getCrop().getId());
        dto.setCropName(mp.getCrop().getName());
        dto.setMarketId(mp.getMarket().getId());
        dto.setMarketName(mp.getMarket().getName());
        dto.setDistrict(mp.getMarket().getDistrict());
        dto.setModalPrice(mp.getModalPrice());
        dto.setMinPrice(mp.getMinPrice());
        dto.setMaxPrice(mp.getMaxPrice());
        dto.setPriceDate(mp.getPriceDate());
        dto.setTrend(mp.getTrend());
        dto.setDemandLevel(mp.getDemandLevel());
        dto.setSupplyLevel(mp.getSupplyLevel());
        dto.setArrivalQuintals(mp.getArrivalQuintals());
        dto.setVariety(mp.getVariety());
        dto.setGrade(mp.getGrade());
        dto.setDataSource(mp.getDataSource());
        return dto;
    }
}
