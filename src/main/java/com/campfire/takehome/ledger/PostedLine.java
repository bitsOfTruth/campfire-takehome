package com.campfire.takehome.ledger;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One debit/credit line of a POSTED journal entry, flattened with its entry's accounting date. */
public record PostedLine(String accountNumber, LocalDate date, BigDecimal debit, BigDecimal credit) {}
