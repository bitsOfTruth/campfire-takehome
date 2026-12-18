package com.campfire.takehome.statement;

import com.campfire.takehome.ledger.DateRange;
import com.campfire.takehome.ledger.LedgerRepository;

/** Builds the income statement for a date range from a {@link LedgerRepository}. */
public class IncomeStatementCalculator {

    private final LedgerRepository ledger;

    public IncomeStatementCalculator(LedgerRepository ledger) {
        this.ledger = ledger;
    }

    public IncomeStatement calculate(DateRange range) {
        throw new UnsupportedOperationException("TDD skeleton");
    }
}
