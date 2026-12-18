package com.campfire.takehome.ledger;

import static com.campfire.takehome.ledger.AccountType.ASSET;
import static com.campfire.takehome.ledger.AccountType.EQUITY;
import static com.campfire.takehome.ledger.AccountType.EXPENSE;
import static com.campfire.takehome.ledger.AccountType.LIABILITY;
import static com.campfire.takehome.ledger.AccountType.REVENUE;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.assertj.core.api.recursive.comparison.RecursiveComparisonConfiguration;
import org.junit.jupiter.api.Test;

/**
 * Behaviour every LedgerRepository adapter must honor, written against the shipped data.json.
 * Any adapter loaded with that dataset must pass. No line order is promised by postedLines, so
 * line assertions are order-insensitive. Amounts are compared numerically (compareTo), so "0"
 * equals "0.00": an adapter returning a different scale is not failing, only a different value is.
 */
abstract class LedgerRepositoryContract {

    protected abstract LedgerRepository repository();

    private static final RecursiveComparisonConfiguration NUMERIC = RecursiveComparisonConfiguration.builder()
            .withComparatorForType(BigDecimal::compareTo, BigDecimal.class)
            .build();

    private static final Set<AccountType> NONE = Set.of();
    private static final Set<AccountType> REVENUE_AND_EXPENSE = Set.of(REVENUE, EXPENSE);

    // ---- company ----

    @Test
    void companyHasNameAndCurrency() {
        assertThat(repository().company()).isEqualTo(new CompanyInfo("Northwind Coffee Roasters", "USD"));
    }

    // ---- accounts ----

    @Test
    void revenueAccountsIncludeContraAndOtherIncome() {
        assertThat(numbers(repository().accounts(Set.of(REVENUE))))
                .containsExactly("4000", "4100", "4900", "7000");
    }

    @Test
    void expenseAccountsIncludeTheInactiveLegacyAccount() {
        List<Account> expenses = repository().accounts(Set.of(EXPENSE));

        assertThat(numbers(expenses)).containsExactly("5000", "6000", "6100", "6200", "6300");
        assertThat(expenses).filteredOn(a -> a.number().equals("6300"))
                .singleElement().extracting(Account::active).isEqualTo(false);
    }

    @Test
    void balanceSheetTypesFilterCorrectly() {
        assertThat(numbers(repository().accounts(Set.of(ASSET, LIABILITY, EQUITY))))
                .containsExactly("1000", "1100", "1200", "2000", "2100", "3000");
    }

    @Test
    void accountsAcrossSeveralTypesAreSortedByNumberNotGroupedByType() {
        assertThat(numbers(repository().accounts(Set.of(EXPENSE, REVENUE, ASSET))))
                .containsExactly("1000", "1100", "1200", "4000", "4100", "4900", "5000",
                        "6000", "6100", "6200", "6300", "7000");
    }

    @Test
    void accountsCarryTheirDescriptiveFields() {
        assertThat(repository().accounts(Set.of(REVENUE))).element(2)
                .isEqualTo(new Account("4900", "Sales Returns & Discounts", REVENUE,
                        AccountSubtype.CONTRA_REVENUE, true));
    }

    @Test
    void noTypesRequestedMeansNoAccounts() {
        assertThat(repository().accounts(NONE)).isEmpty();
    }

    // ---- postedLines: status ----

    @Test
    void voidEntryIsNeverReturned_onlyThePostedTwinAppears() {
        // JE-009 (void) and JE-010 (posted) are identical 8200.00 sales on 2026-02-03.
        List<PostedLine> lines = repository().postedLines(Set.of(REVENUE), day("2026-02-03"));

        assertThat(lines).usingRecursiveFieldByFieldElementComparator(NUMERIC).containsExactly(credit("4000", "2026-02-03", "8200.00"));
    }

    @Test
    void draftEntryIsNeverReturned() {
        // JE-019 is a 5000.00 draft bonus on 6000, dated 2026-03-15.
        assertThat(repository().postedLines(Set.of(EXPENSE), day("2026-03-15"))).isEmpty();
    }

    @Test
    void voidEntryOnBalanceSheetAccountsIsNeverReturned() {
        // JE-025 is a void 3200.00 movement from 1100 to 1000 on 2026-03-18.
        assertThat(repository().postedLines(Set.of(ASSET), day("2026-03-18"))).isEmpty();
    }

    // ---- postedLines: date range ----

    @Test
    void startDateIsInclusive() {
        // JE-007 (rent) is dated exactly 2026-01-01.
        assertThat(repository().postedLines(Set.of(EXPENSE), range("2026-01-01", "2026-01-04")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactly(debit("6100", "2026-01-01", "9000.00"));
    }

    @Test
    void endDateIsInclusive() {
        // JE-021, JE-022, JE-023 are all dated 2026-03-31.
        assertThat(repository().postedLines(REVENUE_AND_EXPENSE, range("2026-03-21", "2026-03-31")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactlyInAnyOrder(
                        credit("4100", "2026-03-31", "1000.00"),
                        debit("6000", "2026-03-31", "18500.00"),
                        credit("7000", "2026-03-31", "42.18"));
    }

    @Test
    void dayAfterTheEndDateIsExcluded() {
        // Nothing in revenue/expense is posted between 2026-03-21 and 2026-03-30.
        assertThat(repository().postedLines(REVENUE_AND_EXPENSE, range("2026-03-21", "2026-03-30"))).isEmpty();
    }

    @Test
    void oneDayRangeReturnsExactlyThatDaysLines() {
        // 2026-01-05: JE-002 sales and JE-003 COGS.
        assertThat(repository().postedLines(REVENUE_AND_EXPENSE, day("2026-01-05")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactlyInAnyOrder(
                        credit("4000", "2026-01-05", "12450.75"),
                        debit("5000", "2026-01-05", "4980.30"));
    }

    @Test
    void entriesOutsideTheRangeAreExcludedOnBothSides() {
        // JE-001 (2025-12-15) and JE-024 (2026-04-01) are 4000 sales just outside Q1.
        List<PostedLine> q1 = repository().postedLines(Set.of(REVENUE), range("2026-01-01", "2026-03-31"));

        assertThat(q1).usingRecursiveFieldByFieldElementComparator(NUMERIC).hasSize(9)
                .noneMatch(l -> l.date().isBefore(LocalDate.parse("2026-01-01")))
                .noneMatch(l -> l.date().isAfter(LocalDate.parse("2026-03-31")))
                .doesNotContain(credit("4000", "2025-12-15", "5000.00"), credit("4000", "2026-04-01", "9100.00"));
    }

    @Test
    void differentRangesGiveDifferentResultsFromTheSameRepository() {
        LedgerRepository repo = repository();

        assertThat(repo.postedLines(Set.of(REVENUE), range("2026-04-01", "2026-04-30")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactly(credit("4000", "2026-04-01", "9100.00"));
        assertThat(repo.postedLines(Set.of(REVENUE), range("2025-12-01", "2025-12-31")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactly(credit("4000", "2025-12-15", "5000.00"));
    }

    @Test
    void rangeWithNoEntriesIsEmpty() {
        assertThat(repository().postedLines(REVENUE_AND_EXPENSE, range("2026-05-01", "2026-05-31"))).isEmpty();
    }

    // ---- postedLines: type filtering and line shape ----

    @Test
    void multiLineEntryYieldsOnlyTheLinesOfRequestedTypes() {
        // JE-016: 1100 debit 14850.00 (asset), 4900 debit 150.00, 4000 credit 15000.00.
        assertThat(repository().postedLines(Set.of(REVENUE), day("2026-03-02")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactlyInAnyOrder(
                        credit("4000", "2026-03-02", "15000.00"),
                        debit("4900", "2026-03-02", "150.00"));
    }

    @Test
    void assetLinesAppearOnlyWhenAssetsAreRequested() {
        // 2026-03-02 also has JE-017: 1200 credit 6012.45.
        assertThat(repository().postedLines(Set.of(ASSET), day("2026-03-02")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactlyInAnyOrder(
                        debit("1100", "2026-03-02", "14850.00"),
                        credit("1200", "2026-03-02", "6012.45"));
    }

    @Test
    void noTypesRequestedMeansNoLines() {
        assertThat(repository().postedLines(NONE, range("2025-01-01", "2026-12-31"))).isEmpty();
    }

    @Test
    void inactiveAccountLinesAreReturned() {
        // JE-008: Coffee Expo on inactive 6300.
        assertThat(repository().postedLines(Set.of(EXPENSE), day("2026-01-20")))
                .usingRecursiveFieldByFieldElementComparator(NUMERIC)
                .containsExactly(debit("6300", "2026-01-20", "2500.10"));
    }

    @Test
    void amountsAreExactDecimalsNotRoundedFloats() {
        PostedLine sale = repository().postedLines(Set.of(REVENUE), day("2026-01-05")).get(0);

        assertThat(sale.credit()).isEqualByComparingTo(new BigDecimal("12450.75"));
        assertThat(sale.debit()).isEqualByComparingTo(new BigDecimal("0.00"));
    }

    @Test
    void everyPostedLineInTheWholeDatasetIsReturnedForAllTypes() {
        // 25 entries minus void JE-009, JE-025 and draft JE-019 = 22 posted; all have two lines
        // except JE-016 (three): 21*2 + 3 = 45.
        Set<AccountType> all = Set.of(ASSET, LIABILITY, EQUITY, REVENUE, EXPENSE);

        assertThat(repository().postedLines(all, range("2000-01-01", "2100-01-01"))).hasSize(45);
    }

    // ---- helpers ----

    private static List<String> numbers(List<Account> accounts) {
        return accounts.stream().map(Account::number).toList();
    }

    private static DateRange day(String date) {
        return range(date, date);
    }

    private static DateRange range(String start, String end) {
        return new DateRange(LocalDate.parse(start), LocalDate.parse(end));
    }

    private static PostedLine debit(String account, String date, String amount) {
        return new PostedLine(account, LocalDate.parse(date), new BigDecimal(amount), new BigDecimal("0.00"));
    }

    private static PostedLine credit(String account, String date, String amount) {
        return new PostedLine(account, LocalDate.parse(date), new BigDecimal("0.00"), new BigDecimal(amount));
    }
}
