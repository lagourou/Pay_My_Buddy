package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Data;

@Entity
@Table(name = "transaction")
@Data
public class Transaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    // Pas de cascade : une transaction ne doit jamais créer, modifier ou supprimer un utilisateur.
    // (Avec CascadeType.ALL, supprimer une transaction supprimait aussi l'expéditeur et le destinataire.)
    @ManyToOne
    @JoinColumn(name = "sender", nullable = false)
    private User sender;

    @ManyToOne
    @JoinColumn(name = "receiver", nullable = false)
    private User receiver;

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    // 2 décimales, comme le solde (account_balance) et le script SQL : DECIMAL(10,2)
    @Column(name = "amount", precision = 10, scale = 2)
    private BigDecimal amount;

    // Frais de 0,5 % prélevés à l'expéditeur, conservés pour la traçabilité (monétisation de l'application)
    @Column(name = "fee", precision = 10, scale = 2)
    private BigDecimal fee;

    @Column(name = "transaction_date", nullable = false, updatable = false)
    private LocalDateTime transactionDate = LocalDateTime.now();

}
