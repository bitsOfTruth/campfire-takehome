package com.campfire.takehome.statement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Response contract for GET /income-statement. Sections are fixed by the spec, so they are
 * named fields rather than a generic list: the client renders them as-is and does no math.
 * All amounts are BigDecimal in Java and decimal strings with 2 places on the wire.
 */
public record IncomeStatement(
        String company,
        String currency,
        LocalDate start,
        LocalDate end,
        Section revenue,
        Section costOfGoodsSold,
        BigDecimal grossProfit,
        Section operatingExpenses,
        BigDecimal operatingIncome,
        Section otherIncome,
        BigDecimal netIncome) {

    /** One report section: a line per account, sorted by account number, and a subtotal. */
    public record Section(List<Line> lines, BigDecimal total) {}

    /** One account's amount in this section, signed so a positive number is the normal direction. */
    public record Line(String account, String name, BigDecimal amount) {}
}
