package com.kisansetu.service;

import com.kisansetu.dto.FarmerProfileDto;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.FarmRepository;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class FarmerService {

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Transactional(readOnly = true)
    public FarmerProfileDto getProfileByUserId(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Farmer f = new Farmer(user, "Pune", "Haveli", "Manchar");
                    return farmerRepository.save(f);
                });

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);

        FarmerProfileDto dto = new FarmerProfileDto();
        dto.setId(farmer.getId());
        dto.setUserId(user.getId());
        dto.setUsername(user.getUsername());
        dto.setFullName(user.getFullName());
        dto.setMobile(user.getMobile());
        dto.setDistrict(farmer.getDistrict());
        dto.setTaluka(farmer.getTaluka());
        dto.setVillage(farmer.getVillage());
        dto.setAge(farmer.getAge());
        String mobileTail = (user.getMobile() != null && user.getMobile().length() >= 4)
                ? user.getMobile().substring(user.getMobile().length() - 4)
                : "XXXX";
        dto.setMaskedAadhaar(farmer.getAadhaarHash() != null ? "•••• •••• " + mobileTail : "•••• •••• " + mobileTail);
        dto.setProfilePhotoUrl(farmer.getProfilePhotoUrl());
        dto.setFarmArea(farm != null ? farm.getTotalArea() : 5.0);
        dto.setCurrentCrop("Onion");

        return dto;
    }

    @Transactional
    public FarmerProfileDto updateProfile(Long userId, FarmerProfileDto updateDto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        if (updateDto.getFullName() != null && !updateDto.getFullName().trim().isEmpty()) {
            user.setFullName(updateDto.getFullName().trim());
        }
        if (updateDto.getMobile() != null && !updateDto.getMobile().trim().isEmpty()) {
            user.setMobile(updateDto.getMobile().trim());
        }
        userRepository.save(user);

        if (updateDto.getDistrict() != null) farmer.setDistrict(updateDto.getDistrict().trim());
        if (updateDto.getTaluka() != null) farmer.setTaluka(updateDto.getTaluka().trim());
        if (updateDto.getVillage() != null) farmer.setVillage(updateDto.getVillage().trim());
        if (updateDto.getAge() != null) farmer.setAge(updateDto.getAge());
        if (updateDto.getProfilePhotoUrl() != null) {
            String nextPhoto = updateDto.getProfilePhotoUrl().trim();
            if (nextPhoto.isEmpty() || nextPhoto.contains("farmer-profile.jpg")) {
                farmer.setProfilePhotoUrl(null);
            } else {
                farmer.setProfilePhotoUrl(nextPhoto);
            }
        }

        farmerRepository.save(farmer);

        return getProfileByUserId(userId);
    }
}

