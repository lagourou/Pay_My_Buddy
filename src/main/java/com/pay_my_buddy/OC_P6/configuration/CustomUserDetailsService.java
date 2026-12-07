package com.pay_my_buddy.OC_P6.configuration;

import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@RequiredArgsConstructor
@Slf4j
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        // Niveau DEBUG : l'email est une donnée personnelle, il ne doit pas remplir les logs de production
        log.debug("Recherche utilisateur avec email: {}", email);

        // Ce message n'est pas affiché à l'utilisateur : Spring Security le remplace par
        // "Bad credentials", ce qui évite de révéler si un compte existe.
        User user = userRepository.findByEmail(email)
                .orElseThrow(
                        () -> new UsernameNotFoundException("L'utilisateur avec l'email " + email + " n'existe pas"));
        log.debug("Utilisateur trouvé: {}", email);
        return new UserDetailsImplements(user);
    }

}
