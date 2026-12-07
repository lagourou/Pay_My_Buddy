package com.pay_my_buddy.OC_P6.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class RegisterRequestDTO {

    @NotBlank(message ="Le nom d'utilisateur est requis")
    @Size(min = 3, max = 30, message = "Le nom d'utilisateur doit contenir entre 3 et 30 caractères")
    private String username;

    @NotBlank(message = "L'email est requis")
    @Email(message = "L'email doit être valide")
    private String email;

    // La contrainte correspond enfin au message (avant : min = 3 alors que le message annonçait 8).
    // Maximum 64 : BCrypt ignore tout ce qui dépasse 72 octets.
    // Exclu du toString() pour ne jamais apparaître dans les logs.
    @NotBlank(message = "Le mot de passe est requis")
    @Size(min = 8, max = 64, message = "Le mot de passe doit contenir entre 8 et 64 caractères")
    @ToString.Exclude
    private String password;

}
