package com.medical.platform.service;

import com.medical.platform.entity.ActivityLevel;
import com.medical.platform.entity.Lifestyle;
import com.medical.platform.entity.RiskLevel;
import com.medical.platform.entity.VitalMeasurement;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * Moteur de recommandations : transforme les données du patient en conseils simples.
 * Les conseils sont classés par priorité (les plus urgents en premier).
 * Unités : tension en mmHg, glycémie et cholestérol en g/L.
 *
 * ATTENTION : conseils généraux, à faire valider par un médecin.
 */
@Service
public class RecommendationEngine {

    public List<String> build(VitalMeasurement m, Lifestyle l, RiskLevel level) {
        List<String> advices = new ArrayList<>();

        // 1) Urgence tension
        if (m != null && m.getSystolicPressure() != null && m.getDiastolicPressure() != null) {
            int sys = m.getSystolicPressure();
            int dia = m.getDiastolicPressure();

            if (sys >= 180 || dia >= 120) {
                advices.add("Votre tension est très élevée : contactez rapidement un médecin ou les urgences, "
                        + "surtout en cas de maux de tête intenses, de douleur dans la poitrine ou de gêne respiratoire.");
            }
        }

        // 2) Niveau de risque calculé par l'IA
        if (level == RiskLevel.HIGH) {
            advices.add("Votre évaluation indique un risque cardiovasculaire élevé : "
                    + "prenez rendez-vous avec votre médecin pour un bilan complet.");
        } else if (level == RiskLevel.MODERATE) {
            advices.add("Votre risque cardiovasculaire est modéré : surveillez régulièrement vos mesures "
                    + "et discutez avec votre médecin des habitudes à améliorer.");
        } else if (level == RiskLevel.LOW) {
            advices.add("Votre risque cardiovasculaire est faible : continuez vos bonnes habitudes "
                    + "et vos contrôles réguliers.");
        }

        // 3) Mesures
        if (m != null) {
            Integer sys = m.getSystolicPressure();
            Integer dia = m.getDiastolicPressure();
            if (sys != null && dia != null && !(sys >= 180 || dia >= 120)) {
                if (sys >= 140 || dia >= 90) {
                    advices.add("Votre tension est élevée : réduisez le sel (moins de 5 g par jour), "
                            + "limitez les aliments transformés et parlez-en à votre médecin.");
                } else if (sys < 90 || dia < 60) {
                    advices.add("Votre tension est basse : buvez suffisamment, levez-vous lentement "
                            + "et consultez votre médecin en cas de vertiges ou de malaise.");
                }
            }

            Double glucose = m.getBloodGlucose();
            if (glucose != null) {
                if (glucose >= 1.26) {
                    advices.add("Votre glycémie est élevée : limitez les sucres rapides et les boissons sucrées, "
                            + "et demandez un bilan à votre médecin.");
                } else if (glucose < 0.70) {
                    advices.add("Votre glycémie est basse : évitez de rester à jeun trop longtemps, gardez une source "
                            + "de sucre à portée de main et consultez votre médecin si cela se répète.");
                }
            }

            Double cholesterol = m.getCholesterol();
            if (cholesterol != null && cholesterol >= 2.4) {
                advices.add("Votre cholestérol est élevé : réduisez les graisses saturées (charcuterie, fritures, "
                        + "pâtisseries) et privilégiez poissons, légumes, légumineuses et aliments riches en fibres.");
            }

            Double bmi = m.getBmi();
            if (bmi != null) {
                if (bmi >= 30) {
                    advices.add("Votre IMC indique une obésité : une perte de poids progressive, avec une alimentation "
                            + "équilibrée et de l'activité physique, réduit nettement le risque cardiovasculaire.");
                } else if (bmi >= 25) {
                    advices.add("Votre IMC indique un surpoids : une alimentation équilibrée et une activité physique "
                            + "régulière vous aideront à revenir vers un poids de santé.");
                } else if (bmi < 18.5) {
                    advices.add("Votre IMC est bas : demandez conseil à votre médecin pour une alimentation adaptée.");
                }
            }
        }

        // 4) Mode de vie
        if (l != null) {
            if (l.isSmoking()) {
                advices.add("Arrêter de fumer est le geste le plus efficace pour protéger votre cœur : "
                        + "demandez à votre médecin de vous accompagner.");
            }
            if (l.getPhysicalActivity() == ActivityLevel.LOW) {
                advices.add("Essayez de pratiquer au moins 150 minutes d'activité physique modérée par semaine "
                        + "(marche rapide, vélo), en commençant progressivement.");
            }
            if ("REGULAR".equals(l.getAlcoholConsumption())) {
                advices.add("Réduisez votre consommation d'alcool : elle augmente la tension et le risque cardiaque.");
            }
            if (l.getSleepDuration() != null && l.getSleepDuration() < 6) {
                advices.add("Vous dormez peu : visez 7 à 9 heures de sommeil par nuit, "
                        + "un manque de sommeil est mauvais pour le cœur.");
            }
        }

        if (advices.isEmpty()) {
            advices.add("Renseignez vos mesures et votre mode de vie pour recevoir des conseils personnalisés.");
        }

        return advices;
    }
}