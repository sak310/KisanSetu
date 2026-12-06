package com.kisansetu.service;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.FarmRepository;
import com.kisansetu.repository.FarmerRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FarmService {

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Transactional(readOnly = true)
    public FarmDto getFarmByUserId(Long userId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId())
                .orElseGet(() -> {
                    Farm newFarm = new Farm();
                    newFarm.setFarmer(farmer);
                    return farmRepository.save(newFarm);
                });

        return mapToDto(farm);
    }

    @Transactional
    public FarmDto saveOrUpdateFarm(Long userId, FarmDto dto) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId())
                .orElse(new Farm());

        farm.setFarmer(farmer);
        if (dto.getFarmName() != null) farm.setFarmName(dto.getFarmName());
        if (dto.getTotalArea() != null) farm.setTotalArea(dto.getTotalArea());
        if (dto.getCultivatedArea() != null) farm.setCultivatedArea(dto.getCultivatedArea());
        if (dto.getOwnershipType() != null) farm.setOwnershipType(dto.getOwnershipType());
        if (dto.getLandType() != null) farm.setLandType(dto.getLandType());
        if (dto.getSoilType() != null) farm.setSoilType(dto.getSoilType());
        if (dto.getIrrigationType() != null) farm.setIrrigationType(dto.getIrrigationType());
        if (dto.getWaterSource() != null) farm.setWaterSource(dto.getWaterSource());
        if (dto.getTractorAvailable() != null) farm.setTractorAvailable(dto.getTractorAvailable());
        if (dto.getDripAvailable() != null) farm.setDripAvailable(dto.getDripAvailable());
        if (dto.getStorageAvailable() != null) farm.setStorageAvailable(dto.getStorageAvailable());

        Farm savedFarm = farmRepository.save(farm);
        return mapToDto(savedFarm);
    }

    private FarmDto mapToDto(Farm farm) {
        FarmDto dto = new FarmDto();
        dto.setId(farm.getId());
        dto.setFarmerId(farm.getFarmer().getId());
        dto.setFarmName(farm.getFarmName());
        dto.setTotalArea(farm.getTotalArea());
        dto.setCultivatedArea(farm.getCultivatedArea());
        dto.setOwnershipType(farm.getOwnershipType());
        dto.setLandType(farm.getLandType());
        dto.setSoilType(farm.getSoilType());
        dto.setIrrigationType(farm.getIrrigationType());
        dto.setWaterSource(farm.getWaterSource());
        dto.setTractorAvailable(farm.getTractorAvailable());
        dto.setDripAvailable(farm.getDripAvailable());
        dto.setStorageAvailable(farm.getStorageAvailable());
        return dto;
    }
}

