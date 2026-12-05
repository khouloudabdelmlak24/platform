package com.medical.platform.service;

import com.medical.platform.dto.AuditLogPage;
import com.medical.platform.dto.AuditLogResponse;
import com.medical.platform.entity.AuditLog;
import com.medical.platform.entity.User;
import com.medical.platform.repository.AuditLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditLogQueryService {

    private static final int MAX_SIZE = 100;

    private final AuditLogRepository auditLogRepository;

    public AuditLogPage search(String action, String email, LocalDate from, LocalDate to, int page, int size) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);

        String safeAction = action == null ? "" : action.trim();
        String safeEmail = email == null ? "" : email.trim();
        LocalDateTime start = (from == null) ? LocalDateTime.of(2000, 1, 1, 0, 0) : from.atStartOfDay();
        LocalDateTime end = (to == null) ? LocalDateTime.now().plusDays(1) : to.plusDays(1).atStartOfDay();

        Page<AuditLog> result = auditLogRepository.search(
                safeAction, safeEmail, start, end, PageRequest.of(safePage, safeSize));

        List<AuditLogResponse> content = result.getContent().stream().map(this::toResponse).toList();

        return new AuditLogPage(content, result.getNumber(), result.getSize(),
                result.getTotalElements(), result.getTotalPages());
    }

    public List<String> getActions() {
        return auditLogRepository.findDistinctActions();
    }

    private AuditLogResponse toResponse(AuditLog log) {
        User user = log.getUser();
        String name = (user == null) ? null : user.getFirstName() + " " + user.getLastName();
        String email = (user == null) ? null : user.getEmail();

        return new AuditLogResponse(
                log.getId(),
                log.getTimestamp(),
                email,
                name,
                log.getAction(),
                log.getResource(),
                log.getIpAddress(),
                log.getDetails()
        );
    }
}