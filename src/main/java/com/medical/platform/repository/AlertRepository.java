package com.medical.platform.repository;

import com.medical.platform.entity.Alert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByPatientIdOrderByCreatedAtDesc(Long patientId);

    List<Alert> findByPatientIdAndAcknowledgedOrderByCreatedAtDesc(Long patientId, boolean acknowledged);

    List<Alert> findAllByOrderByCreatedAtDesc();

    List<Alert> findByAcknowledgedOrderByCreatedAtDesc(boolean acknowledged);

    long countByAcknowledgedFalse();

    // Utilisé quand une mesure est modifiée : on recalcule ses alertes
    void deleteByMeasurementId(Long measurementId);
}