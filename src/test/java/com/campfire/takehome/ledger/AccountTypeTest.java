package com.campfire.takehome.ledger;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class AccountTypeTest {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void revenueIncreasesWithCredits() {
        assertThat(AccountType.REVENUE.balance(d("30.00"), d("100.00"))).isEqualByComparingTo("70.00");
    }

    @Test
    void revenueWithMoreDebitsThanCreditsIsNegative() {
        assertThat(AccountType.REVENUE.balance(d("100.00"), d("30.00"))).isEqualByComparingTo("-70.00");
    }

    @Test
    void expenseIncreasesWithDebits() {
        assertThat(AccountType.EXPENSE.balance(d("100.00"), d("30.00"))).isEqualByComparingTo("70.00");
    }

    @Test
    void expenseWithMoreCreditsThanDebitsIsNegative() {
        assertThat(AccountType.EXPENSE.balance(d("30.00"), d("100.00"))).isEqualByComparingTo("-70.00");
    }

    @Test
    void assetIncreasesWithDebits() {
        assertThat(AccountType.ASSET.balance(d("100.00"), d("30.00"))).isEqualByComparingTo("70.00");
    }

    @Test
    void liabilityIncreasesWithCredits() {
        assertThat(AccountType.LIABILITY.balance(d("30.00"), d("100.00"))).isEqualByComparingTo("70.00");
    }

    @Test
    void equityIncreasesWithCredits() {
        assertThat(AccountType.EQUITY.balance(d("30.00"), d("100.00"))).isEqualByComparingTo("70.00");
    }
}
