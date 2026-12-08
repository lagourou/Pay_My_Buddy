package com.pay_my_buddy.OC_P6.configuration;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * L'heure courante est injectée (au lieu d'appeler LocalDate.now() partout) :
 * les tests peuvent ainsi "avancer le temps" pour vérifier les échéances.
 */
@Configuration
@EnableScheduling
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${paymybuddy.time-zone:Europe/Paris}") String zone) {
        return Clock.system(ZoneId.of(zone));
    }
}
