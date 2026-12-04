package com.medical.platform.service;

import com.medical.platform.entity.Alert;
import com.medical.platform.entity.AlertSeverity;
import com.medical.platform.entity.AlertType;
import com.medical.platform.entity.VitalMeasurement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class AlertRuleServiceTest {

    private final AlertRuleService service = new AlertRuleService();

    // ---------- Aides ----------

    private VitalMeasurement measurement(int sys, int dia, Double glucose, Double cholesterol,
                                         Double weight, Double bmi) {
        VitalMeasurement m = new VitalMeasurement();
        m.setSystolicPressure(sys);
        m.setDiastolicPressure(dia);
        m.setBloodGlucose(glucose);
        m.setCholesterol(cholesterol);
        m.setWeight(weight);
        m.setBmi(bmi);
        return m;
    }

    /** Mesure sans anomalie : 118/76, glycémie 0.9, cholestérol 1.7, poids 70, IMC 22.9 */
    private VitalMeasurement normal() {
        return measurement(118, 76, 0.9, 1.7, 70.0, 22.9);
    }

    private List<AlertType> types(List<Alert> alerts) {
        return alerts.stream().map(Alert::getType).toList();
    }

    private Alert alertOfType(List<Alert> alerts, AlertType type) {
        return alerts.stream().filter(a -> a.getType() == type).findFirst().orElseThrow();
    }

    // ---------- Tests ----------

    @Test
    void normalMeasurement_producesNoAlert() {
        assertThat(service.evaluate(normal(), null)).isEmpty();
    }

    @Test
    void highBloodPressure_producesWarning() {
        List<Alert> alerts = service.evaluate(measurement(150, 95, 0.9, 1.7, 70.0, 22.9), null);

        assertThat(types(alerts)).containsExactly(AlertType.HIGH_BLOOD_PRESSURE);
        assertThat(alerts.get(0).getSeverity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(alerts.get(0).getMessage()).contains("150/95");
    }

    @Test
    void diastolicOnlyHigh_producesWarning() {
        List<Alert> alerts = service.evaluate(measurement(130, 95, 0.9, 1.7, 70.0, 22.9), null);

        assertThat(types(alerts)).containsExactly(AlertType.HIGH_BLOOD_PRESSURE);
    }

    @Test
    void hypertensiveCrisis_producesSingleCriticalAlert() {
        List<Alert> alerts = service.evaluate(measurement(190, 125, 0.9, 1.7, 70.0, 22.9), null);

        // Une seule alerte de tension : la plus grave (pas de doublon "tension élevée")
        assertThat(types(alerts)).containsExactly(AlertType.HYPERTENSIVE_CRISIS);
        assertThat(alerts.get(0).getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
    }

    @Test
    void lowBloodPressure_producesWarning() {
        List<Alert> alerts = service.evaluate(measurement(85, 55, 0.9, 1.7, 70.0, 22.9), null);

        assertThat(types(alerts)).containsExactly(AlertType.LOW_BLOOD_PRESSURE);
        assertThat(alerts.get(0).getSeverity()).isEqualTo(AlertSeverity.WARNING);
    }

    @Test
    void highGlucose_isWarningThenCritical() {
        List<Alert> warning = service.evaluate(measurement(118, 76, 1.4, 1.7, 70.0, 22.9), null);
        List<Alert> critical = service.evaluate(measurement(118, 76, 2.2, 1.7, 70.0, 22.9), null);

        assertThat(alertOfType(warning, AlertType.HYPERGLYCEMIA).getSeverity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(alertOfType(critical, AlertType.HYPERGLYCEMIA).getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
    }

    @Test
    void lowGlucose_isWarningThenCritical() {
        List<Alert> warning = service.evaluate(measurement(118, 76, 0.6, 1.7, 70.0, 22.9), null);
        List<Alert> critical = service.evaluate(measurement(118, 76, 0.5, 1.7, 70.0, 22.9), null);

        assertThat(alertOfType(warning, AlertType.HYPOGLYCEMIA).getSeverity()).isEqualTo(AlertSeverity.WARNING);
        assertThat(alertOfType(critical, AlertType.HYPOGLYCEMIA).getSeverity()).isEqualTo(AlertSeverity.CRITICAL);
    }

    @Test
    void highCholesterol_threshold() {
        List<Alert> high = service.evaluate(measurement(118, 76, 0.9, 2.5, 70.0, 22.9), null);
        List<Alert> justBelow = service.evaluate(measurement(118, 76, 0.9, 2.39, 70.0, 22.9), null);

        assertThat(types(high)).containsExactly(AlertType.HIGH_CHOLESTEROL);
        assertThat(justBelow).isEmpty();
    }

    @Test
    void obesity_andUnderweight_areInfo() {
        List<Alert> obese = service.evaluate(measurement(118, 76, 0.9, 1.7, 95.0, 31.0), null);
        List<Alert> thin = service.evaluate(measurement(118, 76, 0.9, 1.7, 50.0, 17.0), null);

        assertThat(types(obese)).containsExactly(AlertType.OBESITY);
        assertThat(obese.get(0).getSeverity()).isEqualTo(AlertSeverity.INFO);
        assertThat(types(thin)).containsExactly(AlertType.UNDERWEIGHT);
    }

    @Test
    void systolicSpike_needsAtLeast30mmHg() {
        VitalMeasurement previous = measurement(105, 70, 0.9, 1.7, 70.0, 22.9);

        // 135 - 105 = +30 : alerte (135/80 n'est pas une tension élevée)
        List<Alert> spike = service.evaluate(measurement(135, 80, 0.9, 1.7, 70.0, 22.9), previous);
        // 134 - 105 = +29 : pas d'alerte
        List<Alert> noSpike = service.evaluate(measurement(134, 80, 0.9, 1.7, 70.0, 22.9), previous);

        assertThat(types(spike)).containsExactly(AlertType.BLOOD_PRESSURE_SPIKE);
        assertThat(spike.get(0).getMessage()).contains("+30");
        assertThat(noSpike).isEmpty();
    }

    @Test
    void weightChange_needsAtLeast3kg() {
        VitalMeasurement previous = measurement(118, 76, 0.9, 1.7, 70.0, 22.9);

        List<Alert> changed = service.evaluate(measurement(118, 76, 0.9, 1.7, 73.0, 22.9), previous);
        List<Alert> stable = service.evaluate(measurement(118, 76, 0.9, 1.7, 72.9, 22.9), previous);

        assertThat(types(changed)).containsExactly(AlertType.WEIGHT_CHANGE);
        assertThat(changed.get(0).getSeverity()).isEqualTo(AlertSeverity.INFO);
        assertThat(stable).isEmpty();
    }

    @Test
    void noPreviousMeasurement_producesNoVariationAlert() {
        // Première mesure du patient : rien à comparer
        List<Alert> alerts = service.evaluate(measurement(135, 80, 0.9, 1.7, 90.0, 22.9), null);

        assertThat(types(alerts)).doesNotContain(AlertType.BLOOD_PRESSURE_SPIKE, AlertType.WEIGHT_CHANGE);
    }
}