package com.pay_my_buddy.OC_P6.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

import com.pay_my_buddy.OC_P6.support.ApiTestSupport;

@DisplayName("API d'authentification et règles de sécurité")
class AuthApiTest extends ApiTestSupport {

    @Test
    @DisplayName("L'inscription crée le compte et connecte directement l'utilisateur")
    void registerLogsUserIn() throws Exception {
        TestUser alice = newUser("Alice", "0");

        getAs(alice, "/api/auth/me")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(alice.email()))
                .andExpect(jsonPath("$.balance").value(0))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("L'email est enregistré en minuscules et ne peut pas être utilisé deux fois")
    void emailIsNormalizedAndUnique() throws Exception {
        TestUser alice = newUser("Alice", "0");
        assertThat(userRepository.findById(alice.id()).orElseThrow().getEmail()).isEqualTo(alice.email());

        perform(post("/api/auth/register"), new MockHttpSession(), Map.of("username", "Copie",
                "email", "  " + alice.email().toUpperCase() + " ", "password", "motdepasse123"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Un compte existe déjà avec cet email."));
    }

    @Test
    @DisplayName("Inscription invalide : 400 avec un message par champ")
    void registerValidation() throws Exception {
        perform(post("/api/auth/register"), new MockHttpSession(),
                Map.of("username", "A", "email", "pas-un-email", "password", "court"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.username").exists())
                .andExpect(jsonPath("$.errors.email").value("L'email doit être valide"))
                .andExpect(jsonPath("$.errors.password")
                        .value("Le mot de passe doit contenir entre 8 et 64 caractères"));
    }

    @Test
    @DisplayName("Connexion avec le bon mot de passe (insensible à la casse de l'email), puis déconnexion")
    void loginThenLogout() throws Exception {
        TestUser alice = newUser("Alice", "0");
        MockHttpSession session = new MockHttpSession();

        perform(post("/api/auth/login"), session,
                Map.of("email", alice.email().toUpperCase(), "password", "motdepasse123"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(alice.id()));
        mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isOk());

        perform(post("/api/auth/logout"), session, null).andExpect(status().isNoContent());
        mockMvc.perform(get("/api/auth/me").session(session)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Mauvais mot de passe ou email inconnu : même message, rien n'est révélé")
    void wrongCredentials() throws Exception {
        TestUser alice = newUser("Alice", "0");

        perform(post("/api/auth/login"), new MockHttpSession(),
                Map.of("email", alice.email(), "password", "mauvais-mot-de-passe"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email ou mot de passe incorrect."));
        perform(post("/api/auth/login"), new MockHttpSession(),
                Map.of("email", "inconnu@test.fr", "password", "mauvais-mot-de-passe"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Email ou mot de passe incorrect."));
    }

    @Test
    @DisplayName("Force brute : après 5 échecs, la connexion est bloquée 15 minutes (même avec le bon mot de passe)")
    void bruteForceIsBlocked() throws Exception {
        TestUser alice = newUser("Alice", "0");
        Map<String, String> wrong = Map.of("email", alice.email(), "password", "mauvais-mot-de-passe");
        Map<String, String> right = Map.of("email", alice.email(), "password", "motdepasse123");

        for (int i = 0; i < 5; i++) {
            perform(post("/api/auth/login"), new MockHttpSession(), wrong).andExpect(status().isUnauthorized());
        }
        perform(post("/api/auth/login"), new MockHttpSession(), right)
                .andExpect(status().isTooManyRequests());

        clock.advance(java.time.Duration.ofMinutes(16));
        perform(post("/api/auth/login"), new MockHttpSession(), right).andExpect(status().isOk());
    }

    @Test
    @DisplayName("Sans connexion, l'API répond 401 (pas de redirection HTML)")
    void anonymousGets401() throws Exception {
        for (String url : new String[] { "/api/auth/me", "/api/account", "/api/connections", "/api/transactions",
                "/api/loans" }) {
            mockMvc.perform(get(url)).andExpect(status().isUnauthorized());
        }
    }

    @Test
    @DisplayName("Une requête POST sans jeton CSRF est refusée (403)")
    void postWithoutCsrfIsForbidden() throws Exception {
        TestUser alice = newUser("Alice", "0");
        mockMvc.perform(post("/api/account/deposit").session(alice.session())
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 10}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Un jeton CSRF qui ne correspond pas au cookie est refusé (403)")
    void mismatchedCsrfIsForbidden() throws Exception {
        TestUser alice = newUser("Alice", "0");
        mockMvc.perform(post("/api/account/deposit").session(alice.session())
                .cookie(new jakarta.servlet.http.Cookie("XSRF-TOKEN", "jeton-du-cookie"))
                .header("X-XSRF-TOKEN", "jeton-forge-par-un-attaquant")
                .contentType(MediaType.APPLICATION_JSON).content("{\"amount\": 10}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Le cookie XSRF-TOKEN est déposé pour Angular, lisible en JS mais limité au site")
    void csrfCookieIsIssued() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.demoMode").value(false))
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andExpect(cookie().httpOnly("XSRF-TOKEN", false));
    }

    @Test
    @DisplayName("La sonde de santé est publique ; les autres URL et endpoints Actuator ne le sont pas")
    void healthIsPublicOnly() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());
        mockMvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/index.html")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("Les réponses portent des en-têtes de sécurité (anti-iframe, CSP)")
    void securityHeaders() throws Exception {
        mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(result -> {
                    assertThat(result.getResponse().getHeader("X-Frame-Options")).isEqualTo("DENY");
                    assertThat(result.getResponse().getHeader("Content-Security-Policy"))
                            .contains("frame-ancestors 'none'");
                    assertThat(result.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
                });
    }
}
