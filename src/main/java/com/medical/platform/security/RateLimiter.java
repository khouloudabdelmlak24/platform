package com.medical.platform.security;

import java.util.concurrent.ConcurrentHashMap;

/**
 * Limiteur à fenêtre fixe : au plus "maxRequests" appels par clé (adresse IP) et par fenêtre de temps.
 */
public class RateLimiter {

    public record Decision(boolean allowed, long retryAfterSeconds) {
    }

    private final int maxRequests;
    private final long windowMillis;

    // clé -> {début de la fenêtre, nombre d'appels}
    private final ConcurrentHashMap<String, long[]> windows = new ConcurrentHashMap<>();

    public RateLimiter(int maxRequests, long windowMillis) {
        this.maxRequests = maxRequests;
        this.windowMillis = windowMillis;
    }

    public Decision tryAcquire(String key, long nowMillis) {
        long[] window = windows.compute(key, (k, current) -> {
            if (current == null || nowMillis - current[0] >= windowMillis) {
                return new long[]{nowMillis, 1};
            }
            current[1]++;
            return current;
        });

        // Nettoyage occasionnel des fenêtres périmées pour ne pas grossir sans fin
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> nowMillis - e.getValue()[0] >= windowMillis);
        }

        if (window[1] <= maxRequests) {
            return new Decision(true, 0);
        }

        long retryAfter = (windowMillis - (nowMillis - window[0]) + 999) / 1000;
        return new Decision(false, Math.max(retryAfter, 1));
    }
}