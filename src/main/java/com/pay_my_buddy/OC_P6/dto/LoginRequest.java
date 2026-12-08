package com.pay_my_buddy.OC_P6.dto;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "L'email est requis") String email,
        @NotBlank(message = "Le mot de passe est requis") String password) {

    /** Espaces autour de l'email ignorés (copier-coller), avant la validation. */
    public LoginRequest {
        email = email == null ? null : email.trim();
    }

    @Override
    public String toString() {
        return "LoginRequest[]";
    }
}
