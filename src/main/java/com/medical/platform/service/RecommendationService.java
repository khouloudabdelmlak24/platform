package com.medical.platform.service;

import com.medical.platform.dto.RecommendationResponse;
import com.medical.platform.entity.Lifestyle;
import com.medical.platform.entity.Patient;
import com.medical.platform.entity.Recommendation;
import com.medical.platform.entity.RiskAssessment;
import com.medical.platform.entity.RiskLevel;
import com.medical.platform.entity.VitalMeasurement;
import com.medical.platform.repository.LifestyleRepository;
import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.RecommendationRepository;
import com.medical.platform.repository.RiskAssessmentRepository;
import com.medical.platform.repository.VitalMeasurementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecommendationService {

    private final RecommendationRepository recommendationRepository;
    private final VitalMeasurementRepository measurementRepository;
    private final LifestyleRepository lifestyleRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final PatientRepository patientRepository;
    private final RecommendationEngine engine;

    @Transactional(readOnly = true)
    public List<RecommendationResponse> getForPatient(Long patientId, Authentication authentication) {
        checkAccess(patientId, authentication);

        return recommendationRepository.findByPatientIdOrderByIdAsc(patientId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    /** Recalcule les conseils du patient et remplace les anciens. */
    @Transactional
    public List<RecommendationResponse> regenerate(Long patientId, Authentication authentication) {
        checkAccess(patientId, authentication);

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable"));

        VitalMeasurement latestMeasurement = measurementRepository
                .findFirstByPatientIdOrderByMeasurementDateDesc(patientId).orElse(null);

        Lifestyle lifestyle = lifestyleRepository.findByPatientId(patientId).orElse(null);

        // Dernière évaluation avec un score (on ignore les anciennes lignes vides)
        RiskAssessment latestAssessment = riskAssessmentRepository
                .findByPatientIdOrderByCreatedAtDesc(patientId)
                .stream()
                .filter(a -> a.getRiskScore() != null)
                .findFirst()
                .orElse(null);

        RiskLevel level = parseLevel(latestAssessment);

        List<String> advices = engine.build(latestMeasurement, lifestyle, level);

        recommendationRepository.deleteByPatientId(patientId);

        List<Recommendation> toSave = new ArrayList<>();
        for (String advice : advices) {
            Recommendation recommendation = new Recommendation();
            recommendation.setPatient(patient);
            recommendation.setRiskAssessment(latestAssessment);
            recommendation.setContent(advice);
            recommendation.setRiskLevel(level);
            toSave.add(recommendation);
        }

        return recommendationRepository.saveAll(toSave)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private RiskLevel parseLevel(RiskAssessment assessment) {
        if (assessment == null || assessment.getRiskLevel() == null) {
            return null;
        }
        try {
            return RiskLevel.valueOf(assessment.getRiskLevel());
        } catch (IllegalArgumentException e) {
            return null;
        }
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

    private RecommendationResponse toResponse(Recommendation recommendation) {
        return new RecommendationResponse(
                recommendation.getId(),
                recommendation.getPatient().getId(),
                recommendation.getContent(),
                recommendation.getRiskLevel(),
                recommendation.getCreatedAt()
        );
    }
}