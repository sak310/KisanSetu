package com.kisansetu.service;

import com.kisansetu.dto.AuthResponse;
import com.kisansetu.dto.LoginRequest;
import com.kisansetu.dto.RegisterRequest;
import com.kisansetu.entity.AdminAuditLog;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.repository.AdminAuditLogRepository;
import com.kisansetu.repository.FarmRepository;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.repository.UserRepository;
import com.kisansetu.security.JwtTokenProvider;
import com.kisansetu.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    @Autowired
    private AuthenticationManager authenticationManager;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private AdminAuditLogRepository adminAuditLogRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Autowired(required = false)
    private CommunicationService communicationService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String cleanUsername = request.getUsername() != null ? request.getUsername().trim() : "";
        String cleanMobile = request.getMobile() != null ? request.getMobile().trim() : "";
        String cleanEmail = request.getEmail() != null ? request.getEmail().trim() : "";

        if (userRepository.existsByUsernameIgnoreCase(cleanUsername)) {
            throw new BadRequestException("Username '" + cleanUsername + "' is already taken.");
        }
        if (userRepository.existsByMobile(cleanMobile)) {
            throw new BadRequestException("Mobile number '" + cleanMobile + "' is already registered.");
        }
        if (!cleanEmail.isEmpty()) {
            if (!cleanEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
                throw new BadRequestException("Please enter a valid email address.");
            }
            if (userRepository.existsByEmailIgnoreCase(cleanEmail)) {
                throw new BadRequestException("Email '" + cleanEmail + "' is already registered.");
            }
        }

        // 1. Public registration ALWAYS creates ROLE_FARMER (never ADMIN)
        User user = new User(
                cleanUsername,
                passwordEncoder.encode(request.getPassword()),
                request.getFullName().trim(),
                cleanMobile,
                "FARMER"
        );
        user.setEmail(cleanEmail.isEmpty() ? null : cleanEmail);
        user.setActive(true);
        user.setIsDemo(false);
        User savedUser = userRepository.save(user);

        // 2. Create and Save Farmer Profile
        Farmer farmer = new Farmer(
                savedUser,
                request.getDistrict().trim(),
                request.getTaluka().trim(),
                request.getVillage().trim()
        );
        farmer.setIsDemo(false);
        if (request.getAge() != null) farmer.setAge(request.getAge());
        if (request.getAadhaar() != null && !request.getAadhaar().trim().isEmpty()) {
            farmer.setAadhaarHash(passwordEncoder.encode(request.getAadhaar()));
        }
        farmer.setProfilePhotoUrl(null);
        Farmer savedFarmer = farmerRepository.save(farmer);

        // 3. Create Default Farm for the New Farmer
        Farm defaultFarm = new Farm();
        defaultFarm.setFarmer(savedFarmer);
        defaultFarm.setFarmName(savedUser.getFullName() + "'s Farm");
        defaultFarm.setIsDemo(false);
        farmRepository.save(defaultFarm);

        // 4. Notify active administrators of the newly registered genuine farmer
        if (communicationService != null) {
            communicationService.notifyAdmins(
                    "NEW_FARMER_REGISTERED",
                    "NEW_FARMER_" + savedFarmer.getId(),
                    "New Farmer Registered: " + savedUser.getFullName(),
                    "नवीन शेतकरी नोंदणी: " + savedUser.getFullName(),
                    "नया किसान पंजीकरण: " + savedUser.getFullName(),
                    savedUser.getFullName() + " (@" + savedUser.getUsername() + ") registered from "
                            + savedFarmer.getDistrict() + " (" + savedFarmer.getVillage() + ").",
                    savedUser.getFullName() + " (@" + savedUser.getUsername() + ") यांनी "
                            + savedFarmer.getDistrict() + " मधून नोंदणी केली.",
                    savedUser.getFullName() + " (@" + savedUser.getUsername() + ") ने "
                            + savedFarmer.getDistrict() + " से पंजीकरण किया।",
                    "farmer-detail.html?id=" + savedFarmer.getId(),
                    savedFarmer.getId()
            );
        }

        // 5. Authenticate & Generate JWT Token
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(savedUser.getUsername(), request.getPassword())
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        return populateAuthResponse(jwt, savedUser, savedFarmer, "Registration successful");
    }

    public AuthResponse login(LoginRequest request) {
        String uname = request.getUsername() != null ? request.getUsername().trim() : "";
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(uname, request.getPassword())
        );

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new BadRequestException("User record not found"));

        if ("ADMIN".equalsIgnoreCase(user.getRole())) {
            SecurityContextHolder.clearContext();
            throw new AccessDeniedException("Administrator accounts must log in via the Admin Portal.");
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        Farmer farmer = farmerRepository.findByUserId(user.getId()).orElse(null);
        return populateAuthResponse(jwt, user, farmer, "Login successful");
    }

    public AuthResponse adminLogin(LoginRequest request, String clientIp) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new BadRequestException("User record not found"));

        if (!"ADMIN".equalsIgnoreCase(user.getRole())) {
            SecurityContextHolder.clearContext();
            throw new AccessDeniedException("Access denied: Administrator privileges required.");
        }

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        AdminAuditLog audit = new AdminAuditLog();
        audit.setAdminUserId(user.getId());
        audit.setAdminUsername(user.getUsername());
        audit.setActionType("ADMIN_LOGIN");
        audit.setTargetType("USER");
        audit.setTargetId(String.valueOf(user.getId()));
        audit.setDetails("Administrator signed into KisanSetu Admin Panel");
        audit.setIpAddress(clientIp);
        adminAuditLogRepository.save(audit);

        return new AuthResponse(
                jwt,
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                "ADMIN",
                "",
                "Admin login successful"
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof UserPrincipal)) {
            throw new BadRequestException("Not authenticated");
        }

        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new BadRequestException("User record not found"));

        Farmer farmer = farmerRepository.findByUserId(user.getId()).orElse(null);
        return populateAuthResponse(null, user, farmer, "User authenticated");
    }

    private AuthResponse populateAuthResponse(String jwt, User user, Farmer farmer, String message) {
        AuthResponse response = new AuthResponse(
                jwt,
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                farmer != null ? farmer.getDistrict() : "",
                message
        );
        response.setMobile(user.getMobile());
        response.setEmail(user.getEmail());
        boolean demoFlag = Boolean.TRUE.equals(user.getIsDemo()) || (farmer != null && Boolean.TRUE.equals(farmer.getIsDemo()));
        response.setIsDemo(demoFlag);
        if (user.getCreatedAt() != null) {
            response.setCreatedAt(user.getCreatedAt().toString());
        }
        if (farmer != null) {
            response.setAge(farmer.getAge());
            response.setTaluka(farmer.getTaluka());
            response.setVillage(farmer.getVillage());
            response.setProfilePhotoUrl(farmer.getProfilePhotoUrl());
        }
        return response;
    }
}
