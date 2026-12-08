package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;

import com.pay_my_buddy.OC_P6.model.User;

/** Compte de l'utilisateur connecté. Le mot de passe n'est jamais renvoyé. */
public record AccountResponse(Long id, String username, String email, BigDecimal balance) {

    public static AccountResponse from(User user) {
        return new AccountResponse(user.getId(), user.getUsername(), user.getEmail(), user.getBalance());
    }
}
