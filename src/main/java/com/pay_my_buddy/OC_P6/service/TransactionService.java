package com.pay_my_buddy.OC_P6.service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.dto.TransactionResponseDTO;
import com.pay_my_buddy.OC_P6.mapper.TransactionMapper;
import com.pay_my_buddy.OC_P6.model.Transaction;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.TransactionRepository;
import com.pay_my_buddy.OC_P6.repository.UserConnectionsRepository;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/**
 * Service pour la gestion des transactions.
 */
@Service
@RequiredArgsConstructor
public class TransactionService {

    /** Frais prélevés sur chaque paiement : 0,5 %. */
    private static final BigDecimal FEE_RATE = new BigDecimal("0.005");

    private final TransactionRepository transactionRepository;
    private final UserRepository userRepository;
    private final UserConnectionsRepository userConnectionsRepository;
    private final TransactionMapper transactionMapper;

    /**
     * Récupère les transactions envoyées par un utilisateur donné.
     *
     * @param senderId l'ID de l'expéditeur
     * @return la liste des transactions effectuées par l'expéditeur
     */
    public List<Transaction> getTransactionsBySenderId(Long senderId) {
        return transactionRepository.findBySenderId(senderId);
    }

    /**
     * Récupère les transactions reçues par un utilisateur donné.
     *
     * @param receiverId l'ID du destinataire
     * @return la liste des transactions reçues par le destinataire
     */
    public List<Transaction> getTransactionsByReceiverId(Long receiverId) {
        return transactionRepository.findByReceiverId(receiverId);
    }

    /**
     * Crée une nouvelle transaction entre un expéditeur et un destinataire.
     *
     * @param sender      l'expéditeur
     * @param receiver    le destinataire
     * @param amount      le montant de la transaction
     * @param description la description de la transaction
     * @return l'objet Transaction créé
     */
    private Transaction createTransaction(User sender, User receiver, BigDecimal amount, String description) {
        Transaction transaction = new Transaction();
        transaction.setSender(sender);
        transaction.setReceiver(receiver);
        transaction.setAmount(amount);
        transaction.setDescription(description);
        transaction.setTransactionDate(LocalDateTime.now());
        return transaction;
    }

    /**
     * Ajoute une nouvelle transaction entre deux utilisateurs.
     *
     * @param senderId      l'ID de l'expéditeur
     * @param receiverEmail l'email du destinataire
     * @param amount        le montant de la transaction
     * @param description   la description de la transaction
     * @return l'objet DTO représentant la transaction
     */
    @Transactional
    public TransactionResponseDTO addNewTransaction(Long senderId, String receiverEmail, BigDecimal amount,
            String description) {

        // 1. Validation du montant (avant tout accès à la base)
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Le montant doit être supérieur à zéro.");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Le montant ne peut pas avoir plus de 2 décimales.");
        }

        // 2. Identification du destinataire (on ne lit que son id pour ne pas charger
        // l'entité avant de la verrouiller, sinon son solde pourrait être périmé)
        Long receiverId = userRepository.findIdByEmail(receiverEmail)
                .orElseThrow(() -> new IllegalArgumentException("Le destinataire n'existe pas"));

        if (receiverId.equals(senderId)) {
            throw new IllegalArgumentException("Vous ne pouvez pas vous envoyer de l'argent à vous-même.");
        }

        // 3. Règle métier : on ne peut payer qu'une de ses relations
        if (!userConnectionsRepository.existsByUserIdAndConnectionId(senderId, receiverId)) {
            throw new IllegalArgumentException("Ce destinataire ne fait pas partie de vos relations.");
        }

        // 4. Verrouillage des deux comptes, toujours dans le même ordre (id croissant)
        // pour éviter qu'un paiement A->B et un paiement B->A simultanés se bloquent mutuellement.
        User sender;
        User receiver;
        if (senderId < receiverId) {
            sender = lockUser(senderId, "L'expéditeur n'existe pas");
            receiver = lockUser(receiverId, "Le destinataire n'existe pas");
        } else {
            receiver = lockUser(receiverId, "Le destinataire n'existe pas");
            sender = lockUser(senderId, "L'expéditeur n'existe pas");
        }

        // 5. Calcul des frais (0,5 %) et contrôle du solde
        BigDecimal feeAmount = amount.multiply(FEE_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = amount.add(feeAmount);

        if (sender.getAccountBalance().compareTo(totalAmount) < 0) {
            throw new IllegalArgumentException("Le solde de l'expéditeur est insuffisant.");
        }

        sender.setAccountBalance(sender.getAccountBalance().subtract(totalAmount));
        receiver.setAccountBalance(receiver.getAccountBalance().add(amount));

        Transaction transaction = createTransaction(sender, receiver, amount, description);
        transaction.setFee(feeAmount);
        transactionRepository.save(transaction);

        userRepository.saveAll(List.of(sender, receiver));

        return transactionMapper.toTransactionResponseDTO(transaction);
    }

    /**
     * Charge un utilisateur en verrouillant sa ligne jusqu'à la fin de la transaction.
     *
     * @param userId       l'ID de l'utilisateur
     * @param errorMessage le message si l'utilisateur n'existe pas
     * @return l'utilisateur verrouillé
     */
    private User lockUser(Long userId, String errorMessage) {
        return userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new IllegalArgumentException(errorMessage));
    }

    /**
     * Récupère l'historique des transactions d'un utilisateur.
     *
     * @param userId l'ID de l'utilisateur
     * @return une liste des transactions associées à cet utilisateur
     */
    @Transactional
    public List<TransactionResponseDTO> getUserTransactionHistory(Long userId) {
        userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("L'utilisateur n'existe pas"));

        // Copie modifiable : la liste renvoyée par le repository peut être immuable
        List<Transaction> transactions = new ArrayList<>(transactionRepository.findBySenderId(userId));
        transactions.addAll(transactionRepository.findByReceiverId(userId));

        return transactions.stream()
                .sorted(Comparator.comparing(Transaction::getTransactionDate).reversed())
                .map(transactionMapper::toTransactionResponseDTO)
                .collect(Collectors.toList());
    }
}
