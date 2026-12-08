package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record PaymentRequest(
        @NotBlank(message = "Veuillez choisir une relation")
        @Email(message = "L'email doit être valide")
        String email,

        @NotBlank(message = "La description est requise")
        @Size(max = 140, message = "La description est limitée à 140 caractères")
        String description,

        @NotNull(message = "Le montant est requis")
        @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à zéro")
        @Digits(integer = 8, fraction = 2, message = "Le montant ne peut pas avoir plus de 2 décimales")
        BigDecimal amount) {

    /** Espaces autour de l'email ignorés (copier-coller), avant la validation. */
    public PaymentRequest {
        email = email == null ? null : email.trim();
    }
}
