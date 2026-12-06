package com.medical.platform.service;

import com.medical.platform.dto.PatientRiskSummary;
import com.medical.platform.dto.PredictRequest;
import com.medical.platform.entity.Lifestyle;
import com.medical.platform.repository.LifestyleRepository;
import com.medical.platform.dto.PredictResponse;
import com.medical.platform.dto.RiskAssessmentResponse;
import com.medical.platform.entity.Patient;
import com.medical.platform.entity.RiskAssessment;
import com.medical.platform.entity.VitalMeasurement;
import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.RiskAssessmentRepository;
import com.medical.platform.repository.VitalMeasurementRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.Period;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RiskAssessmentService {

    private final PatientRepository patientRepository;
    private final VitalMeasurementRepository measurementRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final AiPredictionService aiPredictionService;
    private final AuditService auditService;
    private final LifestyleRepository lifestyleRepository;
    private final RecommendationService recommendationService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    public RiskAssessmentResponse runPrediction(Long patientId, HttpServletRequest httpRequest, Authentication authentication) {
        checkAccess(patientId, authentication);

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new IllegalArgumentException("Patient non trouvé avec l'id : " + patientId));

        List<VitalMeasurement> measurements = measurementRepository.findByPatientIdOrderByMeasurementDateDesc(patientId);
        if (measurements.isEmpty()) {
            throw new IllegalStateException("Aucune mesure vitale enregistrée pour ce patient : impossible de lancer une prédiction");
        }
        VitalMeasurement latest = measurements.get(0);

        if (patient.getDateOfBirth() == null) {
            throw new IllegalStateException("Date de naissance manquante pour ce patient : impossible de lancer une prédiction");
        }

        double ageYears = Period.between(patient.getDateOfBirth(), LocalDate.now()).getYears();
        int genderCode = mapGender(patient.getGender());

        Lifestyle lifestyle = lifestyleRepository.findByPatientId(patientId).orElse(null);

        PredictRequest predictRequest = PredictRequest.builder()
                .ageYears(ageYears)
                .gender(genderCode)
                .height(latest.getHeight())
                .weight(latest.getWeight())
                .systolicPressure(latest.getSystolicPressure())
                .diastolicPressure(latest.getDiastolicPressure())
                .cholesterol(mapCholesterol(latest.getCholesterol()) != null ? mapCholesterol(latest.getCholesterol()) : 1)
                .bloodGlucose(mapGlucose(latest.getBloodGlucose()))
                .smoke(LifestyleMapper.smoke(lifestyle))
                .alcohol(LifestyleMapper.alcohol(lifestyle))
                .physicalActivity(LifestyleMapper.physicalActivity(lifestyle))
                .build();

        PredictResponse prediction = aiPredictionService.predict(predictRequest);
        if (prediction == null) {
            throw new org.springframework.web.server.ResponseStatusException(
                    org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                    "Le service IA est indisponible, impossible de lancer la prédiction pour le moment");
        }

        RiskAssessment assessment = new RiskAssessment();
        assessment.setPatient(patient);
        assessment.setRiskScore(prediction.getRiskScore());
        assessment.setRiskLevel(prediction.getRiskLevel());
        assessment.setModelVersion(prediction.getModelVersion());
        try {
            assessment.setTopFactorsJson(objectMapper.writeValueAsString(prediction.getTopFactors()));
        } catch (Exception e) {
            assessment.setTopFactorsJson("[]");
        }
        riskAssessmentRepository.save(assessment);

        auditService.log(
                patient.getUser(),
                "PREDICTION_EXECUTED",
                "RiskAssessment",
                "Prédiction exécutée pour le patient id " + patientId + " (niveau : " + prediction.getRiskLevel() + ")",
                httpRequest
        );

        // Les conseils suivent toujours la derniere evaluation
        recommendationService.regenerate(patientId, authentication);
        return toResponse(assessment);
    }

    public List<RiskAssessmentResponse> getHistory(Long patientId, Authentication authentication) {
        checkAccess(patientId, authentication);
        return riskAssessmentRepository.findByPatientIdOrderByCreatedAtDesc(patientId)
                .stream()
                .map(this::toResponse)
                .toList();
    }
    // Derniere evaluation de chaque patient (pour le dashboard du medecin)
    public List<PatientRiskSummary> getLatestForAllPatients() {
        return riskAssessmentRepository.findLatestForEachPatient()
                .stream()
                .map(a -> new PatientRiskSummary(
                        a.getPatient().getId(),
                        a.getRiskScore(),
                        a.getRiskLevel(),
                        a.getCreatedAt()))
                .toList();
    }

    /**
     * Convertit le genre texte stocké en base ("Homme"/"Femme") vers la convention
     * numérique attendue par le modèle (1 = femme, 2 = homme, comme dans le dataset d'entraînement).
     */
    private int mapGender(String gender) {
        if (gender == null) return 1;
        return gender.equalsIgnoreCase("Homme") ? 2 : 1;
    }

    /**
     * Le cholestérol/glycémie sont stockés en g/L côté application, alors que le modèle
     * attend une échelle catégorielle 1 (normal) / 2 (au-dessus) / 3 (bien au-dessus),
     * identique à celle du dataset d'entraînement.
     */
    private Integer mapCholesterol(Double value) {
        if (value == null) return null;
        if (value >= 2.4) return 3;
        if (value >= 2.0) return 2;
        return 1;
    }

    private Integer mapGlucose(Double value) {
        if (value == null) return null;
        if (value >= 1.26) return 3;
        if (value >= 1.10) return 2;
        return 1;
    }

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

    private RiskAssessmentResponse toResponse(RiskAssessment assessment) {
        List<PredictResponse.RiskFactor> factors;
        try {
            factors = objectMapper.readValue(
                    assessment.getTopFactorsJson(),
                    objectMapper.getTypeFactory().constructCollectionType(List.class, PredictResponse.RiskFactor.class)
            );
        } catch (Exception e) {
            factors = List.of();
        }

        return RiskAssessmentResponse.builder()
                .id(assessment.getId())
                .riskScore(assessment.getRiskScore())
                .riskLevel(assessment.getRiskLevel())
                .modelVersion(assessment.getModelVersion())
                .topFactors(factors)
                .createdAt(assessment.getCreatedAt())
                .build();
    }
}