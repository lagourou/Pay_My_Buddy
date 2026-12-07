package com.pay_my_buddy.OC_P6;

import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.boot.SpringApplication;

public class OcP6ApplicationTest {

    // L'ancien test contextLoads() était vide (pas de @SpringBootTest) : il ne chargeait rien.
    // Le démarrage complet de l'application est désormais vérifié par SecurityIntegrationTest.

    @Test
    void testMain() {
        String[] args = {};

        try (MockedStatic<SpringApplication> mockedSpringApp = Mockito.mockStatic(SpringApplication.class)) {
            OcP6Application.main(args);
            mockedSpringApp.verify(() -> SpringApplication.run(OcP6Application.class, args), Mockito.times(1));
        }
    }
}
