package com.pay_my_buddy.OC_P6.web;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.pay_my_buddy.OC_P6.dto.AddConnectionRequest;
import com.pay_my_buddy.OC_P6.dto.ConnectionResponse;
import com.pay_my_buddy.OC_P6.security.AuthenticatedUser;
import com.pay_my_buddy.OC_P6.service.ConnectionService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/connections")
@RequiredArgsConstructor
public class ConnectionController {

    private final ConnectionService connectionService;

    @GetMapping
    public List<ConnectionResponse> list(@AuthenticationPrincipal AuthenticatedUser user) {
        return connectionService.list(user.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ConnectionResponse add(@AuthenticationPrincipal AuthenticatedUser user,
            @Valid @RequestBody AddConnectionRequest request) {
        return connectionService.add(user.getId(), request.email());
    }
}
