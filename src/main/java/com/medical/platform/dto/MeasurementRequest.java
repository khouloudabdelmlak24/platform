package com.medical.platform.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MeasurementRequest {

    @NotNull(message = "La pression systolique est obligatoire")
    @Min(value = 50, message = "La pression systolique doit être comprise entre 50 et 300 mmHg")
    @Max(value = 300, message = "La pression systolique doit être comprise entre 50 et 300 mmHg")
    private Integer systolicPressure;

    @NotNull(message = "La pression diastolique est obligatoire")
    @Min(value = 30, message = "La pression diastolique doit être comprise entre 30 et 200 mmHg")
    @Max(value = 200, message = "La pression diastolique doit être comprise entre 30 et 200 mmHg")
    private Integer diastolicPressure;

    // En g/L
    @DecimalMin(value = "0.2", message = "La glycémie doit être comprise entre 0.2 et 6 g/L")
    @DecimalMax(value = "6.0", message = "La glycémie doit être comprise entre 0.2 et 6 g/L")
    private Double bloodGlucose;

    // En g/L
    @DecimalMin(value = "0.5", message = "Le cholestérol doit être compris entre 0.5 et 6 g/L")
    @DecimalMax(value = "6.0", message = "Le cholestérol doit être compris entre 0.5 et 6 g/L")
    private Double cholesterol;

    @DecimalMin(value = "20.0", message = "Le poids doit être compris entre 20 et 300 kg")
    @DecimalMax(value = "300.0", message = "Le poids doit être compris entre 20 et 300 kg")
    private Double weight;

    @DecimalMin(value = "100.0", message = "La taille doit être comprise entre 100 et 250 cm")
    @DecimalMax(value = "250.0", message = "La taille doit être comprise entre 100 et 250 cm")
    private Double height;
}