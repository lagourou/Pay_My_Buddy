package com.pay_my_buddy.OC_P6.unit;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.pay_my_buddy.OC_P6.model.Loan;
import com.pay_my_buddy.OC_P6.model.RepaymentFrequency;
import com.pay_my_buddy.OC_P6.model.User;
import com.pay_my_buddy.OC_P6.service.LoanCalendarExporter;

@DisplayName("Export agenda iCalendar")
class LoanCalendarExporterTest {

    @Test
    @DisplayName("Lignes de 75 octets maximum (repliées), caractères spéciaux échappés, fins de ligne CRLF")
    void respectsRfc5545() {
        User lender = user(1L, "Alice");
        User borrower = user(2L, "Bob");
        String longPurpose = "Achat d'un vélo électrique; casque, antivol et sacoches inclus pour aller au travail tous les jours";
        LocalDateTime now = LocalDateTime.of(2026, 3, 2, 10, 0);
        Loan loan = Loan.propose(lender, borrower, lender, new BigDecimal("120.00"), longPurpose, 2,
                RepaymentFrequency.WEEKLY, LocalDate.of(2026, 3, 9), now);
        loan.accept(2L, now);
        ReflectionTestUtils.setField(loan, "id", 7L);

        String ics = LoanCalendarExporter.export(loan, 2L, now);

        for (String line : ics.split("\r\n")) {
            assertThat(line.getBytes(StandardCharsets.UTF_8).length).isLessThanOrEqualTo(75);
        }
        assertThat(ics.replace("\r\n ", "")).contains("vélo électrique\\; casque\\, antivol");
        assertThat(ics).contains("UID:loan-7-1@paymybuddy", "UID:loan-7-2@paymybuddy", "DTSTAMP:20260302T100000Z");
        assertThat(ics.replace("\r\n", "")).doesNotContain("\n");
    }

    private static User user(Long id, String name) {
        User user = new User(name, name.toLowerCase() + "@test.fr", "hash");
        user.setId(id);
        return user;
    }
}
