package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

/** Dépôt simulé (aucun prestataire de paiement réel) : plafonné par opération. */
public record DepositRequest(
        @NotNull(message = "Le montant est requis")
        @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à zéro")
        @DecimalMax(value = "1000.00", message = "Le dépôt est limité à 1000 € par opération")
        @Digits(integer = 8, fraction = 2, message = "Le montant ne peut pas avoir plus de 2 décimales")
        BigDecimal amount) {
}
