package com.pay_my_buddy.OC_P6.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Calcul de l'échéancier d'un prêt : une seule source de vérité, utilisée à la fois
 * pour l'aperçu affiché pendant la saisie et pour créer les échéances à l'acceptation.
 */
public final class LoanSchedule {

    private LoanSchedule() {
    }

    /** Une ligne de l'échéancier. */
    public record Line(int number, LocalDate dueDate, BigDecimal amount) {
    }

    /**
     * Découpe le montant en échéances égales, au centime près.
     * Les centimes qui ne se répartissent pas (ex. 100 € en 3 fois) sont ajoutés à la
     * dernière échéance : 33,33 + 33,33 + 33,34. La somme est donc toujours exacte.
     *
     * @param principal    montant prêté (2 décimales)
     * @param count        nombre d'échéances (au moins 1)
     * @param frequency    rythme des remboursements
     * @param firstDueDate date de la 1re échéance
     * @return les échéances, dans l'ordre
     */
    public static List<Line> compute(BigDecimal principal, int count, RepaymentFrequency frequency,
            LocalDate firstDueDate) {
        if (count < 1) {
            throw new IllegalArgumentException("Il faut au moins une échéance");
        }
        BigDecimal regular = principal.divide(BigDecimal.valueOf(count), 2, RoundingMode.DOWN);
        BigDecimal last = principal.subtract(regular.multiply(BigDecimal.valueOf(count - 1L)));

        List<Line> lines = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            BigDecimal amount = (i == count - 1) ? last : regular;
            lines.add(new Line(i + 1, frequency.dueDate(firstDueDate, i), amount));
        }
        return lines;
    }
}
