package com.pay_my_buddy.OC_P6.unitaire.service;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.mockito.MockitoAnnotations;

import com.pay_my_buddy.OC_P6.dto.TransactionResponseDTO;
import com.pay_my_buddy.OC_P6.mapper.TransactionMapper;
import com.pay_my_buddy.OC_P6.model.Transaction;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.TransactionRepository;
import com.pay_my_buddy.OC_P6.repository.UserConnectionsRepository;
import com.pay_my_buddy.OC_P6.repository.UserRepository;
import com.pay_my_buddy.OC_P6.service.TransactionService;

class TransactionServiceTest {

    @Mock
    private TransactionRepository transactionRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private UserConnectionsRepository userConnectionsRepository;

    @Mock
    private TransactionMapper transactionMapper;

    @InjectMocks
    private TransactionService transactionService;

    private User sender;
    private User receiver;
    private Transaction transaction;

    @BeforeEach
    @SuppressWarnings("unused")
    void setUp() {
        MockitoAnnotations.openMocks(this);

        // Initialise un expéditeur avec un solde de 100
        sender = new User();
        sender.setId(1L);
        sender.setUsername("Laurent");
        sender.setEmail("laurent@example.com");
        sender.setAccountBalance(BigDecimal.valueOf(100));
        // Initialise un destinataire avec un solde de 50
        receiver = new User();
        receiver.setId(2L);
        receiver.setUsername("Jean");
        receiver.setEmail("jean@example.com");
        receiver.setAccountBalance(BigDecimal.valueOf(50));
        // Initialise une transaction fictive de 20
        transaction = new Transaction();
        transaction.setSender(sender);
        transaction.setReceiver(receiver);
        transaction.setAmount(BigDecimal.valueOf(20));
        transaction.setDescription("Paiement");
    }

    /** Simule un expéditeur (id 1) et un destinataire (id 2) existants et en relation. */
    private void mockValidSenderAndReceiver() {
        when(userRepository.findIdByEmail("jean@example.com")).thenReturn(Optional.of(2L));
        when(userConnectionsRepository.existsByUserIdAndConnectionId(1L, 2L)).thenReturn(true);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(receiver));
    }

    @Test
    void testAddNewTransactionSuccess() {

        // Simule l'ajout d'une transaction réussie
        mockValidSenderAndReceiver();
        when(transactionRepository.save(any(Transaction.class))).thenReturn(transaction);
        when(transactionMapper.toTransactionResponseDTO(any(Transaction.class)))
                .thenReturn(new TransactionResponseDTO());

        TransactionResponseDTO result = transactionService.addNewTransaction(1L, "jean@example.com",
                BigDecimal.valueOf(20), "Paiement");

        assertNotNull(result);
        verify(transactionRepository, times(1)).save(any(Transaction.class));
    }

    @Test
    void testAddNewTransactionAppliesFeeAndUpdatesBalances() {

        // 20 € envoyés => 0,10 € de frais (0,5 %) : l'expéditeur paie 20,10 €, le destinataire reçoit 20 €
        mockValidSenderAndReceiver();

        transactionService.addNewTransaction(1L, "jean@example.com", new BigDecimal("20.00"), "Paiement");

        assertEquals(0, new BigDecimal("79.90").compareTo(sender.getAccountBalance()));
        assertEquals(0, new BigDecimal("70.00").compareTo(receiver.getAccountBalance()));

        // Les frais sont enregistrés avec la transaction
        ArgumentCaptor<Transaction> captor = ArgumentCaptor.forClass(Transaction.class);
        verify(transactionRepository).save(captor.capture());
        assertEquals(new BigDecimal("0.10"), captor.getValue().getFee());
        assertEquals(new BigDecimal("20.00"), captor.getValue().getAmount());
    }

    @Test
    void testAddNewTransactionLocksAccountsInIdOrder() {

        // Paiement de l'utilisateur 2 vers l'utilisateur 1 : le verrou est quand même posé
        // d'abord sur l'id 1 puis sur l'id 2 (ordre fixe => pas d'interblocage)
        when(userRepository.findIdByEmail("laurent@example.com")).thenReturn(Optional.of(1L));
        when(userConnectionsRepository.existsByUserIdAndConnectionId(2L, 1L)).thenReturn(true);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(sender));
        when(userRepository.findByIdForUpdate(2L)).thenReturn(Optional.of(receiver));

        transactionService.addNewTransaction(2L, "laurent@example.com", BigDecimal.TEN, "Remboursement");

        InOrder order = inOrder(userRepository);
        order.verify(userRepository).findByIdForUpdate(1L);
        order.verify(userRepository).findByIdForUpdate(2L);
    }

    @Test
    void testAddNewTransactionInsufficientBalance() {

        // Simule un solde insuffisant
        sender.setAccountBalance(BigDecimal.valueOf(5));
        mockValidSenderAndReceiver();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", BigDecimal.valueOf(20), "Paiement"));
        assertEquals("Le solde de l'expéditeur est insuffisant.", exception.getMessage());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void testAddNewTransactionInsufficientBalanceBecauseOfFee() {

        // Solde exactement égal au montant : les frais de 0,5 % le rendent insuffisant
        sender.setAccountBalance(new BigDecimal("20.00"));
        mockValidSenderAndReceiver();

        assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", new BigDecimal("20.00"), "Paiement"));
    }

    @Test
    void testAddNewTransactionNegativeAmount() {

        // Vérifie qu'une transaction avec un montant négatif est rejetée, sans accès à la base
        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", BigDecimal.valueOf(-10),
                        "Paiement"));
        assertEquals("Le montant doit être supérieur à zéro.", exception.getMessage());
        verify(userRepository, never()).findIdByEmail(any());
    }

    @Test
    void testAddNewTransactionNullAmount() {

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", null, "Paiement"));
        assertEquals("Le montant doit être supérieur à zéro.", exception.getMessage());
    }

    @Test
    void testAddNewTransactionTooManyDecimals() {

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", new BigDecimal("10.555"),
                        "Paiement"));
        assertEquals("Le montant ne peut pas avoir plus de 2 décimales.", exception.getMessage());
    }

    @Test
    void testAddNewTransactionReceiverNotFound() {

        when(userRepository.findIdByEmail("inconnu@example.com")).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "inconnu@example.com", BigDecimal.TEN, "Paiement"));
        assertEquals("Le destinataire n'existe pas", exception.getMessage());
    }

    @Test
    void testAddNewTransactionToSelfIsRejected() {

        // L'expéditeur (id 1) essaie de se payer lui-même
        when(userRepository.findIdByEmail("laurent@example.com")).thenReturn(Optional.of(1L));

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "laurent@example.com", BigDecimal.TEN, "Paiement"));
        assertEquals("Vous ne pouvez pas vous envoyer de l'argent à vous-même.", exception.getMessage());
        verify(userRepository, never()).findByIdForUpdate(anyLong());
    }

    @Test
    void testAddNewTransactionToNonConnectionIsRejected() {

        // Le destinataire existe mais ne fait pas partie des relations de l'expéditeur
        when(userRepository.findIdByEmail("jean@example.com")).thenReturn(Optional.of(2L));
        when(userConnectionsRepository.existsByUserIdAndConnectionId(1L, 2L)).thenReturn(false);

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", BigDecimal.TEN, "Paiement"));
        assertEquals("Ce destinataire ne fait pas partie de vos relations.", exception.getMessage());
        verify(transactionRepository, never()).save(any());
    }

    @Test
    void testAddNewTransaction_UserNotFound() {

        // Simule le cas où l'expéditeur n'existe pas en base de données
        when(userRepository.findIdByEmail("jean@example.com")).thenReturn(Optional.of(2L));
        when(userConnectionsRepository.existsByUserIdAndConnectionId(1L, 2L)).thenReturn(true);
        when(userRepository.findByIdForUpdate(1L)).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.addNewTransaction(1L, "jean@example.com", BigDecimal.valueOf(20), "Paiement"));

        assertEquals("L'expéditeur n'existe pas", exception.getMessage());
    }

    @Test
    void testGetUserTransactionHistorySuccess() {

        // Simule la récupération de l'historique des transactions
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));
        when(transactionRepository.findBySenderId(1L)).thenReturn(Arrays.asList(transaction));
        when(transactionRepository.findByReceiverId(1L)).thenReturn(List.of(transaction));
        when(transactionMapper.toTransactionResponseDTO(any(Transaction.class)))
                .thenReturn(new TransactionResponseDTO());

        List<TransactionResponseDTO> result = transactionService.getUserTransactionHistory(1L);

        assertNotNull(result);
        assertEquals(2, result.size());
    }

    @Test
    void testGetUserTransactionHistoryUserNotFound() {

        // Vérifie qu'une exception est levée si l'utilisateur n'existe pas
        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class,
                () -> transactionService.getUserTransactionHistory(1L));
        assertEquals("L'utilisateur n'existe pas", exception.getMessage());
    }

    @Test
    void testGetUserTransactionHistory_EmptyList() {

        // Simule le cas où l'utilisateur existe dans la base de données
        when(userRepository.findById(1L)).thenReturn(Optional.of(sender));

        // Simule le fait que l'utilisateur n'a envoyé ni reçu de transactions
        when(transactionRepository.findBySenderId(1L)).thenReturn(Arrays.asList());
        when(transactionRepository.findByReceiverId(1L)).thenReturn(Arrays.asList());

        List<TransactionResponseDTO> result = transactionService.getUserTransactionHistory(1L);

        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

}
