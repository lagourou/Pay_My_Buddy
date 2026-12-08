package com.pay_my_buddy.OC_P6.unit;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.pay_my_buddy.OC_P6.security.LoginAttemptService;
import com.pay_my_buddy.OC_P6.support.MutableClock;

@DisplayName("Protection contre la force brute")
class LoginAttemptServiceTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-03-02T09:00:00Z"), ZoneOffset.UTC);
    private final LoginAttemptService service = new LoginAttemptService(clock);

    @Test
    @DisplayName("Bloqué au 5e échec, quelle que soit la casse de l'email")
    void blocksAfterFiveFailures() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("Alice@Test.fr");
        }
        assertThat(service.isBlocked("alice@test.fr")).isFalse();
        service.recordFailure(" alice@test.fr ");
        assertThat(service.isBlocked("ALICE@TEST.FR")).isTrue();
        assertThat(service.isBlocked("bob@test.fr")).isFalse();
    }

    @Test
    @DisplayName("Le blocage expire après 15 minutes ; les échecs anciens ne comptent plus")
    void windowExpires() {
        for (int i = 0; i < 5; i++) {
            service.recordFailure("alice@test.fr");
        }
        clock.advance(Duration.ofMinutes(16));
        assertThat(service.isBlocked("alice@test.fr")).isFalse();

        service.recordFailure("alice@test.fr");
        assertThat(service.isBlocked("alice@test.fr")).isFalse();
    }

    @Test
    @DisplayName("Une connexion réussie remet le compteur à zéro")
    void successResets() {
        for (int i = 0; i < 4; i++) {
            service.recordFailure("alice@test.fr");
        }
        service.recordSuccess("alice@test.fr");
        service.recordFailure("alice@test.fr");
        assertThat(service.isBlocked("alice@test.fr")).isFalse();
        assertThat(service.isBlocked(null)).isFalse();
    }
}
