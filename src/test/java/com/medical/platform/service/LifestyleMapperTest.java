package com.medical.platform.service;

import com.medical.platform.entity.ActivityLevel;
import com.medical.platform.entity.Lifestyle;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class LifestyleMapperTest {

    private Lifestyle lifestyle(boolean smoking, ActivityLevel activity, String alcohol) {
        Lifestyle l = new Lifestyle();
        l.setSmoking(smoking);
        l.setPhysicalActivity(activity);
        l.setAlcoholConsumption(alcohol);
        return l;
    }

    @Test
    void sansModeDeVieRienNEstEnvoye() {
        assertNull(LifestyleMapper.smoke(null));
        assertNull(LifestyleMapper.alcohol(null));
        assertNull(LifestyleMapper.physicalActivity(null));
    }

    @Test
    void tabacFumeurDonne1EtNonFumeurDonne0() {
        assertEquals(1, LifestyleMapper.smoke(lifestyle(true, null, null)));
        assertEquals(0, LifestyleMapper.smoke(lifestyle(false, null, null)));
    }

    @Test
    void activiteFaibleDonne0() {
        assertEquals(0, LifestyleMapper.physicalActivity(lifestyle(false, ActivityLevel.LOW, null)));
    }

    @Test
    void activiteModereeOuElevee_donne1() {
        assertEquals(1, LifestyleMapper.physicalActivity(lifestyle(false, ActivityLevel.MODERATE, null)));
        assertEquals(1, LifestyleMapper.physicalActivity(lifestyle(false, ActivityLevel.HIGH, null)));
    }

    @Test
    void activiteNonRenseigneeNEnvoieRien() {
        assertNull(LifestyleMapper.physicalActivity(lifestyle(false, null, null)));
    }

    @Test
    void alcoolRegulierOuQuotidienDonne1() {
        assertEquals(1, LifestyleMapper.alcohol(lifestyle(false, null, "R\u00e9guli\u00e8re")));
        assertEquals(1, LifestyleMapper.alcohol(lifestyle(false, null, "Quotidien")));
    }

    @Test
    void alcoolJamaisAucunOuOccasionnelDonne0() {
        assertEquals(0, LifestyleMapper.alcohol(lifestyle(false, null, "Jamais")));
        assertEquals(0, LifestyleMapper.alcohol(lifestyle(false, null, "Aucune")));
        assertEquals(0, LifestyleMapper.alcohol(lifestyle(false, null, "Occasionnel")));
    }

    @Test
    void alcoolVideOuInconnuNEnvoieRien() {
        assertNull(LifestyleMapper.alcohol(lifestyle(false, null, null)));
        assertNull(LifestyleMapper.alcohol(lifestyle(false, null, "   ")));
        assertNull(LifestyleMapper.alcohol(lifestyle(false, null, "valeur inconnue")));
    }
}