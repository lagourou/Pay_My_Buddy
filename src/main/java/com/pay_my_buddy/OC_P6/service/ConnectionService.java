package com.pay_my_buddy.OC_P6.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.dto.ConnectionResponse;
import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;
import com.pay_my_buddy.OC_P6.exception.ConflictException;
import com.pay_my_buddy.OC_P6.exception.NotFoundException;
import com.pay_my_buddy.OC_P6.model.Connection;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.ConnectionRepository;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/** Relations : on ne peut payer ou proposer un prêt qu'à une personne ajoutée à ses relations. */
@Service
@RequiredArgsConstructor
public class ConnectionService {

    private final ConnectionRepository connectionRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public List<ConnectionResponse> list(Long userId) {
        return connectionRepository.findAllWithFriend(userId).stream()
                .map(c -> ConnectionResponse.from(c.getFriend()))
                .toList();
    }

    @Transactional
    public ConnectionResponse add(Long userId, String email) {
        User owner = userRepository.findById(userId)
                .orElseThrow(() -> new NotFoundException("Compte introuvable."));
        User friend = userRepository.findByEmail(AccountService.normalizeEmail(email))
                .orElseThrow(() -> new NotFoundException("Aucun utilisateur trouvé avec cet email."));
        if (owner.getId().equals(friend.getId())) {
            throw new BusinessRuleException("Vous ne pouvez pas vous ajouter vous-même.");
        }
        if (isConnected(owner.getId(), friend.getId())) {
            throw new ConflictException(friend.getUsername() + " fait déjà partie de vos relations.");
        }
        connectionRepository.save(new Connection(owner, friend, LocalDateTime.now(clock)));
        return ConnectionResponse.from(friend);
    }

    public boolean isConnected(Long userId, Long friendId) {
        return connectionRepository.existsByIdUserIdAndIdConnectionId(userId, friendId);
    }

    /**
     * Retrouve une relation par email, en vérifiant qu'elle fait bien partie des relations
     * de l'utilisateur.
     */
    @Transactional(readOnly = true)
    public User requireConnection(Long userId, String email) {
        User friend = userRepository.findByEmail(AccountService.normalizeEmail(email))
                .orElseThrow(() -> new NotFoundException("Ce destinataire n'existe pas."));
        if (friend.getId().equals(userId)) {
            throw new BusinessRuleException("Vous ne pouvez pas faire cette opération avec vous-même.");
        }
        if (!isConnected(userId, friend.getId())) {
            throw new BusinessRuleException("Cette personne ne fait pas partie de vos relations.");
        }
        return friend;
    }
}
