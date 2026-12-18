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
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;
import java.util.Base64;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class FarmerService {

    private static final long MAX_PHOTO_BYTES = 3L * 1024L * 1024L;
    private static final Set<String> ALLOWED_PHOTO_EXT = new HashSet<>(Arrays.asList("jpg", "jpeg", "png", "webp"));

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Value("${kisansetu.profile.upload-dir:uploads/profile-photos}")
    private String profileUploadDir;

    public static class ProtectedPhotoPayload {
        public final byte[] bytes;
        public final String contentType;
        public ProtectedPhotoPayload(byte[] bytes, String contentType) {
            this.bytes = bytes;
            this.contentType = contentType;
        }
    }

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
        dto.setEmail(user.getEmail());
        dto.setCreatedAt(user.getCreatedAt() != null ? user.getCreatedAt() : farmer.getCreatedAt());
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
        dto.setFarmArea(farm != null ? farm.getTotalArea() : null);
        dto.setLandUnit(farm != null && farm.getLandUnit() != null ? farm.getLandUnit() : "ACRE");
        dto.setCurrentCrop(farm != null && farm.getCurrentCrops() != null && !farm.getCurrentCrops().trim().isEmpty()
                ? farm.getCurrentCrops().trim()
                : null);
        if (farm != null) {
            dto.setCultivatedArea(farm.getCultivatedArea());
            dto.setIrrigatedArea(farm.getIrrigatedArea());
            dto.setRainfedArea(farm.getRainfedArea());
            dto.setSoilType(farm.getSoilType());
            dto.setIrrigationType(farm.getIrrigationType());
            dto.setFarmingMethod(farm.getFarmingMethod());
            dto.setSoilFertility(farm.getSoilFertility());
            dto.setWaterAvailability(farm.getWaterAvailability());
            dto.setWaterSource(farm.getWaterSource());
            dto.setFarmName(farm.getFarmName());
            dto.setPreferredCrops(farm.getPreferredCrops());
            dto.setPreviousCrops(farm.getPreviousCrops());
            dto.setSowingSeason(farm.getSowingSeason());
            dto.setExpectedSowingDate(farm.getExpectedSowingDate());
            dto.setExpectedHarvestPeriod(farm.getExpectedHarvestPeriod());
        }
        dto.setUpdatedAt(farm != null && farm.getUpdatedAt() != null ? farm.getUpdatedAt() : farmer.getUpdatedAt());
        dto.setIsDemo(Boolean.TRUE.equals(user.getIsDemo()) || Boolean.TRUE.equals(farmer.getIsDemo()));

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
            if (userRepository.existsByMobileAndIdNot(cleanMob, user.getId())) {
                throw new BadRequestException("Mobile number '" + cleanMob + "' is already registered to another account.");
            }
            user.setMobile(cleanMob);
        }
        if (updateDto.getEmail() != null) {
            String cleanEmail = updateDto.getEmail().trim();
            if (!cleanEmail.isEmpty()) {
                if (!cleanEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                    throw new BadRequestException("Please enter a valid email address.");
                }
                if (userRepository.existsByEmailIgnoreCaseAndIdNot(cleanEmail, user.getId())) {
                    throw new BadRequestException("Email '" + cleanEmail + "' is already registered to another account.");
                }
            }
            user.setEmail(cleanEmail.isEmpty() ? null : cleanEmail);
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
                deleteStoredPhotoQuietly(farmer.getProfilePhotoPath());
                farmer.setProfilePhotoPath(null);
                farmer.setProfilePhotoUrl(null);
            } else if (!nextPhoto.equals(farmer.getProfilePhotoUrl())) {
                farmer.setProfilePhotoUrl(nextPhoto);
            }
        }

        farmerRepository.save(farmer);
        return getProfileByUserId(userId);
    }

    @Transactional
    public FarmerProfileDto uploadProfilePhoto(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Please choose an image file (JPG, PNG, or WEBP).");
        }
        if (file.getSize() > MAX_PHOTO_BYTES) {
            throw new BadRequestException("Profile photo size must not exceed 3 MB.");
        }
        String origName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "";
        String contentType = file.getContentType() != null ? file.getContentType() : "";
        String ext = resolvePhotoExt(origName, contentType);
        if (!ALLOWED_PHOTO_EXT.contains(ext)) {
            throw new BadRequestException("Only JPG, JPEG, PNG, or WEBP profile photos are allowed.");
        }

        byte[] rawBytes;
        try {
            rawBytes = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Failed to read uploaded profile photo.");
        }

        if ("webp".equals(ext)) {
            boolean isWebp = rawBytes.length >= 12
                    && rawBytes[0] == 'R' && rawBytes[1] == 'I' && rawBytes[2] == 'F' && rawBytes[3] == 'F'
                    && rawBytes[8] == 'W' && rawBytes[9] == 'E' && rawBytes[10] == 'B' && rawBytes[11] == 'P';
            if (!isWebp) {
                throw new BadRequestException("Uploaded WEBP image is invalid or corrupted.");
            }
        } else {
            try {
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(rawBytes));
                if (img == null || img.getWidth() < 16 || img.getHeight() < 16) {
                    throw new BadRequestException("Uploaded profile photo is corrupted or invalid.");
                }
            } catch (IOException e) {
                throw new BadRequestException("Uploaded profile photo could not be decoded.");
            }
        }

        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        try {
            Path farmerDir = Paths.get(profileUploadDir, String.valueOf(farmer.getId())).toAbsolutePath().normalize();
            Files.createDirectories(farmerDir);
            Path target = farmerDir.resolve(UUID.randomUUID().toString() + "." + ext);
            Files.copy(new ByteArrayInputStream(rawBytes), target, StandardCopyOption.REPLACE_EXISTING);

            deleteStoredPhotoQuietly(farmer.getProfilePhotoPath());
            farmer.setProfilePhotoPath(target.toString());
            farmer.setProfilePhotoUrl("/api/v1/farmer/profile/photo");
            farmerRepository.save(farmer);
            return getProfileByUserId(userId);
        } catch (IOException e) {
            throw new RuntimeException("Unable to store profile photo on server.");
        }
    }

    @Transactional(readOnly = true)
    public ProtectedPhotoPayload loadProtectedProfilePhotoByUserId(Long userId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        return readPhotoPayload(farmer);
    }

    @Transactional(readOnly = true)
    public ProtectedPhotoPayload loadProtectedProfilePhotoByFarmerId(Long farmerId) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "id", farmerId));
        return readPhotoPayload(farmer);
    }

    private ProtectedPhotoPayload readPhotoPayload(Farmer farmer) {
        if (farmer.getProfilePhotoPath() != null && !farmer.getProfilePhotoPath().trim().isEmpty()) {
            Path p = Paths.get(farmer.getProfilePhotoPath()).toAbsolutePath().normalize();
            if (Files.exists(p) && Files.isRegularFile(p)) {
                try {
                    String lower = p.getFileName().toString().toLowerCase();
                    String mime = lower.endsWith(".png") ? "image/png"
                            : (lower.endsWith(".webp") ? "image/webp" : "image/jpeg");
                    return new ProtectedPhotoPayload(Files.readAllBytes(p), mime);
                } catch (IOException e) {
                    throw new RuntimeException("Could not read saved profile photo.");
                }
            }
        }
        String url = farmer.getProfilePhotoUrl();
        if (url != null && url.startsWith("data:image/")) {
            int comma = url.indexOf(',');
            int semi = url.indexOf(';');
            if (comma > 11 && semi > 5 && semi < comma) {
                String mime = url.substring(5, semi);
                byte[] bytes = Base64.getDecoder().decode(url.substring(comma + 1));
                return new ProtectedPhotoPayload(bytes, mime);
            }
        }
        throw new ResourceNotFoundException("ProfilePhoto", "farmerId", farmer.getId());
    }

    private String resolvePhotoExt(String origName, String contentType) {
        int dot = origName.lastIndexOf('.');
        String ext = (dot >= 0 && dot < origName.length() - 1) ? origName.substring(dot + 1).toLowerCase() : "";
        if (ALLOWED_PHOTO_EXT.contains(ext)) return ext;
        if ("image/png".equalsIgnoreCase(contentType)) return "png";
        if ("image/webp".equalsIgnoreCase(contentType)) return "webp";
        if ("image/jpeg".equalsIgnoreCase(contentType) || "image/jpg".equalsIgnoreCase(contentType)) return "jpg";
        return "";
    }

    private void deleteStoredPhotoQuietly(String pathStr) {
        if (pathStr == null || pathStr.trim().isEmpty()) return;
        try {
            Files.deleteIfExists(Paths.get(pathStr).toAbsolutePath().normalize());
        } catch (Exception ignored) {}
    }
}
