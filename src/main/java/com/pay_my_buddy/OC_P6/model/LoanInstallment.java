package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;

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
import jakarta.persistence.Version;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * Une échéance de remboursement. Les règles (payer, demander un report, y répondre)
 * sont ici, au plus près des données, plutôt que dispersées dans les services.
 */
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "loan_installments")
public class LoanInstallment {

    /** Un report ne peut pas repousser une échéance de plus de 30 jours. */
    public static final int MAX_POSTPONE_DAYS = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loan_id", nullable = false, updatable = false)
    private Loan loan;

    @Column(name = "installment_number", nullable = false, updatable = false)
    private int number;

    @Column(name = "due_date", nullable = false)
    private LocalDate dueDate;

    @Column(name = "original_due_date", nullable = false, updatable = false)
    private LocalDate originalDueDate;

    @Column(nullable = false, precision = 12, scale = 2, updatable = false)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private InstallmentStatus status = InstallmentStatus.PENDING;

    @Column(name = "paid_at")
    private LocalDateTime paidAt;

    @Column(name = "postpone_requested_date")
    private LocalDate postponeRequestedDate;

    @Column(nullable = false)
    private boolean postponed;

    @Version
    private long version;

    LoanInstallment(Loan loan, LoanSchedule.Line line) {
        this.loan = loan;
        this.number = line.number();
        this.dueDate = line.dueDate();
        this.originalDueDate = line.dueDate();
        this.amount = line.amount();
    }

    public boolean isPaid() {
        return status == InstallmentStatus.PAID;
    }

    /** À payer aujourd'hui ou avant. */
    public boolean isDue(LocalDate today) {
        return !isPaid() && !dueDate.isAfter(today);
    }

    /** Date d'échéance dépassée et toujours pas payée. */
    public boolean isLate(LocalDate today) {
        return !isPaid() && dueDate.isBefore(today);
    }

    /** Payée au plus tard à la date d'échéance (reportée le cas échéant). */
    public boolean wasPaidOnTime() {
        return isPaid() && !paidAt.toLocalDate().isAfter(dueDate);
    }

    public boolean hasPendingPostponement() {
        return postponeRequestedDate != null;
    }

    void markPaid(LocalDateTime now) {
        if (isPaid()) {
            throw new BusinessRuleException("Cette échéance est déjà payée.");
        }
        status = InstallmentStatus.PAID;
        paidAt = now;
        postponeRequestedDate = null;
    }

    /**
     * L'emprunteur demande à repousser cette échéance. Une seule fois par échéance,
     * de 30 jours au maximum : c'est un geste ponctuel, pas un moyen de ne jamais payer.
     */
    void requestPostponement(LocalDate newDate) {
        if (isPaid()) {
            throw new BusinessRuleException("Cette échéance est déjà payée.");
        }
        if (postponed) {
            throw new BusinessRuleException("Cette échéance a déjà été reportée une fois.");
        }
        if (hasPendingPostponement()) {
            throw new BusinessRuleException("Une demande de report est déjà en attente pour cette échéance.");
        }
        if (newDate == null || !newDate.isAfter(dueDate)) {
            throw new BusinessRuleException("La nouvelle date doit être après la date prévue.");
        }
        if (newDate.isAfter(dueDate.plusDays(MAX_POSTPONE_DAYS))) {
            throw new BusinessRuleException("Un report est limité à " + MAX_POSTPONE_DAYS + " jours.");
        }
        postponeRequestedDate = newDate;
    }

    /** Le prêteur accepte ou refuse la demande de report. */
    void answerPostponement(boolean accepted) {
        if (!hasPendingPostponement()) {
            throw new BusinessRuleException("Aucune demande de report en attente pour cette échéance.");
        }
        if (accepted) {
            dueDate = postponeRequestedDate;
            postponed = true;
        }
        postponeRequestedDate = null;
    }
}
