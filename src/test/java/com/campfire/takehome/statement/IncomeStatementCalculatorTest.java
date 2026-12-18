package com.campfire.takehome.statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.campfire.takehome.ledger.Account;
import com.campfire.takehome.ledger.AccountSubtype;
import com.campfire.takehome.ledger.AccountType;
import com.campfire.takehome.ledger.CompanyInfo;
import com.campfire.takehome.ledger.DateRange;
import com.campfire.takehome.ledger.LedgerRepository;
import com.campfire.takehome.ledger.PostedLine;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * The calculator only deals in numbers, so every amount is compared numerically (isEqualByComparingTo).
 * How amounts are written ("0.00", 2 decimal places) is a serialization concern tested elsewhere.
 */
class IncomeStatementCalculatorTest {

    private static final LocalDate DAY = LocalDate.of(2024, 3, 15);
    private static final DateRange RANGE = new DateRange(LocalDate.of(2024, 1, 1), LocalDate.of(2024, 12, 31));

    // ---- helpers -------------------------------------------------------------------------------

    static class FakeLedger implements LedgerRepository {
        CompanyInfo company = new CompanyInfo("Acme Inc", "USD");
        final List<Account> accounts = new ArrayList<>();
        final List<PostedLine> lines = new ArrayList<>();

        FakeLedger account(Account a) {
            accounts.add(a);
            return this;
        }

        FakeLedger line(PostedLine l) {
            lines.add(l);
            return this;
        }

        @Override
        public CompanyInfo company() {
            return company;
        }

        @Override
        public List<Account> accounts(Set<AccountType> types) {
            return accounts.stream().filter(a -> types.contains(a.type())).toList();
        }

        @Override
        public List<PostedLine> postedLines(Set<AccountType> types, DateRange range) {
            return lines.stream()
                    .filter(l -> accounts.stream()
                            .anyMatch(a -> a.number().equals(l.accountNumber()) && types.contains(a.type())))
                    .toList();
        }
    }

    private static Account revenue(String no) {
        return new Account(no, "Rev " + no, AccountType.REVENUE, AccountSubtype.OPERATING_REVENUE, true);
    }

    private static Account contra(String no) {
        return new Account(no, "Contra " + no, AccountType.REVENUE, AccountSubtype.CONTRA_REVENUE, true);
    }

    private static Account cogs(String no) {
        return new Account(no, "COGS " + no, AccountType.EXPENSE, AccountSubtype.COGS, true);
    }

    private static Account opex(String no) {
        return new Account(no, "Opex " + no, AccountType.EXPENSE, AccountSubtype.OPERATING_EXPENSE, true);
    }

    private static Account otherIncome(String no) {
        return new Account(no, "Other " + no, AccountType.REVENUE, AccountSubtype.OTHER_INCOME, true);
    }

    private static Account inactive(Account a) {
        return new Account(a.number(), a.name(), a.type(), a.subtype(), false);
    }

    private static PostedLine debit(String no, String amount) {
        return new PostedLine(no, DAY, new BigDecimal(amount), new BigDecimal("0.00"));
    }

    private static PostedLine credit(String no, String amount) {
        return new PostedLine(no, DAY, new BigDecimal("0.00"), new BigDecimal(amount));
    }

    private static IncomeStatement calc(FakeLedger ledger) {
        return new IncomeStatementCalculator(ledger).calculate(RANGE);
    }

    private static List<String> accountNumbers(IncomeStatement.Section s) {
        return s.lines().stream().map(IncomeStatement.Line::account).toList();
    }

    private static BigDecimal amountOf(IncomeStatement.Section s, String no) {
        return s.lines().stream().filter(l -> l.account().equals(no)).findFirst().orElseThrow().amount();
    }

    // ---- tests ---------------------------------------------------------------------------------

    @Test
    void assetLiabilityAndEquityAccountsNeverAffectTheStatement() {
        Account cash = new Account("1000", "Cash", AccountType.ASSET, AccountSubtype.BALANCE_SHEET, true);
        Account payable = new Account("2000", "Payable", AccountType.LIABILITY, AccountSubtype.BALANCE_SHEET, true);
        Account retained = new Account("3000", "Retained", AccountType.EQUITY, AccountSubtype.BALANCE_SHEET, true);
        FakeLedger ledger = new FakeLedger()
                .account(cash).account(payable).account(retained).account(revenue("4000"))
                .line(debit("1000", "900.00")).line(credit("2000", "900.00")).line(credit("3000", "50.00"))
                .line(credit("4000", "100.00"));

        IncomeStatement s = calc(ledger);

        assertThat(accountNumbers(s.revenue())).containsExactly("4000");
        assertThat(s.netIncome()).isEqualByComparingTo("100.00");
    }

    @Test
    void revenueAccountAmountIsCreditsMinusDebits() {
        FakeLedger ledger = new FakeLedger().account(revenue("4000"))
                .line(credit("4000", "100.00")).line(debit("4000", "30.00"));

        assertThat(amountOf(calc(ledger).revenue(), "4000")).isEqualByComparingTo("70.00");
    }

    @Test
    void expenseAccountAmountIsDebitsMinusCredits() {
        FakeLedger ledger = new FakeLedger().account(opex("6000"))
                .line(debit("6000", "100.00")).line(credit("6000", "30.00"));

        assertThat(amountOf(calc(ledger).operatingExpenses(), "6000")).isEqualByComparingTo("70.00");
    }

    @Test
    void contraRevenueAppearsAsNegativeLineInRevenueAndReducesTotal() {
        FakeLedger ledger = new FakeLedger().account(revenue("4000")).account(contra("4900"))
                .line(credit("4000", "1000.00")).line(debit("4900", "150.00"));

        IncomeStatement s = calc(ledger);

        assertThat(accountNumbers(s.revenue())).containsExactly("4000", "4900");
        assertThat(amountOf(s.revenue(), "4900")).isEqualByComparingTo("-150.00");
        assertThat(s.revenue().total()).isEqualByComparingTo("850.00");
    }

    @Test
    void creditedExpenseAccountIsNegativeLineAndReducesSectionTotal() {
        FakeLedger ledger = new FakeLedger().account(opex("6000")).account(opex("6100"))
                .line(debit("6000", "500.00"))
                .line(credit("6100", "80.00")); // vendor credit

        IncomeStatement s = calc(ledger);

        assertThat(amountOf(s.operatingExpenses(), "6100")).isEqualByComparingTo("-80.00");
        assertThat(s.operatingExpenses().total()).isEqualByComparingTo("420.00");
    }

    @Test
    void otherIncomeIsItsOwnSectionAndNotPartOfRevenue() {
        FakeLedger ledger = new FakeLedger().account(revenue("4000")).account(otherIncome("7000"))
                .line(credit("4000", "1000.00")).line(credit("7000", "40.00"));

        IncomeStatement s = calc(ledger);

        assertThat(accountNumbers(s.revenue())).containsExactly("4000");
        assertThat(s.revenue().total()).isEqualByComparingTo("1000.00");
        assertThat(accountNumbers(s.otherIncome())).containsExactly("7000");
        assertThat(s.otherIncome().total()).isEqualByComparingTo("40.00");
    }

    @Test
    void cogsAndOperatingExpensesGoToTheirOwnSections() {
        FakeLedger ledger = new FakeLedger().account(cogs("5000")).account(opex("6000"))
                .line(debit("5000", "300.00")).line(debit("6000", "200.00"));

        IncomeStatement s = calc(ledger);

        assertThat(accountNumbers(s.costOfGoodsSold())).containsExactly("5000");
        assertThat(accountNumbers(s.operatingExpenses())).containsExactly("6000");
    }

    @Test
    void accountWithNoActivityIsListedAtZero_includingInactiveAccounts() {
        FakeLedger ledger = new FakeLedger()
                .account(revenue("4000"))
                .account(inactive(opex("6500")))
                .line(credit("4000", "10.00"));

        IncomeStatement s = calc(ledger);

        assertThat(accountNumbers(s.operatingExpenses())).containsExactly("6500");
        assertThat(amountOf(s.operatingExpenses(), "6500")).isEqualByComparingTo("0.00");
    }

    @Test
    void inactiveAccountWithActivityIsIncludedInTotals() {
        FakeLedger ledger = new FakeLedger().account(inactive(opex("6500")))
                .line(debit("6500", "75.00"));

        IncomeStatement s = calc(ledger);

        assertThat(amountOf(s.operatingExpenses(), "6500")).isEqualByComparingTo("75.00");
        assertThat(s.operatingExpenses().total()).isEqualByComparingTo("75.00");
    }

    @Test
    void linesAreSortedByAccountNumberRegardlessOfInputOrder() {
        FakeLedger ledger = new FakeLedger()
                .account(revenue("4200")).account(revenue("4000")).account(contra("4900")).account(revenue("4100"));

        assertThat(accountNumbers(calc(ledger).revenue())).containsExactly("4000", "4100", "4200", "4900");
    }

    @Test
    void multipleLinesOnOneAccountAreSummed() {
        FakeLedger ledger = new FakeLedger().account(revenue("4000"))
                .line(credit("4000", "100.00")).line(credit("4000", "250.50"))
                .line(debit("4000", "20.25")).line(credit("4000", "0.75"));

        assertThat(amountOf(calc(ledger).revenue(), "4000")).isEqualByComparingTo("331.00");
    }

    /*
     * Hand-computed (independent of the implementation):
     *   Revenue:  4000 = 10000.00 cr - 500.00 dr  =  9500.00
     *             4900 (contra) = 1200.00 dr      = -1200.00      total revenue = 8300.00
     *   COGS:     5000 = 3000.00 dr - 200.00 cr   =  2800.00      total cogs    = 2800.00
     *   grossProfit = 8300.00 - 2800.00 = 5500.00
     *   Opex:     6000 = 1500.50 dr; 6100 = 700.25 dr             total opex    = 2200.75
     *   operatingIncome = 5500.00 - 2200.75 = 3299.25
     *   Other income: 7000 = 400.10 cr - 50.00 dr = 350.10        total other   = 350.10
     *   netIncome = 3299.25 + 350.10 = 3649.35
     */
    @Test
    void sectionTotalsAndDerivedFiguresMatchHandComputedExample() {
        FakeLedger ledger = new FakeLedger()
                .account(revenue("4000")).account(contra("4900"))
                .account(cogs("5000"))
                .account(opex("6000")).account(opex("6100"))
                .account(otherIncome("7000"))
                .line(credit("4000", "10000.00")).line(debit("4000", "500.00"))
                .line(debit("4900", "1200.00"))
                .line(debit("5000", "3000.00")).line(credit("5000", "200.00"))
                .line(debit("6000", "1500.50"))
                .line(debit("6100", "700.25"))
                .line(credit("7000", "400.10")).line(debit("7000", "50.00"));

        IncomeStatement s = calc(ledger);

        assertThat(s.revenue().total()).isEqualByComparingTo("8300.00");
        assertThat(s.costOfGoodsSold().total()).isEqualByComparingTo("2800.00");
        assertThat(s.grossProfit()).isEqualByComparingTo("5500.00");
        assertThat(s.operatingExpenses().total()).isEqualByComparingTo("2200.75");
        assertThat(s.operatingIncome()).isEqualByComparingTo("3299.25");
        assertThat(s.otherIncome().total()).isEqualByComparingTo("350.10");
        assertThat(s.netIncome()).isEqualByComparingTo("3649.35");
    }

    @Test
    void netLossIsNegative() {
        FakeLedger ledger = new FakeLedger().account(revenue("4000")).account(opex("6000"))
                .line(credit("4000", "100.00")).line(debit("6000", "250.00"));

        IncomeStatement s = calc(ledger);

        assertThat(s.operatingIncome()).isEqualByComparingTo("-150.00");
        assertThat(s.netIncome()).isEqualByComparingTo("-150.00");
    }

    @Test
    void emptyLedgerYieldsEmptySectionsAndZeroFigures() {
        IncomeStatement s = calc(new FakeLedger());

        assertThat(s.revenue().lines()).isEmpty();
        assertThat(s.costOfGoodsSold().lines()).isEmpty();
        assertThat(s.operatingExpenses().lines()).isEmpty();
        assertThat(s.otherIncome().lines()).isEmpty();
        for (BigDecimal v : List.of(s.revenue().total(), s.costOfGoodsSold().total(), s.grossProfit(),
                s.operatingExpenses().total(), s.operatingIncome(), s.otherIncome().total(), s.netIncome())) {
            assertThat(v).isEqualByComparingTo("0.00");
        }
    }

    @Test
    void requestedTypeWithUnmappedSubtypeFailsNamingTheAccount() {
        Account odd = new Account("4999", "Mystery", AccountType.REVENUE, AccountSubtype.BALANCE_SHEET, true);
        FakeLedger ledger = new FakeLedger().account(revenue("4000")).account(odd);

        assertThatThrownBy(() -> calc(ledger))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("4999");
    }

    @Test
    void companyCurrencyAndRangeArePassedThrough() {
        FakeLedger ledger = new FakeLedger();
        ledger.company = new CompanyInfo("Widgets GmbH", "EUR");
        DateRange oneDay = new DateRange(DAY, DAY);

        IncomeStatement s = new IncomeStatementCalculator(ledger).calculate(oneDay);

        assertThat(s.company()).isEqualTo("Widgets GmbH");
        assertThat(s.currency()).isEqualTo("EUR");
        assertThat(s.start()).isEqualTo(DAY);
        assertThat(s.end()).isEqualTo(DAY);
    }
}
