package com.medical.platform.controller;

import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final UserRepository userRepository;
    private final PatientRepository patientRepository;

    @GetMapping("/stats")
    public ResponseEntity<Map<String, Long>> getStats() {
        // Les médecins sont comptés via le rôle de l'utilisateur
        long totalDoctors = userRepository.findAll().stream()
                .filter(user -> "DOCTOR".equals(String.valueOf(user.getRole())))
                .count();

        return ResponseEntity.ok(Map.of(
                "totalUsers", userRepository.count(),
                "totalPatients", patientRepository.count(),
                "totalDoctors", totalDoctors
        ));
    }
}