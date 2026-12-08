package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.pay_my_buddy.OC_P6.model.RepaymentFrequency;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Paramètres de l'aperçu d'échéancier affiché pendant la saisie d'un prêt. */
public record SchedulePreviewRequest(
        @NotNull @DecimalMin("10.00") @DecimalMax("5000.00") @Digits(integer = 8, fraction = 2)
        BigDecimal principal,
        @NotNull @Min(1) @Max(12) Integer installmentCount,
        @NotNull RepaymentFrequency frequency,
        @NotNull LocalDate firstDueDate) {
}
