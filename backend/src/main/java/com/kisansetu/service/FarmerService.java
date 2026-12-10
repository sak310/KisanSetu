package com.kisansetu.service;

import com.kisansetu.dto.FarmerProfileDto;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import com.kisansetu.exception.BadRequestException;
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

    @Transactional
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
        dto.setState(farmer.getState() != null ? farmer.getState() : "Maharashtra");
        dto.setDistrict(farmer.getDistrict());
        dto.setTaluka(farmer.getTaluka());
        dto.setVillage(farmer.getVillage());
        dto.setPreferredLanguage(farmer.getPreferredLanguage() != null ? farmer.getPreferredLanguage() : "en");
        dto.setAge(farmer.getAge());
        String mobileTail = (user.getMobile() != null && user.getMobile().length() >= 4)
                ? user.getMobile().substring(user.getMobile().length() - 4)
                : "XXXX";
        dto.setMaskedAadhaar("•••• •••• " + mobileTail);
        dto.setProfilePhotoUrl(farmer.getProfilePhotoUrl());
        dto.setFarmArea(farm != null ? farm.getTotalArea() : 5.0);
        dto.setLandUnit(farm != null && farm.getLandUnit() != null ? farm.getLandUnit() : "ACRE");
        dto.setCurrentCrop(farm != null && farm.getCurrentCrops() != null && !farm.getCurrentCrops().trim().isEmpty()
                ? farm.getCurrentCrops().split(",")[0].trim()
                : "Onion");
        dto.setUpdatedAt(farmer.getUpdatedAt());

        return dto;
    }

    @Transactional
    public FarmerProfileDto updateProfile(Long userId, FarmerProfileDto updateDto) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", userId));

        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        if (updateDto.getFullName() != null) {
            String name = updateDto.getFullName().trim();
            if (name.length() < 2 || name.length() > 120) {
                throw new BadRequestException("Farmer name must be between 2 and 120 characters.");
            }
            user.setFullName(name);
        }
        if (updateDto.getMobile() != null) {
            String cleanMob = updateDto.getMobile().trim();
            if (!cleanMob.matches("^[6-9]\\d{9}$")) {
                throw new BadRequestException("Please enter a valid 10-digit Indian mobile number.");
            }
            user.setMobile(cleanMob);
        }
        userRepository.save(user);

        if (updateDto.getState() != null && !updateDto.getState().trim().isEmpty()) {
            farmer.setState(updateDto.getState().trim());
        }
        if (updateDto.getDistrict() != null && !updateDto.getDistrict().trim().isEmpty()) {
            farmer.setDistrict(updateDto.getDistrict().trim());
        }
        if (updateDto.getTaluka() != null && !updateDto.getTaluka().trim().isEmpty()) {
            farmer.setTaluka(updateDto.getTaluka().trim());
        }
        if (updateDto.getVillage() != null && !updateDto.getVillage().trim().isEmpty()) {
            farmer.setVillage(updateDto.getVillage().trim());
        }
        if (updateDto.getPreferredLanguage() != null) {
            String lang = updateDto.getPreferredLanguage().trim().toLowerCase();
            if (lang.equals("en") || lang.equals("mr") || lang.equals("hi")) {
                farmer.setPreferredLanguage(lang);
            }
        }
        if (updateDto.getAge() != null) {
            if (updateDto.getAge() < 18 || updateDto.getAge() > 110) {
                throw new BadRequestException("Age must be between 18 and 110.");
            }
            farmer.setAge(updateDto.getAge());
        }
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
