package com.medical.platform.service;

import com.medical.platform.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * Supprime les jetons de renouvellement expirés : chaque nuit à 3 h, et une fois au démarrage.
 * Les jetons annulés mais non expirés sont conservés, ils servent à détecter une réutilisation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RefreshTokenCleanupJob {

    private final RefreshTokenRepository refreshTokenRepository;

    @EventListener(ApplicationReadyEvent.class)
    public void purgeAtStartup() {
        purgeExpiredTokens();
    }

    @Scheduled(cron = "0 0 3 * * *")
    public void purgeExpiredTokens() {
        int deleted = refreshTokenRepository.deleteExpired(LocalDateTime.now());
        log.info("Purge des jetons de renouvellement expirés : {} supprimé(s)", deleted);
    }
}