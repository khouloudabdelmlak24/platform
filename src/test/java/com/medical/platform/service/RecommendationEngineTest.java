package com.medical.platform.service;

import com.medical.platform.entity.ActivityLevel;
import com.medical.platform.entity.Lifestyle;
import com.medical.platform.entity.RiskLevel;
import com.medical.platform.entity.VitalMeasurement;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class RecommendationEngineTest {

    private final RecommendationEngine engine = new RecommendationEngine();

    // ---------- Aides ----------

    private VitalMeasurement measurement(int sys, int dia, Double glucose, Double cholesterol, Double bmi) {
        VitalMeasurement m = new VitalMeasurement();
        m.setSystolicPressure(sys);
        m.setDiastolicPressure(dia);
        m.setBloodGlucose(glucose);
        m.setCholesterol(cholesterol);
        m.setBmi(bmi);
        return m;
    }

    private VitalMeasurement normal() {
        return measurement(118, 76, 0.9, 1.7, 24.0);
    }

    private Lifestyle lifestyle(boolean smoking, ActivityLevel activity, String alcohol, Double sleep) {
        Lifestyle l = new Lifestyle();
        l.setSmoking(smoking);
        l.setPhysicalActivity(activity);
        l.setAlcoholConsumption(alcohol);
        l.setSleepDuration(sleep);
        return l;
    }

    /** Position du premier conseil qui contient ce texte (-1 s'il n'existe pas). */
    private int indexOf(List<String> advices, String text) {
        for (int i = 0; i < advices.size(); i++) {
            if (advices.get(i).contains(text)) {
                return i;
            }
        }
        return -1;
    }

    // ---------- Tests ----------

    @Test
    void noData_returnsInvitationMessage() {
        List<String> advices = engine.build(null, null, null);

        assertThat(advices).hasSize(1);
        assertThat(advices.get(0)).contains("Renseignez vos mesures");
    }

    @Test
    void crisis_comesFirst_thenRiskLevel() {
        List<String> advices = engine.build(measurement(190, 125, 0.9, 1.7, 24.0), null, RiskLevel.HIGH);

        assertThat(advices.get(0)).contains("très élevée");
        assertThat(advices.get(1)).contains("risque cardiovasculaire élevé");
    }

    @Test
    void crisis_doesNotAlsoSayHighBloodPressure() {
        List<String> advices = engine.build(measurement(190, 125, 0.9, 1.7, 24.0), null, null);

        assertThat(advices).noneMatch(a -> a.contains("Votre tension est élevée"));
    }

    @Test
    void advicesAreOrderedByPriority() {
        VitalMeasurement m = measurement(150, 95, 1.4, 2.5, 31.0);
        Lifestyle l = lifestyle(true, ActivityLevel.MODERATE, "NONE", 8.0);

        List<String> advices = engine.build(m, l, RiskLevel.MODERATE);

        int risk = indexOf(advices, "risque cardiovasculaire est modéré");
        int pressure = indexOf(advices, "Votre tension est élevée");
        int glucose = indexOf(advices, "Votre glycémie est élevée");
        int cholesterol = indexOf(advices, "Votre cholestérol est élevé");
        int bmi = indexOf(advices, "Votre IMC indique une obésité");
        int smoking = indexOf(advices, "Arrêter de fumer");

        assertThat(risk).isGreaterThanOrEqualTo(0);
        assertThat(risk).isLessThan(pressure);
        assertThat(pressure).isLessThan(glucose);
        assertThat(glucose).isLessThan(cholesterol);
        assertThat(cholesterol).isLessThan(bmi);
        assertThat(bmi).isLessThan(smoking);
    }

    @Test
    void lowRiskAndHealthyHabits_returnSingleReassuringAdvice() {
        Lifestyle healthy = lifestyle(false, ActivityLevel.MODERATE, "NONE", 8.0);

        List<String> advices = engine.build(normal(), healthy, RiskLevel.LOW);

        assertThat(advices).hasSize(1);
        assertThat(advices.get(0)).contains("faible");
    }

    @Test
    void lifestyle_generatesOneAdvicePerBadHabit() {
        Lifestyle bad = lifestyle(true, ActivityLevel.LOW, "REGULAR", 5.0);

        List<String> advices = engine.build(normal(), bad, null);

        assertThat(advices).hasSize(4);
        assertThat(advices).anyMatch(a -> a.contains("Arrêter de fumer"));
        assertThat(advices).anyMatch(a -> a.contains("150 minutes"));
        assertThat(advices).anyMatch(a -> a.contains("alcool"));
        assertThat(advices).anyMatch(a -> a.contains("7 à 9 heures"));
    }

    @Test
    void bmiAdvices_obesityOverweightUnderweight() {
        List<String> obese = engine.build(measurement(118, 76, 0.9, 1.7, 31.0), null, null);
        List<String> overweight = engine.build(measurement(118, 76, 0.9, 1.7, 27.0), null, null);
        List<String> underweight = engine.build(measurement(118, 76, 0.9, 1.7, 17.0), null, null);

        assertThat(obese).anyMatch(a -> a.contains("obésité"));
        assertThat(overweight).anyMatch(a -> a.contains("surpoids"));
        assertThat(underweight).anyMatch(a -> a.contains("IMC est bas"));
    }
}