package com.medical.platform.service;

import com.medical.platform.dto.MeasurementResponse;
import com.medical.platform.dto.MeasurementStats;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.OptionalDouble;
import java.util.function.Function;

@Service
@RequiredArgsConstructor
public class MeasurementStatsService {

    // Variation relative minimale (2 %) pour parler de hausse ou de baisse
    private static final double TREND_THRESHOLD = 0.02;

    private final MeasurementService measurementService;

    public MeasurementStats getStats(Long patientId, LocalDate from, LocalDate to, Authentication authentication) {
        // Le contrôle d'accès (médecin ou patient lui-même) est fait par MeasurementService
        List<MeasurementResponse> list = new ArrayList<>(
                measurementService.getMeasurementsForPatient(patientId, from, to, authentication));
        // MeasurementService renvoie du plus récent au plus ancien : on remet dans l'ordre chronologique
        Collections.reverse(list);

        return new MeasurementStats(
                list.size(),
                avg(list, MeasurementResponse::getSystolicPressure),
                avg(list, MeasurementResponse::getDiastolicPressure),
                min(list, MeasurementResponse::getSystolicPressure),
                max(list, MeasurementResponse::getSystolicPressure),
                min(list, MeasurementResponse::getDiastolicPressure),
                max(list, MeasurementResponse::getDiastolicPressure),
                avg(list, MeasurementResponse::getBloodGlucose),
                avg(list, MeasurementResponse::getCholesterol),
                avg(list, MeasurementResponse::getWeight),
                avg(list, MeasurementResponse::getBmi),
                trend(list, MeasurementResponse::getSystolicPressure),
                trend(list, MeasurementResponse::getDiastolicPressure),
                trend(list, MeasurementResponse::getWeight),
                trend(list, MeasurementResponse::getBmi)
        );
    }

    private Double avg(List<MeasurementResponse> list, Function<MeasurementResponse, ? extends Number> getter) {
        OptionalDouble average = list.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .mapToDouble(Number::doubleValue)
                .average();
        return average.isPresent() ? round1(average.getAsDouble()) : null;
    }

    private Integer min(List<MeasurementResponse> list, Function<MeasurementResponse, Integer> getter) {
        return list.stream().map(getter).filter(Objects::nonNull).min(Integer::compare).orElse(null);
    }

    private Integer max(List<MeasurementResponse> list, Function<MeasurementResponse, Integer> getter) {
        return list.stream().map(getter).filter(Objects::nonNull).max(Integer::compare).orElse(null);
    }

    /**
     * Compare la moyenne de la moitié la plus récente des mesures
     * à celle de la moitié la plus ancienne (liste en ordre chronologique).
     */
    private String trend(List<MeasurementResponse> list, Function<MeasurementResponse, ? extends Number> getter) {
        List<Double> values = list.stream()
                .map(getter)
                .filter(Objects::nonNull)
                .map(Number::doubleValue)
                .toList();

        int n = values.size();
        if (n < 2) {
            return "INSUFFICIENT_DATA";
        }

        int half = n / 2;
        double older = values.subList(0, half).stream().mapToDouble(Double::doubleValue).average().orElse(0);
        double recent = values.subList(n - half, n).stream().mapToDouble(Double::doubleValue).average().orElse(0);

        if (older == 0) {
            return "STABLE";
        }

        double change = (recent - older) / older;
        if (change > TREND_THRESHOLD) {
            return "UP";
        }
        if (change < -TREND_THRESHOLD) {
            return "DOWN";
        }
        return "STABLE";
    }

    private double round1(double value) {
        return Math.round(value * 10.0) / 10.0;
    }
}