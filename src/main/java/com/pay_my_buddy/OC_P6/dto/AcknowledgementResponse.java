package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Données de la reconnaissance de dette imprimable. Le montant est donné en chiffres
 * ET en lettres, comme l'exige l'article 1376 du Code civil.
 */
public record AcknowledgementResponse(
        Long loanId,
        String lenderName,
        String lenderEmail,
        String borrowerName,
        String borrowerEmail,
        BigDecimal principal,
        String principalInWords,
        String purpose,
        LocalDate agreementDate,
        List<ScheduleLineResponse> schedule) {
}
