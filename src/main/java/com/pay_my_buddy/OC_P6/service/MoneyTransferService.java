package com.pay_my_buddy.OC_P6.service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;
import com.pay_my_buddy.OC_P6.exception.NotFoundException;
import com.pay_my_buddy.OC_P6.model.Loan;
import com.pay_my_buddy.OC_P6.model.Transaction;
import com.pay_my_buddy.OC_P6.model.TransactionKind;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.TransactionRepository;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import lombok.RequiredArgsConstructor;

/**
 * Seul endroit de l'application qui déplace de l'argent d'un compte à un autre.
 * <p>
 * Paiements, versements de prêt et remboursements passent tous par ici : la règle de
 * verrouillage (et donc la protection contre la double dépense) n'est écrite qu'une fois.
 */
@Service
@RequiredArgsConstructor
public class MoneyTransferService {

    private final EntityManager entityManager;
    private final TransactionRepository transactionRepository;
    private final Clock clock;

    /** Les deux comptes d'un mouvement, verrouillés. */
    public record LockedPair(User from, User to) {
    }

    /**
     * Verrouille les deux comptes, toujours dans le même ordre (id croissant) : si A paie B
     * pendant que B paie A, les deux opérations ne peuvent pas s'attendre mutuellement
     * (interblocage). Doit être appelé dans une transaction existante.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public LockedPair lock(Long fromId, Long toId) {
        if (fromId < toId) {
            User from = lockAccount(fromId);
            return new LockedPair(from, lockAccount(toId));
        }
        User to = lockAccount(toId);
        return new LockedPair(lockAccount(fromId), to);
    }

    /**
     * Débite {@code amount + fee} du premier compte, crédite {@code amount} sur le second et
     * enregistre la transaction. Les comptes doivent avoir été verrouillés avec {@link #lock}.
     *
     * @throws BusinessRuleException si le solde est insuffisant
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public Transaction move(LockedPair pair, BigDecimal amount, BigDecimal fee, TransactionKind kind,
            String description, Loan loan) {
        BigDecimal total = amount.add(fee);
        if (!pair.from().canAfford(total)) {
            throw new BusinessRuleException("Solde insuffisant : il manque "
                    + total.subtract(pair.from().getBalance()).toPlainString().replace('.', ',') + " €.");
        }
        pair.from().debit(total);
        pair.to().credit(amount);
        return transactionRepository.save(
                new Transaction(pair.from(), pair.to(), kind, description, amount, fee, loan,
                        LocalDateTime.now(clock)));
    }

    /**
     * Verrouille un compte (SELECT ... FOR UPDATE) et relit son solde au moment du verrou.
     * <p>
     * Le "refresh" est indispensable : si le compte avait déjà été chargé plus tôt dans la
     * transaction (par exemple pour vérifier une relation), son solde en mémoire pourrait être
     * périmé, et un crédit fait entre-temps par une autre opération serait écrasé.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public User lockAccount(Long id) {
        User user = entityManager.find(User.class, id);
        if (user == null) {
            throw new NotFoundException("Compte introuvable.");
        }
        entityManager.refresh(user, LockModeType.PESSIMISTIC_WRITE);
        return user;
    }
}
