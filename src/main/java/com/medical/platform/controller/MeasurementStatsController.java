package com.medical.platform.controller;

import com.medical.platform.dto.MeasurementStats;
import com.medical.platform.service.MeasurementStatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/patients/{patientId}/measurements/stats")
@RequiredArgsConstructor
public class MeasurementStatsController {

    private final MeasurementStatsService statsService;

    // Exemple : GET /api/patients/1/measurements/stats?from=2026-11-01&to=2026-12-31
    @GetMapping
    public ResponseEntity<MeasurementStats> getStats(
            @PathVariable Long patientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            Authentication authentication
    ) {
        return ResponseEntity.ok(statsService.getStats(patientId, from, to, authentication));
    }
}