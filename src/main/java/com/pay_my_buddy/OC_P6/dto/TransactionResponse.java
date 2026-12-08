package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.pay_my_buddy.OC_P6.model.Transaction;
import com.pay_my_buddy.OC_P6.model.TransactionKind;

/**
 * Une ligne d'historique vue par l'utilisateur connecté : "SENT" si l'argent est sorti
 * de son compte, "RECEIVED" s'il y est entré.
 */
public record TransactionResponse(
        Long id,
        Direction direction,
        String counterpartName,
        String description,
        BigDecimal amount,
        BigDecimal fee,
        TransactionKind kind,
        Long loanId,
        LocalDateTime createdAt) {

    public enum Direction {
        SENT, RECEIVED
    }

    public static TransactionResponse from(Transaction t, Long viewerId) {
        boolean sent = t.getSender().getId().equals(viewerId);
        return new TransactionResponse(
                t.getId(),
                sent ? Direction.SENT : Direction.RECEIVED,
                sent ? t.getReceiver().getUsername() : t.getSender().getUsername(),
                t.getDescription(),
                t.getAmount(),
                // Les frais ne concernent que l'expéditeur
                sent ? t.getFee() : BigDecimal.ZERO,
                t.getKind(),
                t.getLoan() != null ? t.getLoan().getId() : null,
                t.getCreatedAt());
    }
}
