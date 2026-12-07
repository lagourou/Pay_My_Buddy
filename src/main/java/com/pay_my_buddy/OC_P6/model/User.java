package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.util.Set;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

@Getter
@Setter
@ToString(onlyExplicitlyIncluded = true)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "user")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    @Column(name = "id")
    private Long id;

    @ToString.Include
    @Column(name = "username")
    private String username;

    // Unicité garantie aussi par la base : l'email sert d'identifiant de connexion
    @Column(name = "email", nullable = false, unique = true)
    private String email;

    @Column(name = "password", nullable = false)
    private String password;

    @Column(name = "account_balance", precision = 10, scale = 2)
    private BigDecimal accountBalance = BigDecimal.valueOf(0.00);

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(name = "user_connections", joinColumns = @JoinColumn(name = "user_id"), inverseJoinColumns = @JoinColumn(name = "connection_id"))
    private Set<User> friends;

    // Pas de cascade : l'historique financier ne doit pas être supprimé avec l'utilisateur
    // (la base l'interdit d'ailleurs : ON DELETE RESTRICT dans script.sql).
    @OneToMany(mappedBy = "sender", fetch = FetchType.LAZY)
    private Set<Transaction> sentTransactions;

    @OneToMany(mappedBy = "receiver", fetch = FetchType.LAZY)
    private Set<Transaction> receivedTransactions;
}
