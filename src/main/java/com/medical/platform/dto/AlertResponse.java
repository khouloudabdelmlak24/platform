package com.medical.platform.dto;

import com.medical.platform.entity.AlertSeverity;
import com.medical.platform.entity.AlertType;

import java.time.LocalDateTime;

public record AlertResponse(
        Long id,
        Long patientId,
        Long measurementId,
        AlertType type,
        AlertSeverity severity,
        String message,
        boolean acknowledged,
        LocalDateTime acknowledgedAt,
        LocalDateTime createdAt
) {}