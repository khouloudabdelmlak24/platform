package com.medical.platform.service;

import com.medical.platform.dto.MeasurementRequest;
import com.medical.platform.dto.MeasurementResponse;
import com.medical.platform.entity.Alert;
import com.medical.platform.entity.Patient;
import com.medical.platform.entity.VitalMeasurement;
import com.medical.platform.repository.AlertRepository;
import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.VitalMeasurementRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class MeasurementService {

    private final VitalMeasurementRepository measurementRepository;
    private final PatientRepository patientRepository;
    private final AuditService auditService;
    private final AlertRuleService alertRuleService;
    private final AlertRepository alertRepository;

    /** Ancienne signature conservée : toutes les mesures, sans filtre. */
    public List<MeasurementResponse> getMeasurementsForPatient(Long patientId, Authentication authentication) {
        return getMeasurementsForPatient(patientId, null, null, authentication);
    }

    /** from et to sont optionnels (dates incluses). */
    public List<MeasurementResponse> getMeasurementsForPatient(Long patientId, LocalDate from, LocalDate to,
                                                               Authentication authentication) {
        checkAccess(patientId, authentication);

        if (from != null && to != null && from.isAfter(to)) {
            throw new IllegalArgumentException("La date de début doit être antérieure ou égale à la date de fin");
        }

        List<VitalMeasurement> list;
        if (from == null && to == null) {
            list = measurementRepository.findByPatientIdOrderByMeasurementDateDesc(patientId);
        } else {
            LocalDateTime start = (from != null) ? from.atStartOfDay() : LocalDateTime.of(1900, 1, 1, 0, 0);
            LocalDateTime end = (to != null) ? to.atTime(LocalTime.MAX) : LocalDateTime.of(2999, 12, 31, 23, 59, 59);
            list = measurementRepository
                    .findByPatientIdAndMeasurementDateBetweenOrderByMeasurementDateDesc(patientId, start, end);
        }

        return list.stream().map(this::toResponse).toList();
    }

    @Transactional
    public MeasurementResponse addMeasurement(Long patientId, MeasurementRequest request,
                                              HttpServletRequest httpRequest, Authentication authentication) {
        checkAccess(patientId, authentication);
        validateBloodPressure(request);

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient non trouvé avec l'id : " + patientId));

        // La mesure précédente, lue AVANT d'enregistrer la nouvelle
        VitalMeasurement previous = measurementRepository
                .findFirstByPatientIdOrderByMeasurementDateDesc(patientId).orElse(null);

        VitalMeasurement measurement = new VitalMeasurement();
        measurement.setPatient(patient);
        applyRequest(measurement, request);

        measurementRepository.save(measurement);

        createAlerts(measurement, previous);

        auditService.log(
                patient.getUser(),
                "ADD_MEASUREMENT",
                "VitalMeasurement",
                "Nouvelle mesure ajoutée pour le patient id " + patientId,
                httpRequest
        );

        return toResponse(measurement);
    }

    @Transactional
    public MeasurementResponse updateMeasurement(Long patientId, Long measurementId, MeasurementRequest request,
                                                 HttpServletRequest httpRequest, Authentication authentication) {
        checkAccess(patientId, authentication);
        validateBloodPressure(request);

        VitalMeasurement measurement = findOwnedMeasurement(patientId, measurementId);
        applyRequest(measurement, request);
        // saveAndFlush : l'IMC est recalculé avant l'évaluation des règles
        measurementRepository.saveAndFlush(measurement);

        // On recalcule les alertes de cette mesure
        alertRepository.deleteByMeasurementId(measurementId);
        VitalMeasurement previous = measurementRepository
                .findFirstByPatientIdAndMeasurementDateBeforeOrderByMeasurementDateDesc(
                        patientId, measurement.getMeasurementDate())
                .orElse(null);
        createAlerts(measurement, previous);

        auditService.log(
                measurement.getPatient().getUser(),
                "UPDATE_MEASUREMENT",
                "VitalMeasurement",
                "Mesure " + measurementId + " modifiée pour le patient id " + patientId,
                httpRequest
        );

        return toResponse(measurement);
    }

    public void deleteMeasurement(Long patientId, Long measurementId,
                                  HttpServletRequest httpRequest, Authentication authentication) {
        checkAccess(patientId, authentication);

        VitalMeasurement measurement = findOwnedMeasurement(patientId, measurementId);
        // Les alertes liées sont supprimées par la base (ON DELETE CASCADE)
        measurementRepository.delete(measurement);

        auditService.log(
                measurement.getPatient().getUser(),
                "DELETE_MEASUREMENT",
                "VitalMeasurement",
                "Mesure " + measurementId + " supprimée pour le patient id " + patientId,
                httpRequest
        );
    }

    // ---------- Aides privées ----------

    private void createAlerts(VitalMeasurement measurement, VitalMeasurement previous) {
        List<Alert> alerts = alertRuleService.evaluate(measurement, previous);
        if (!alerts.isEmpty()) {
            alertRepository.saveAll(alerts);
        }
    }

    private void applyRequest(VitalMeasurement measurement, MeasurementRequest request) {
        measurement.setSystolicPressure(request.getSystolicPressure());
        measurement.setDiastolicPressure(request.getDiastolicPressure());
        measurement.setBloodGlucose(request.getBloodGlucose());
        measurement.setCholesterol(request.getCholesterol());
        measurement.setWeight(request.getWeight());
        measurement.setHeight(request.getHeight());
    }

    private void validateBloodPressure(MeasurementRequest request) {
        if (request.getSystolicPressure() != null && request.getDiastolicPressure() != null
                && request.getSystolicPressure() <= request.getDiastolicPressure()) {
            throw new IllegalArgumentException("La pression systolique doit être supérieure à la pression diastolique");
        }
    }

    /** Retourne la mesure si elle existe ET appartient bien à ce patient, sinon 404. */
    private VitalMeasurement findOwnedMeasurement(Long patientId, Long measurementId) {
        VitalMeasurement measurement = measurementRepository.findById(measurementId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Mesure introuvable"));

        if (!measurement.getPatient().getId().equals(patientId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Mesure introuvable");
        }
        return measurement;
    }

    /**
     * Un DOCTOR peut consulter n'importe quel patient.
     * Un PATIENT ne peut consulter que son propre dossier.
     */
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
            throw new org.springframework.security.access.AccessDeniedException(
                    "Vous n'avez pas accès aux données de ce patient"
            );
        }
    }

    private MeasurementResponse toResponse(VitalMeasurement measurement) {
        return MeasurementResponse.builder()
                .id(measurement.getId())
                .systolicPressure(measurement.getSystolicPressure())
                .diastolicPressure(measurement.getDiastolicPressure())
                .bloodGlucose(measurement.getBloodGlucose())
                .cholesterol(measurement.getCholesterol())
                .weight(measurement.getWeight())
                .height(measurement.getHeight())
                .bmi(measurement.getBmi())
                .riskLevel(measurement.getRiskLevel())
                .riskScore(measurement.getRiskScore())
                .riskFactors(measurement.getRiskFactors())
                .measurementDate(measurement.getMeasurementDate())
                .build();
    }
}