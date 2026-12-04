package com.medical.platform.controller;

import com.medical.platform.dto.RecommendationResponse;
import com.medical.platform.service.RecommendationService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patients/{patientId}/recommendations")
@RequiredArgsConstructor
public class RecommendationController {

    private final RecommendationService recommendationService;

    @GetMapping
    public ResponseEntity<List<RecommendationResponse>> getRecommendations(
            @PathVariable Long patientId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(recommendationService.getForPatient(patientId, authentication));
    }

    // Recalcule les conseils à partir des données actuelles du patient
    @PostMapping
    public ResponseEntity<List<RecommendationResponse>> regenerate(
            @PathVariable Long patientId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(recommendationService.regenerate(patientId, authentication));
    }
}