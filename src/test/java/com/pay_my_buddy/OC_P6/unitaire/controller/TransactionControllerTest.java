package com.pay_my_buddy.OC_P6.unitaire.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.math.BigDecimal;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.pay_my_buddy.OC_P6.configuration.UserDetailsImplements;
import com.pay_my_buddy.OC_P6.controller.TransactionController;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.service.TransactionService;
import com.pay_my_buddy.OC_P6.service.UserConnectionsService;
import com.pay_my_buddy.OC_P6.service.UserService;
import com.pay_my_buddy.OC_P6.unitaire.configuration.TestSecurityConfig;

/**
 * Tests du contrôleur des transactions (paiement entre relations et dépôt).
 */
@WebMvcTest(TransactionController.class)
@Import(TestSecurityConfig.class)
class TransactionControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserService userService;

    @MockitoBean
    private TransactionService transactionService;

    @MockitoBean
    private UserConnectionsService userConnectionsService;

    private User testUser;
    private UserDetailsImplements userDetails;

    @BeforeEach
    void setUp() throws Exception {
        testUser = new User();
        testUser.setId(1L);
        testUser.setUsername("testuser");
        testUser.setEmail("test@example.com");
        testUser.setPassword("hash");
        testUser.setAccountBalance(new BigDecimal("100.00"));
        userDetails = new UserDetailsImplements(testUser);

        when(userService.getUserById(1L)).thenReturn(testUser);
        when(userConnectionsService.getUserConnections(1L)).thenReturn(List.of());
        when(transactionService.getUserTransactionHistory(1L)).thenReturn(List.of());
    }

    @Test
    @DisplayName("GET /transaction affiche la page avec le solde, les relations et l'historique")
    void testShowTransactionPage() throws Exception {
        mockMvc.perform(get("/transaction").with(user(userDetails)))
                .andExpect(status().isOk())
                .andExpect(view().name("transaction"))
                .andExpect(model().attribute("userBalance", new BigDecimal("100.00")))
                .andExpect(model().attributeExists("friends", "transactionsList", "transactionRequest"));
    }

    @Test
    @DisplayName("POST /pay valide : le service est appelé et un message de succès est affiché")
    void testPaySuccess() throws Exception {
        mockMvc.perform(post("/pay").with(user(userDetails)).with(csrf())
                .param("email", "ami@example.com")
                .param("description", "Restaurant")
                .param("amount", "12.50"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transaction"))
                .andExpect(flash().attribute("success", "Paiement réussi"));

        verify(transactionService).addNewTransaction(1L, "ami@example.com", new BigDecimal("12.50"), "Restaurant");
    }

    @Test
    @DisplayName("POST /pay sans montant : refusé par la validation, le service n'est jamais appelé")
    void testPayWithoutAmountIsRejected() throws Exception {
        mockMvc.perform(post("/pay").with(user(userDetails)).with(csrf())
                .param("email", "ami@example.com")
                .param("description", "Restaurant"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Erreur : Le montant est requis"));

        verify(transactionService, never()).addNewTransaction(anyLong(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("POST /pay avec un montant négatif : refusé par la validation")
    void testPayNegativeAmountIsRejected() throws Exception {
        mockMvc.perform(post("/pay").with(user(userDetails)).with(csrf())
                .param("email", "ami@example.com")
                .param("description", "Restaurant")
                .param("amount", "-5"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("error"));

        verify(transactionService, never()).addNewTransaction(anyLong(), anyString(), any(), anyString());
    }

    @Test
    @DisplayName("POST /pay refusé par une règle métier : le message du service est affiché")
    void testPayBusinessRuleErrorIsDisplayed() throws Exception {
        when(transactionService.addNewTransaction(eq(1L), eq("ami@example.com"), any(), anyString()))
                .thenThrow(new IllegalArgumentException("Le solde de l'expéditeur est insuffisant."));

        mockMvc.perform(post("/pay").with(user(userDetails)).with(csrf())
                .param("email", "ami@example.com")
                .param("description", "Restaurant")
                .param("amount", "500"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/transaction"))
                .andExpect(flash().attribute("error", "Erreur : Le solde de l'expéditeur est insuffisant."));
    }

    @Test
    @DisplayName("POST /payment valide : le montant est ajouté au compte de l'utilisateur connecté")
    void testDepositSuccess() throws Exception {
        mockMvc.perform(post("/payment").with(user(userDetails)).with(csrf())
                .param("amount", "50"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("success", "Dépôt réussi"));

        verify(userService).addBalance(testUser, new BigDecimal("50"));
    }

    @Test
    @DisplayName("POST /payment au-delà du plafond : refusé")
    void testDepositAboveLimitIsRejected() throws Exception {
        mockMvc.perform(post("/payment").with(user(userDetails)).with(csrf())
                .param("amount", "1000000"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", "Erreur : Le dépôt est limité à 1000 € par opération"));

        verify(userService, never()).addBalance(any(), any());
    }
}
