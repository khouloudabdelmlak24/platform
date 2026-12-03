package com.medical.platform.dto;

import com.medical.platform.entity.ActivityLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class LifestyleRequest {

    @NotNull(message = "Indiquez si vous fumez ou non")
    private Boolean smoking;

    // LOW, MODERATE ou HIGH
    private ActivityLevel physicalActivity;

    @Size(max = 255, message = "L'alimentation ne doit pas dépasser 255 caractères")
    private String diet;

    @Pattern(regexp = "NONE|OCCASIONAL|REGULAR",
            message = "La consommation d'alcool doit valoir NONE, OCCASIONAL ou REGULAR")
    private String alcoholConsumption;

    @DecimalMin(value = "0.0", message = "La durée de sommeil doit être comprise entre 0 et 24 heures")
    @DecimalMax(value = "24.0", message = "La durée de sommeil doit être comprise entre 0 et 24 heures")
    private Double sleepDuration;
}