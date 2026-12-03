package com.medical.platform.service;

import com.medical.platform.entity.Alert;
import com.medical.platform.entity.AlertSeverity;
import com.medical.platform.entity.AlertType;
import com.medical.platform.entity.VitalMeasurement;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Moteur de règles : décide quelles alertes une mesure déclenche.
 * Il ne sauvegarde rien, il renvoie seulement la liste des alertes à créer.
 *
 * ATTENTION : seuils indicatifs, à faire valider par un médecin.
 * Unités : tension en mmHg, glycémie et cholestérol en g/L, poids en kg.
 */
@Service
public class AlertRuleService {

    // Tension (mmHg)
    private static final int CRISIS_SYSTOLIC = 180;
    private static final int CRISIS_DIASTOLIC = 120;
    private static final int HIGH_SYSTOLIC = 140;
    private static final int HIGH_DIASTOLIC = 90;
    private static final int LOW_SYSTOLIC = 90;
    private static final int LOW_DIASTOLIC = 60;

    // Variations par rapport à la mesure précédente
    private static final int SYSTOLIC_SPIKE = 30;
    private static final double WEIGHT_CHANGE_KG = 3.0;

    // IMC
    private static final double OBESITY_BMI = 30.0;
    private static final double UNDERWEIGHT_BMI = 18.5;

    // Glycémie (g/L)
    private static final double GLUCOSE_CRITICAL_HIGH = 2.0;
    private static final double GLUCOSE_HIGH = 1.26;
    private static final double GLUCOSE_LOW = 0.70;
    private static final double GLUCOSE_CRITICAL_LOW = 0.54;

    // Cholestérol total (g/L)
    private static final double CHOLESTEROL_HIGH = 2.4;

    /**
     * @param current  la mesure qui vient d'être enregistrée
     * @param previous la mesure précédente du même patient (peut être null)
     */
    public List<Alert> evaluate(VitalMeasurement current, VitalMeasurement previous) {
        List<Alert> alerts = new ArrayList<>();

        Integer sys = current.getSystolicPressure();
        Integer dia = current.getDiastolicPressure();

        // --- Tension artérielle : une seule alerte, la plus grave ---
        if (sys != null && dia != null) {
            String reading = sys + "/" + dia + " mmHg";

            if (sys >= CRISIS_SYSTOLIC || dia >= CRISIS_DIASTOLIC) {
                alerts.add(build(current, AlertType.HYPERTENSIVE_CRISIS, AlertSeverity.CRITICAL,
                        "Tension très élevée (" + reading + ") : crise hypertensive possible, avis médical urgent."));
            } else if (sys >= HIGH_SYSTOLIC || dia >= HIGH_DIASTOLIC) {
                alerts.add(build(current, AlertType.HIGH_BLOOD_PRESSURE, AlertSeverity.WARNING,
                        "Tension élevée (" + reading + ")."));
            } else if (sys < LOW_SYSTOLIC || dia < LOW_DIASTOLIC) {
                alerts.add(build(current, AlertType.LOW_BLOOD_PRESSURE, AlertSeverity.WARNING,
                        "Tension basse (" + reading + ")."));
            }
        }

        // --- Glycémie : une seule alerte, la plus grave ---
        Double glucose = current.getBloodGlucose();
        if (glucose != null) {
            if (glucose >= GLUCOSE_CRITICAL_HIGH) {
                alerts.add(build(current, AlertType.HYPERGLYCEMIA, AlertSeverity.CRITICAL,
                        String.format("Glycémie très élevée (%.2f g/L).", glucose)));
            } else if (glucose >= GLUCOSE_HIGH) {
                alerts.add(build(current, AlertType.HYPERGLYCEMIA, AlertSeverity.WARNING,
                        String.format("Glycémie élevée (%.2f g/L).", glucose)));
            } else if (glucose < GLUCOSE_CRITICAL_LOW) {
                alerts.add(build(current, AlertType.HYPOGLYCEMIA, AlertSeverity.CRITICAL,
                        String.format("Glycémie très basse (%.2f g/L).", glucose)));
            } else if (glucose < GLUCOSE_LOW) {
                alerts.add(build(current, AlertType.HYPOGLYCEMIA, AlertSeverity.WARNING,
                        String.format("Glycémie basse (%.2f g/L).", glucose)));
            }
        }

        // --- Cholestérol ---
        Double cholesterol = current.getCholesterol();
        if (cholesterol != null && cholesterol >= CHOLESTEROL_HIGH) {
            alerts.add(build(current, AlertType.HIGH_CHOLESTEROL, AlertSeverity.WARNING,
                    String.format("Cholestérol élevé (%.2f g/L).", cholesterol)));
        }

        // --- IMC ---
        Double bmi = current.getBmi();
        if (bmi != null) {
            if (bmi >= OBESITY_BMI) {
                alerts.add(build(current, AlertType.OBESITY, AlertSeverity.INFO,
                        String.format("IMC élevé (%.1f) : obésité.", bmi)));
            } else if (bmi < UNDERWEIGHT_BMI) {
                alerts.add(build(current, AlertType.UNDERWEIGHT, AlertSeverity.INFO,
                        String.format("IMC bas (%.1f) : insuffisance pondérale.", bmi)));
            }
        }

        // --- Variations brusques par rapport à la mesure précédente ---
        if (previous != null) {
            if (sys != null && previous.getSystolicPressure() != null) {
                int diff = sys - previous.getSystolicPressure();
                if (Math.abs(diff) >= SYSTOLIC_SPIKE) {
                    alerts.add(build(current, AlertType.BLOOD_PRESSURE_SPIKE, AlertSeverity.WARNING,
                            "Variation brusque de la tension systolique : " + (diff > 0 ? "+" : "") + diff
                                    + " mmHg depuis la mesure précédente."));
                }
            }
            if (current.getWeight() != null && previous.getWeight() != null) {
                double diff = current.getWeight() - previous.getWeight();
                if (Math.abs(diff) >= WEIGHT_CHANGE_KG) {
                    alerts.add(build(current, AlertType.WEIGHT_CHANGE, AlertSeverity.INFO,
                            String.format("Variation de poids : %+.1f kg depuis la mesure précédente.", diff)));
                }
            }
        }

        return alerts;
    }

    private Alert build(VitalMeasurement measurement, AlertType type, AlertSeverity severity, String message) {
        Alert alert = new Alert();
        alert.setPatient(measurement.getPatient());
        alert.setMeasurement(measurement);
        alert.setType(type);
        alert.setSeverity(severity);
        alert.setMessage(message);
        return alert;
    }
}