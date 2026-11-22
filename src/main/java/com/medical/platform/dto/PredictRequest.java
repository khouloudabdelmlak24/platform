package com.medical.platform.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@Builder
@AllArgsConstructor
public class PredictRequest {

    @JsonProperty("age_years")
    private Double ageYears;

    @JsonProperty("gender")
    private Integer gender;

    @JsonProperty("height")
    private Double height;

    @JsonProperty("weight")
    private Double weight;

    @JsonProperty("systolic_pressure")
    private Integer systolicPressure;

    @JsonProperty("diastolic_pressure")
    private Integer diastolicPressure;

    @JsonProperty("cholesterol")
    private Integer cholesterol;

    @JsonProperty("blood_glucose")
    private Integer bloodGlucose;

    @JsonProperty("smoke")
    private Integer smoke;

    @JsonProperty("alcohol")
    private Integer alcohol;

    @JsonProperty("physical_activity")
    private Integer physicalActivity;
}