package com.medical.platform.service;

import com.medical.platform.entity.RefreshToken;
import com.medical.platform.entity.User;
import com.medical.platform.repository.RefreshTokenRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Gère les jetons de renouvellement : création, rotation (usage unique) et révocation.
 * Pas de @Transactional volontairement : la révocation de tous les jetons en cas de
 * réutilisation doit rester enregistrée même quand la méthode se termine par une exception 401.
 */
@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditService auditService;

    // 7 jours par défaut
    @Value("${jwt.refresh-expiration:604800000}")
    private long refreshExpirationMs;

    public record Rotated(User user, String newToken) {
    }

    /** Crée un jeton et retourne sa valeur en clair (la seule fois où elle existe côté serveur). */
    public String create(User user) {
        String raw = generateRawToken();

        RefreshToken entity = new RefreshToken();
        entity.setTokenHash(hash(raw));
        entity.setUser(user);
        entity.setExpiresAt(LocalDateTime.now().plus(refreshExpirationMs, ChronoUnit.MILLIS));
        refreshTokenRepository.save(entity);

        return raw;
    }

    /** Vérifie le jeton, l'annule, et en émet un nouveau (rotation). */
    public Rotated rotate(String rawToken, HttpServletRequest httpRequest) {
        RefreshToken stored = refreshTokenRepository.findByTokenHash(hash(rawToken))
                .orElseThrow(this::invalidSession);

        if (stored.isRevoked()) {
            // Un jeton déjà utilisé revient : on annule toutes les sessions de cet utilisateur
            refreshTokenRepository.revokeAllByUserId(stored.getUser().getId());
            auditService.log(stored.getUser(), "TOKEN_REUSE_DETECTED", "User",
                    "Réutilisation d'un jeton de renouvellement : toutes les sessions ont été annulées", httpRequest);
            throw invalidSession();
        }

        if (stored.getExpiresAt().isBefore(LocalDateTime.now())) {
            stored.setRevoked(true);
            refreshTokenRepository.save(stored);
            throw invalidSession();
        }

        stored.setRevoked(true);
        refreshTokenRepository.save(stored);

        return new Rotated(stored.getUser(), create(stored.getUser()));
    }

    /** Annule un jeton (déconnexion). Retourne l'utilisateur concerné, ou null si le jeton est inconnu. */
    public User revoke(String rawToken) {
        return refreshTokenRepository.findByTokenHash(hash(rawToken))
                .map(token -> {
                    token.setRevoked(true);
                    refreshTokenRepository.save(token);
                    return token.getUser();
                })
                .orElse(null);
    }

    private ResponseStatusException invalidSession() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session expirée, veuillez vous reconnecter");
    }

    private String generateRawToken() {
        byte[] bytes = new byte[48];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    static String hash(String raw) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(raw.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 indisponible", e);
        }
    }
}