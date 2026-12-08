package com.pay_my_buddy.OC_P6.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.pay_my_buddy.OC_P6.dto.PaymentRequest;
import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;
import com.pay_my_buddy.OC_P6.service.TransactionService;
import com.pay_my_buddy.OC_P6.support.ApiTestSupport;

@DisplayName("API des relations et des paiements")
class PaymentApiTest extends ApiTestSupport {

    @Autowired
    private TransactionService transactionService;

    @Test
    @DisplayName("Ajouter une relation, puis la retrouver dans la liste")
    void addConnection() throws Exception {
        TestUser alice = newUser("Alice", "0");
        TestUser bob = newUser("Bob", "0");

        connect(alice, bob);
        getAs(alice, "/api/connections")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].email").value(bob.email()))
                .andExpect(jsonPath("$[0].username").value("Bob"));
        // La relation est à sens unique : Bob n'a pas (encore) ajouté Alice
        getAs(bob, "/api/connections").andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("Relations impossibles : soi-même, inconnu, doublon")
    void invalidConnections() throws Exception {
        TestUser alice = newUser("Alice", "0");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);

        postAs(alice, "/api/connections", Map.of("email", alice.email()))
                .andExpect(status().isUnprocessableEntity());
        postAs(alice, "/api/connections", Map.of("email", "personne@test.fr"))
                .andExpect(status().isNotFound());
        postAs(alice, "/api/connections", Map.of("email", bob.email()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Bob fait déjà partie de vos relations."));
    }

    @Test
    @DisplayName("Paiement : le destinataire reçoit le montant, l'expéditeur paie 0,5 % de frais")
    void paymentWithFee() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);

        pay(alice, bob, "40.00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.direction").value("SENT"))
                .andExpect(jsonPath("$.fee").value(0.20))
                .andExpect(jsonPath("$.kind").value("PAYMENT"));

        assertThat(balanceOf(alice)).isEqualByComparingTo("59.80");
        assertThat(balanceOf(bob)).isEqualByComparingTo("40.00");
    }

    @Test
    @DisplayName("Historique paginé, vu de chaque côté (envoyé / reçu, frais visibles par l'expéditeur seulement)")
    void historyIsPaginatedAndOriented() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);
        for (int i = 1; i <= 3; i++) {
            pay(alice, bob, i + ".00").andExpect(status().isCreated());
            clock.advance(java.time.Duration.ofMinutes(1));
        }

        getAs(alice, "/api/transactions?page=0&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2))
                .andExpect(jsonPath("$.content.length()").value(2))
                .andExpect(jsonPath("$.content[0].amount").value(3.00))
                .andExpect(jsonPath("$.content[0].counterpartName").value("Bob"));
        getAs(bob, "/api/transactions")
                .andExpect(jsonPath("$.content[0].direction").value("RECEIVED"))
                .andExpect(jsonPath("$.content[0].counterpartName").value("Alice"))
                .andExpect(jsonPath("$.content[0].fee").value(0));
    }

    @Test
    @DisplayName("Paiements refusés : pas une relation, soi-même, solde insuffisant, montant invalide")
    void refusedPayments() throws Exception {
        TestUser alice = newUser("Alice", "10.00");
        TestUser bob = newUser("Bob", "0");
        TestUser stranger = newUser("Inconnu", "0");
        connect(alice, bob);

        pay(alice, stranger, "1.00").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Cette personne ne fait pas partie de vos relations."));
        postAs(alice, "/api/transactions", Map.of("email", alice.email(), "description", "x", "amount", "1"))
                .andExpect(status().isUnprocessableEntity());
        pay(alice, bob, "10.00").andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Solde insuffisant : il manque 0,05 €."));
        pay(alice, bob, "0").andExpect(status().isBadRequest());
        pay(alice, bob, "1.234").andExpect(status().isBadRequest());

        assertThat(balanceOf(alice)).isEqualByComparingTo("10.00");
        assertThat(balanceOf(bob)).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    @DisplayName("Concurrence : 10 paiements simultanés ne peuvent pas dépenser plus que le solde")
    void concurrentPaymentsCannotOverspend() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);

        ExecutorService pool = Executors.newFixedThreadPool(10);
        List<Callable<Boolean>> payments = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            payments.add(() -> {
                try {
                    transactionService.pay(alice.id(),
                            new PaymentRequest(bob.email(), "Paiement simultané", new BigDecimal("20.00")));
                    return true;
                } catch (BusinessRuleException e) {
                    return false;
                }
            });
        }
        int succeeded = 0;
        for (Future<Boolean> result : pool.invokeAll(payments)) {
            if (result.get()) {
                succeeded++;
            }
        }
        pool.shutdown();

        // 4 x 20,10 € = 80,40 € ; un 5e paiement aurait demandé 100,50 €
        assertThat(succeeded).isEqualTo(4);
        assertThat(balanceOf(alice)).isEqualByComparingTo("19.60");
        assertThat(balanceOf(bob)).isEqualByComparingTo("80.00");
    }

    private org.springframework.test.web.servlet.ResultActions pay(TestUser from, TestUser to, String amount)
            throws Exception {
        return postAs(from, "/api/transactions",
                Map.of("email", to.email(), "description", "Test", "amount", amount));
    }
}
