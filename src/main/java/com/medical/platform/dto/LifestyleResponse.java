package com.medical.platform.dto;

import com.medical.platform.entity.ActivityLevel;

/**
 * "configured" vaut false tant que le patient n'a jamais renseigné son mode de vie.
 */
public record LifestyleResponse(
        boolean smoking,
        ActivityLevel physicalActivity,
        String diet,
        String alcoholConsumption,
        Double sleepDuration,
        boolean configured
) {}