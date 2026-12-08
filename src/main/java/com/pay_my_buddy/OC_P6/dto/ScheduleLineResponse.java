package com.pay_my_buddy.OC_P6.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

import com.pay_my_buddy.OC_P6.model.LoanSchedule;

public record ScheduleLineResponse(int number, LocalDate dueDate, BigDecimal amount) {

    public static ScheduleLineResponse from(LoanSchedule.Line line) {
        return new ScheduleLineResponse(line.number(), line.dueDate(), line.amount());
    }
}
