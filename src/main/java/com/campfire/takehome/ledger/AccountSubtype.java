package com.campfire.takehome.ledger;

/** Finer classification inside a type; reports use it to place an account (data field `subtype`). */
public enum AccountSubtype {
    OPERATING_REVENUE, CONTRA_REVENUE, COGS, OPERATING_EXPENSE, OTHER_INCOME, BALANCE_SHEET
}
