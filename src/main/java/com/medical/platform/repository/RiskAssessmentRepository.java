package com.medical.platform.repository;

import com.medical.platform.entity.RiskAssessment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface RiskAssessmentRepository extends JpaRepository<RiskAssessment, Long> {
    List<RiskAssessment> findByPatientIdOrderByCreatedAtDesc(Long patientId);

    // Derniere evaluation (avec un score) de chaque patient
    @Query("""
        SELECT r FROM RiskAssessment r
        WHERE r.riskScore IS NOT NULL
          AND r.createdAt = (
              SELECT MAX(r2.createdAt) FROM RiskAssessment r2
              WHERE r2.patient.id = r.patient.id AND r2.riskScore IS NOT NULL
          )
        """)
    List<RiskAssessment> findLatestForEachPatient();
}