package com.medical.platform.controller;

import com.medical.platform.dto.PatientRiskSummary;
import com.medical.platform.service.RiskAssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/doctor/risk-assessments")
@RequiredArgsConstructor
public class DoctorRiskController {

    private final RiskAssessmentService riskAssessmentService;

    // Derniere evaluation de chaque patient (reserve au medecin par /api/doctor/**)
    @GetMapping("/latest")
    public List<PatientRiskSummary> latest() {
        return riskAssessmentService.getLatestForAllPatients();
    }
}