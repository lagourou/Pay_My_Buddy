package com.pay_my_buddy.OC_P6.model;

import java.time.LocalDate;

/** Rythme des remboursements. */
public enum RepaymentFrequency {
    WEEKLY {
        @Override
        public LocalDate dueDate(LocalDate firstDueDate, int index) {
            return firstDueDate.plusWeeks(index);
        }
    },
    MONTHLY {
        @Override
        public LocalDate dueDate(LocalDate firstDueDate, int index) {
            // Calculé depuis la 1re date (et non de proche en proche) : un prêt commencé
            // le 31 janvier tombe le 28/29 février puis revient au 31 mars.
            return firstDueDate.plusMonths(index);
        }
    };

    /**
     * @param firstDueDate date de la 1re échéance
     * @param index        rang de l'échéance, à partir de 0
     * @return la date de cette échéance
     */
    public abstract LocalDate dueDate(LocalDate firstDueDate, int index);
}
