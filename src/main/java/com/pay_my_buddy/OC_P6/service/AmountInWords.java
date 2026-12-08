package com.pay_my_buddy.OC_P6.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Écrit un montant en euros en toutes lettres, selon l'orthographe française traditionnelle
 * (celle des actes juridiques) : « mille deux cent cinquante euros et cinquante centimes ».
 * <p>
 * Règles gérées : « et » dans 21, 31... 71 ; « quatre-vingts » et « deux cents » prennent un
 * « s » seulement en fin de nombre ; « mille » est invariable ; « un million d'euros ».
 */
public final class AmountInWords {

    private static final String[] UNITS = { "zéro", "un", "deux", "trois", "quatre", "cinq", "six", "sept",
            "huit", "neuf", "dix", "onze", "douze", "treize", "quatorze", "quinze", "seize" };
    private static final String[] TENS = { "", "dix", "vingt", "trente", "quarante", "cinquante", "soixante" };

    private AmountInWords() {
    }

    /**
     * @param amount montant positif, au plus 999 999 999,99
     * @return le montant en lettres
     */
    public static String euros(BigDecimal amount) {
        if (amount == null || amount.signum() < 0 || amount.compareTo(new BigDecimal("1000000000")) >= 0) {
            throw new IllegalArgumentException("Montant hors limites : " + amount);
        }
        BigDecimal rounded = amount.setScale(2, RoundingMode.HALF_UP);
        long euros = rounded.longValue();
        int cents = rounded.remainder(BigDecimal.ONE).movePointRight(2).intValue();

        StringBuilder text = new StringBuilder();
        if (euros > 0 || cents == 0) {
            text.append(number(euros));
            // « un million d'euros », mais « un million deux euros »
            boolean roundMillions = euros >= 1_000_000 && euros % 1_000_000 == 0;
            text.append(roundMillions ? " d'euros" : euros > 1 ? " euros" : " euro");
        }
        if (cents > 0) {
            if (euros > 0) {
                text.append(" et ");
            }
            text.append(number(cents)).append(cents > 1 ? " centimes" : " centime");
        }
        return text.toString();
    }

    /** Nombre entier de 0 à 999 999 999 en lettres. */
    static String number(long n) {
        if (n == 0) {
            return UNITS[0];
        }
        int millions = (int) (n / 1_000_000);
        int thousands = (int) (n / 1000 % 1000);
        int rest = (int) (n % 1000);

        StringBuilder text = new StringBuilder();
        if (millions > 0) {
            // « millions » est un nom : « quatre-vingts millions », « deux cents millions »
            text.append(belowThousand(millions, true)).append(millions > 1 ? " millions" : " million");
        }
        if (thousands > 0) {
            appendWithSpace(text, thousands == 1 ? "mille"
                    // « mille » n'est pas un nom : « quatre-vingt mille », « deux cent mille »
                    : belowThousand(thousands, false) + " mille");
        }
        if (rest > 0) {
            appendWithSpace(text, belowThousand(rest, true));
        }
        return text.toString();
    }

    /**
     * @param plural vrai si « cents » / « quatre-vingts » peuvent prendre un « s » (fin de nombre)
     */
    private static String belowThousand(int n, boolean plural) {
        int hundreds = n / 100;
        int rest = n % 100;
        StringBuilder text = new StringBuilder();
        if (hundreds > 0) {
            if (hundreds > 1) {
                text.append(UNITS[hundreds]).append(' ');
            }
            text.append("cent");
            if (hundreds > 1 && rest == 0 && plural) {
                text.append('s');
            }
        }
        if (rest > 0) {
            appendWithSpace(text, belowHundred(rest, plural));
        }
        return text.toString();
    }

    private static String belowHundred(int n, boolean plural) {
        if (n <= 16) {
            return UNITS[n];
        }
        if (n < 20) {
            return "dix-" + UNITS[n - 10];
        }
        int tens = n / 10;
        int unit = n % 10;
        if (tens == 7 || tens == 9) {
            // 70-79 = soixante + 10..19 ; 90-99 = quatre-vingt + 10..19
            String base = tens == 7 ? "soixante" : "quatre-vingt";
            String teen = belowHundred(10 + unit, plural);
            return base + (tens == 7 && unit == 1 ? " et " : "-") + teen;
        }
        if (tens == 8) {
            return unit == 0 ? (plural ? "quatre-vingts" : "quatre-vingt") : "quatre-vingt-" + UNITS[unit];
        }
        if (unit == 0) {
            return TENS[tens];
        }
        return TENS[tens] + (unit == 1 ? " et un" : "-" + UNITS[unit]);
    }

    private static void appendWithSpace(StringBuilder text, String part) {
        if (text.length() > 0) {
            text.append(' ');
        }
        text.append(part);
    }
}
