package com.medical.platform.controller;

import com.medical.platform.dto.AlertResponse;
import com.medical.platform.service.AlertService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/patients/{patientId}/alerts")
@RequiredArgsConstructor
public class PatientAlertController {

    private final AlertService alertService;

    // Exemple : GET /api/patients/1/alerts?acknowledged=false
    @GetMapping
    public ResponseEntity<List<AlertResponse>> getAlerts(
            @PathVariable Long patientId,
            @RequestParam(required = false) Boolean acknowledged,
            Authentication authentication
    ) {
        return ResponseEntity.ok(alertService.getForPatient(patientId, acknowledged, authentication));
    }
}