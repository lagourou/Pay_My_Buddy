package com.pay_my_buddy.OC_P6.dto;

/**
 * Fiabilité d'un emprunteur, calculée sur tout son historique de remboursements :
 * part des échéances payées à temps parmi celles déjà arrivées à échéance.
 * {@code percent} vaut null s'il n'y a pas encore d'historique.
 */
public record ReliabilityResponse(int onTime, int total, Integer percent) {
}
