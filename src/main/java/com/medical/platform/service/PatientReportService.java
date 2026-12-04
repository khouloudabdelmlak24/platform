package com.medical.platform.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.medical.platform.dto.MeasurementStats;
import com.medical.platform.entity.Alert;
import com.medical.platform.entity.Lifestyle;
import com.medical.platform.entity.Patient;
import com.medical.platform.entity.Recommendation;
import com.medical.platform.entity.RiskAssessment;
import com.medical.platform.entity.User;
import com.medical.platform.entity.VitalMeasurement;
import com.medical.platform.repository.AlertRepository;
import com.medical.platform.repository.LifestyleRepository;
import com.medical.platform.repository.PatientRepository;
import com.medical.platform.repository.RecommendationRepository;
import com.medical.platform.repository.RiskAssessmentRepository;
import com.medical.platform.repository.VitalMeasurementRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Génère le rapport PDF d'un patient : profil, risque, mesures, mode de vie, conseils et alertes.
 */
@Service
@RequiredArgsConstructor
public class PatientReportService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private static final Color BLUE = new Color(25, 118, 210);
    private static final Color LIGHT_GREY = new Color(240, 240, 240);
    private static final Color BORDER = new Color(210, 210, 210);

    private static final Font TITLE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 20, BLUE);
    private static final Font H2 = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 13, BLUE);
    private static final Font BOLD = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, Color.BLACK);
    private static final Font TEXT = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.BLACK);
    private static final Font SMALL = FontFactory.getFont(FontFactory.HELVETICA, 8, Color.GRAY);

    private static final Map<String, String> FEATURE_LABELS = Map.ofEntries(
            Map.entry("age_years", "Âge"),
            Map.entry("gender", "Genre"),
            Map.entry("height", "Taille"),
            Map.entry("weight", "Poids"),
            Map.entry("bmi", "IMC"),
            Map.entry("ap_hi", "Tension systolique"),
            Map.entry("ap_lo", "Tension diastolique"),
            Map.entry("pulse_pressure", "Pression pulsée"),
            Map.entry("cholesterol", "Cholestérol"),
            Map.entry("gluc", "Glycémie"),
            Map.entry("smoke", "Tabac"),
            Map.entry("alco", "Alcool"),
            Map.entry("active", "Activité physique")
    );

    private final PatientRepository patientRepository;
    private final RiskAssessmentRepository riskAssessmentRepository;
    private final VitalMeasurementRepository measurementRepository;
    private final LifestyleRepository lifestyleRepository;
    private final RecommendationRepository recommendationRepository;
    private final AlertRepository alertRepository;
    private final MeasurementStatsService statsService;
    private final AuditService auditService;

    // Champ initialisé : Lombok ne l'inclut pas dans le constructeur
    private final ObjectMapper objectMapper = new ObjectMapper();

    public byte[] generate(Long patientId, HttpServletRequest httpRequest, Authentication authentication) {
        checkAccess(patientId, authentication);

        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Patient introuvable"));
        User user = patient.getUser();

        RiskAssessment risk = riskAssessmentRepository.findByPatientIdOrderByCreatedAtDesc(patientId)
                .stream()
                .filter(a -> a.getRiskScore() != null)
                .findFirst()
                .orElse(null);
        List<VitalMeasurement> measurements = measurementRepository.findByPatientIdOrderByMeasurementDateDesc(patientId);
        MeasurementStats stats = statsService.getStats(patientId, null, null, authentication);
        Lifestyle lifestyle = lifestyleRepository.findByPatientId(patientId).orElse(null);
        List<Recommendation> recommendations = recommendationRepository.findByPatientIdOrderByIdAsc(patientId);
        List<Alert> alerts = alertRepository.findByPatientIdOrderByCreatedAtDesc(patientId);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document document = new Document(PageSize.A4, 40, 40, 45, 45);

        try {
            PdfWriter.getInstance(document, out);
            document.open();

            addHeader(document, user);
            addProfile(document, user, patient);
            addRisk(document, risk);
            addMeasurements(document, measurements, stats);
            addLifestyle(document, lifestyle);
            addRecommendations(document, recommendations);
            addAlerts(document, alerts);
            addFooter(document);

            document.close();
        } catch (DocumentException e) {
            throw new IllegalStateException("Impossible de générer le rapport PDF", e);
        }

        auditService.log(
                user,
                "EXPORT_REPORT",
                "Patient",
                "Rapport PDF généré pour le patient id " + patientId,
                httpRequest
        );

        return out.toByteArray();
    }

    // ---------- Sections du document ----------

    private void addHeader(Document document, User user) throws DocumentException {
        Paragraph title = new Paragraph("Rapport de suivi cardiovasculaire", TITLE);
        title.setSpacingAfter(2);
        document.add(title);

        document.add(new Paragraph(
                "Patient : " + user.getFirstName() + " " + user.getLastName()
                        + "   |   Généré le " + LocalDateTime.now().format(DATE_TIME),
                SMALL));
    }

    private void addProfile(Document document, User user, Patient patient) throws DocumentException {
        addSection(document, "Profil du patient");

        PdfPTable table = keyValueTable();
        addRow(table, "Nom", user.getFirstName() + " " + user.getLastName());
        addRow(table, "Email", user.getEmail());

        LocalDate birth = patient.getDateOfBirth();
        String birthText = (birth == null)
                ? "-"
                : birth.format(DATE) + " (" + Period.between(birth, LocalDate.now()).getYears() + " ans)";
        addRow(table, "Date de naissance", birthText);
        addRow(table, "Genre", orDash(patient.getGender()));
        addRow(table, "Adresse", orDash(patient.getAddress()));
        addRow(table, "Contact d'urgence", orDash(patient.getEmergencyContact()));
        addRow(table, "Antécédents médicaux", orDash(patient.getMedicalHistory()));
        addRow(table, "Antécédents familiaux", orDash(patient.getFamilyHistory()));
        addRow(table, "Traitements en cours", orDash(patient.getCurrentTreatments()));
        document.add(table);
    }

    private void addRisk(Document document, RiskAssessment risk) throws DocumentException {
        addSection(document, "Niveau de risque cardiovasculaire");

        if (risk == null) {
            addText(document, "Aucune évaluation du risque n'a encore été réalisée pour ce patient.");
            return;
        }

        int percent = (int) Math.round(risk.getRiskScore() * 100);
        addText(document, "Probabilité estimée : " + percent + " %   -   " + levelLabel(risk.getRiskLevel()));
        addText(document, "Évaluation du " + risk.getCreatedAt().format(DATE_TIME)
                + (risk.getModelVersion() != null ? " (modèle " + risk.getModelVersion() + ")" : ""));

        List<Map<String, Object>> factors = parseFactors(risk.getTopFactorsJson());
        if (!factors.isEmpty()) {
            Paragraph sub = new Paragraph("Facteurs qui influencent ce résultat :", BOLD);
            sub.setSpacingBefore(4);
            sub.setSpacingAfter(2);
            document.add(sub);

            for (Map<String, Object> factor : factors) {
                String feature = String.valueOf(factor.get("feature"));
                String label = FEATURE_LABELS.getOrDefault(feature, feature);
                boolean increases = "increase".equals(String.valueOf(factor.get("direction")));
                addText(document, "-  " + label + " : " + (increases ? "augmente le risque" : "diminue le risque"));
            }
        }
    }

    private void addMeasurements(Document document, List<VitalMeasurement> measurements, MeasurementStats stats)
            throws DocumentException {
        addSection(document, "Mesures");

        if (measurements.isEmpty()) {
            addText(document, "Aucune mesure enregistrée.");
            return;
        }

        if (stats.count() > 0) {
            addText(document, "Statistiques sur " + stats.count() + " mesure(s) : tension moyenne "
                    + fmt(stats.avgSystolic()) + "/" + fmt(stats.avgDiastolic()) + " mmHg ("
                    + trend(stats.systolicTrend()) + "), poids moyen " + fmt(stats.avgWeight()) + " kg ("
                    + trend(stats.weightTrend()) + "), IMC moyen " + fmt(stats.avgBmi()) + " ("
                    + trend(stats.bmiTrend()) + ").");
        }

        Paragraph sub = new Paragraph("Dernières mesures (10 maximum) :", BOLD);
        sub.setSpacingBefore(4);
        sub.setSpacingAfter(4);
        document.add(sub);

        PdfPTable table = new PdfPTable(new float[]{2.3f, 1.3f, 1.5f, 1.7f, 1.3f, 1f});
        table.setWidthPercentage(100);
        for (String header : new String[]{"Date", "Tension", "Glycémie (g/L)", "Cholestérol (g/L)", "Poids (kg)", "IMC"}) {
            table.addCell(cell(header, BOLD, LIGHT_GREY));
        }

        for (VitalMeasurement m : measurements.stream().limit(10).toList()) {
            table.addCell(cell(m.getMeasurementDate().format(DATE_TIME), TEXT, null));
            table.addCell(cell(m.getSystolicPressure() + "/" + m.getDiastolicPressure(), TEXT, null));
            table.addCell(cell(fmt2(m.getBloodGlucose()), TEXT, null));
            table.addCell(cell(fmt2(m.getCholesterol()), TEXT, null));
            table.addCell(cell(fmt(m.getWeight()), TEXT, null));
            table.addCell(cell(fmt(m.getBmi()), TEXT, null));
        }
        document.add(table);
    }

    private void addLifestyle(Document document, Lifestyle lifestyle) throws DocumentException {
        addSection(document, "Mode de vie");

        if (lifestyle == null) {
            addText(document, "Mode de vie non renseigné.");
            return;
        }

        PdfPTable table = keyValueTable();
        addRow(table, "Tabac", lifestyle.isSmoking() ? "Fumeur" : "Non fumeur");
        addRow(table, "Activité physique", activityLabel(lifestyle));
        addRow(table, "Alcool", alcoholLabel(lifestyle.getAlcoholConsumption()));
        addRow(table, "Alimentation", orDash(lifestyle.getDiet()));
        addRow(table, "Sommeil", lifestyle.getSleepDuration() == null ? "-" : fmt(lifestyle.getSleepDuration()) + " h par nuit");
        document.add(table);
    }

    private void addRecommendations(Document document, List<Recommendation> recommendations) throws DocumentException {
        addSection(document, "Conseils");

        if (recommendations.isEmpty()) {
            addText(document, "Aucun conseil généré pour le moment.");
            return;
        }

        int number = 1;
        for (Recommendation r : recommendations) {
            addText(document, number + ".  " + r.getContent());
            number++;
        }
    }

    private void addAlerts(Document document, List<Alert> alerts) throws DocumentException {
        addSection(document, "Alertes");

        if (alerts.isEmpty()) {
            addText(document, "Aucune alerte.");
            return;
        }

        long pending = alerts.stream().filter(a -> !a.isAcknowledged()).count();
        addText(document, alerts.size() + " alerte(s) au total, dont " + pending + " non traitée(s). Les 8 plus récentes :");

        for (Alert a : alerts.stream().limit(8).toList()) {
            addText(document, "-  [" + severityLabel(a.getSeverity().name()) + "] "
                    + a.getCreatedAt().format(DATE_TIME) + " : " + a.getMessage()
                    + (a.isAcknowledged() ? " (traitée)" : ""));
        }
    }

    private void addFooter(Document document) throws DocumentException {
        Paragraph footer = new Paragraph(
                "Document généré par la Plateforme Santé Digitale. Outil d'aide à la décision : "
                        + "ce rapport ne constitue ni un diagnostic ni un avis médical et ne remplace pas la consultation d'un médecin.",
                SMALL);
        footer.setSpacingBefore(20);
        document.add(footer);
    }

    // ---------- Aides PDF ----------

    private void addSection(Document document, String title) throws DocumentException {
        Paragraph p = new Paragraph(title, H2);
        p.setSpacingBefore(14);
        p.setSpacingAfter(6);
        document.add(p);
    }

    private void addText(Document document, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, TEXT);
        p.setSpacingAfter(3);
        document.add(p);
    }

    private PdfPTable keyValueTable() {
        PdfPTable table = new PdfPTable(new float[]{1.6f, 3.4f});
        table.setWidthPercentage(100);
        return table;
    }

    private void addRow(PdfPTable table, String label, String value) {
        PdfPCell left = new PdfPCell(new Phrase(label, BOLD));
        left.setBorder(PdfPCell.NO_BORDER);
        left.setPadding(3);
        PdfPCell right = new PdfPCell(new Phrase(value, TEXT));
        right.setBorder(PdfPCell.NO_BORDER);
        right.setPadding(3);
        table.addCell(left);
        table.addCell(right);
    }

    private PdfPCell cell(String text, Font font, Color background) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setPadding(4);
        cell.setBorderColor(BORDER);
        cell.setHorizontalAlignment(Element.ALIGN_LEFT);
        if (background != null) {
            cell.setBackgroundColor(background);
        }
        return cell;
    }

    // ---------- Aides de formatage ----------

    private String orDash(String value) {
        return (value == null || value.isBlank()) ? "-" : value;
    }

    private String fmt(Double value) {
        return value == null ? "-" : String.format(Locale.FRANCE, "%.1f", value);
    }

    private String fmt2(Double value) {
        return value == null ? "-" : String.format(Locale.FRANCE, "%.2f", value);
    }

    private String trend(String trend) {
        return switch (trend) {
            case "UP" -> "en hausse";
            case "DOWN" -> "en baisse";
            case "STABLE" -> "stable";
            default -> "données insuffisantes";
        };
    }

    private String levelLabel(String level) {
        if (level == null) {
            return "Niveau inconnu";
        }
        return switch (level) {
            case "LOW" -> "Risque faible";
            case "MODERATE" -> "Risque modéré";
            case "HIGH" -> "Risque élevé";
            default -> level;
        };
    }

    private String severityLabel(String severity) {
        return switch (severity) {
            case "CRITICAL" -> "Critique";
            case "WARNING" -> "Avertissement";
            default -> "Info";
        };
    }

    private String activityLabel(Lifestyle lifestyle) {
        if (lifestyle.getPhysicalActivity() == null) {
            return "-";
        }
        return switch (lifestyle.getPhysicalActivity()) {
            case LOW -> "Faible";
            case MODERATE -> "Modérée";
            case HIGH -> "Élevée";
        };
    }

    private String alcoholLabel(String alcohol) {
        if (alcohol == null) {
            return "-";
        }
        return switch (alcohol) {
            case "NONE" -> "Aucune";
            case "OCCASIONAL" -> "Occasionnelle";
            case "REGULAR" -> "Régulière";
            default -> alcohol;
        };
    }

    private List<Map<String, Object>> parseFactors(String json) {
        if (json == null || json.isBlank()) {
            return List.of();
        }
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            return List.of();
        }
    }

    /** Un médecin accède à tous les patients, un patient seulement à son propre dossier. */
    private void checkAccess(Long patientId, Authentication authentication) {
        boolean isDoctor = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(role -> role.equals("ROLE_DOCTOR"));

        if (isDoctor) {
            return;
        }

        String email = authentication.getName();
        Patient patient = patientRepository.findByUserEmail(email)
                .orElseThrow(() -> new IllegalArgumentException("Patient non trouvé pour l'email : " + email));

        if (!patient.getId().equals(patientId)) {
            throw new AccessDeniedException("Vous n'avez pas accès aux données de ce patient");
        }
    }
}