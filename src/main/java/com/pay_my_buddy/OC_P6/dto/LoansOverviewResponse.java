package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.util.List;

/**
 * Vue d'ensemble : ce qu'on me doit, ce que je dois, les propositions qui attendent
 * ma réponse, puis la liste des prêts.
 */
public record LoansOverviewResponse(
        BigDecimal toReceive,
        BigDecimal toRepay,
        long awaitingMyAnswer,
        List<LoanSummaryResponse> loans) {
}
