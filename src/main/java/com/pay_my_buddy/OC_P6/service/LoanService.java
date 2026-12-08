package com.pay_my_buddy.OC_P6.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.dto.AcknowledgementResponse;
import com.pay_my_buddy.OC_P6.dto.InstallmentResponse;
import com.pay_my_buddy.OC_P6.dto.LoanDetailResponse;
import com.pay_my_buddy.OC_P6.dto.LoanProposalRequest;
import com.pay_my_buddy.OC_P6.dto.LoanRole;
import com.pay_my_buddy.OC_P6.dto.LoanSummaryResponse;
import com.pay_my_buddy.OC_P6.dto.LoansOverviewResponse;
import com.pay_my_buddy.OC_P6.dto.ReliabilityResponse;
import com.pay_my_buddy.OC_P6.dto.ScheduleLineResponse;
import com.pay_my_buddy.OC_P6.dto.SchedulePreviewRequest;
import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;
import com.pay_my_buddy.OC_P6.exception.ForbiddenActionException;
import com.pay_my_buddy.OC_P6.exception.NotFoundException;
import com.pay_my_buddy.OC_P6.model.Loan;
import com.pay_my_buddy.OC_P6.model.LoanInstallment;
import com.pay_my_buddy.OC_P6.model.LoanSchedule;
import com.pay_my_buddy.OC_P6.model.LoanStatus;
import com.pay_my_buddy.OC_P6.model.TransactionKind;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.LoanInstallmentRepository;
import com.pay_my_buddy.OC_P6.repository.LoanRepository;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Prêts entre amis : proposition, acceptation (avec versement), remboursements manuels
 * ou automatiques, reports négociés, reconnaissance de dette et export agenda.
 * <p>
 * Les prêts sont sans frais ni intérêts : l'objectif est d'aider un proche, pas de gagner
 * de l'argent sur lui.
 */
@Service
@RequiredArgsConstructor
public class LoanService {

    /** La 1re échéance doit tomber dans les 90 jours. */
    public static final int MAX_DAYS_BEFORE_FIRST_DUE = 90;

    private final LoanRepository loanRepository;
    private final LoanInstallmentRepository installmentRepository;
    private final UserRepository userRepository;
    private final ConnectionService connectionService;
    private final MoneyTransferService moneyTransferService;
    private final Clock clock;

    // ---------- Proposition ----------

    public List<ScheduleLineResponse> preview(SchedulePreviewRequest request) {
        return LoanSchedule.compute(request.principal(), request.installmentCount(), request.frequency(),
                request.firstDueDate()).stream().map(ScheduleLineResponse::from).toList();
    }

    @Transactional
    public LoanDetailResponse propose(Long userId, LoanProposalRequest request) {
        LocalDate today = today();
        if (!request.firstDueDate().isAfter(today)) {
            throw new BusinessRuleException("La première échéance doit être dans le futur.");
        }
        if (request.firstDueDate().isAfter(today.plusDays(MAX_DAYS_BEFORE_FIRST_DUE))) {
            throw new BusinessRuleException(
                    "La première échéance doit tomber dans les " + MAX_DAYS_BEFORE_FIRST_DUE + " jours.");
        }
        User counterpart = connectionService.requireConnection(userId, request.counterpartEmail());
        User me = userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Compte introuvable."));

        boolean iLend = request.myRole() == LoanRole.LENDER;
        Loan loan = Loan.propose(iLend ? me : counterpart, iLend ? counterpart : me, me, request.principal(),
                request.purpose().trim(), request.installmentCount(), request.frequency(), request.firstDueDate(),
                now());
        return toDetail(loanRepository.save(loan), userId);
    }

    // ---------- Réponse à une proposition ----------

    /**
     * Accepte la proposition : l'échéancier est créé et le montant est versé du prêteur à
     * l'emprunteur, dans une seule transaction (tout ou rien).
     */
    @Transactional
    public LoanDetailResponse accept(Long loanId, Long userId) {
        Loan loan = loadFor(loanId, userId);
        loan.accept(userId, now());

        MoneyTransferService.LockedPair pair = moneyTransferService.lock(loan.getLender().getId(),
                loan.getBorrower().getId());
        if (!pair.from().canAfford(loan.getPrincipal())) {
            // Message différent selon qui accepte : on ne révèle pas le solde du prêteur à l'emprunteur
            throw new BusinessRuleException(loan.isLender(userId)
                    ? "Votre solde est insuffisant pour verser ce prêt. Ajoutez de l'argent puis réessayez."
                    : "Le prêteur n'a pas encore assez d'argent sur son compte pour verser ce prêt.");
        }
        moneyTransferService.move(pair, loan.getPrincipal(), BigDecimal.ZERO, TransactionKind.LOAN_DISBURSEMENT,
                "Prêt : " + loan.getPurpose(), loan);
        return toDetail(loan, userId);
    }

    @Transactional
    public LoanDetailResponse decline(Long loanId, Long userId) {
        Loan loan = loadFor(loanId, userId);
        loan.decline(userId, now());
        return toDetail(loan, userId);
    }

    @Transactional
    public LoanDetailResponse cancel(Long loanId, Long userId) {
        Loan loan = loadFor(loanId, userId);
        loan.cancel(userId, now());
        return toDetail(loan, userId);
    }

    // ---------- Remboursements ----------

    /** L'emprunteur rembourse la prochaine échéance sans attendre sa date. */
    @Transactional
    public LoanDetailResponse repayNext(Long loanId, Long userId) {
        Loan loan = loadFor(loanId, userId);
        if (!loan.isBorrower(userId)) {
            throw new ForbiddenActionException("Seul l'emprunteur peut rembourser.");
        }
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new BusinessRuleException("Ce prêt n'est pas en cours de remboursement.");
        }
        LoanInstallment next = loan.nextPendingInstallment()
                .orElseThrow(() -> new BusinessRuleException("Toutes les échéances sont déjà payées."));
        pay(loan, next);
        return toDetail(loan, userId);
    }

    /** Échéances que le prélèvement automatique doit traiter aujourd'hui. */
    @Transactional(readOnly = true)
    public List<Long> collectibleInstallmentIds(LocalDate today) {
        return installmentRepository.findCollectibleIds(today);
    }

    /**
     * Prélèvement automatique d'une échéance (appelé par {@link LoanCollectionJob}, une
     * transaction par échéance : un échec n'empêche pas les autres prélèvements).
     *
     * @return true si l'échéance a été payée, false si le solde de l'emprunteur est
     *         insuffisant (elle passe alors "en retard" et sera retentée le lendemain)
     */
    @Transactional
    public boolean collectInstallment(Long installmentId, LocalDate today) {
        LoanInstallment installment = installmentRepository.findById(installmentId)
                .orElseThrow(() -> new NotFoundException("Échéance introuvable."));
        Loan loan = installment.getLoan();
        if (loan.getStatus() != LoanStatus.ACTIVE || !installment.isDue(today)
                || installment.hasPendingPostponement()) {
            return false;
        }
        MoneyTransferService.LockedPair pair = moneyTransferService.lock(loan.getBorrower().getId(),
                loan.getLender().getId());
        if (!pair.from().canAfford(installment.getAmount())) {
            return false;
        }
        moveRepayment(loan, installment, pair);
        return true;
    }

    // ---------- Reports ----------

    @Transactional
    public LoanDetailResponse requestPostponement(Long loanId, int installmentNumber, Long userId,
            LocalDate newDate) {
        Loan loan = loadFor(loanId, userId);
        loan.requestPostponement(userId, installmentNumber, newDate);
        return toDetail(loan, userId);
    }

    @Transactional
    public LoanDetailResponse answerPostponement(Long loanId, int installmentNumber, Long userId,
            boolean accepted) {
        Loan loan = loadFor(loanId, userId);
        loan.answerPostponement(userId, installmentNumber, accepted);
        return toDetail(loan, userId);
    }

    // ---------- Lecture ----------

    @Transactional(readOnly = true)
    public LoansOverviewResponse overview(Long userId) {
        LocalDate today = today();
        List<Loan> loans = loanRepository.findAllInvolving(userId);

        BigDecimal toReceive = BigDecimal.ZERO;
        BigDecimal toRepay = BigDecimal.ZERO;
        long awaitingMyAnswer = 0;
        for (Loan loan : loans) {
            if (loan.getStatus() == LoanStatus.ACTIVE) {
                if (loan.isLender(userId)) {
                    toReceive = toReceive.add(loan.remainingAmount());
                } else {
                    toRepay = toRepay.add(loan.remainingAmount());
                }
            }
            if (isAwaitingAnswerFrom(loan, userId)) {
                awaitingMyAnswer++;
            }
        }
        List<LoanSummaryResponse> summaries = loans.stream().map(l -> toSummary(l, userId, today)).toList();
        return new LoansOverviewResponse(toReceive, toRepay, awaitingMyAnswer, summaries);
    }

    @Transactional(readOnly = true)
    public LoanDetailResponse detail(Long loanId, Long userId) {
        return toDetail(loadFor(loanId, userId), userId);
    }

    /**
     * Fiabilité d'un emprunteur : part des échéances payées à temps parmi celles dont la date
     * est passée (payées ou non). Aide le prêteur à décider, sans jugement : c'est un fait.
     */
    @Transactional(readOnly = true)
    public ReliabilityResponse reliability(Long borrowerId) {
        LocalDate today = today();
        int onTime = 0;
        int total = 0;
        for (LoanInstallment installment : installmentRepository.findAllByBorrower(borrowerId)) {
            if (installment.isPaid()) {
                total++;
                if (installment.wasPaidOnTime()) {
                    onTime++;
                }
            } else if (installment.isLate(today)) {
                total++;
            }
        }
        Integer percent = total == 0 ? null : Math.round(onTime * 100f / total);
        return new ReliabilityResponse(onTime, total, percent);
    }

    /** Données de la reconnaissance de dette, disponible une fois le prêt accepté. */
    @Transactional(readOnly = true)
    public AcknowledgementResponse acknowledgement(Long loanId, Long userId) {
        Loan loan = loadFor(loanId, userId);
        if (!hasAgreement(loan)) {
            throw new BusinessRuleException("La reconnaissance de dette est disponible une fois le prêt accepté.");
        }
        return new AcknowledgementResponse(loan.getId(), loan.getLender().getUsername(),
                loan.getLender().getEmail(), loan.getBorrower().getUsername(), loan.getBorrower().getEmail(),
                loan.getPrincipal(), AmountInWords.euros(loan.getPrincipal()), loan.getPurpose(),
                loan.getRespondedAt().toLocalDate(),
                loan.getInstallments().stream()
                        .map(i -> new ScheduleLineResponse(i.getNumber(), i.getDueDate(), i.getAmount()))
                        .toList());
    }

    /** Fichier .ics des échéances restantes, à importer dans Google Agenda, Outlook, etc. */
    @Transactional(readOnly = true)
    public String calendar(Long loanId, Long userId) {
        Loan loan = loadFor(loanId, userId);
        if (loan.getStatus() != LoanStatus.ACTIVE) {
            throw new BusinessRuleException("L'export agenda est disponible pour un prêt en cours.");
        }
        return LoanCalendarExporter.export(loan, userId, now());
    }

    // ---------- Outils internes ----------

    private void pay(Loan loan, LoanInstallment installment) {
        MoneyTransferService.LockedPair pair = moneyTransferService.lock(loan.getBorrower().getId(),
                loan.getLender().getId());
        moveRepayment(loan, installment, pair);
    }

    private void moveRepayment(Loan loan, LoanInstallment installment, MoneyTransferService.LockedPair pair) {
        moneyTransferService.move(pair, installment.getAmount(), BigDecimal.ZERO, TransactionKind.LOAN_REPAYMENT,
                "Remboursement " + installment.getNumber() + "/" + loan.getInstallmentCount() + " : "
                        + loan.getPurpose(),
                loan);
        loan.recordPayment(installment, now());
    }

    /** Un prêt n'est visible que par ses deux participants (404 pour les autres : rien n'est révélé). */
    private Loan loadFor(Long loanId, Long userId) {
        return loanRepository.findWithParties(loanId)
                .filter(loan -> loan.involves(userId))
                .orElseThrow(() -> new NotFoundException("Prêt introuvable."));
    }

    private static boolean isAwaitingAnswerFrom(Loan loan, Long userId) {
        return loan.getStatus() == LoanStatus.PROPOSED && !loan.isInitiator(userId);
    }

    private static boolean hasAgreement(Loan loan) {
        return loan.getStatus() == LoanStatus.ACTIVE || loan.getStatus() == LoanStatus.COMPLETED;
    }

    private LoanSummaryResponse toSummary(Loan loan, Long userId, LocalDate today) {
        LoanInstallment next = loan.getStatus() == LoanStatus.ACTIVE
                ? loan.nextPendingInstallment().orElse(null)
                : null;
        int paidCount = (int) loan.getInstallments().stream().filter(LoanInstallment::isPaid).count();
        boolean late = loan.getInstallments().stream().anyMatch(i -> i.isLate(today));
        return new LoanSummaryResponse(loan.getId(), roleOf(loan, userId), loan.counterpartOf(userId).getUsername(),
                loan.getPurpose(), loan.getPrincipal(), loan.remainingAmount(), loan.getStatus(),
                isAwaitingAnswerFrom(loan, userId), loan.getInstallmentCount(), paidCount,
                next != null ? next.getDueDate() : null, next != null ? next.getAmount() : null,
                loan.getStatus() == LoanStatus.ACTIVE && late, loan.getCreatedAt());
    }

    private LoanDetailResponse toDetail(Loan loan, Long userId) {
        LocalDate today = today();
        boolean active = loan.getStatus() == LoanStatus.ACTIVE;
        boolean proposed = loan.getStatus() == LoanStatus.PROPOSED;
        boolean iAmBorrower = loan.isBorrower(userId);
        User counterpart = loan.counterpartOf(userId);

        LoanDetailResponse.Actions actions = new LoanDetailResponse.Actions(
                proposed && !loan.isInitiator(userId),
                proposed && !loan.isInitiator(userId),
                proposed && loan.isInitiator(userId),
                active && iAmBorrower,
                hasAgreement(loan));

        List<ScheduleLineResponse> planned = proposed
                ? LoanSchedule.compute(loan.getPrincipal(), loan.getInstallmentCount(), loan.getFrequency(),
                        loan.getFirstDueDate()).stream().map(ScheduleLineResponse::from).toList()
                : List.of();

        return new LoanDetailResponse(loan.getId(), roleOf(loan, userId), counterpart.getUsername(),
                counterpart.getEmail(), loan.getPurpose(), loan.getPrincipal(), loan.repaidAmount(),
                loan.remainingAmount(), loan.getStatus(), loan.getFrequency(), loan.getInstallmentCount(),
                loan.getFirstDueDate(), loan.getCreatedAt(), loan.getRespondedAt(), loan.getCompletedAt(),
                loan.isInitiator(userId), actions, reliability(loan.getBorrower().getId()), planned,
                loan.getInstallments().stream()
                        .map(i -> InstallmentResponse.from(i, today, iAmBorrower, active))
                        .toList());
    }

    private static LoanRole roleOf(Loan loan, Long userId) {
        return loan.isLender(userId) ? LoanRole.LENDER : LoanRole.BORROWER;
    }

    private LocalDate today() {
        return LocalDate.now(clock);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}
