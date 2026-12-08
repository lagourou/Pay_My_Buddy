package com.pay_my_buddy.OC_P6.exception;

import org.springframework.http.HttpStatus;

/** 404 : l'élément n'existe pas (ou n'est pas visible par cet utilisateur). */
public class NotFoundException extends ApiException {

    public NotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, message);
    }
}
