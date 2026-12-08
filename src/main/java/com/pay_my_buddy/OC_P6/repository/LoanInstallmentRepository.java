package com.pay_my_buddy.OC_P6.repository;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.pay_my_buddy.OC_P6.model.LoanInstallment;

public interface LoanInstallmentRepository extends JpaRepository<LoanInstallment, Long> {

    /**
     * Échéances à prélever : non payées, date atteinte, prêt en cours, sans demande de
     * report en attente (le prêteur doit d'abord y répondre).
     */
    @Query("""
            SELECT i.id FROM LoanInstallment i
            WHERE i.status = com.pay_my_buddy.OC_P6.model.InstallmentStatus.PENDING
              AND i.dueDate <= :today
              AND i.postponeRequestedDate IS NULL
              AND i.loan.status = com.pay_my_buddy.OC_P6.model.LoanStatus.ACTIVE
            ORDER BY i.dueDate, i.id
            """)
    List<Long> findCollectibleIds(@Param("today") LocalDate today);

    /** Toutes les échéances d'un emprunteur (sert au calcul de sa fiabilité). */
    @Query("SELECT i FROM LoanInstallment i WHERE i.loan.borrower.id = :borrowerId")
    List<LoanInstallment> findAllByBorrower(@Param("borrowerId") Long borrowerId);
}
