package com.medical.platform.service;

import com.medical.platform.dto.AlertResponse;
import com.medical.platform.entity.Alert;
import com.medical.platform.entity.Patient;
import com.medical.platform.repository.AlertRepository;
import com.medical.platform.repository.PatientRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AlertService {

    private final AlertRepository alertRepository;
    private final PatientRepository patientRepository;
    private final AuditService auditService;

    /** Alertes d'un patient. acknowledged = null : toutes ; true/false : filtrées. */
    @Transactional(readOnly = true)
    public List<AlertResponse> getForPatient(Long patientId, Boolean acknowledged, Authentication authentication) {
        checkAccess(patientId, authentication);

        List<Alert> alerts = (acknowledged == null)
                ? alertRepository.findByPatientIdOrderByCreatedAtDesc(patientId)
                : alertRepository.findByPatientIdAndAcknowledgedOrderByCreatedAtDesc(patientId, acknowledged);

        return alerts.stream().map(this::toResponse).toList();
    }

    /** Centre d'alertes du médecin : toutes les alertes de tous les patients. */
    @Transactional(readOnly = true)
    public List<AlertResponse> getAll(Boolean acknowledged) {
        List<Alert> alerts = (acknowledged == null)
                ? alertRepository.findAllByOrderByCreatedAtDesc()
                : alertRepository.findByAcknowledgedOrderByCreatedAtDesc(acknowledged);

        return alerts.stream().map(this::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public long countUnacknowledged() {
        return alertRepository.countByAcknowledgedFalse();
    }

    @Transactional
    public AlertResponse acknowledge(Long alertId, HttpServletRequest httpRequest) {
        Alert alert = alertRepository.findById(alertId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Alerte introuvable"));

        // Déjà acquittée : on ne change rien
        if (!alert.isAcknowledged()) {
            alert.setAcknowledged(true);
            alert.setAcknowledgedAt(LocalDateTime.now());
            alertRepository.save(alert);

            auditService.log(
                    alert.getPatient().getUser(),
                    "ACKNOWLEDGE_ALERT",
                    "Alert",
                    "Alerte " + alertId + " acquittée pour le patient id " + alert.getPatient().getId(),
                    httpRequest
            );
        }

        return toResponse(alert);
    }

    /** Un médecin accède à tous les patients, un patient seulement à son propre dossier. */
    private void checkAccess(Long patientId, Authentication authentication) {
        boolean isDoctor = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_DOCTOR"));

        if (isDoctor) {
            return;
        }

        String email = authentication.getName();
        Patient patient = patientRepository.findByUserEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Patient non trouvé pour l'email : " + email));

        if (!patient.getId().equals(patientId)) {
            throw new AccessDeniedException("Vous n'avez pas accès aux données de ce patient");
        }
    }

    private AlertResponse toResponse(Alert alert) {
        return new AlertResponse(
                alert.getId(),
                alert.getPatient().getId(),
                alert.getMeasurement() != null ? alert.getMeasurement().getId() : null,
                alert.getType(),
                alert.getSeverity(),
                alert.getMessage(),
                alert.isAcknowledged(),
                alert.getAcknowledgedAt(),
                alert.getCreatedAt()
        );
    }
}