package com.pay_my_buddy.OC_P6.dto;

import jakarta.validation.constraints.NotNull;

public record PostponeAnswerRequest(@NotNull(message = "Réponse requise") Boolean accepted) {
}
