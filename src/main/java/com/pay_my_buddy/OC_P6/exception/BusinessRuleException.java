package com.pay_my_buddy.OC_P6.exception;

import org.springframework.http.HttpStatus;

/** 422 : la demande est bien formée mais enfreint une règle métier (solde insuffisant...). */
public class BusinessRuleException extends ApiException {

    public BusinessRuleException(String message) {
        super(HttpStatus.UNPROCESSABLE_ENTITY, message);
    }
}
