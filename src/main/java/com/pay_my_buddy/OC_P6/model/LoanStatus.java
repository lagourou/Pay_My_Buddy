package com.pay_my_buddy.OC_P6.model;

/** Cycle de vie d'un prêt. */
public enum LoanStatus {
    /** Proposé par l'un, en attente de la réponse de l'autre. */
    PROPOSED,
    /** Accepté : l'argent a été versé, les échéances sont en cours. */
    ACTIVE,
    /** Toutes les échéances sont payées. */
    COMPLETED,
    /** Refusé par la personne qui a reçu la proposition. */
    DECLINED,
    /** Retiré par la personne qui l'avait proposé, avant toute réponse. */
    CANCELLED
}
