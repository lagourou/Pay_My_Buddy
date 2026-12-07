package com.pay_my_buddy.OC_P6.controller;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pay_my_buddy.OC_P6.dto.RegisterRequestDTO;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.repository.UserRepository;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class RegisterController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @GetMapping("/register")
    public String register(Model model) {

        log.info("Accès à la page d'inscription");
        model.addAttribute("user", new RegisterRequestDTO());
        return "register";
    }

    // BindingResult doit suivre IMMÉDIATEMENT le paramètre validé (@Valid) : sinon Spring lève
    // une exception au lieu de remplir "result", et les erreurs ne s'affichent jamais dans le formulaire.
    @PostMapping("/register")
    public String registerUser(@Valid @ModelAttribute("user") RegisterRequestDTO userDto, BindingResult result,
            Model model, RedirectAttributes redirectAttributes) {

        if (result.hasErrors()) {
            log.warn("Erreur dans le formulaire d'inscription");
            return "register";
        }

        if (userRepository.findByEmail(userDto.getEmail()).isPresent()) {

            log.warn("Tentative d'inscription avec un email déjà utilisé");
            model.addAttribute("error", "Email déjà utilisé");
            return "register";
        }
        User user = new User();
        user.setUsername(userDto.getUsername());
        user.setEmail(userDto.getEmail());
        user.setPassword(passwordEncoder.encode(userDto.getPassword()));
        userRepository.save(user);

        log.info("Nouvel utilisateur inscrit (ID: {})", user.getId());
        // Attribut "flash" : contrairement au Model, il survit à la redirection vers /login
        redirectAttributes.addFlashAttribute("success", "Inscription réussie");
        return "redirect:/login";
    }

}
