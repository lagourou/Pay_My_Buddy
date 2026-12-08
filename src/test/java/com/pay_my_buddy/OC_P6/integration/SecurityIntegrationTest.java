package com.pay_my_buddy.OC_P6.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestBuilders.formLogin;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.authenticated;
import static org.springframework.security.test.web.servlet.response.SecurityMockMvcResultMatchers.unauthenticated;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithUserDetails;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.repository.TransactionRepository;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

/**
 * Tests d'intégration : l'application complète est démarrée avec la VRAIE configuration de sécurité
 * ({@code SecurityConfig}) et une base H2 remplie par {@code data.sql}.
 * <p>
 * Contrairement aux tests unitaires de contrôleurs (qui utilisent une sécurité "tout autorisé"),
 * ces tests vérifient réellement les règles d'accès, la protection CSRF, la connexion, la déconnexion
 * et un paiement de bout en bout. Chaque test est annulé (rollback) à la fin : la base reste intacte.
 * <p>
 * Données de test : test@example.com (id 1, solde 800 €) est en relation avec les ids 2, 3 et 4 ;
 * jdoe@gmail.com (id 2, solde 0 €) n'a aucune relation.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TransactionRepository transactionRepository;

    // ---------- Accès anonyme ----------

    @Test
    @DisplayName("Un visiteur non connecté est redirigé vers /login sur une page protégée")
    void anonymousUserIsRedirectedToLogin() throws Exception {
        for (String page : new String[] { "/transaction", "/profil", "/userConnections" }) {
            mockMvc.perform(get(page))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrlPattern("**/login"));
        }
    }

    @Test
    @DisplayName("Les pages publiques (connexion, inscription, CSS) sont accessibles sans être connecté")
    void publicPagesAreAccessible() throws Exception {
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());
        mockMvc.perform(get("/css/style.css")).andExpect(status().isOk());
    }

    @Test
    @DisplayName("La sonde de santé est publique mais n'expose aucun détail")
    void healthEndpointIsPublicWithoutDetails() throws Exception {
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(content().json("{\"status\":\"UP\"}", true));
    }

    @Test
    @DisplayName("Les autres endpoints Actuator ne sont pas exposés")
    @WithUserDetails("test@example.com")
    void otherActuatorEndpointsAreNotExposed() throws Exception {
        mockMvc.perform(get("/actuator/env")).andExpect(status().isNotFound());
    }

    // ---------- Connexion ----------

    @Test
    @DisplayName("Inscription puis connexion avec le formulaire : le mot de passe est stocké haché")
    void registerThenLogin() throws Exception {
        mockMvc.perform(post("/register").with(csrf())
                .param("username", "nouveau")
                .param("email", "nouveau@example.com")
                .param("password", "MotDePasse123"))
                .andExpect(redirectedUrl("/login"));

        String storedPassword = userRepository.findByEmail("nouveau@example.com").orElseThrow().getPassword();
        assertNotEquals("MotDePasse123", storedPassword);

        mockMvc.perform(formLogin("/login").user("nouveau@example.com").password("MotDePasse123"))
                .andExpect(authenticated())
                .andExpect(redirectedUrl("/transaction"));
    }

    @Test
    @DisplayName("Connexion refusée avec un mauvais mot de passe")
    void loginWithWrongPasswordFails() throws Exception {
        mockMvc.perform(formLogin("/login").user("test@example.com").password("mauvais"))
                .andExpect(unauthenticated())
                .andExpect(redirectedUrl("/login?error"));
    }

    // ---------- CSRF ----------

    @Test
    @DisplayName("Un POST sans jeton CSRF est rejeté (403), même pour un utilisateur connecté")
    @WithUserDetails("test@example.com")
    void postWithoutCsrfIsForbidden() throws Exception {
        mockMvc.perform(post("/pay")
                .param("email", "jdoe@gmail.com")
                .param("description", "Sans CSRF")
                .param("amount", "10"))
                .andExpect(status().isForbidden());
    }

    // ---------- Déconnexion ----------

    @Test
    @DisplayName("La déconnexion fonctionne en POST avec le jeton CSRF")
    @WithUserDetails("test@example.com")
    void logoutWithPostWorks() throws Exception {
        mockMvc.perform(post("/logout").with(csrf()))
                .andExpect(redirectedUrl("/login?logout"))
                .andExpect(unauthenticated());
    }

    @Test
    @DisplayName("Un simple lien GET /logout ne déconnecte plus l'utilisateur")
    @WithUserDetails("test@example.com")
    void logoutWithGetDoesNotLogout() throws Exception {
        MvcResult result = mockMvc.perform(get("/logout")).andReturn();
        assertNotEquals("/login?logout", result.getResponse().getRedirectedUrl());
    }

    // ---------- Paiement de bout en bout ----------

    @Test
    @DisplayName("Paiement à une relation : soldes mis à jour, frais de 0,5 % enregistrés")
    @WithUserDetails("test@example.com")
    void paymentToConnectionUpdatesBalances() throws Exception {
        long transactionsBefore = transactionRepository.count();

        mockMvc.perform(post("/pay").with(csrf())
                .param("email", "jdoe@gmail.com")
                .param("description", "Cinéma")
                .param("amount", "100.00"))
                .andExpect(redirectedUrl("/transaction"))
                .andExpect(flash().attribute("success", "Paiement réussi"));

        // 800 - (100 + 0,50 de frais) = 699,50 ; le destinataire reçoit 100
        assertEquals(0, new BigDecimal("699.50")
                .compareTo(userRepository.findByEmail("test@example.com").orElseThrow().getAccountBalance()));
        assertEquals(0, new BigDecimal("100.00")
                .compareTo(userRepository.findByEmail("jdoe@gmail.com").orElseThrow().getAccountBalance()));
        assertEquals(transactionsBefore + 1, transactionRepository.count());
        assertEquals(0, new BigDecimal("0.50").compareTo(
                transactionRepository.findBySenderId(1L).stream()
                        .filter(t -> "Cinéma".equals(t.getDescription()))
                        .findFirst().orElseThrow().getFee()));
    }

    @Test
    @DisplayName("La page Transférer affiche le solde et le formulaire de dépôt")
    @WithUserDetails("test@example.com")
    void transactionPageShowsBalanceAndDepositForm() throws Exception {
        String html = mockMvc.perform(get("/transaction"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        org.junit.jupiter.api.Assertions.assertTrue(html.contains("800,00 €"), "le solde doit être affiché");
        org.junit.jupiter.api.Assertions.assertTrue(html.contains("action=\"/payment\""),
                "le formulaire de dépôt doit appeler /payment");
    }

    @Test
    @DisplayName("Un dépôt crédite le solde ; un dépôt au-delà de 1000 € est refusé")
    @WithUserDetails("jdoe@gmail.com")
    void depositCreditsBalanceAndIsCapped() throws Exception {
        mockMvc.perform(post("/payment").with(csrf()).param("amount", "150.00"))
                .andExpect(redirectedUrl("/transaction"))
                .andExpect(flash().attribute("success", "Dépôt réussi"));
        assertEquals(0, new BigDecimal("150.00")
                .compareTo(userRepository.findByEmail("jdoe@gmail.com").orElseThrow().getAccountBalance()));

        mockMvc.perform(post("/payment").with(csrf()).param("amount", "1000.01"))
                .andExpect(redirectedUrl("/transaction"))
                .andExpect(flash().attribute("error", "Erreur : Le dépôt est limité à 1000 € par opération"));
        assertEquals(0, new BigDecimal("150.00")
                .compareTo(userRepository.findByEmail("jdoe@gmail.com").orElseThrow().getAccountBalance()));
    }

    @Test
    @DisplayName("Paiement refusé si le destinataire n'est pas une relation")
    @WithUserDetails("jdoe@gmail.com")
    void paymentToNonConnectionIsRejected() throws Exception {
        mockMvc.perform(post("/pay").with(csrf())
                .param("email", "test@example.com")
                .param("description", "Pas une relation")
                .param("amount", "1"))
                .andExpect(flash().attribute("error", "Erreur : Ce destinataire ne fait pas partie de vos relations."));
    }

    @Test
    @DisplayName("Paiement à soi-même refusé")
    @WithUserDetails("test@example.com")
    void paymentToSelfIsRejected() throws Exception {
        mockMvc.perform(post("/pay").with(csrf())
                .param("email", "test@example.com")
                .param("description", "A moi-même")
                .param("amount", "10"))
                .andExpect(flash().attribute("error", "Erreur : Vous ne pouvez pas vous envoyer de l'argent à vous-même."));

        assertEquals(0, new BigDecimal("800.00")
                .compareTo(userRepository.findByEmail("test@example.com").orElseThrow().getAccountBalance()));
    }

    // ---------- Profil ----------

    @Test
    @DisplayName("Impossible de prendre l'email d'un autre utilisateur dans son profil")
    @WithUserDetails("test@example.com")
    void profileUpdateWithExistingEmailIsRejected() throws Exception {
        mockMvc.perform(post("/modify-profil").with(csrf())
                .param("username", "TestUser")
                .param("email", "jdoe@gmail.com")
                .param("password", "NouveauMotDePasse"))
                .andExpect(redirectedUrl("/profil"))
                .andExpect(flash().attribute("error", "Cet email est déjà utilisé par un autre compte"));

        assertEquals("test@example.com", userRepository.findById(1L).orElseThrow().getEmail());
    }
}
