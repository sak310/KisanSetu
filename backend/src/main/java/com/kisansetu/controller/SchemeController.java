package com.kisansetu.controller;

import com.kisansetu.dto.SchemeDto;
import com.kisansetu.service.SchemeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/schemes")
public class SchemeController {

    @Autowired
    private SchemeService schemeService;

    @GetMapping
    public ResponseEntity<List<SchemeDto>> getSchemes(@RequestParam(required = false) String category) {
        return ResponseEntity.ok(schemeService.getSchemes(category));
    }

    @GetMapping("/{id}")
    public ResponseEntity<SchemeDto> getSchemeById(@PathVariable Long id) {
        return ResponseEntity.ok(schemeService.getSchemeById(id));
    }
}

