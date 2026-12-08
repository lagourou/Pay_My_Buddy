package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Mouvement d'argent entre deux comptes. Immuable : une fois créé, il n'a pas de setter.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "transactions")
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // LAZY : on ne charge l'expéditeur / le destinataire que si on en a besoin
    // (les requêtes d'historique les récupèrent explicitement en une seule fois).
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sender_id", nullable = false, updatable = false)
    private User sender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "receiver_id", nullable = false, updatable = false)
    private User receiver;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, updatable = false)
    private TransactionKind kind;

    @Column(length = 140, updatable = false)
    private String description;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal amount;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal fee;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "loan_id", updatable = false)
    private Loan loan;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public Transaction(User sender, User receiver, TransactionKind kind, String description, BigDecimal amount,
            BigDecimal fee, Loan loan, LocalDateTime createdAt) {
        this.sender = sender;
        this.receiver = receiver;
        this.kind = kind;
        this.description = description;
        this.amount = amount;
        this.fee = fee;
        this.loan = loan;
        this.createdAt = createdAt;
    }
}
