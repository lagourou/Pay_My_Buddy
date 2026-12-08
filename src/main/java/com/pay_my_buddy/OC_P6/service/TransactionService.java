package com.pay_my_buddy.OC_P6.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.dto.PageResponse;
import com.pay_my_buddy.OC_P6.dto.PaymentRequest;
import com.pay_my_buddy.OC_P6.dto.TransactionResponse;
import com.pay_my_buddy.OC_P6.model.Transaction;
import com.pay_my_buddy.OC_P6.model.TransactionKind;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.TransactionRepository;

import lombok.RequiredArgsConstructor;

/** Paiements entre relations et historique. */
@Service
@RequiredArgsConstructor
public class TransactionService {

    /** Frais prélevés sur chaque paiement : 0,5 % (modèle économique de l'application). */
    public static final BigDecimal FEE_RATE = new BigDecimal("0.005");

    private final TransactionRepository transactionRepository;
    private final ConnectionService connectionService;
    private final MoneyTransferService moneyTransferService;

    public static BigDecimal feeFor(BigDecimal amount) {
        return amount.multiply(FEE_RATE).setScale(2, RoundingMode.HALF_UP);
    }

    @Transactional
    public TransactionResponse pay(Long senderId, PaymentRequest request) {
        User receiver = connectionService.requireConnection(senderId, request.email());
        MoneyTransferService.LockedPair pair = moneyTransferService.lock(senderId, receiver.getId());
        Transaction transaction = moneyTransferService.move(pair, request.amount(), feeFor(request.amount()),
                TransactionKind.PAYMENT, request.description().trim(), null);
        return TransactionResponse.from(transaction, senderId);
    }

    @Transactional(readOnly = true)
    public PageResponse<TransactionResponse> history(Long userId, int page, int size) {
        PageRequest pageRequest = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 50),
                Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return PageResponse.of(transactionRepository.findHistory(userId, pageRequest),
                t -> TransactionResponse.from(t, userId));
    }
}
