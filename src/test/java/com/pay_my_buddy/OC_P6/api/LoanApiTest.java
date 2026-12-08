package com.pay_my_buddy.OC_P6.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.LocalDate;
import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import com.fasterxml.jackson.databind.JsonNode;
import com.pay_my_buddy.OC_P6.service.LoanCollectionJob;
import com.pay_my_buddy.OC_P6.support.ApiTestSupport;

/**
 * Prêts entre amis, de bout en bout. Date de départ : lundi 2 mars 2026
 * (l'horloge des tests est avancée pour simuler le passage des échéances).
 */
@DisplayName("API des prêts entre amis")
class LoanApiTest extends ApiTestSupport {

    @Autowired
    private LoanCollectionJob collectionJob;

    // ------------------------------------------------------------------ outils

    private long propose(TestUser initiator, TestUser counterpart, String myRole, String principal, int count,
            String frequency, LocalDate firstDue) throws Exception {
        return json(proposeRequest(initiator, counterpart, myRole, principal, count, frequency, firstDue)
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions proposeRequest(TestUser initiator,
            TestUser counterpart, String myRole, String principal, int count, String frequency, LocalDate firstDue)
            throws Exception {
        return postAs(initiator, "/api/loans", Map.of("counterpartEmail", counterpart.email(), "myRole", myRole,
                "principal", principal, "purpose", "Caution d'appartement", "installmentCount", count,
                "frequency", frequency, "firstDueDate", firstDue.toString()));
    }

    private JsonNode detail(TestUser user, long loanId) throws Exception {
        return json(getAs(user, "/api/loans/" + loanId).andExpect(status().isOk()));
    }

    /** Avance l'horloge à la date donnée (10 h, heure de Paris) puis lance le prélèvement du jour. */
    private void collectOn(LocalDate date) {
        clock.set(date.atTime(10, 0).atZone(PARIS).toInstant());
        collectionJob.run(date);
    }

    /** État ("PAID", "LATE", "PENDING") de l'échéance n (à partir de 1) de ce prêt. */
    private String state(TestUser user, long loanId, int number) throws Exception {
        return detail(user, loanId).get("installments").get(number - 1).get("state").asText();
    }

    // ------------------------------------------------------------------ tests

    @Test
    @DisplayName("Aperçu : 100 € en 3 fois = 33,33 + 33,33 + 33,34 (la somme est exacte)")
    void preview() throws Exception {
        TestUser alice = newUser("Alice", "0");
        postAs(alice, "/api/loans/preview", Map.of("principal", "100.00", "installmentCount", 3,
                "frequency", "MONTHLY", "firstDueDate", "2026-01-31"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].amount").value(33.33))
                .andExpect(jsonPath("$[2].amount").value(33.34))
                // Fin de mois : 31 janvier -> 28 février -> 31 mars
                .andExpect(jsonPath("$[1].dueDate").value("2026-02-28"))
                .andExpect(jsonPath("$[2].dueDate").value("2026-03-31"));
    }

    @Test
    @DisplayName("Cycle complet : proposition, acceptation avec versement, remboursements manuel puis automatiques")
    void fullLifecycle() throws Exception {
        TestUser alice = newUser("Alice", "500.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);

        long loanId = propose(alice, bob, "LENDER", "300.00", 3, "MONTHLY", LocalDate.of(2026, 3, 10));

        // Proposition : visible des deux côtés, avec l'échéancier prévu
        JsonNode proposal = detail(alice, loanId);
        assertThat(proposal.get("status").asText()).isEqualTo("PROPOSED");
        assertThat(proposal.get("plannedSchedule").size()).isEqualTo(3);
        assertThat(proposal.get("actions").get("cancel").asBoolean()).isTrue();
        assertThat(proposal.get("actions").get("accept").asBoolean()).isFalse();
        assertThat(detail(bob, loanId).get("actions").get("accept").asBoolean()).isTrue();
        getAs(bob, "/api/loans").andExpect(jsonPath("$.awaitingMyAnswer").value(1))
                .andExpect(jsonPath("$.loans[0].awaitingMyAnswer").value(true));
        assertThat(balanceOf(alice)).isEqualByComparingTo("500.00");

        // Acceptation : l'argent est versé, sans frais
        postAs(bob, "/api/loans/" + loanId + "/accept", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.installments.length()").value(3))
                .andExpect(jsonPath("$.actions.repayNext").value(true));
        assertThat(balanceOf(alice)).isEqualByComparingTo("200.00");
        assertThat(balanceOf(bob)).isEqualByComparingTo("300.00");
        getAs(alice, "/api/loans").andExpect(jsonPath("$.toReceive").value(300.00));
        getAs(bob, "/api/loans").andExpect(jsonPath("$.toRepay").value(300.00));
        getAs(bob, "/api/transactions")
                .andExpect(jsonPath("$.content[0].kind").value("LOAN_DISBURSEMENT"))
                .andExpect(jsonPath("$.content[0].loanId").value(loanId));

        // Remboursement anticipé de la 1re échéance par Bob
        postAs(bob, "/api/loans/" + loanId + "/repay", null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.installments[0].state").value("PAID"))
                .andExpect(jsonPath("$.repaid").value(100.00));
        assertThat(balanceOf(bob)).isEqualByComparingTo("200.00");

        // Les deux échéances suivantes sont prélevées automatiquement à leur date
        collectOn(LocalDate.of(2026, 4, 9));
        assertThat(state(bob, loanId, 2)).isEqualTo("PENDING");
        collectOn(LocalDate.of(2026, 4, 10));
        assertThat(state(bob, loanId, 2)).isEqualTo("PAID");
        assertThat(state(bob, loanId, 3)).isEqualTo("PENDING");
        collectOn(LocalDate.of(2026, 5, 10));

        JsonNode done = detail(alice, loanId);
        assertThat(done.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(done.get("remaining").decimalValue()).isEqualByComparingTo("0");
        assertThat(done.get("completedAt").isNull()).isFalse();
        assertThat(done.get("borrowerReliability").get("percent").asInt()).isEqualTo(100);
        assertThat(balanceOf(alice)).isEqualByComparingTo("500.00");
        assertThat(balanceOf(bob)).isEqualByComparingTo("0.00");

        // Reconnaissance de dette : montant en chiffres ET en lettres
        getAs(alice, "/api/loans/" + loanId + "/acknowledgement")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.principalInWords").value("trois cents euros"))
                .andExpect(jsonPath("$.lenderName").value("Alice"))
                .andExpect(jsonPath("$.borrowerName").value("Bob"))
                .andExpect(jsonPath("$.schedule.length()").value(3));
    }

    @Test
    @DisplayName("Demande d'emprunt : c'est l'emprunteur qui propose, le prêteur accepte et verse")
    void borrowerAsks() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        connect(bob, alice);

        long loanId = propose(bob, alice, "BORROWER", "50.00", 2, "WEEKLY", today().plusDays(7));
        assertThat(detail(bob, loanId).get("myRole").asText()).isEqualTo("BORROWER");

        postAs(alice, "/api/loans/" + loanId + "/accept", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.myRole").value("LENDER"))
                .andExpect(jsonPath("$.actions.repayNext").value(false));
        assertThat(balanceOf(alice)).isEqualByComparingTo("50.00");
        assertThat(balanceOf(bob)).isEqualByComparingTo("50.00");
        postAs(alice, "/api/loans/" + loanId + "/repay", null).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Prêteur sans assez d'argent : acceptation refusée, rien n'est modifié, et son solde n'est pas révélé")
    void lenderWithoutFunds() throws Exception {
        TestUser alice = newUser("Alice", "20.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);
        long loanId = propose(alice, bob, "LENDER", "100.00", 2, "MONTHLY", today().plusDays(10));

        postAs(bob, "/api/loans/" + loanId + "/accept", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail")
                        .value("Le prêteur n'a pas encore assez d'argent sur son compte pour verser ce prêt."));
        // Annulation complète de l'opération (transaction) : toujours une proposition, sans échéance
        JsonNode stillProposed = detail(bob, loanId);
        assertThat(stillProposed.get("status").asText()).isEqualTo("PROPOSED");
        assertThat(stillProposed.get("installments").size()).isZero();

        postAs(alice, "/api/account/deposit", Map.of("amount", "80.00")).andExpect(status().isOk());
        postAs(bob, "/api/loans/" + loanId + "/accept", null).andExpect(status().isOk());

        // Quand c'est le prêteur qui accepte, le message lui parle de SON solde
        TestUser chloe = newUser("Chloé", "0");
        connect(bob, chloe);
        long request = propose(bob, chloe, "BORROWER", "30.00", 1, "WEEKLY", today().plusDays(7));
        postAs(chloe, "/api/loans/" + request + "/accept", null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value(
                        "Votre solde est insuffisant pour verser ce prêt. Ajoutez de l'argent puis réessayez."));
    }

    @Test
    @DisplayName("Répondre à une proposition : seulement l'autre personne, une seule fois")
    void answeringRules() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        TestUser outsider = newUser("Eve", "0");
        connect(alice, bob);

        long loanId = propose(alice, bob, "LENDER", "40.00", 1, "WEEKLY", today().plusDays(7));
        postAs(alice, "/api/loans/" + loanId + "/accept", null).andExpect(status().isForbidden());
        postAs(bob, "/api/loans/" + loanId + "/cancel", null).andExpect(status().isForbidden());
        // Une personne extérieure ne voit même pas que le prêt existe
        getAs(outsider, "/api/loans/" + loanId).andExpect(status().isNotFound());
        postAs(outsider, "/api/loans/" + loanId + "/accept", null).andExpect(status().isNotFound());

        postAs(bob, "/api/loans/" + loanId + "/decline", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("DECLINED"));
        postAs(bob, "/api/loans/" + loanId + "/accept", null).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("Cette proposition a déjà reçu une réponse."));
        getAs(alice, "/api/loans/" + loanId + "/acknowledgement").andExpect(status().isUnprocessableEntity());
        getAs(alice, "/api/loans/" + loanId + "/calendar.ics").andExpect(status().isUnprocessableEntity());

        long second = propose(alice, bob, "LENDER", "40.00", 1, "WEEKLY", today().plusDays(7));
        postAs(alice, "/api/loans/" + second + "/cancel", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));
        postAs(alice, "/api/loans/" + second + "/cancel", null).andExpect(status().isUnprocessableEntity());
        postAs(bob, "/api/loans/" + second + "/repay", null).andExpect(status().isUnprocessableEntity());
        assertThat(balanceOf(alice)).isEqualByComparingTo("100.00");
    }

    @Test
    @DisplayName("Propositions invalides : pas une relation, dates hors limites, montant hors limites")
    void invalidProposals() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        TestUser stranger = newUser("Eve", "0");
        connect(alice, bob);

        proposeRequest(alice, stranger, "LENDER", "50.00", 1, "WEEKLY", today().plusDays(7))
                .andExpect(status().isUnprocessableEntity());
        proposeRequest(alice, bob, "LENDER", "50.00", 1, "WEEKLY", today())
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("La première échéance doit être dans le futur."));
        proposeRequest(alice, bob, "LENDER", "50.00", 1, "WEEKLY", today().plusDays(91))
                .andExpect(status().isUnprocessableEntity());
        proposeRequest(alice, bob, "LENDER", "5.00", 1, "WEEKLY", today().plusDays(7))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.principal").value("Un prêt est d'au moins 10 €"));
        proposeRequest(alice, bob, "LENDER", "50.00", 13, "WEEKLY", today().plusDays(7))
                .andExpect(status().isBadRequest());
        postAs(alice, "/api/loans", Map.of("counterpartEmail", bob.email(), "myRole", "AMI",
                "principal", "50", "purpose", "Test", "installmentCount", 1, "frequency", "WEEKLY",
                "firstDueDate", today().plusDays(7).toString()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Requête invalide."));
        getAs(alice, "/api/loans/abc").andExpect(status().isBadRequest());
    }

    @Nested
    @DisplayName("Reports d'échéance")
    class Postponements {

        @Test
        @DisplayName("Demande acceptée : la date change, le prélèvement attend la nouvelle date, un seul report par échéance")
        void acceptedPostponement() throws Exception {
            TestUser alice = newUser("Alice", "200.00");
            TestUser bob = newUser("Bob", "0");
            connect(alice, bob);
            long loanId = propose(alice, bob, "LENDER", "100.00", 2, "MONTHLY", LocalDate.of(2026, 3, 10));
            postAs(bob, "/api/loans/" + loanId + "/accept", null).andExpect(status().isOk());

            postAs(bob, "/api/loans/" + loanId + "/installments/1/postpone", Map.of("newDate", "2026-03-20"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.installments[0].postponeRequestedDate").value("2026-03-20"))
                    .andExpect(jsonPath("$.installments[0].canRequestPostponement").value(false));
            assertThat(detail(alice, loanId).get("installments").get(0).get("canAnswerPostponement").asBoolean())
                    .isTrue();

            // En attente de réponse : pas de prélèvement à la date initiale
            collectOn(LocalDate.of(2026, 3, 10));
            assertThat(state(bob, loanId, 1)).isEqualTo("PENDING");

            postAs(alice, "/api/loans/" + loanId + "/installments/1/postpone/answer", Map.of("accepted", true))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.installments[0].dueDate").value("2026-03-20"))
                    .andExpect(jsonPath("$.installments[0].originalDueDate").value("2026-03-10"))
                    .andExpect(jsonPath("$.installments[0].postponed").value(true));
            postAs(bob, "/api/loans/" + loanId + "/installments/1/postpone", Map.of("newDate", "2026-03-25"))
                    .andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.detail").value("Cette échéance a déjà été reportée une fois."));

            collectOn(LocalDate.of(2026, 3, 19));
            assertThat(state(bob, loanId, 1)).isEqualTo("PENDING");
            collectOn(LocalDate.of(2026, 3, 20));
            assertThat(state(bob, loanId, 1)).isEqualTo("PAID");
        }

        @Test
        @DisplayName("Règles : 30 jours maximum, après la date prévue, seul l'emprunteur demande, seul le prêteur répond")
        void postponementRules() throws Exception {
            TestUser alice = newUser("Alice", "200.00");
            TestUser bob = newUser("Bob", "0");
            connect(alice, bob);
            long loanId = propose(alice, bob, "LENDER", "100.00", 2, "MONTHLY", LocalDate.of(2026, 3, 10));
            postAs(bob, "/api/loans/" + loanId + "/accept", null).andExpect(status().isOk());
            String url = "/api/loans/" + loanId + "/installments/1/postpone";

            postAs(bob, url, Map.of("newDate", "2026-04-10")).andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.detail").value("Un report est limité à 30 jours."));
            postAs(bob, url, Map.of("newDate", "2026-03-09")).andExpect(status().isUnprocessableEntity());
            postAs(alice, url, Map.of("newDate", "2026-03-15")).andExpect(status().isForbidden());
            postAs(bob, "/api/loans/" + loanId + "/installments/9/postpone", Map.of("newDate", "2026-03-15"))
                    .andExpect(status().isNotFound());
            postAs(alice, url + "/answer", Map.of("accepted", true)).andExpect(status().isUnprocessableEntity())
                    .andExpect(jsonPath("$.detail").value("Aucune demande de report en attente pour cette échéance."));

            postAs(bob, url, Map.of("newDate", "2026-03-15")).andExpect(status().isOk());
            postAs(bob, url, Map.of("newDate", "2026-03-16")).andExpect(status().isUnprocessableEntity());
            postAs(bob, url + "/answer", Map.of("accepted", true)).andExpect(status().isForbidden());

            // Refus : la date d'origine est conservée, l'emprunteur peut redemander
            postAs(alice, url + "/answer", Map.of("accepted", false)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.installments[0].dueDate").value("2026-03-10"))
                    .andExpect(jsonPath("$.installments[0].postponed").value(false))
                    .andExpect(jsonPath("$.installments[0].canAnswerPostponement").value(false));
            assertThat(detail(bob, loanId).get("installments").get(0).get("canRequestPostponement").asBoolean())
                    .isTrue();
        }
    }

    @Test
    @DisplayName("Solde insuffisant à l'échéance : l'échéance passe en retard, puis est prélevée dès que possible")
    void lateInstallmentAndReliability() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);
        long loanId = propose(alice, bob, "LENDER", "60.00", 1, "WEEKLY", LocalDate.of(2026, 3, 9));
        postAs(bob, "/api/loans/" + loanId + "/accept", null).andExpect(status().isOk());
        // Bob dépense tout l'argent prêté
        connect(bob, alice);
        postAs(bob, "/api/transactions", Map.of("email", alice.email(), "description", "Dépense", "amount", "59.70"))
                .andExpect(status().isCreated());
        assertThat(balanceOf(bob)).isEqualByComparingTo("0.00");

        collectOn(LocalDate.of(2026, 3, 9));
        assertThat(state(alice, loanId, 1)).isEqualTo("PENDING");

        clock.advance(Duration.ofDays(1));
        JsonNode late = detail(alice, loanId);
        assertThat(late.get("installments").get(0).get("state").asText()).isEqualTo("LATE");
        assertThat(late.get("borrowerReliability").get("percent").asInt()).isZero();
        getAs(alice, "/api/loans").andExpect(jsonPath("$.loans[0].late").value(true));

        postAs(bob, "/api/account/deposit", Map.of("amount", "60.00")).andExpect(status().isOk());
        collectOn(LocalDate.of(2026, 3, 11));

        JsonNode paid = detail(bob, loanId);
        assertThat(paid.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(paid.get("installments").get(0).get("paidOnTime").asBoolean()).isFalse();
        assertThat(paid.get("borrowerReliability").get("total").asInt()).isEqualTo(1);
        assertThat(paid.get("borrowerReliability").get("onTime").asInt()).isZero();
    }

    @Test
    @DisplayName("Sans historique, la fiabilité est inconnue (pas de note injuste)")
    void reliabilityWithoutHistory() throws Exception {
        TestUser alice = newUser("Alice", "100.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);
        long loanId = propose(alice, bob, "LENDER", "20.00", 1, "WEEKLY", today().plusDays(7));
        assertThat(detail(alice, loanId).get("borrowerReliability").get("percent").isNull()).isTrue();
    }

    @Test
    @DisplayName("Export agenda (.ics) : une alerte la veille de chaque échéance restante")
    void calendarExport() throws Exception {
        TestUser alice = newUser("Alice", "300.00");
        TestUser bob = newUser("Bob", "0");
        connect(alice, bob);
        long loanId = propose(alice, bob, "LENDER", "150.00", 3, "WEEKLY", LocalDate.of(2026, 3, 9));
        postAs(bob, "/api/loans/" + loanId + "/accept", null).andExpect(status().isOk());
        postAs(bob, "/api/loans/" + loanId + "/repay", null).andExpect(status().isOk());

        String ics = getAs(bob, "/api/loans/" + loanId + "/calendar.ics")
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/calendar"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"pret-" + loanId + ".ics\""))
                .andReturn().getResponse().getContentAsString();

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\n").endsWith("END:VCALENDAR\r\n");
        // 1re échéance déjà payée : il en reste 2
        assertThat(ics.split("BEGIN:VEVENT", -1)).hasSize(3);
        assertThat(ics).contains("DTSTART;VALUE=DATE:20260316", "SUMMARY:Remboursement à Alice : 50\\,00 €",
                "TRIGGER:-P1D");

        String lenderIcs = getAs(alice, "/api/loans/" + loanId + "/calendar.ics").andReturn().getResponse()
                .getContentAsString();
        assertThat(lenderIcs).contains("Remboursement attendu de Bob");
    }
}
