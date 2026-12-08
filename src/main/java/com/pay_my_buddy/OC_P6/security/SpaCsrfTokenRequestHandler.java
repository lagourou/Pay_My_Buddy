package com.pay_my_buddy.OC_P6.security;

import java.util.function.Supplier;

import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.csrf.CsrfTokenRequestHandler;
import org.springframework.security.web.csrf.XorCsrfTokenRequestAttributeHandler;
import org.springframework.util.StringUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Protection CSRF adaptée à une application Angular (configuration recommandée par la
 * documentation Spring Security pour les "Single Page Applications").
 * <p>
 * Le serveur dépose le jeton dans le cookie XSRF-TOKEN ; Angular le relit et le renvoie
 * automatiquement dans l'en-tête X-XSRF-TOKEN de chaque requête POST/PUT/DELETE.
 * Un site malveillant ne peut pas lire ce cookie, donc ne peut pas forger l'en-tête.
 */
public final class SpaCsrfTokenRequestHandler implements CsrfTokenRequestHandler {

    private final CsrfTokenRequestHandler plain = new CsrfTokenRequestAttributeHandler();
    private final CsrfTokenRequestHandler xor = new XorCsrfTokenRequestAttributeHandler();

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, Supplier<CsrfToken> csrfToken) {
        // Protection BREACH pour les jetons rendus dans une réponse
        this.xor.handle(request, response, csrfToken);
        // Force la génération du jeton, donc l'écriture du cookie, dès la 1re requête
        csrfToken.get();
    }

    @Override
    public String resolveCsrfTokenValue(HttpServletRequest request, CsrfToken csrfToken) {
        String headerValue = request.getHeader(csrfToken.getHeaderName());
        // En-tête envoyé par Angular : valeur brute du cookie. Sinon : paramètre de formulaire masqué (XOR).
        return (StringUtils.hasText(headerValue) ? this.plain : this.xor).resolveCsrfTokenValue(request, csrfToken);
    }
}
