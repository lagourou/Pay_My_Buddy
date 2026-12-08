package com.pay_my_buddy.OC_P6.service;

import java.time.Clock;
import java.time.LocalDate;

import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Prélèvement automatique des échéances, chaque matin (6 h par défaut) et au démarrage de
 * l'application (pour rattraper un jour où elle était arrêtée).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoanCollectionJob {

    private final LoanService loanService;
    private final Clock clock;

    /** Bilan d'un passage. */
    public record Report(int paid, int insufficientBalance, int errors) {
    }

    @Scheduled(cron = "${paymybuddy.loans.collection-cron:0 0 6 * * *}", zone = "${paymybuddy.time-zone:Europe/Paris}")
    public void collectDaily() {
        run(LocalDate.now(clock));
    }

    @EventListener(ApplicationReadyEvent.class)
    public void catchUpAtStartup() {
        run(LocalDate.now(clock));
    }

    public Report run(LocalDate today) {
        int paid = 0;
        int insufficient = 0;
        int errors = 0;
        for (Long installmentId : loanService.collectibleInstallmentIds(today)) {
            try {
                if (loanService.collectInstallment(installmentId, today)) {
                    paid++;
                } else {
                    insufficient++;
                }
            } catch (RuntimeException e) {
                // Une échéance en erreur (ex. modifiée en même temps) ne bloque pas les autres
                errors++;
                log.warn("Prélèvement de l'échéance {} impossible : {}", installmentId, e.getMessage());
            }
        }
        if (paid + insufficient + errors > 0) {
            log.info("Prélèvements du {} : {} payée(s), {} solde insuffisant, {} erreur(s)", today, paid,
                    insufficient, errors);
        }
        return new Report(paid, insufficient, errors);
    }
}
