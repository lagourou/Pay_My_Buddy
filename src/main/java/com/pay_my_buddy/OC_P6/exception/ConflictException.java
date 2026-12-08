package com.pay_my_buddy.OC_P6.exception;

import org.springframework.http.HttpStatus;

/** 409 : l'action entre en conflit avec l'existant (email déjà utilisé, relation déjà ajoutée...). */
public class ConflictException extends ApiException {

    public ConflictException(String message) {
        super(HttpStatus.CONFLICT, message);
    }
}
