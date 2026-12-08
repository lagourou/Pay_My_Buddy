package com.pay_my_buddy.OC_P6.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import com.pay_my_buddy.OC_P6.service.AmountInWords;

@DisplayName("Montant en toutes lettres (reconnaissance de dette)")
class AmountInWordsTest {

    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource(delimiter = '|', value = {
            "0        | zéro euro",
            "1        | un euro",
            "0.01     | un centime",
            "0.50     | cinquante centimes",
            "16       | seize euros",
            "17       | dix-sept euros",
            "21       | vingt et un euros",
            "22       | vingt-deux euros",
            "70       | soixante-dix euros",
            "71       | soixante et onze euros",
            "77       | soixante-dix-sept euros",
            "80       | quatre-vingts euros",
            "81       | quatre-vingt-un euros",
            "91       | quatre-vingt-onze euros",
            "99       | quatre-vingt-dix-neuf euros",
            "100      | cent euros",
            "101      | cent un euros",
            "200      | deux cents euros",
            "250      | deux cent cinquante euros",
            "1000     | mille euros",
            "1250.50  | mille deux cent cinquante euros et cinquante centimes",
            "2000     | deux mille euros",
            "80000    | quatre-vingt mille euros",
            "200000   | deux cent mille euros",
            "1000000  | un million d'euros",
            "80000000 | quatre-vingts millions d'euros",
            "1000002  | un million deux euros",
            "5000     | cinq mille euros",
            "1.01     | un euro et un centime" })
    void convertsAmounts(String amount, String expected) {
        assertThat(AmountInWords.euros(new BigDecimal(amount))).isEqualTo(expected);
    }

    @Test
    @DisplayName("Montants hors limites refusés")
    void rejectsOutOfRange() {
        assertThatThrownBy(() -> AmountInWords.euros(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmountInWords.euros(new BigDecimal("1000000000")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> AmountInWords.euros(null)).isInstanceOf(IllegalArgumentException.class);
    }
}
