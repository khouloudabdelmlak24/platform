package com.medical.platform.controller;

import com.medical.platform.dto.AlertResponse;
import com.medical.platform.service.AlertService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

// Réservé au rôle DOCTOR par la règle /api/doctor/** de SecurityConfig
@RestController
@RequestMapping("/api/doctor/alerts")
@RequiredArgsConstructor
public class DoctorAlertController {

    private final AlertService alertService;

    // Exemple : GET /api/doctor/alerts?acknowledged=false
    @GetMapping
    public ResponseEntity<List<AlertResponse>> getAll(@RequestParam(required = false) Boolean acknowledged) {
        return ResponseEntity.ok(alertService.getAll(acknowledged));
    }

    // Pastille du nombre d'alertes non traitées
    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> count() {
        return ResponseEntity.ok(Map.of("unacknowledged", alertService.countUnacknowledged()));
    }

    @PatchMapping("/{alertId}/acknowledge")
    public ResponseEntity<AlertResponse> acknowledge(@PathVariable Long alertId, HttpServletRequest httpRequest) {
        return ResponseEntity.ok(alertService.acknowledge(alertId, httpRequest));
    }
}