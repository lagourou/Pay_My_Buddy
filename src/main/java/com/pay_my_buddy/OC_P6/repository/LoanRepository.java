package com.pay_my_buddy.OC_P6.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pay_my_buddy.OC_P6.model.Loan;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    /** Tous les prêts où l'utilisateur est prêteur ou emprunteur, les plus récents d'abord. */
    @EntityGraph(attributePaths = { "lender", "borrower", "initiator" })
    @Query("""
            SELECT l FROM Loan l
            WHERE l.lender.id = :userId OR l.borrower.id = :userId
            ORDER BY l.createdAt DESC, l.id DESC
            """)
    List<Loan> findAllInvolving(@Param("userId") Long userId);

    @EntityGraph(attributePaths = { "lender", "borrower", "initiator" })
    @Query("SELECT l FROM Loan l WHERE l.id = :id")
    Optional<Loan> findWithParties(@Param("id") Long id);
}
