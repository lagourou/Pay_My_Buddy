package com.pay_my_buddy.OC_P6.exception;

import org.springframework.http.HttpStatus;

/** 403 : l'utilisateur est concerné mais n'a pas le droit de faire cette action. */
public class ForbiddenActionException extends ApiException {

    public ForbiddenActionException(String message) {
        super(HttpStatus.FORBIDDEN, message);
    }
}
