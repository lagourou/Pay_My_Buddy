package com.pay_my_buddy.OC_P6.exception;

/**
 * Levée lorsqu'un utilisateur essaie d'utiliser un email déjà associé à un autre compte.
 */
public class EmailAlreadyUsedException extends RuntimeException {

    public EmailAlreadyUsedException(String message) {
        super(message);
    }

}
