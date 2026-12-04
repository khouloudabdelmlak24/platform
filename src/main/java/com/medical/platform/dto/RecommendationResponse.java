package com.medical.platform.dto;

import com.medical.platform.entity.RiskLevel;

import java.time.LocalDateTime;

public record RecommendationResponse(
        Long id,
        Long patientId,
        String content,
        RiskLevel riskLevel,
        LocalDateTime createdAt
) {}