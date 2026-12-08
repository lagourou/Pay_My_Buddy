package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;
import com.pay_my_buddy.OC_P6.exception.ForbiddenActionException;
import com.pay_my_buddy.OC_P6.exception.NotFoundException;

import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Prêt entre deux relations, avec son échéancier.
 * <p>
 * Toutes les transitions d'état passent par les méthodes de cette classe
 * (proposer, accepter, refuser, annuler, rembourser, reporter) : il est impossible
 * de mettre un prêt dans un état incohérent depuis un service ou un contrôleur.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "loans")
public class Loan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lender_id", nullable = false, updatable = false)
    private User lender;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "borrower_id", nullable = false, updatable = false)
    private User borrower;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "initiator_id", nullable = false, updatable = false)
    private User initiator;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal principal;

    @Column(nullable = false, length = 140, updatable = false)
    private String purpose;

    @Column(name = "installment_count", nullable = false, updatable = false)
    private int installmentCount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10, updatable = false)
    private RepaymentFrequency frequency;

    @Column(name = "first_due_date", nullable = false, updatable = false)
    private LocalDate firstDueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private LoanStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "responded_at")
    private LocalDateTime respondedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Version
    private long version;

    @OneToMany(mappedBy = "loan", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("number ASC")
    private List<LoanInstallment> installments = new ArrayList<>();

    /** Crée une proposition de prêt, en attente de la réponse de l'autre personne. */
    public static Loan propose(User lender, User borrower, User initiator, BigDecimal principal, String purpose,
            int installmentCount, RepaymentFrequency frequency, LocalDate firstDueDate, LocalDateTime now) {
        Loan loan = new Loan();
        loan.lender = lender;
        loan.borrower = borrower;
        loan.initiator = initiator;
        loan.principal = principal;
        loan.purpose = purpose;
        loan.installmentCount = installmentCount;
        loan.frequency = frequency;
        loan.firstDueDate = firstDueDate;
        loan.status = LoanStatus.PROPOSED;
        loan.createdAt = now;
        return loan;
    }

    // ---------- Qui est qui ----------

    public boolean involves(Long userId) {
        return isLender(userId) || isBorrower(userId);
    }

    public boolean isLender(Long userId) {
        return lender.getId().equals(userId);
    }

    public boolean isBorrower(Long userId) {
        return borrower.getId().equals(userId);
    }

    public boolean isInitiator(Long userId) {
        return initiator.getId().equals(userId);
    }

    /** L'autre personne du prêt, vue depuis {@code userId}. */
    public User counterpartOf(Long userId) {
        return isLender(userId) ? borrower : lender;
    }

    // ---------- Transitions ----------

    /**
     * La personne qui a reçu la proposition l'accepte : les échéances sont créées.
     * Le versement de l'argent est fait par le service, dans la même transaction.
     */
    public void accept(Long userId, LocalDateTime now) {
        requireRespondent(userId);
        status = LoanStatus.ACTIVE;
        respondedAt = now;
        LoanSchedule.compute(principal, installmentCount, frequency, firstDueDate)
                .forEach(line -> installments.add(new LoanInstallment(this, line)));
    }

    public void decline(Long userId, LocalDateTime now) {
        requireRespondent(userId);
        status = LoanStatus.DECLINED;
        respondedAt = now;
    }

    /** L'auteur de la proposition la retire avant que l'autre ait répondu. */
    public void cancel(Long userId, LocalDateTime now) {
        requireStatus(LoanStatus.PROPOSED, "Seule une proposition en attente peut être annulée.");
        if (!isInitiator(userId)) {
            throw new ForbiddenActionException("Seule la personne qui a fait la proposition peut l'annuler.");
        }
        status = LoanStatus.CANCELLED;
        respondedAt = now;
    }

    /** Enregistre le paiement d'une échéance ; clôture le prêt si c'était la dernière. */
    public void recordPayment(LoanInstallment installment, LocalDateTime now) {
        requireStatus(LoanStatus.ACTIVE, "Ce prêt n'est pas en cours de remboursement.");
        installment.markPaid(now);
        if (installments.stream().allMatch(LoanInstallment::isPaid)) {
            status = LoanStatus.COMPLETED;
            completedAt = now;
        }
    }

    public void requestPostponement(Long userId, int installmentNumber, LocalDate newDate) {
        requireStatus(LoanStatus.ACTIVE, "Ce prêt n'est pas en cours de remboursement.");
        if (!isBorrower(userId)) {
            throw new ForbiddenActionException("Seul l'emprunteur peut demander un report.");
        }
        installment(installmentNumber).requestPostponement(newDate);
    }

    public void answerPostponement(Long userId, int installmentNumber, boolean accepted) {
        requireStatus(LoanStatus.ACTIVE, "Ce prêt n'est pas en cours de remboursement.");
        if (!isLender(userId)) {
            throw new ForbiddenActionException("Seul le prêteur peut répondre à une demande de report.");
        }
        installment(installmentNumber).answerPostponement(accepted);
    }

    // ---------- Lecture ----------

    public LoanInstallment installment(int number) {
        return installments.stream()
                .filter(i -> i.getNumber() == number)
                .findFirst()
                .orElseThrow(() -> new NotFoundException("Échéance introuvable."));
    }

    /** Prochaine échéance à payer (par ordre de numéro). */
    public Optional<LoanInstallment> nextPendingInstallment() {
        return installments.stream().filter(i -> !i.isPaid()).findFirst();
    }

    public BigDecimal repaidAmount() {
        return installments.stream()
                .filter(LoanInstallment::isPaid)
                .map(LoanInstallment::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal remainingAmount() {
        return status == LoanStatus.ACTIVE || status == LoanStatus.COMPLETED
                ? principal.subtract(repaidAmount())
                : BigDecimal.ZERO;
    }

    // ---------- Contrôles ----------

    private void requireRespondent(Long userId) {
        requireStatus(LoanStatus.PROPOSED, "Cette proposition a déjà reçu une réponse.");
        if (isInitiator(userId)) {
            throw new ForbiddenActionException("Vous ne pouvez pas répondre à votre propre proposition.");
        }
    }

    private void requireStatus(LoanStatus expected, String message) {
        if (status != expected) {
            throw new BusinessRuleException(message);
        }
    }
}
