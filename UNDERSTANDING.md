# Understanding the problem

A walkthrough of what we're building and why the numbers are trickier than they look.
Read top to bottom; each section builds on the last. Every example uses real entries from
the dataset (Northwind Coffee Roasters).

## 1. What an income statement is

A report of **activity over a period** (here, any start/end date): what the company earned,
what it spent, and what was left. It is built *only* from revenue and expense accounts.
Cash, receivables, inventory, payables, deferred revenue and retained earnings are
"balance sheet" accounts. They show up in the journal but never on this report.

The layout we must produce:

```
Revenue                      (product + subscription, minus returns/discounts)
Cost of goods sold
  = Gross profit             (Revenue - COGS)
Operating expenses
  = Operating income         (Gross profit - Opex)
Other income                 (interest)
  = Net income               (Operating income + Other income)
```

## 2. Double entry in one paragraph

Every journal entry has 2+ lines. Each line debits or credits one account. Total debits =
total credits in every entry. Which side *increases* an account depends on its type:

| Account type | Increases with | Report it as |
|---|---|---|
| Asset, Expense | Debit | debit - credit |
| Liability, Equity, Revenue | Credit | credit - debit |

So the sign rule for our code is: **revenue lines = credit - debit; expense lines =
debit - credit.** This is the single most important formula. Get it backwards and every
number is wrong in a way that still looks plausible.

Example, JE-002 (January product sales): debit Accounts Receivable 12,450.75 / credit
Product Revenue 12,450.75. We ignore the AR line (balance sheet). The revenue line is a
credit of 12,450.75, so Product Revenue gains +12,450.75.

## 3. The traps in this dataset

Each one is a deliberate test. All were checked against the actual data.

**a) Draft and void entries must be excluded.** Only `posted` counts.
- JE-009 (void): February sales "entered twice". JE-010 is the real one. Counting both
  double-counts 8,200.00 of revenue.
- JE-019 (draft): a 5,000.00 bonus accrual pending approval. Counting it inflates salaries.
- JE-025 (void): a payment on balance-sheet accounts only, so it doesn't matter here, but
  it is out of date order (id 025, dated March 18) so don't assume sorted input.

**b) Contra-revenue reduces revenue; it is not an expense.** Account 4900 "Sales Returns &
Discounts" has type `revenue`, but its natural activity is *debits*. With revenue's
credit - debit rule, it comes out negative, which is correct: it subtracts from the Revenue
section. Examples: JE-012 return (650.25) and the 150.00 discount inside JE-016. Note
JE-016 has **three** lines, so don't assume two-line entries.

**c) Expenses can go negative.** JE-020 is a vendor credit: it *credits* Software (6200) by
100.00. With debit - credit, that line is -100.00, so Software for Q1 is
1,199.97 - 100.00 = 1,099.97. We report as recorded; we don't "fix" it.

**d) Timing is whatever the books say.** Don't re-accrue or reclassify.
- JE-004 bills 12,000.00 for an annual subscription, credited to *Deferred Revenue*
  (a liability). It is **not** revenue on that date. Only the monthly recognition entries
  (JE-005/014/021: 1,000.00 each, to Subscription Revenue) are revenue.
- JE-007 expenses all of Jan-Mar rent (9,000.00) on Jan 1. A query for February alone
  shows no rent; a query for Q1 shows all of it. That's "correct as recorded".

**e) Inclusive date boundaries.** A range 2026-01-01 to 2026-03-31 includes entries dated
exactly on both days (JE-007 is on Jan 1; JE-021/022/023 are on Mar 31). JE-001 is dated
2025-12-15 and JE-024 is 2026-04-01; both fall outside Q1. Boundary tests matter here.

**f) The inactive account still reports.** 6300 "Marketing (legacy)" is `is_active: false`,
but JE-008 posted 2,500.10 to it in January. `is_active` only says whether *new* entries
may be posted today; history still counts. Dropping it would understate expenses.

**g) Only some lines of an entry matter.** Most entries are one income-statement line plus
one balance-sheet line. The code must filter to revenue/expense subtypes and ignore the
rest, not require entries to "balance" within the statement.

## 4. Worked answer: Q1 2026 (2026-01-01 to 2026-03-31)

Computed by script and re-derived by hand; they agree.

```
Revenue
  4000 Product Revenue                 35,650.75   (12,450.75 + 8,200.00 + 15,000.00)
  4100 Subscription Revenue             3,000.00   (3 x 1,000.00)
  4900 Returns & Discounts               -800.25   (650.25 + 150.00)
  Total revenue                        37,850.50
Cost of goods sold
  5000 COGS                            14,272.75   (4,980.30 + 3,280.00 + 6,012.45)
Gross profit                           23,577.75
Operating expenses
  6000 Salaries                        55,500.00   (3 x 18,500.00; draft bonus excluded)
  6100 Rent                             9,000.00
  6200 Software                         1,099.97
  6300 Marketing (legacy)               2,500.10
  Total operating expenses             68,100.07
Operating income                      -44,522.32
Other income
  7000 Interest Income                     42.18
Net income                            -44,480.14
```

**Q1 net income = -44,480.14.** It's a loss because payroll (55,500) alone exceeds
gross profit (23,577.75), and only 3,000 of the 12,000 annual subscription has been
recognized as revenue so far. That is "correct as recorded", not a bug.

Sanity check you can do yourself: if you wrongly included the void sale (+8,200.00) and the
draft bonus (-5,000.00), net income would shift by +3,200.00, which is the kind of error
a test must be able to detect.

## 5. What this means for the build

- The core is one function: for each posted line in range, map account -> section by
  `subtype`, compute `credit - debit` (revenue types) or `debit - credit` (expense types),
  sum per account, then per section.
- Everything is `BigDecimal`; compare dates as dates, not strings.
- Tests should pin the traps above: void/draft exclusion, contra-revenue netting, negative
  expense, both date boundaries, inactive account, and the Q1 total.
- Entries all balance in this dataset (verified), so no load-time validation is *required*,
  though a cheap check is reasonable.

## Parking lot (not investigated)
- Whether "Revenue" should show gross revenue and returns as separate lines or one net
  line. I lean to separate lines with a net subtotal; this is a presentation choice to make
  together.
