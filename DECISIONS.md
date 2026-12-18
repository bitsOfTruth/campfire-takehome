# Decision log

Technical decisions and the reasoning behind them. Numbering is kept from the original
log, so there are gaps. Assumptions about the data are in NOTES.md.

## D1. Stack: Spring Boot + static HTML/vanilla JS, served by the same app
- **Chosen:** Spring Boot (Java, Gradle) backend; one static `index.html` + JS in
  `src/main/resources/static`, calling the JSON endpoint with `fetch()`.
- **Why:** One process, one command (`./gradlew bootRun`), no Node/npm, no CORS, no build
  step. The README requires the JSON endpoint anyway, so the page is just a client of it.
  Small enough to read and change by hand in the no-AI follow-up session.
- **Rejected:** React/Vue (adds toolchain, nothing here needs it; the user has no
  frontend experience, so more code they'd have to explain). Thymeleaf (works, but adds a
  second HTML-returning controller beside the JSON one).
- **Cost:** No component model or type checking on the frontend. Acceptable at this size.

## D8. (Resolved) Response model: named sections, accounts never in more than one
- Each account appears in exactly one section, chosen by `subtype` (not in every section).
- Contra-revenue (4900) is a negative line inside Revenue, already netted into the total.
- Lines sorted by account number for stable output and tests.
- See `statement/IncomeStatement.java`.

## D9. (Resolved) Zero-activity accounts are listed at 0.00
- Audience is accountants; a zero is information (confirms nothing posted). Chosen over
  omitting empty accounts. Consequence: inactive 6300 appears on every statement, even
  ranges with no activity; revisit if that looks odd.
- Applies to every account whose subtype maps to a section, not balance-sheet accounts.

## D15. (Revised) Dates
- One-day ranges (`start == end`) are valid.
- Missing/malformed dates and `start > end` -> HTTP 400.
- Future dates are ALLOWED; they simply show every line at 0.00. (Originally 400; dropped
  to keep scope tight, which also removes the need for an injected `Clock`.)

## D17. (Resolved) Extensibility is a design goal
- Data access sits behind an abstraction so the source is replaceable (even a real DB;
  in-memory DB is a stretch goal).
- A repository/DTO layer can request different slices of data (by account type/subtype),
  with calculation logic decoupled per type/subtype. Income statement is the first user.

## D19. (Resolved) Which accounts "count" is an income-statement rule, not a general one
- The rule "this subtype appears in a section" belongs to the income-statement layer (a
  declarative subtype -> section mapping). The repository and the balance logic know
  nothing about income statements, so a balance sheet or other report can reuse them.
- Reusable and general: balance sign comes from account TYPE (debit-normal: asset,
  expense; credit-normal: liability, equity, revenue); section placement comes from
  SUBTYPE (D8). So contra revenue (type revenue) nets negative inside Revenue.
- Asset/liability/equity are left out simply because no income-statement section maps
  their subtypes; no special-case filter on `balance_sheet` or on type.

## D20. (Resolved) Data access abstraction
- Own small repository interface with a JSON adapter now; an in-memory H2 adapter through
  Spring Data JDBC is a stretch goal. A shared contract test suite should run against every
  adapter. No library gives "any data source" for free (Spring Data only covers stores
  that have a module).
- Not designing for SQL pushdown. The interface should express which slice the caller
  needs; how the adapter answers is its business. (Exact methods: see D21.)

## D21. (Resolved) Repository is sliced by account TYPE; reports place accounts by SUBTYPE
- Interface (package `ledger`, knows nothing about income statements):
  `company()`, `accounts(Set<AccountType>)`, `postedLines(Set<AccountType>, DateRange)`.
  `postedLines` returns flat lines (account number, date, debit, credit); "posted only" is
  a contract every adapter honors (only posted entries count, see NOTES.md). The calculator does all summing.
- User's reasoning: type is higher in the information hierarchy than subtype, so it is the
  more likely axis for other reports to divide along. Income statement asks for REVENUE
  and EXPENSE; asset/liability/equity are never requested.
- The income-statement layer then groups by subtype into sections. An account of a
  requested type whose subtype has no section mapping fails loudly (IllegalStateException)
  instead of silently vanishing: dropping revenue would give a wrong statement. This is
  a layout-gap check, not data validation (the data is assumed clean, see NOTES.md). Confirmed by the user.
- Accounts are requested separately from lines so zero-activity accounts still get a line.
