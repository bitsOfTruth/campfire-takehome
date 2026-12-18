# NOTES

## Q1 2026 net income (2026-01-01 to 2026-03-31)
**-44,480.14.** Revenue 37,850.50, COGS 14,272.75, gross profit 23,577.75, operating expenses 68,100.07,
operating income -44,522.32, other income 42.18.

## Assumptions
- Only `posted` journal entries count. `draft` (awaiting approval) and `void` (cancelled) are excluded.
- Inactive accounts are included. We cannot tell when an account became inactive, so its entries inside
  the range may still belong on the statement.
- Every revenue/expense account gets a line in its section, even at `0.00`; for accountants a zero is
  information.
- Date ranges are inclusive on both ends. A one-day range is valid. Future dates are allowed and just show
  zeros.
- The dataset is trusted: no validation of balanced entries, unknown accounts or type/subtype mismatch.
- Amounts are `BigDecimal` internally and two-decimal strings in the JSON. Calculators only handle numbers;
  formatting happens at serialization.
- Revenue and expense lines are signed by account type (revenue: credit minus debit; expense: debit minus
  credit). Section placement comes from the account subtype. Contra revenue (4900) is a negative line in
  Revenue; a vendor credit makes a negative expense line.

## Key decisions (detail in DECISIONS.md)
- **Stack:** Spring Boot plus one static HTML/JS page served by the same app. One command to run, no
  Node, and small enough to read and change by hand.
- **Response shape:** four named sections (revenue, COGS, operating expenses, other income), each with a
  line per account and a total, plus three computed figures (gross profit, operating income, net income).
  Each account appears in exactly one section, chosen by its subtype; contra revenue is a negative line.
- **Zero lines:** every account in a section is listed, even at `0.00`.
- **Dates:** inclusive on both ends; one-day and future ranges are valid.
- **Extensibility:** data access sits behind a `LedgerRepository` interface with a shared contract test, so
  another source (such as a database) can be checked against the same behavior.
- **Slicing by type:** the repository returns accounts and posted lines by account type, and knows nothing
  about reports. A report's own layer decides which accounts it shows and where.
- **Reports are separate:** the rule for which accounts appear on an income statement lives in the
  income-statement layer, so another report can reuse the repository and the sign rule.

## How the numbers were checked
- Q1 derived by hand from the data (UNDERSTANDING.md) and cross-checked with a separate script.
- End-to-end tests pin Q1 line by line and six other ranges (February with a void duplicate sale, single
  days on the boundaries, a draft-only day, a void-only day, a wide range). Those expected values were
  re-derived independently of whoever wrote the tests.
- Mutation checks: flipping the sign, dropping the posted filter, making the end date exclusive and removing
  the two-decimal normalization each made tests fail.

## Where AI helped, and where it was wrong or not trusted
- Helped: walkthrough of the accounting traps, the test lists, and the implementations (through workers).
- Wrong or over-built, caught by the user:
  - Planned a loader feeding the calculator directly; the user required a replaceable data-source
    abstraction (repository layer) with a shared contract test.
  - Keyed "which accounts count" on the `balance_sheet` subtype; the user steered to slicing by account type,
    with that rule living only in the income-statement layer.
  - Planned workers writing tests and code together; the user required tests first, with a review gate.
  - Recommended omitting zero-activity accounts; the user chose to list them.
  - Pinned `"0.00"` in calculator tests; the user moved scale to serialization.
  - A test asserting the repository call arguments was questioned and replaced with a behavior test.
  - Offered `long` cents as the exact "primitive" money option; asking what strings really cost showed
    `BigDecimal` with string output was simpler.

## Next, if we had more time (in priority order)
1. Make the computed rows (gross profit, operating income, net income) read less abruptly. They have no
   account lines, so they look like bare single lines between sections. Show how each is derived (for
   example "Revenue - Cost of goods sold") or style them as subtotals. An accountant will know what they
   are, so this is polish, not a correctness issue.
2. An in-memory database adapter (H2 via Spring Data JDBC) for `LedgerRepository`, passing the same contract
   tests, to prove the abstraction.
3. More thorough error handling: errors as a JSON object (`{"error": ..., "field": ...}`) instead of plain
   text, and load-time data validation (balanced entries, known accounts, consistent type/subtype) if the
   data source is ever not already clean.
4. A balance sheet or other report on the same ledger layer; it needs an "as of" query because it sums from
   the beginning of time rather than over a period.
