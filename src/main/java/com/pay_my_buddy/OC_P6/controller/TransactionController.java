package com.pay_my_buddy.OC_P6.controller;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.pay_my_buddy.OC_P6.configuration.UserDetailsImplements;
import com.pay_my_buddy.OC_P6.dto.AccountBalanceRequestDTO;
import com.pay_my_buddy.OC_P6.dto.TransactionRequestDTO;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.service.TransactionService;
import com.pay_my_buddy.OC_P6.service.UserConnectionsService;
import com.pay_my_buddy.OC_P6.service.UserService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Controller
@RequiredArgsConstructor
@Slf4j
public class TransactionController {

    private final UserService userService;
    private final TransactionService transactionService;
    private final UserConnectionsService userConnectionsService;

    @GetMapping("/transaction")
    public String transaction(Model model, @AuthenticationPrincipal UserDetailsImplements userDetails,
            @ModelAttribute TransactionRequestDTO transactionRequest,
            @ModelAttribute AccountBalanceRequestDTO balanceRequest) throws Exception {

        log.info("Accès à la page des transactions");
        model.addAttribute("balanceResponse", balanceRequest);
        model.addAttribute("transactionResponse", transactionRequest);
        model.addAttribute("friends", userConnectionsService.getUserConnections(userDetails.getId()));
        model.addAttribute("transactionsList", transactionService.getUserTransactionHistory(userDetails.getId()));
        model.addAttribute("userBalance", userService.getUserById(userDetails.getId()).getAccountBalance());
        model.addAttribute("transactionRequest", new TransactionRequestDTO());

        return "transaction";
    }

    @PostMapping("/pay")
    public String pay(@Valid @ModelAttribute TransactionRequestDTO transactionRequest, BindingResult bindingResult,
            @AuthenticationPrincipal UserDetailsImplements userDetails, RedirectAttributes redirectAttributes) {

        // Les contraintes du DTO (email, description, montant) sont désormais réellement vérifiées
        if (bindingResult.hasErrors()) {
            log.warn("Paiement refusé : formulaire invalide");
            redirectAttributes.addFlashAttribute("error", "Erreur : " + firstErrorMessage(bindingResult));
            return "redirect:/transaction";
        }

        try {
            log.info("Paiement en cours (utilisateur ID: {})", userDetails.getId());
            transactionService.addNewTransaction(userDetails.getId(), transactionRequest.getEmail(),
                    transactionRequest.getAmount(), transactionRequest.getDescription());

            redirectAttributes.addFlashAttribute("success", "Paiement réussi");
        } catch (IllegalArgumentException e) {
            log.warn("Échec du paiement : {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", "Erreur : " + e.getMessage());
        }
        return "redirect:/transaction";
    }

    /**
     * Dépôt d'argent sur son propre compte.
     * <p>
     * Attention : aucune page n'appelle cet endpoint et aucun prestataire de paiement n'est branché.
     * Le montant est donc validé et plafonné par {@link AccountBalanceRequestDTO} pour limiter les abus.
     */
    @PostMapping("/payment")
    public String payment(@Valid @ModelAttribute AccountBalanceRequestDTO balanceRequest, BindingResult bindingResult,
            @AuthenticationPrincipal UserDetailsImplements userDetails, RedirectAttributes redirectAttributes)
            throws Exception {

        if (bindingResult.hasErrors()) {
            log.warn("Dépôt refusé : montant invalide");
            redirectAttributes.addFlashAttribute("error", "Erreur : " + firstErrorMessage(bindingResult));
            return "redirect:/transaction";
        }

        // Recherche par id (fiable même si l'utilisateur vient de changer d'email)
        User user = userService.getUserById(userDetails.getId());
        log.info("Dépôt de {} sur le compte de l'utilisateur ID: {}", balanceRequest.getAmount(), user.getId());
        userService.addBalance(user, balanceRequest.getAmount());

        redirectAttributes.addFlashAttribute("success", "Dépôt réussi");

        return "redirect:/transaction";
    }

    /** Renvoie le premier message d'erreur de validation, à afficher à l'utilisateur. */
    private String firstErrorMessage(BindingResult bindingResult) {
        FieldError fieldError = bindingResult.getFieldError();
        return fieldError != null ? fieldError.getDefaultMessage() : "formulaire invalide";
    }
}