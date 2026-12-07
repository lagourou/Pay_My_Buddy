package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;

import org.springframework.format.annotation.NumberFormat;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class AccountBalanceRequestDTO {

    // Plafond par dépôt : aucun prestataire de paiement réel n'est branché, on limite donc
    // le montant qu'un utilisateur peut s'ajouter en une seule opération.
    @NotNull(message = "Le montant est requis")
    @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à zéro")
    @DecimalMax(value = "1000.00", message = "Le dépôt est limité à 1000 € par opération")
    @Digits(integer = 8, fraction = 2, message = "Le montant ne peut pas avoir plus de 2 décimales")
    @NumberFormat(style = NumberFormat.Style.NUMBER)
    private BigDecimal amount;

}
