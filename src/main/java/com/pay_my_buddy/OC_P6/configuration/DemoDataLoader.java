package com.pay_my_buddy.OC_P6.configuration;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.model.Connection;
import com.pay_my_buddy.OC_P6.model.Loan;
import com.pay_my_buddy.OC_P6.model.LoanInstallment;
import com.pay_my_buddy.OC_P6.model.RepaymentFrequency;
import com.pay_my_buddy.OC_P6.model.Transaction;
import com.pay_my_buddy.OC_P6.model.TransactionKind;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.ConnectionRepository;
import com.pay_my_buddy.OC_P6.repository.LoanRepository;
import com.pay_my_buddy.OC_P6.repository.TransactionRepository;
import com.pay_my_buddy.OC_P6.repository.UserRepository;
import com.pay_my_buddy.OC_P6.service.TransactionService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * Jeu de données de démonstration (activé par {@code paymybuddy.demo-data=true}).
 * <p>
 * Crée trois comptes reliés entre eux, quelques paiements et des prêts dans tous les états,
 * pour qu'un visiteur du portfolio puisse explorer l'application en un clic.
 * Ne fait rien si la base contient déjà des comptes.
 */
@Slf4j
@Component
@Order(0)
@RequiredArgsConstructor
@ConditionalOnProperty(name = "paymybuddy.demo-data", havingValue = "true")
public class DemoDataLoader implements ApplicationRunner {

    /** Mot de passe des comptes de démonstration (affiché sur l'écran de connexion en mode démo). */
    public static final String DEMO_PASSWORD = "demo1234";

    private final UserRepository userRepository;
    private final ConnectionRepository connectionRepository;
    private final TransactionRepository transactionRepository;
    private final LoanRepository loanRepository;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (userRepository.count() > 0) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(clock);
        LocalDate today = now.toLocalDate();
        String hash = passwordEncoder.encode(DEMO_PASSWORD);

        User alice = account("Alice Martin", "alice@demo.fr", hash, "420.00");
        User bob = account("Bob Durand", "bob@demo.fr", hash, "85.50");
        User chloe = account("Chloé Bernard", "chloe@demo.fr", hash, "1250.00");

        connect(alice, bob, now);
        connect(alice, chloe, now);
        connect(bob, alice, now);
        connect(chloe, alice, now);
        connect(chloe, bob, now);

        payment(alice, bob, "Restaurant de vendredi", "32.40", now.minusDays(12));
        payment(chloe, alice, "Billets de concert", "58.00", now.minusDays(9));
        payment(bob, alice, "Courses de la coloc", "27.15", now.minusDays(4));

        // Prêt en cours : Alice a prêté 300 € à Bob pour sa caution, 1re échéance déjà payée
        Loan deposit = Loan.propose(alice, bob, bob, new BigDecimal("300.00"), "Caution du nouvel appartement",
                3, RepaymentFrequency.MONTHLY, today.minusDays(20), now.minusDays(35));
        deposit.accept(alice.getId(), now.minusDays(34));
        loanRepository.save(deposit);
        disbursement(deposit, now.minusDays(34));
        LoanInstallment first = deposit.installment(1);
        deposit.recordPayment(first, now.minusDays(20));
        repayment(deposit, first, now.minusDays(20));

        // Proposition en attente : Chloé propose de prêter 150 € à Alice
        loanRepository.save(Loan.propose(chloe, alice, chloe, new BigDecimal("150.00"),
                "Réparation du vélo", 3, RepaymentFrequency.WEEKLY, today.plusDays(7), now.minusHours(5)));

        // Prêt terminé : Alice a remboursé 80 € à Chloé en 2 fois, à temps
        Loan finished = Loan.propose(chloe, alice, alice, new BigDecimal("80.00"), "Cadeau d'anniversaire",
                2, RepaymentFrequency.WEEKLY, today.minusDays(30), now.minusDays(40));
        finished.accept(chloe.getId(), now.minusDays(39));
        loanRepository.save(finished);
        disbursement(finished, now.minusDays(39));
        for (LoanInstallment installment : finished.getInstallments()) {
            LocalDateTime paidAt = installment.getDueDate().atTime(9, 0);
            finished.recordPayment(installment, paidAt);
            repayment(finished, installment, paidAt);
        }

        log.info("Données de démonstration créées : alice@demo.fr, bob@demo.fr, chloe@demo.fr");
    }

    private User account(String name, String email, String hash, String balance) {
        User user = new User(name, email, hash);
        user.setBalance(new BigDecimal(balance));
        return userRepository.save(user);
    }

    private void connect(User owner, User friend, LocalDateTime now) {
        connectionRepository.save(new Connection(owner, friend, now));
    }

    private void payment(User from, User to, String description, String amount, LocalDateTime at) {
        BigDecimal value = new BigDecimal(amount);
        transactionRepository.save(new Transaction(from, to, TransactionKind.PAYMENT, description, value,
                TransactionService.feeFor(value), null, at));
    }

    private void disbursement(Loan loan, LocalDateTime at) {
        transactionRepository.save(new Transaction(loan.getLender(), loan.getBorrower(),
                TransactionKind.LOAN_DISBURSEMENT, "Prêt : " + loan.getPurpose(), loan.getPrincipal(),
                BigDecimal.ZERO, loan, at));
    }

    private void repayment(Loan loan, LoanInstallment installment, LocalDateTime at) {
        transactionRepository.save(new Transaction(loan.getBorrower(), loan.getLender(),
                TransactionKind.LOAN_REPAYMENT,
                "Remboursement " + installment.getNumber() + "/" + loan.getInstallmentCount() + " : "
                        + loan.getPurpose(),
                installment.getAmount(), BigDecimal.ZERO, loan, at));
    }
}
