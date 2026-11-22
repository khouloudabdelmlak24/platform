package com.medical.platform.controller;

import com.medical.platform.dto.RiskAssessmentResponse;
import com.medical.platform.service.RiskAssessmentService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class RiskAssessmentController {

    private final RiskAssessmentService riskAssessmentService;

    @PostMapping("/doctor/patients/{id}/predict")
    public ResponseEntity<RiskAssessmentResponse> predict(
            @PathVariable("id") Long patientId,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        return ResponseEntity.ok(riskAssessmentService.runPrediction(patientId, httpRequest, authentication));
    }

    @GetMapping("/patients/{id}/risk-assessments")
    public ResponseEntity<List<RiskAssessmentResponse>> getHistory(
            @PathVariable("id") Long patientId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(riskAssessmentService.getHistory(patientId, authentication));
    }
}