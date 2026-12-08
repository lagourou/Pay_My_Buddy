package com.pay_my_buddy.OC_P6.dto;

import com.pay_my_buddy.OC_P6.model.User;

public record ConnectionResponse(Long id, String username, String email) {

    public static ConnectionResponse from(User user) {
        return new ConnectionResponse(user.getId(), user.getUsername(), user.getEmail());
    }
}
