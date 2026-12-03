package com.medical.platform.controller;

import com.medical.platform.dto.LifestyleRequest;
import com.medical.platform.dto.LifestyleResponse;
import com.medical.platform.service.LifestyleService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/patients/{patientId}/lifestyle")
@RequiredArgsConstructor
public class LifestyleController {

    private final LifestyleService lifestyleService;

    @GetMapping
    public ResponseEntity<LifestyleResponse> getLifestyle(
            @PathVariable Long patientId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lifestyleService.getLifestyle(patientId, authentication));
    }

    @PutMapping
    public ResponseEntity<LifestyleResponse> saveLifestyle(
            @PathVariable Long patientId,
            @Valid @RequestBody LifestyleRequest request,
            HttpServletRequest httpRequest,
            Authentication authentication
    ) {
        return ResponseEntity.ok(lifestyleService.saveLifestyle(patientId, request, httpRequest, authentication));
    }
}