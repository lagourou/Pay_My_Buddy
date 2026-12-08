package com.pay_my_buddy.OC_P6.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AddConnectionRequest(
        @NotBlank(message = "L'email est requis")
        @Email(message = "L'email doit être valide")
        String email) {

    /** Espaces autour de l'email ignorés (copier-coller), avant la validation. */
    public AddConnectionRequest {
        email = email == null ? null : email.trim();
    }
}
