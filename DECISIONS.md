# Decision log

Running log of tradeoffs and the reasoning behind them. Verbose on purpose; trim to the
interesting points before submission. Newest entries at the bottom.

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

## D2. Orchestration: two workers, not more
- **Chosen:** Worker A = backend + accounting tests. Worker B = static page, started once
  the response shape is final. Orchestrator (me) does data review, the independent
  hand-computed check, README and NOTES.
- **Why:** The task is small; every extra worker re-reads context and burns tokens.
  Judgment calls about the data stay with the orchestrator because the user must be able
  to defend them in review.
- **Risk:** A and B drift apart if the contract changes. Mitigation: D3.

## D3. Response shape is finalized before workers start
- "Fix" meant *finalize*, not *attach*. One written JSON example is the contract; neither
  worker changes it without checking with the orchestrator.
- Amounts are decimal **strings**, not JSON numbers (keeps `BigDecimal` exactness across
  the wire; avoids JS float parsing).

## D4. Money is `BigDecimal` end to end
- No `double`/`float` anywhere. Parse from the JSON strings, sum, serialize back as
  strings with 2 decimal places.

## D5. Decision log kept by the orchestrator, not a worker
- It needs conversation context and judgment about what matters; a cold worker would have
  to re-derive that.

## Open questions (to resolve after reading the full dataset)
- Draft and void entries: README says only `posted` is "in the books", so exclude both.
  Confirm against the data and record in NOTES.md.
- Date range: inclusive of both `start` and `end`? Entries have dates, no times, so
  inclusive on both ends is the natural reading. Validate `start <= end`.
- Contra-revenue (`4900`): shown inside Revenue as a reducing line, not as an expense.
- Credit-to-expense entries (e.g. JE-020 vendor credit): an expense line can be negative.
  Keep it as recorded; do not reclassify.
- Inactive accounts (`is_active=false`): report historical activity anyway; the flag only
  governs new postings. Check whether the data has any.
- Entries whose lines do not balance, or reference unknown accounts: decide whether to
  reject at load or report. Check whether the data has any.
- Toolchain: build requests Java 25, machine has Java 26. Verify first build.

## D6. (Resolved) Amounts: `BigDecimal` + decimal strings on the wire
- Considered `double` (rejected: README grades on exactness, floats drift by cents) and
  `long` cents (exact and primitive, but needs a hand-written parser, invites dollar/cent
  unit confusion, and hard-wires 2-decimal currencies).
- Strings turned out to be cheap: the server computes every total, so the client only
  displays them, and `BigDecimal` parses/serializes them natively. Arithmetic never
  happens on strings. Supersedes the open point in D4.

## D7. (Resolved) Toolchain: Java 21 via the foojay resolver
- Starter requested Java 25; only 26 installed. Chose 21 (LTS, safest for a reviewer).
- Added `foojay-resolver-convention` to `settings.gradle.kts` so Gradle downloads the
  toolchain on demand. Cost: one build plugin and a first-build download.
- Also: removed unused `restclient` starters; `chmod +x gradlew` (it was not executable,
  so `./gradlew` failed).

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

## D10. Working process: checkpoints
- Small commits as checkpoints so changes can be made quickly and reverted cheaply.

---
## Round 2: design direction from the user (resolves most "Open questions" above)

## D11. (Resolved) Only `posted` entries count — ASSUMPTION, call out in NOTES.md
- `draft` (not yet approved) and `void` (cancelled) are excluded. Stated as an explicit
  assumption because the README's "in the books" wording implies it but never says it.

## D12. (Resolved) Inactive accounts are included
- We do not know *when* an account became inactive, so its debits/credits inside the
  requested range may still be valid. `is_active` is ignored for reporting. (Refines D9.)

## D13. (Resolved) Zero-activity accounts: a line for every account in each section
- Clarified: every account whose subtype belongs to a section gets a line in that section
  even at 0.00 (D9). Not "every account in every section".

## D14. (Revised) Data validation is OUT OF SCOPE
- Originally "fail fast on unbalanced entries / unknown accounts / type-subtype mismatch".
  Revised: we assume the dataset is already validated and cleaned; we are at the mercy of
  whoever supplies the data. No validation code. A real DB would also enforce integrity
  itself, and a statement-time check could not verify entry balance from filtered lines.
- Consequence: the app trusts its input; NOTES.md should say so as an assumption.

## D15. (Revised) Dates
- One-day ranges (`start == end`) are valid.
- Missing/malformed dates and `start > end` -> HTTP 400.
- Future dates are ALLOWED; they simply show every line at 0.00. (Originally 400; dropped
  to keep scope tight, which also removes the need for an injected `Clock`.)

## D16. (Resolved) Delivery process: test-first (TDD)
- Write the test or suite for a component before implementing it, for the 80% cases up
  front. Code is designed for unit testing (pure logic, injected dependencies).
- Every unit test must be meaningful; no chasing coverage. Unreachable code does not exist.
- Trustworthy end-to-end tests are required, written component-by-component, not at once.
- Cover more than one date range, not just Q1.

## D17. (Resolved) Extensibility is a design goal
- Data access sits behind an abstraction so the source is replaceable (even a real DB;
  in-memory DB is a stretch goal).
- A repository/DTO layer can request different slices of data (by account type/subtype),
  with calculation logic decoupled per type/subtype. Income statement is the first user.

## D18. (Resolved) Frontend tests: basic, user has no strong opinion
- Specifics pending (see orchestrator proposal in the conversation).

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
  needs; how the adapter answers is its business. (Exact methods: see D21, pending.)

## D21. (Resolved) Repository is sliced by account TYPE; reports place accounts by SUBTYPE
- Interface (package `ledger`, knows nothing about income statements):
  `company()`, `accounts(Set<AccountType>)`, `postedLines(Set<AccountType>, DateRange)`.
  `postedLines` returns flat lines (account number, date, debit, credit); "posted only" is
  a contract every adapter honors (D11). The calculator does all summing.
- User's reasoning: type is higher in the information hierarchy than subtype, so it is the
  more likely axis for other reports to divide along. Income statement asks for REVENUE
  and EXPENSE; asset/liability/equity are never requested.
- The income-statement layer then groups by subtype into sections. An account of a
  requested type whose subtype has no section mapping fails loudly (IllegalStateException)
  instead of silently vanishing: dropping revenue would give a wrong statement. This is
  a layout-gap check, not data validation (D14). Orchestrator default; user to veto.
- Accounts are requested separately from lines so zero-activity accounts still get a line.

## D22. (Resolved) TDD workflow with workers
- Per component: a worker writes tests and shows them failing; the user reviews the
  calculator's tests before implementation (firm gate); an implementer makes them pass.
  Lighter review for other components. Independent components' tests can be written in
  parallel.

## D23. (Resolved) Frontend and HTTP tests
- Serialization: BigDecimal as 2-decimal JSON strings, pinned by an end-to-end test.
- MockMvc for HTTP edge cases (bad dates, 400 messages, JSON shape); a few tests against a
  real server on a random port for end-to-end trust.
- Frontend: only `formatAmount` has logic; a tiny browser `test.html` with a handful of
  assertions, kept very light.
