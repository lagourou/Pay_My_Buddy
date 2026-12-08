package com.pay_my_buddy.OC_P6.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public record PostponeRequest(@NotNull(message = "La nouvelle date est requise") LocalDate newDate) {
}
