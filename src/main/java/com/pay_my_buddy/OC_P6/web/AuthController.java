package com.pay_my_buddy.OC_P6.web;

import org.springframework.http.HttpStatus;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.context.SecurityContextHolderStrategy;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.pay_my_buddy.OC_P6.dto.AccountResponse;
import com.pay_my_buddy.OC_P6.dto.LoginRequest;
import com.pay_my_buddy.OC_P6.dto.RegisterRequest;
import com.pay_my_buddy.OC_P6.security.AuthenticatedUser;
import com.pay_my_buddy.OC_P6.security.LoginAttemptService;
import com.pay_my_buddy.OC_P6.service.AccountService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Inscription, connexion et utilisateur courant. La déconnexion (POST /api/auth/logout)
 * est gérée directement par Spring Security (voir SecurityConfig).
 */
@Slf4j
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AccountService accountService;
    private final AuthenticationManager authenticationManager;
    private final SecurityContextRepository securityContextRepository;
    private final LoginAttemptService loginAttemptService;
    @Value("${paymybuddy.demo-data:false}")
    private boolean demoMode;
    private final SecurityContextHolderStrategy securityContextHolderStrategy = SecurityContextHolder
            .getContextHolderStrategy();

    /** Réponse de {@link #csrf()} : indique au front si les comptes de démonstration existent. */
    public record SessionConfig(boolean demoMode) {
    }

    /**
     * Appelé au démarrage d'Angular : dépose le cookie XSRF-TOKEN (voir SpaCsrfTokenRequestHandler)
     * et indique si le mode démonstration est actif (boutons de connexion rapide).
     */
    @GetMapping("/csrf")
    public SessionConfig csrf() {
        return new SessionConfig(demoMode);
    }

    /** Crée le compte puis connecte directement l'utilisateur. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public AccountResponse register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        AccountResponse account = accountService.register(request);
        log.info("Nouveau compte créé (id {})", account.id());
        authenticate(account.email(), request.password(), httpRequest, httpResponse);
        return account;
    }

    @PostMapping("/login")
    public AccountResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest,
            HttpServletResponse httpResponse) {
        if (loginAttemptService.isBlocked(request.email())) {
            throw new TooManyAttemptsException();
        }
        try {
            AuthenticatedUser user = authenticate(request.email(), request.password(), httpRequest, httpResponse);
            loginAttemptService.recordSuccess(request.email());
            return accountService.getAccount(user.getId());
        } catch (AuthenticationException e) {
            loginAttemptService.recordFailure(request.email());
            throw e;
        }
    }

    @GetMapping("/me")
    public AccountResponse me(@AuthenticationPrincipal AuthenticatedUser user) {
        return accountService.getAccount(user.getId());
    }

    /**
     * Vérifie l'email et le mot de passe, puis enregistre l'utilisateur dans une session
     * dont l'identifiant est renouvelé (protection contre la fixation de session).
     */
    private AuthenticatedUser authenticate(String email, String password, HttpServletRequest request,
            HttpServletResponse response) {
        Authentication authentication = authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken.unauthenticated(AccountService.normalizeEmail(email), password));
        if (request.getSession(false) != null) {
            request.changeSessionId();
        }
        SecurityContext context = securityContextHolderStrategy.createEmptyContext();
        context.setAuthentication(authentication);
        securityContextHolderStrategy.setContext(context);
        securityContextRepository.saveContext(context, request, response);
        return (AuthenticatedUser) authentication.getPrincipal();
    }

    /** Trop d'échecs de connexion récents pour cet email. */
    public static class TooManyAttemptsException extends RuntimeException {
        private static final long serialVersionUID = 1L;

        public TooManyAttemptsException() {
            super("Trop de tentatives de connexion. Réessayez dans 15 minutes.");
        }
    }
}
