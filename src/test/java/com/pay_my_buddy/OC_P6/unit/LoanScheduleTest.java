package com.pay_my_buddy.OC_P6.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.pay_my_buddy.OC_P6.model.LoanSchedule;
import com.pay_my_buddy.OC_P6.model.RepaymentFrequency;

@DisplayName("Calcul de l'échéancier")
class LoanScheduleTest {

    @ParameterizedTest(name = "{0} € en {1} fois : la somme des échéances est toujours exacte")
    @CsvSource({ "100.00,3", "10.00,12", "5000.00,7", "33.33,2", "999.99,11", "10.01,12" })
    void sumIsExact(String principal, int count) {
        List<LoanSchedule.Line> lines = LoanSchedule.compute(new BigDecimal(principal), count,
                RepaymentFrequency.MONTHLY, LocalDate.of(2026, 1, 15));
        assertThat(lines).hasSize(count);
        assertThat(lines.stream().map(LoanSchedule.Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(principal);
        // Toutes les échéances sont égales sauf, éventuellement, la dernière (quelques centimes de plus)
        BigDecimal regular = lines.get(0).amount();
        assertThat(lines.subList(0, count - 1)).allMatch(l -> l.amount().compareTo(regular) == 0);
        assertThat(lines.get(count - 1).amount().subtract(regular).abs())
                .isLessThan(new BigDecimal("0.12"));
    }

    @Test
    @DisplayName("Hebdomadaire : une échéance tous les 7 jours, numérotées à partir de 1")
    void weekly() {
        List<LoanSchedule.Line> lines = LoanSchedule.compute(new BigDecimal("30.00"), 3, RepaymentFrequency.WEEKLY,
                LocalDate.of(2026, 3, 2));
        assertThat(lines).extracting(LoanSchedule.Line::dueDate).containsExactly(LocalDate.of(2026, 3, 2),
                LocalDate.of(2026, 3, 9), LocalDate.of(2026, 3, 16));
        assertThat(lines).extracting(LoanSchedule.Line::number).containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("Mensuel en fin de mois : 31 janvier, 28 février, 31 mars (pas de dérive)")
    void monthlyEndOfMonth() {
        List<LoanSchedule.Line> lines = LoanSchedule.compute(new BigDecimal("90.00"), 3,
                RepaymentFrequency.MONTHLY, LocalDate.of(2026, 1, 31));
        assertThat(lines).extracting(LoanSchedule.Line::dueDate).containsExactly(LocalDate.of(2026, 1, 31),
                LocalDate.of(2026, 2, 28), LocalDate.of(2026, 3, 31));
    }

    @Test
    @DisplayName("Au moins une échéance")
    void atLeastOne() {
        assertThatThrownBy(() -> LoanSchedule.compute(BigDecimal.TEN, 0, RepaymentFrequency.WEEKLY,
                LocalDate.now())).isInstanceOf(IllegalArgumentException.class);
    }
}
