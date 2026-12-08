package com.pay_my_buddy.OC_P6.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

import com.pay_my_buddy.OC_P6.model.Loan;
import com.pay_my_buddy.OC_P6.model.LoanInstallment;

/**
 * Génère un fichier agenda (format iCalendar, RFC 5545) avec une alerte la veille de
 * chaque échéance restante : un rappel fiable sans envoyer d'email ni de notification.
 */
public final class LoanCalendarExporter {

    private static final String CRLF = "\r\n";
    private static final DateTimeFormatter DATE = DateTimeFormatter.BASIC_ISO_DATE;
    private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    private LoanCalendarExporter() {
    }

    public static String export(Loan loan, Long viewerId, LocalDateTime now) {
        boolean borrower = loan.isBorrower(viewerId);
        String counterpart = loan.counterpartOf(viewerId).getUsername();
        String stamp = now.atOffset(ZoneOffset.UTC).format(UTC_STAMP);

        StringBuilder ics = new StringBuilder();
        line(ics, "BEGIN:VCALENDAR");
        line(ics, "VERSION:2.0");
        line(ics, "PRODID:-//Pay My Buddy//Prets entre amis//FR");
        line(ics, "CALSCALE:GREGORIAN");
        line(ics, "METHOD:PUBLISH");
        for (LoanInstallment installment : loan.getInstallments()) {
            if (installment.isPaid()) {
                continue;
            }
            String amount = installment.getAmount().toPlainString().replace('.', ',') + " €";
            String summary = borrower
                    ? "Remboursement à " + counterpart + " : " + amount
                    : "Remboursement attendu de " + counterpart + " : " + amount;
            line(ics, "BEGIN:VEVENT");
            line(ics, "UID:loan-" + loan.getId() + "-" + installment.getNumber() + "@paymybuddy");
            line(ics, "DTSTAMP:" + stamp);
            line(ics, "DTSTART;VALUE=DATE:" + installment.getDueDate().format(DATE));
            line(ics, "DTEND;VALUE=DATE:" + installment.getDueDate().plusDays(1).format(DATE));
            line(ics, "SUMMARY:" + escape(summary));
            line(ics, "DESCRIPTION:" + escape("Échéance " + installment.getNumber() + "/"
                    + loan.getInstallmentCount() + " du prêt « " + loan.getPurpose() + " »"));
            line(ics, "BEGIN:VALARM");
            line(ics, "ACTION:DISPLAY");
            line(ics, "DESCRIPTION:" + escape(summary));
            line(ics, "TRIGGER:-P1D");
            line(ics, "END:VALARM");
            line(ics, "END:VEVENT");
        }
        line(ics, "END:VCALENDAR");
        return ics.toString();
    }

    /** Caractères spéciaux du format iCalendar. */
    static String escape(String text) {
        return text.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\n", "\\n");
    }

    /** Les lignes de plus de 75 octets doivent être "pliées" (suite précédée d'une espace). */
    private static void line(StringBuilder ics, String content) {
        StringBuilder current = new StringBuilder();
        int bytes = 0;
        for (int i = 0; i < content.length();) {
            int codePoint = content.codePointAt(i);
            String ch = new String(Character.toChars(codePoint));
            int size = ch.getBytes(StandardCharsets.UTF_8).length;
            if (bytes + size > 75) {
                ics.append(current).append(CRLF);
                current.setLength(0);
                current.append(' ');
                bytes = 1;
            }
            current.append(ch);
            bytes += size;
            i += Character.charCount(codePoint);
        }
        ics.append(current).append(CRLF);
    }
}
