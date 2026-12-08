package com.pay_my_buddy.OC_P6.service;

import java.math.BigDecimal;
import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.pay_my_buddy.OC_P6.dto.AccountResponse;
import com.pay_my_buddy.OC_P6.dto.RegisterRequest;
import com.pay_my_buddy.OC_P6.dto.UpdateProfileRequest;
import com.pay_my_buddy.OC_P6.exception.BusinessRuleException;
import com.pay_my_buddy.OC_P6.exception.ConflictException;
import com.pay_my_buddy.OC_P6.exception.NotFoundException;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/** Inscription, profil et dépôt d'argent. */
@Service
@RequiredArgsConstructor
public class AccountService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final MoneyTransferService moneyTransferService;

    /** Les emails sont comparés sans tenir compte des majuscules ni des espaces autour. */
    public static String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    @Transactional
    public AccountResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        if (userRepository.existsByEmail(email)) {
            throw new ConflictException("Un compte existe déjà avec cet email.");
        }
        User user = new User(request.username().trim(), email, passwordEncoder.encode(request.password()));
        return AccountResponse.from(userRepository.save(user));
    }

    @Transactional(readOnly = true)
    public AccountResponse getAccount(Long userId) {
        return AccountResponse.from(findUser(userId));
    }

    @Transactional
    public AccountResponse updateProfile(Long userId, UpdateProfileRequest request) {
        User user = findUser(userId);
        String newEmail = normalizeEmail(request.email());
        boolean emailChanges = !newEmail.equals(user.getEmail());
        boolean passwordChanges = StringUtils.hasText(request.newPassword());

        // Opérations sensibles : on redemande le mot de passe actuel
        if ((emailChanges || passwordChanges) && (!StringUtils.hasText(request.currentPassword())
                || !passwordEncoder.matches(request.currentPassword(), user.getPasswordHash()))) {
            throw new BusinessRuleException("Mot de passe actuel incorrect.");
        }
        if (emailChanges && userRepository.existsByEmailAndIdNot(newEmail, userId)) {
            throw new ConflictException("Cet email est déjà utilisé par un autre compte.");
        }

        user.setUsername(request.username().trim());
        user.setEmail(newEmail);
        if (passwordChanges) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        }
        return AccountResponse.from(user);
    }

    /** Dépôt simulé : le compte est verrouillé pendant l'opération (pas de mise à jour perdue). */
    @Transactional
    public AccountResponse deposit(Long userId, BigDecimal amount) {
        User user = moneyTransferService.lockAccount(userId);
        user.credit(amount);
        return AccountResponse.from(user);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new NotFoundException("Compte introuvable."));
    }
}
