package com.pay_my_buddy.OC_P6.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Inscription d'un nouvel utilisateur. */
public record RegisterRequest(
        @NotBlank(message = "Le nom d'utilisateur est requis")
        @Size(min = 3, max = 30, message = "Le nom d'utilisateur doit contenir entre 3 et 30 caractères")
        String username,

        @NotBlank(message = "L'email est requis")
        @Email(message = "L'email doit être valide")
        @Size(max = 254, message = "L'email est trop long")
        String email,

        @NotBlank(message = "Le mot de passe est requis")
        @Size(min = 8, max = 64, message = "Le mot de passe doit contenir entre 8 et 64 caractères")
        String password) {

    /** Espaces autour de l'email ignorés (copier-coller), avant la validation. */
    public RegisterRequest {
        email = email == null ? null : email.trim();
    }

    /** Le mot de passe ne doit jamais apparaître dans les logs. */
    @Override
    public String toString() {
        return "RegisterRequest[username=" + username + "]";
    }
}
