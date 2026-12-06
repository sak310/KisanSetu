package com.kisansetu.service;

import com.kisansetu.dto.SchemeDto;
import com.kisansetu.entity.Scheme;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.SchemeRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

@Service
public class SchemeService {

    @Autowired
    private SchemeRepository schemeRepository;

    @Transactional(readOnly = true)
    public List<SchemeDto> getSchemes(String category) {
        List<Scheme> list;
        if (category != null && !category.trim().isEmpty() && !category.equalsIgnoreCase("all")) {
            list = schemeRepository.findByCategoryIgnoreCaseAndIsActiveTrue(category.trim());
        } else {
            list = schemeRepository.findByIsActiveTrue();
        }
        return list.stream().map(this::mapToDto).collect(Collectors.toList());
    }

    @Transactional(readOnly = true)
    public SchemeDto getSchemeById(Long id) {
        Scheme scheme = schemeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Scheme", "id", id));
        return mapToDto(scheme);
    }

    private SchemeDto mapToDto(Scheme scheme) {
        SchemeDto dto = new SchemeDto();
        dto.setId(scheme.getId());
        dto.setTitle(scheme.getTitle());
        dto.setTitleMr(scheme.getTitleMr());
        dto.setTitleHi(scheme.getTitleHi());
        dto.setCategory(scheme.getCategory());
        dto.setShortDescription(scheme.getShortDescription());
        dto.setFullDescription(scheme.getFullDescription());
        dto.setEligibility(scheme.getEligibility());
        dto.setBenefits(scheme.getBenefits());
        dto.setApplicationLink(scheme.getApplicationLink());
        dto.setImageUrl(scheme.getImageUrl());
        return dto;
    }
}

