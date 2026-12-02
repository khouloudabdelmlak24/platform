package com.medical.platform.controller;

import com.medical.platform.dto.MeasurementRequest;
import com.medical.platform.dto.MeasurementResponse;
import com.medical.platform.service.MeasurementService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/patients/{patientId}/measurements")
@RequiredArgsConstructor
public class MeasurementController {

    private final MeasurementService measurementService;

    // Exemple : GET /api/patients/1/measurements?from=2026-12-01&to=2026-12-31
    @GetMapping
    public ResponseEntity<List<MeasurementResponse>> getMeasurements(
            @PathVariable Long patientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            Authentication authentication
    ) {
        return ResponseEntity.ok(measurementService.getMeasurementsForPatient(patientId, from, to, authentication));
    }

    @PostMapping
    public ResponseEntity<MeasurementResponse> addMeasurement(
            @PathVariable Long patientId,
            @Valid @RequestBody MeasurementRequest request,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        return ResponseEntity.ok(measurementService.addMeasurement(patientId, request, httpRequest, authentication));
    }

    @PutMapping("/{measurementId}")
    public ResponseEntity<MeasurementResponse> updateMeasurement(
            @PathVariable Long patientId,
            @PathVariable Long measurementId,
            @Valid @RequestBody MeasurementRequest request,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                measurementService.updateMeasurement(patientId, measurementId, request, httpRequest, authentication));
    }

    @DeleteMapping("/{measurementId}")
    public ResponseEntity<Void> deleteMeasurement(
            @PathVariable Long patientId,
            @PathVariable Long measurementId,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        measurementService.deleteMeasurement(patientId, measurementId, httpRequest, authentication);
        return ResponseEntity.noContent().build();
    }
}