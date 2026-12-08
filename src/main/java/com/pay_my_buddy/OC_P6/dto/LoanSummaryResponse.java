package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.pay_my_buddy.OC_P6.model.LoanStatus;

/** Un prêt dans la liste "Mes prêts". */
public record LoanSummaryResponse(
        Long id,
        LoanRole myRole,
        String counterpartName,
        String purpose,
        BigDecimal principal,
        BigDecimal remaining,
        LoanStatus status,
        boolean awaitingMyAnswer,
        int installmentCount,
        int paidCount,
        LocalDate nextDueDate,
        BigDecimal nextDueAmount,
        boolean late,
        LocalDateTime createdAt) {
}
