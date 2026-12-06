package com.kisansetu.service;

import com.kisansetu.dto.AuthResponse;
import com.kisansetu.dto.LoginRequest;
import com.kisansetu.dto.RegisterRequest;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.repository.FarmRepository;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.repository.UserRepository;
import com.kisansetu.security.JwtTokenProvider;
import com.kisansetu.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import javax.annotation.PostConstruct;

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
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtTokenProvider tokenProvider;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new BadRequestException("Username '" + request.getUsername() + "' is already taken.");
        }
        if (userRepository.existsByMobile(request.getMobile())) {
            throw new BadRequestException("Mobile number '" + request.getMobile() + "' is already registered.");
        }

        // 1. Create and Save User
        User user = new User(
                request.getUsername(),
                passwordEncoder.encode(request.getPassword()),
                request.getFullName(),
                request.getMobile(),
                "FARMER"
        );
        User savedUser = userRepository.save(user);

        // 2. Create and Save Farmer Profile
        Farmer farmer = new Farmer(
                savedUser,
                request.getDistrict(),
                request.getTaluka(),
                request.getVillage()
        );
        if (request.getAge() != null) farmer.setAge(request.getAge());
        if (request.getAadhaar() != null && !request.getAadhaar().trim().isEmpty()) {
            farmer.setAadhaarHash(passwordEncoder.encode(request.getAadhaar()));
        }
        farmer.setProfilePhotoUrl(null);
        Farmer savedFarmer = farmerRepository.save(farmer);

        // 3. Create Default Farm for the New Farmer
        Farm defaultFarm = new Farm();
        defaultFarm.setFarmer(savedFarmer);
        defaultFarm.setFarmName(request.getFullName() + "'s Farm");
        farmRepository.save(defaultFarm);

        // 4. Authenticate & Generate JWT Token
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );
        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);

        AuthResponse response = new AuthResponse(
                jwt,
                savedUser.getId(),
                savedUser.getUsername(),
                savedUser.getFullName(),
                savedUser.getRole(),
                savedFarmer.getDistrict(),
                "Registration successful"
        );
        response.setMobile(savedUser.getMobile());
        response.setAge(savedFarmer.getAge());
        response.setTaluka(savedFarmer.getTaluka());
        response.setVillage(savedFarmer.getVillage());
        response.setProfilePhotoUrl(null);
        return response;
    }

    public AuthResponse login(LoginRequest request) {
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.getUsername(), request.getPassword())
        );

        SecurityContextHolder.getContext().setAuthentication(authentication);
        String jwt = tokenProvider.generateToken(authentication);
        UserPrincipal userPrincipal = (UserPrincipal) authentication.getPrincipal();

        User user = userRepository.findById(userPrincipal.getId())
                .orElseThrow(() -> new BadRequestException("User record not found"));

        Farmer farmer = farmerRepository.findByUserId(user.getId()).orElse(null);

        AuthResponse response = new AuthResponse(
                jwt,
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                farmer != null ? farmer.getDistrict() : "",
                "Login successful"
        );
        response.setMobile(user.getMobile());
        if (farmer != null) {
            response.setAge(farmer.getAge());
            response.setTaluka(farmer.getTaluka());
            response.setVillage(farmer.getVillage());
            response.setProfilePhotoUrl(farmer.getProfilePhotoUrl());
        }
        return response;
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

        AuthResponse response = new AuthResponse(
                null,
                user.getId(),
                user.getUsername(),
                user.getFullName(),
                user.getRole(),
                farmer != null ? farmer.getDistrict() : "",
                "User authenticated"
        );
        response.setMobile(user.getMobile());
        if (farmer != null) {
            response.setAge(farmer.getAge());
            response.setTaluka(farmer.getTaluka());
            response.setVillage(farmer.getVillage());
            response.setProfilePhotoUrl(farmer.getProfilePhotoUrl());
        }
        return response;
    }
}

