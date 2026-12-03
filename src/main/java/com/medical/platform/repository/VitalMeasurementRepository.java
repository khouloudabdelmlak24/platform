package com.medical.platform.repository;

import com.medical.platform.entity.VitalMeasurement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface VitalMeasurementRepository extends JpaRepository<VitalMeasurement, Long> {

    List<VitalMeasurement> findByPatientIdOrderByMeasurementDateDesc(Long patientId);

    List<VitalMeasurement> findByPatientIdAndMeasurementDateBetweenOrderByMeasurementDateDesc(
            Long patientId, LocalDateTime start, LocalDateTime end);

    // Dernière mesure du patient (avant d'enregistrer la nouvelle)
    Optional<VitalMeasurement> findFirstByPatientIdOrderByMeasurementDateDesc(Long patientId);

    // Mesure juste avant une date donnée
    Optional<VitalMeasurement> findFirstByPatientIdAndMeasurementDateBeforeOrderByMeasurementDateDesc(
            Long patientId, LocalDateTime date);
}