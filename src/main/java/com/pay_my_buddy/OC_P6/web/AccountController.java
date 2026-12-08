package com.pay_my_buddy.OC_P6.web;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.pay_my_buddy.OC_P6.dto.AccountResponse;
import com.pay_my_buddy.OC_P6.dto.DepositRequest;
import com.pay_my_buddy.OC_P6.dto.UpdateProfileRequest;
import com.pay_my_buddy.OC_P6.security.AuthenticatedUser;
import com.pay_my_buddy.OC_P6.service.AccountService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/account")
@RequiredArgsConstructor
public class AccountController {

    private final AccountService accountService;

    @GetMapping
    public AccountResponse get(@AuthenticationPrincipal AuthenticatedUser user) {
        return accountService.getAccount(user.getId());
    }

    @PutMapping
    public AccountResponse update(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody UpdateProfileRequest request) {
        return accountService.updateProfile(user.getId(), request);
    }

    @PostMapping("/deposit")
    public AccountResponse deposit(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody DepositRequest request) {
        return accountService.deposit(user.getId(), request.amount());
    }
}
