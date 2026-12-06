package com.medical.platform.service;

import com.medical.platform.entity.ActivityLevel;
import com.medical.platform.entity.Lifestyle;

import java.text.Normalizer;

/**
 * Convertit le mode de vie saisi par le patient vers la convention 0/1 du jeu
 * d'entrainement. Une valeur absente ou inconnue renvoie null : le service IA
 * applique alors sa valeur par defaut.
 */
public final class LifestyleMapper {

    private LifestyleMapper() {
    }

    public static Integer smoke(Lifestyle lifestyle) {
        if (lifestyle == null) {
            return null;
        }
        return lifestyle.isSmoking() ? 1 : 0;
    }

    public static Integer physicalActivity(Lifestyle lifestyle) {
        if (lifestyle == null || lifestyle.getPhysicalActivity() == null) {
            return null;
        }
        return lifestyle.getPhysicalActivity() == ActivityLevel.LOW ? 0 : 1;
    }

    public static Integer alcohol(Lifestyle lifestyle) {
        if (lifestyle == null) {
            return null;
        }
        String value = normalize(lifestyle.getAlcoholConsumption());
        if (value.isEmpty()) {
            return null;
        }
        if (value.contains("regul") || value.contains("quotid") || value.contains("frequent")
                || value.contains("souvent") || value.contains("excess")) {
            return 1;
        }
        if (value.contains("jamais") || value.contains("aucun") || value.equals("non")
                || value.contains("occasion") || value.contains("rare")) {
            return 0;
        }
        return null;
    }

    private static String normalize(String text) {
        if (text == null) {
            return "";
        }
        return Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase()
                .trim();
    }
}