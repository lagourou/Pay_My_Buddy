package com.pay_my_buddy.OC_P6.exception;

import org.springframework.http.HttpStatus;

/**
 * Erreur métier connue, renvoyée telle quelle au front avec un code HTTP précis.
 * Le message est rédigé pour être affiché directement à l'utilisateur.
 */
public abstract class ApiException extends RuntimeException {

    private final HttpStatus status;

    protected ApiException(HttpStatus status, String message) {
        super(message);
        this.status = status;
    }

    public HttpStatus getStatus() {
        return status;
    }
}
