package com.pay_my_buddy.OC_P6.api;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;

import com.pay_my_buddy.OC_P6.configuration.DemoDataLoader;
import com.pay_my_buddy.OC_P6.support.ApiTestSupport;

/** Les données de démonstration (base séparée) sont cohérentes et utilisables. */
@TestPropertySource(properties = {
        "paymybuddy.demo-data=true",
        "spring.datasource.url=jdbc:h2:mem:demodb;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1" })
@DisplayName("Données de démonstration")
class DemoDataTest extends ApiTestSupport {

    @Test
    @DisplayName("Alice peut se connecter et voit un prêt en cours, une proposition et un prêt terminé")
    void aliceSeesEveryLoanState() throws Exception {
        MockHttpSession session = new MockHttpSession();
        perform(post("/api/auth/login"), session,
                Map.of("email", "alice@demo.fr", "password", DemoDataLoader.DEMO_PASSWORD))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/auth/csrf")).andExpect(jsonPath("$.demoMode").value(true));
        mockMvc.perform(get("/api/loans").session(session))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.loans.length()").value(3))
                .andExpect(jsonPath("$.awaitingMyAnswer").value(1))
                .andExpect(jsonPath("$.toReceive").value(200.00));
        mockMvc.perform(get("/api/connections").session(session))
                .andExpect(jsonPath("$.length()").value(2));
        mockMvc.perform(get("/api/transactions").session(session))
                .andExpect(jsonPath("$.totalElements").value(8));
    }
}
