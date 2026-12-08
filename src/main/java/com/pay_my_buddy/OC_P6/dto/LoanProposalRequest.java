package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.pay_my_buddy.OC_P6.model.RepaymentFrequency;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Proposition de prêt. {@code myRole} indique si l'utilisateur connecté prête (LENDER)
 * ou demande à emprunter (BORROWER) à sa relation.
 */
public record LoanProposalRequest(
        @NotBlank(message = "Veuillez choisir une relation")
        @Email(message = "L'email doit être valide")
        String counterpartEmail,

        @NotNull(message = "Précisez si vous prêtez ou si vous empruntez")
        LoanRole myRole,

        @NotNull(message = "Le montant est requis")
        @DecimalMin(value = "10.00", message = "Un prêt est d'au moins 10 €")
        @DecimalMax(value = "5000.00", message = "Un prêt est limité à 5000 €")
        @Digits(integer = 8, fraction = 2, message = "Le montant ne peut pas avoir plus de 2 décimales")
        BigDecimal principal,

        @NotBlank(message = "Indiquez l'objet du prêt")
        @Size(min = 3, max = 140, message = "L'objet du prêt doit contenir entre 3 et 140 caractères")
        String purpose,

        @NotNull(message = "Le nombre d'échéances est requis")
        @Min(value = 1, message = "Il faut au moins une échéance")
        @Max(value = 12, message = "12 échéances au maximum")
        Integer installmentCount,

        @NotNull(message = "Le rythme de remboursement est requis")
        RepaymentFrequency frequency,

        @NotNull(message = "La date de la première échéance est requise")
        LocalDate firstDueDate) {

    /** Espaces autour de l'email ignorés (copier-coller), avant la validation. */
    public LoanProposalRequest {
        counterpartEmail = counterpartEmail == null ? null : counterpartEmail.trim();
    }
}
