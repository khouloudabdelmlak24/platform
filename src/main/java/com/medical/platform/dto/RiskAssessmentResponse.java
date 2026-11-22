package com.medical.platform.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

@Getter
@Setter
@Builder
@AllArgsConstructor
public class RiskAssessmentResponse {
    private Long id;
    private Double riskScore;
    private String riskLevel;
    private String modelVersion;
    private List<PredictResponse.RiskFactor> topFactors;
    private LocalDateTime createdAt;
}