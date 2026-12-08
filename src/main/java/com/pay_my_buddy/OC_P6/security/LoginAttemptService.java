package com.pay_my_buddy.OC_P6.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import lombok.RequiredArgsConstructor;

/**
 * Protection contre les attaques par force brute : après 5 échecs de connexion en
 * 15 minutes sur un même email, les tentatives sont bloquées pendant 15 minutes.
 * <p>
 * Stockage en mémoire : suffisant pour une seule instance de l'application. Avec plusieurs
 * instances, il faudrait un stockage partagé (Redis par exemple).
 */
@Service
@RequiredArgsConstructor
public class LoginAttemptService {

    static final int MAX_FAILURES = 5;
    static final Duration WINDOW = Duration.ofMinutes(15);

    private final Clock clock;
    private final Map<String, Failures> failuresByEmail = new ConcurrentHashMap<>();

    private record Failures(int count, Instant firstFailure) {
    }

    public boolean isBlocked(String email) {
        Failures failures = failuresByEmail.get(key(email));
        if (failures == null) {
            return false;
        }
        if (isExpired(failures)) {
            failuresByEmail.remove(key(email), failures);
            return false;
        }
        return failures.count() >= MAX_FAILURES;
    }

    public void recordFailure(String email) {
        Instant now = clock.instant();
        failuresByEmail.compute(key(email), (k, current) -> current == null || isExpired(current)
                ? new Failures(1, now)
                : new Failures(current.count() + 1, current.firstFailure()));
    }

    public void recordSuccess(String email) {
        failuresByEmail.remove(key(email));
    }

    private boolean isExpired(Failures failures) {
        return failures.firstFailure().plus(WINDOW).isBefore(clock.instant());
    }

    private static String key(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
