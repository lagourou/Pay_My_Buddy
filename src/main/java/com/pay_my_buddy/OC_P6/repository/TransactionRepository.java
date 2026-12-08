package com.pay_my_buddy.OC_P6.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pay_my_buddy.OC_P6.model.Transaction;

public interface TransactionRepository extends JpaRepository<Transaction, Long> {

    /**
     * Historique paginé d'un utilisateur (envoyé + reçu), du plus récent au plus ancien.
     * L'EntityGraph charge l'expéditeur et le destinataire dans la même requête :
     * pas de requête supplémentaire par ligne (problème dit "N+1").
     */
    @EntityGraph(attributePaths = { "sender", "receiver" })
    @Query(value = "SELECT t FROM Transaction t WHERE t.sender.id = :userId OR t.receiver.id = :userId",
            countQuery = "SELECT COUNT(t) FROM Transaction t WHERE t.sender.id = :userId OR t.receiver.id = :userId")
    Page<Transaction> findHistory(@Param("userId") Long userId, Pageable pageable);
}
