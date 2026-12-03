package com.medical.platform.dto;

/**
 * Statistiques sur les mesures d'un patient.
 * Les tendances valent : UP, DOWN, STABLE ou INSUFFICIENT_DATA (moins de 2 mesures).
 */
public record MeasurementStats(
        int count,
        Double avgSystolic,
        Double avgDiastolic,
        Integer minSystolic,
        Integer maxSystolic,
        Integer minDiastolic,
        Integer maxDiastolic,
        Double avgGlucose,
        Double avgCholesterol,
        Double avgWeight,
        Double avgBmi,
        String systolicTrend,
        String diastolicTrend,
        String weightTrend,
        String bmiTrend
) {}