package com.pay_my_buddy.OC_P6.configuration;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import com.pay_my_buddy.OC_P6.model.User;

import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

// @Data remplacé : le mot de passe (haché) ne doit jamais apparaître dans toString()
// (logs, messages d'erreur), et l'égalité repose uniquement sur l'identifiant.
@Getter
@Setter
@ToString(exclude = "password")
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@NoArgsConstructor
@Slf4j
public class UserDetailsImplements implements UserDetails {

    @EqualsAndHashCode.Include
    private Long id;
    private String username;
    private String email;
    private String password;

    public UserDetailsImplements(User user) {

        log.info("Création de l'objet UserDetails pour utilisateur ID: {}", user.getId());
        this.id = user.getId();
        this.username = user.getUsername();
        this.email = user.getEmail();
        this.password = user.getPassword();

    }

    @Override
    public String getPassword() {
        return password;
    }

    @Override
    public String getUsername() {
        return username;
    }

    public String getEmail() {
        return email;
    }

    public Long getId() {
        return id;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        log.info("Aucune autorisation définie pour utilisateur ID: {}", id);
        return List.of();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }
}
