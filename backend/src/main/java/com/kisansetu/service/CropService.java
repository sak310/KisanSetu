package com.kisansetu.service;

import com.kisansetu.dto.CropDto;
import com.kisansetu.dto.CropHistoryDto;
import com.kisansetu.entity.Crop;
import com.kisansetu.entity.CropHistory;
import com.kisansetu.entity.Farm;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.CropHistoryRepository;
import com.kisansetu.repository.CropRepository;
import com.kisansetu.repository.FarmRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class CropService {

    @Autowired
    private CropRepository cropRepository;

    @Autowired
    private CropHistoryRepository cropHistoryRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Transactional(readOnly = true)
    public List<CropDto> getAllCrops() {
        return cropRepository.findAll().stream()
                .map(this::mapCropToDto)
                .collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public List<CropHistoryDto> getCropHistoryByFarmId(Long farmId) {
        return cropHistoryRepository.findByFarmIdOrderByHarvestYearDesc(farmId).stream()
                .map(this::mapHistoryToDto)
                .collect(Collectors.toList());
    }

    @Transactional
    public CropHistoryDto addCropHistory(Long farmId, CropHistoryDto historyDto) {
        Farm farm = farmRepository.findById(farmId)
                .orElseThrow(() -> new ResourceNotFoundException("Farm", "id", farmId));

        Crop crop = cropRepository.findById(historyDto.getCropId())
                .orElseThrow(() -> new ResourceNotFoundException("Crop", "id", historyDto.getCropId()));

        CropHistory history = new CropHistory();
        history.setFarm(farm);
        history.setCrop(crop);
        history.setSeason(historyDto.getSeason());
        history.setHarvestYear(historyDto.getHarvestYear());
        history.setYieldQuintals(historyDto.getYieldQuintals());
        history.setMarketPriceReceived(historyDto.getMarketPriceReceived());

        CropHistory saved = cropHistoryRepository.save(history);
        return mapHistoryToDto(saved);
    }

    private CropDto mapCropToDto(Crop crop) {
        return new CropDto(
                crop.getId(),
                crop.getName(),
                crop.getLocalNameMr(),
                crop.getLocalNameHi(),
                crop.getCategory(),
                crop.getDurationDays(),
                crop.getIdealSoil(),
                crop.getSeason(),
                crop.getImageUrl()
        );
    }

    private CropHistoryDto mapHistoryToDto(CropHistory ch) {
        CropHistoryDto dto = new CropHistoryDto();
        dto.setId(ch.getId());
        dto.setFarmId(ch.getFarm().getId());
        dto.setCropId(ch.getCrop().getId());
        dto.setCropName(ch.getCrop().getName());
        dto.setSeason(ch.getSeason());
        dto.setHarvestYear(ch.getHarvestYear());
        dto.setYieldQuintals(ch.getYieldQuintals());
        dto.setMarketPriceReceived(ch.getMarketPriceReceived());
        return dto;
    }
}

