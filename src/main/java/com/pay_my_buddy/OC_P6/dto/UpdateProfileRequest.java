package com.pay_my_buddy.OC_P6.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Modification du profil. Changer d'email ou de mot de passe exige le mot de passe actuel :
 * quelqu'un qui trouverait une session ouverte ne peut pas prendre le contrôle du compte.
 */
public record UpdateProfileRequest(
        @NotBlank(message = "Le nom d'utilisateur est requis")
        @Size(min = 3, max = 30, message = "Le nom d'utilisateur doit contenir entre 3 et 30 caractères")
        String username,

        @NotBlank(message = "L'email est requis")
        @Email(message = "L'email doit être valide")
        @Size(max = 254, message = "L'email est trop long")
        String email,

        String currentPassword,

        @Size(min = 8, max = 64, message = "Le nouveau mot de passe doit contenir entre 8 et 64 caractères")
        String newPassword) {

    /** Espaces autour de l'email ignorés (copier-coller), avant la validation. */
    public UpdateProfileRequest {
        email = email == null ? null : email.trim();
    }

    @Override
    public String toString() {
        return "UpdateProfileRequest[username=" + username + "]";
    }
}
