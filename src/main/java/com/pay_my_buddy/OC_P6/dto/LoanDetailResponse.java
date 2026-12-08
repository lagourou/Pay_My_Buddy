package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.pay_my_buddy.OC_P6.model.LoanStatus;
import com.pay_my_buddy.OC_P6.model.RepaymentFrequency;

/** Détail d'un prêt, vu par l'utilisateur connecté. */
public record LoanDetailResponse(
        Long id,
        LoanRole myRole,
        String counterpartName,
        String counterpartEmail,
        String purpose,
        BigDecimal principal,
        BigDecimal repaid,
        BigDecimal remaining,
        LoanStatus status,
        RepaymentFrequency frequency,
        int installmentCount,
        LocalDate firstDueDate,
        LocalDateTime createdAt,
        LocalDateTime respondedAt,
        LocalDateTime completedAt,
        boolean proposedByMe,
        Actions actions,
        ReliabilityResponse borrowerReliability,
        List<ScheduleLineResponse> plannedSchedule,
        List<InstallmentResponse> installments) {

    /** Actions possibles pour l'utilisateur connecté, calculées par le serveur. */
    public record Actions(boolean accept, boolean decline, boolean cancel, boolean repayNext,
            boolean acknowledgement) {
    }
}
