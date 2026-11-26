package com.medical.platform.dto;

import java.time.LocalDateTime;

public record PatientRiskSummary(
        Long patientId,
        Double riskScore,
        String riskLevel,
        LocalDateTime createdAt
) {}