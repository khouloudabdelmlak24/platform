package com.medical.platform.service;

import com.medical.platform.dto.LifestyleRequest;
import com.medical.platform.dto.LifestyleResponse;
import com.medical.platform.entity.Lifestyle;
import com.medical.platform.entity.Patient;
import com.medical.platform.repository.LifestyleRepository;
import com.medical.platform.repository.PatientRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class LifestyleService {

    private final LifestyleRepository lifestyleRepository;
    private final PatientRepository patientRepository;
    private final AuditService auditService;

    public LifestyleResponse getLifestyle(Long patientId, Authentication authentication) {
        checkAccess(patientId, authentication);

        return lifestyleRepository.findByPatientId(patientId)
                .map(this::toResponse)
                .orElseGet(() -> new LifestyleResponse(false, null, null, null, null, false));
    }

    /** Crée le mode de vie s'il n'existe pas encore, sinon le met à jour. */
    public LifestyleResponse saveLifestyle(Long patientId, LifestyleRequest request,
                                           HttpServletRequest httpRequest, Authentication authentication) {
        checkAccess(patientId, authentication);

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable"));

        Lifestyle lifestyle = lifestyleRepository.findByPatientId(patientId)
                .orElseGet(() -> {
                    Lifestyle created = new Lifestyle();
                    created.setPatient(patient);
                    return created;
                });

        lifestyle.setSmoking(request.getSmoking());
        lifestyle.setPhysicalActivity(request.getPhysicalActivity());
        lifestyle.setDiet(request.getDiet());
        lifestyle.setAlcoholConsumption(request.getAlcoholConsumption());
        lifestyle.setSleepDuration(request.getSleepDuration());

        lifestyleRepository.save(lifestyle);

        auditService.log(
                patient.getUser(),
                "UPDATE_LIFESTYLE",
                "Lifestyle",
                "Mode de vie mis à jour pour le patient id " + patientId,
                httpRequest
        );

        return toResponse(lifestyle);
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

    private LifestyleResponse toResponse(Lifestyle lifestyle) {
        return new LifestyleResponse(
                lifestyle.isSmoking(),
                lifestyle.getPhysicalActivity(),
                lifestyle.getDiet(),
                lifestyle.getAlcoholConsumption(),
                lifestyle.getSleepDuration(),
                true
        );
    }
}