package com.medical.platform.controller;

import com.medical.platform.service.PatientReportService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patients/{patientId}/report")
@RequiredArgsConstructor
public class PatientReportController {

    private final PatientReportService reportService;

    @GetMapping
    public ResponseEntity<byte[]> download(
            @PathVariable Long patientId,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        byte[] pdf = reportService.generate(patientId, httpRequest, authentication);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"rapport-patient-" + patientId + ".pdf\"")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}