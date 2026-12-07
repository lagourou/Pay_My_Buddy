package com.pay_my_buddy.OC_P6.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import com.pay_my_buddy.OC_P6.model.User;

import jakarta.persistence.LockModeType;

@Repository
public interface UserRepository extends JpaRepository<User, Long> {
    // Recherche un utilisateur par son email
    Optional<User> findByEmail(String email);

    // Récupère uniquement l'id d'un utilisateur à partir de son email (sans charger l'entité)
    @Query("SELECT u.id FROM User u WHERE u.email = :email")
    Optional<Long> findIdByEmail(@Param("email") String email);

    // Vérifie si un email est déjà utilisé par un autre utilisateur (modification du profil)
    boolean existsByEmailAndIdNot(String email, Long id);

    // Charge un utilisateur en posant un verrou d'écriture (SELECT ... FOR UPDATE) jusqu'à la fin
    // de la transaction : deux paiements simultanés sur le même compte sont traités l'un après
    // l'autre, ce qui empêche de dépenser deux fois le même solde.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT u FROM User u WHERE u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Long id);

}
