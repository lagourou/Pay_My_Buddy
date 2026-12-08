package com.pay_my_buddy.OC_P6.model;

/** État d'une échéance. Le retard n'est pas stocké : il se déduit de la date du jour. */
public enum InstallmentStatus {
    PENDING,
    PAID
}
