package com.pay_my_buddy.OC_P6.support;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import jakarta.servlet.http.Cookie;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

/**
 * Base des tests d'API : application complète (vraie sécurité, vraies transactions),
 * base H2 créée par les migrations Flyway, et utilisateurs réellement connectés par session.
 * <p>
 * Chaque test crée ses propres comptes (emails uniques) : les tests sont indépendants
 * sans avoir à vider la base.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ApiTestSupport.ClockTestConfig.class)
public abstract class ApiTestSupport {

    /** Date de référence des tests : un lundi, 10 h à Paris. */
    public static final Instant START = Instant.parse("2026-03-02T09:00:00Z");
    public static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected ObjectMapper objectMapper;

    @Autowired
    protected MutableClock clock;

    @Autowired
    protected UserRepository userRepository;

    /** Remplace l'horloge système par une horloge contrôlée par les tests. */
    @TestConfiguration
    public static class ClockTestConfig {
        @Bean
        @Primary
        public MutableClock testClock() {
            return new MutableClock(START, PARIS);
        }
    }

    @BeforeEach
    void resetClock() {
        clock.set(START);
    }

    /** Un utilisateur de test connecté. */
    public record TestUser(Long id, String email, String username, MockHttpSession session) {
    }

    protected LocalDate today() {
        return LocalDate.now(clock);
    }

    protected static String uniqueEmail(String prefix) {
        return prefix + "-" + UUID.randomUUID().toString().substring(0, 8) + "@test.fr";
    }

    /** Inscrit un utilisateur (il est alors connecté) et lui donne un solde. */
    protected TestUser newUser(String name, String balance) throws Exception {
        String email = uniqueEmail(name.toLowerCase());
        MockHttpSession session = new MockHttpSession();
        JsonNode account = json(perform(post("/api/auth/register"), session,
                Map.of("username", name, "email", email, "password", "motdepasse123"))
                .andExpect(status().isCreated()));
        TestUser user = new TestUser(account.get("id").asLong(), email, name, session);
        if (new BigDecimal(balance).signum() > 0) {
            perform(post("/api/account/deposit"), session, Map.of("amount", balance)).andExpect(status().isOk());
        }
        return user;
    }

    /** "owner" ajoute "friend" à ses relations. */
    protected void connect(TestUser owner, TestUser friend) throws Exception {
        perform(post("/api/connections"), owner.session(), Map.of("email", friend.email()))
                .andExpect(status().isCreated());
    }

    protected BigDecimal balanceOf(TestUser user) {
        return userRepository.findById(user.id()).orElseThrow().getBalance();
    }

    /** Valeur quelconque : le serveur vérifie seulement que le cookie et l'en-tête sont identiques. */
    protected static final String CSRF_TOKEN = "jeton-csrf-de-test";

    /**
     * Requête JSON avec le jeton CSRF envoyé exactement comme le fait Angular :
     * cookie XSRF-TOKEN + même valeur dans l'en-tête X-XSRF-TOKEN.
     */
    protected ResultActions perform(MockHttpServletRequestBuilder request, MockHttpSession session, Object body)
            throws Exception {
        request.cookie(new Cookie("XSRF-TOKEN", CSRF_TOKEN)).header("X-XSRF-TOKEN", CSRF_TOKEN)
                .contentType(MediaType.APPLICATION_JSON);
        if (session != null) {
            request.session(session);
        }
        if (body != null) {
            request.content(objectMapper.writeValueAsString(body));
        }
        return mockMvc.perform(request);
    }

    protected ResultActions getAs(TestUser user, String url) throws Exception {
        return mockMvc.perform(get(url).session(user.session()));
    }

    protected ResultActions postAs(TestUser user, String url, Object body) throws Exception {
        return perform(post(url), user.session(), body);
    }

    protected JsonNode json(ResultActions result) throws Exception {
        return objectMapper.readTree(result.andReturn().getResponse().getContentAsString());
    }
}
