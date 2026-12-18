package com.campfire.takehome.ledger;

import java.math.BigDecimal;

/** The five fundamental account types. Decides which side (debit/credit) increases a balance. */
public enum AccountType {
    ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE;

    /** Balance of an account of this type for the given total debits and credits, signed so that
     *  a positive number is the account's normal direction. */
    public BigDecimal balance(BigDecimal debit, BigDecimal credit) {
        throw new UnsupportedOperationException("TDD skeleton");
    }
}
