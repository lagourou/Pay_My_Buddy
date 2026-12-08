package com.pay_my_buddy.OC_P6.model;

/** Nature d'un mouvement d'argent, affichée dans l'historique. */
public enum TransactionKind {
    /** Paiement classique entre relations (frais de 0,5 %). */
    PAYMENT,
    /** Versement du prêteur à l'emprunteur quand un prêt est accepté (sans frais). */
    LOAN_DISBURSEMENT,
    /** Remboursement d'une échéance par l'emprunteur (sans frais). */
    LOAN_REPAYMENT
}
