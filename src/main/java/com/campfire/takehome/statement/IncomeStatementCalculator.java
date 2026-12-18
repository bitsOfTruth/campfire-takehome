package com.campfire.takehome.statement;

import com.campfire.takehome.ledger.Account;
import com.campfire.takehome.ledger.AccountSubtype;
import com.campfire.takehome.ledger.AccountType;
import com.campfire.takehome.ledger.DateRange;
import com.campfire.takehome.ledger.LedgerRepository;
import com.campfire.takehome.ledger.PostedLine;
import com.campfire.takehome.statement.IncomeStatement.Line;
import com.campfire.takehome.statement.IncomeStatement.Section;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Builds the income statement for a date range from a {@link LedgerRepository}. */
public class IncomeStatementCalculator {

    /** The income statement's own rule: which accounts it shows are the revenue and expense types. */
    private static final Set<AccountType> TYPES = Set.of(AccountType.REVENUE, AccountType.EXPENSE);

    private enum SectionName { REVENUE, COGS, OPERATING_EXPENSES, OTHER_INCOME }

    /** Which section each subtype belongs to. A requested-type account whose subtype is not listed here makes calculate() fail. */
    private static final Map<AccountSubtype, SectionName> SECTION_OF = Map.of(
            AccountSubtype.OPERATING_REVENUE, SectionName.REVENUE,
            AccountSubtype.CONTRA_REVENUE, SectionName.REVENUE,
            AccountSubtype.COGS, SectionName.COGS,
            AccountSubtype.OPERATING_EXPENSE, SectionName.OPERATING_EXPENSES,
            AccountSubtype.OTHER_INCOME, SectionName.OTHER_INCOME);

    private final LedgerRepository ledger;

    public IncomeStatementCalculator(LedgerRepository ledger) {
        this.ledger = ledger;
    }

    public IncomeStatement calculate(DateRange range) {
        Map<String, List<PostedLine>> linesByAccount = ledger.postedLines(TYPES, range).stream()
                .collect(Collectors.groupingBy(PostedLine::accountNumber));

        Map<SectionName, List<Line>> linesBySection = new EnumMap<>(SectionName.class);
        for (SectionName name : SectionName.values()) {
            linesBySection.put(name, new ArrayList<>());
        }
        for (Account account : ledger.accounts(TYPES)) {
            SectionName section = SECTION_OF.get(account.subtype());
            if (section == null) {
                throw new IllegalStateException("Account " + account.number() + " has type " + account.type()
                        + " but subtype " + account.subtype() + " has no income statement section");
            }
            BigDecimal amount = balance(account, linesByAccount.getOrDefault(account.number(), List.of()));
            linesBySection.get(section).add(new Line(account.number(), account.name(), amount));
        }

        Section revenue = section(linesBySection.get(SectionName.REVENUE));
        Section cogs = section(linesBySection.get(SectionName.COGS));
        Section opex = section(linesBySection.get(SectionName.OPERATING_EXPENSES));
        Section other = section(linesBySection.get(SectionName.OTHER_INCOME));

        BigDecimal grossProfit = revenue.total().subtract(cogs.total());
        BigDecimal operatingIncome = grossProfit.subtract(opex.total());
        BigDecimal netIncome = operatingIncome.add(other.total());

        return new IncomeStatement(ledger.company().name(), ledger.company().currency(),
                range.start(), range.end(),
                revenue, cogs, grossProfit, opex, operatingIncome, other, netIncome);
    }

    private static BigDecimal balance(Account account, List<PostedLine> lines) {
        BigDecimal debit = lines.stream().map(PostedLine::debit).reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal credit = lines.stream().map(PostedLine::credit).reduce(BigDecimal.ZERO, BigDecimal::add);
        return account.type().balance(debit, credit);
    }

    private static Section section(List<Line> lines) {
        List<Line> sorted = lines.stream().sorted(Comparator.comparing(Line::account)).toList();
        BigDecimal total = sorted.stream().map(Line::amount).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new Section(sorted, total);
    }
}
