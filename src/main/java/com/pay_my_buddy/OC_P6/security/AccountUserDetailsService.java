package com.pay_my_buddy.OC_P6.security;

import java.util.Locale;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.pay_my_buddy.OC_P6.repository.UserRepository;

import lombok.RequiredArgsConstructor;

/** Charge un compte à partir de l'email saisi sur l'écran de connexion. */
@Service
@RequiredArgsConstructor
public class AccountUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        // Message volontairement vague : il n'est jamais montré, et on ne veut pas
        // révéler (même dans les logs) si un email possède un compte.
        return userRepository.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .map(AuthenticatedUser::from)
                .orElseThrow(() -> new UsernameNotFoundException("Identifiants invalides"));
    }
}
