package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

/**
 * Compte d'un utilisateur de Pay My Buddy.
 * <p>
 * Le solde n'est jamais modifié directement par un contrôleur : seuls les services
 * le font, après avoir verrouillé la ligne en base (voir {@code UserRepository#findByIdForUpdate}).
 */
@Getter
@Setter
@NoArgsConstructor
@ToString(onlyExplicitlyIncluded = true)
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @ToString.Include
    @Column(nullable = false, length = 30)
    private String username;

    /** Toujours stocké en minuscules : sert d'identifiant de connexion. */
    @Column(nullable = false, unique = true, length = 254)
    private String email;

    /** Empreinte BCrypt du mot de passe (jamais le mot de passe lui-même). */
    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal balance = BigDecimal.ZERO;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public User(String username, String email, String passwordHash) {
        this.username = username;
        this.email = email;
        this.passwordHash = passwordHash;
    }

    /** Crédite le compte. */
    public void credit(BigDecimal amount) {
        balance = balance.add(amount);
    }

    /** Débite le compte ; l'appelant doit avoir vérifié le solde avec {@link #canAfford}. */
    public void debit(BigDecimal amount) {
        if (!canAfford(amount)) {
            throw new IllegalStateException("Solde insuffisant");
        }
        balance = balance.subtract(amount);
    }

    public boolean canAfford(BigDecimal amount) {
        return balance.compareTo(amount) >= 0;
    }
}
