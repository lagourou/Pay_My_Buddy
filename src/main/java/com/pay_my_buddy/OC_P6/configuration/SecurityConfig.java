package com.pay_my_buddy.OC_P6.configuration;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
@Slf4j
public class SecurityConfig {

        private final CustomUserDetailsService customUserDetailsService;

        @Bean
        public PasswordEncoder passwordEncoder() {
                log.info("Initialisation du mot de passe encoder");
                return new BCryptPasswordEncoder();
        }

        @Bean
        public AuthenticationManager authenticationManager(HttpSecurity http, PasswordEncoder passwordEncoder)
                        throws Exception {
                log.info("Configuration de l'Authentication Manager");
                AuthenticationManagerBuilder authenticationManagerBuilder = http
                                .getSharedObject(AuthenticationManagerBuilder.class);
                authenticationManagerBuilder.userDetailsService(customUserDetailsService)
                                .passwordEncoder(passwordEncoder);

                return authenticationManagerBuilder.build();
        }

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {

                log.info("Définition des règles de sécurité");
                return http.authorizeHttpRequests(auth -> auth
                                // Pages publiques et ressources statiques
                                .requestMatchers("/", "/login", "/register", "/css/**").permitAll()
                                // Sonde de santé utilisée par Docker / la CI (n'expose que UP/DOWN)
                                .requestMatchers("/actuator/health").permitAll()
                                // Tout le reste nécessite d'être connecté
                                .anyRequest().authenticated())
                                .formLogin(form -> form.loginPage("/login").defaultSuccessUrl("/transaction", true)
                                                .permitAll())
                                // Déconnexion uniquement en POST (comportement par défaut de Spring Security) :
                                // le jeton CSRF est exigé, un simple lien externe ne peut plus déconnecter
                                // l'utilisateur.
                                .logout(logout -> logout
                                                .logoutUrl("/logout")
                                                .logoutSuccessUrl("/login?logout")
                                                .permitAll())
                                .build();
        }
}
