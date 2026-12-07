package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;

import org.springframework.format.annotation.NumberFormat;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class TransactionRequestDTO {

    @NotBlank(message = "Veuillez sélectionner une relation")
    @Email(message = "L'email du destinataire n'est pas valide")
    private String email;

    @NotBlank(message = "La description est requise")
    @Size(min = 5, max = 50, message = "La description doit contenir entre 5 et 50 caractères")
    private String description;

    // 2 décimales, comme les colonnes amount et account_balance (DECIMAL(10,2))
    @NotNull(message = "Le montant est requis")
    @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à zéro")
    @Digits(integer = 8, fraction = 2, message = "Le montant ne peut pas avoir plus de 2 décimales")
    @NumberFormat(style = NumberFormat.Style.NUMBER)
    private BigDecimal amount;

}
