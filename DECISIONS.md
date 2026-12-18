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
