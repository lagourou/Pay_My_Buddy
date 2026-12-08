package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.pay_my_buddy.OC_P6.model.LoanInstallment;

/**
 * Une échéance, avec les actions que l'utilisateur connecté peut faire dessus :
 * le front n'a qu'à afficher les boutons autorisés, les règles restent côté serveur.
 */
public record InstallmentResponse(
        int number,
        LocalDate dueDate,
        LocalDate originalDueDate,
        BigDecimal amount,
        State state,
        LocalDateTime paidAt,
        boolean paidOnTime,
        boolean postponed,
        LocalDate postponeRequestedDate,
        boolean canRequestPostponement,
        boolean canAnswerPostponement) {

    public enum State {
        PAID, LATE, PENDING
    }

    public static InstallmentResponse from(LoanInstallment i, LocalDate today, boolean viewerIsBorrower,
            boolean loanActive) {
        State state = i.isPaid() ? State.PAID : i.isLate(today) ? State.LATE : State.PENDING;
        return new InstallmentResponse(
                i.getNumber(),
                i.getDueDate(),
                i.getOriginalDueDate(),
                i.getAmount(),
                state,
                i.getPaidAt(),
                i.wasPaidOnTime(),
                i.isPostponed(),
                i.getPostponeRequestedDate(),
                loanActive && viewerIsBorrower && !i.isPaid() && !i.isPostponed() && !i.hasPendingPostponement(),
                loanActive && !viewerIsBorrower && i.hasPendingPostponement());
    }
}
