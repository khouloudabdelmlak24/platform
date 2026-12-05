package com.medical.platform.dto;

import java.time.LocalDateTime;

public record AuditLogResponse(
        Long id,
        LocalDateTime timestamp,
        String userEmail,
        String userName,
        String action,
        String resource,
        String ipAddress,
        String details
) {
}