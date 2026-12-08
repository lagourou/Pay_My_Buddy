package com.pay_my_buddy.OC_P6.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import com.pay_my_buddy.OC_P6.support.ApiTestSupport;

@DisplayName("API du compte : profil et dépôt")
class AccountApiTest extends ApiTestSupport {

    @Test
    @DisplayName("Un dépôt crédite le solde ; au-delà de 1000 € il est refusé")
    void deposit() throws Exception {
        TestUser alice = newUser("Alice", "150.00");
        assertThat(balanceOf(alice)).isEqualByComparingTo("150.00");

        postAs(alice, "/api/account/deposit", Map.of("amount", "1000.01"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Le dépôt est limité à 1000 € par opération"));
        postAs(alice, "/api/account/deposit", Map.of("amount", "10.555"))
                .andExpect(status().isBadRequest());
        assertThat(balanceOf(alice)).isEqualByComparingTo("150.00");
    }

    @Test
    @DisplayName("Changer seulement son nom ne demande pas le mot de passe")
    void updateUsername() throws Exception {
        TestUser alice = newUser("Alice", "0");
        update(alice, "Alice M.", alice.email(), null, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("Alice M."));
    }

    @Test
    @DisplayName("Changer d'email ou de mot de passe exige le mot de passe actuel")
    void sensitiveChangesNeedCurrentPassword() throws Exception {
        TestUser alice = newUser("Alice", "0");
        String newEmail = uniqueEmail("alice.new");

        update(alice, "Alice", newEmail, null, null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Mot de passe actuel incorrect."));
        update(alice, "Alice", alice.email(), "faux-mot-de-passe", "nouveau-mdp-123")
                .andExpect(status().isUnprocessableEntity());

        update(alice, "Alice", newEmail, "motdepasse123", "nouveau-mdp-123")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(newEmail));

        // Le nouveau mot de passe et le nouvel email fonctionnent
        perform(post("/api/auth/login"), new MockHttpSession(),
                Map.of("email", newEmail, "password", "nouveau-mdp-123"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("Impossible de prendre l'email d'un autre compte")
    void emailOfAnotherAccount() throws Exception {
        TestUser alice = newUser("Alice", "0");
        TestUser bob = newUser("Bob", "0");
        update(alice, "Alice", bob.email(), "motdepasse123", null)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Cet email est déjà utilisé par un autre compte."));
    }

    @Test
    @DisplayName("Les données envoyées sont validées")
    void updateValidation() throws Exception {
        TestUser alice = newUser("Alice", "0");
        update(alice, "", "pas-un-email", null, "court")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.newPassword").exists());
        assertThat(balanceOf(alice)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    private org.springframework.test.web.servlet.ResultActions update(TestUser user, String username, String email,
            String currentPassword, String newPassword) throws Exception {
        Map<String, String> body = new HashMap<>();
        body.put("username", username);
        body.put("email", email);
        body.put("currentPassword", currentPassword);
        body.put("newPassword", newPassword);
        return perform(put("/api/account"), user.session(), body);
    }
}
