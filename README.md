# Campfire take-home: income statement

A Spring Boot service that reads a fixed ledger (`src/main/resources/data.json`) and serves an income statement for a date range. A small static page, served by the same app, lets you pick dates and see the statement.

Demo and walkthrough videos are in the release [here](https://github.com/bitsOfTruth/campfire-takehome/releases/tag/v0.1.0).

## Versions

- Java 21, set through a Gradle toolchain. The foojay resolver plugin downloads it if it is not installed. You only need a JDK on your PATH to launch Gradle itself.
- Gradle 9.9.4 (via the included wrapper; nothing to install)
- Spring Boot 4.2.1 (spring-boot-starter-webmvc)

## Run

```
./gradlew bootRun
```

Then open http://localhost:8080. The frontend is plain HTML/JS/CSS under `src/main/resources/static`, served by the same app: there is no separate frontend process and no npm.

## Tests

```
./gradlew test
```

The suite covers:

- Unit tests for the account sign rule (`AccountTypeTest`) and the statement calculator (`IncomeStatementCalculatorTest`).
- Repository contract tests (`LedgerRepositoryContract`, run against `JsonLedgerRepository`).
- MockMvc controller tests (`IncomeStatementControllerTest`).
- End-to-end tests against the real dataset, with the app on a random port (`IncomeStatementEndToEndTest`).

The frontend's amount formatting has a tiny browser test: with the app running, open http://localhost:8080/test.html.

## API

```
curl "http://localhost:8080/income-statement?start=2025-12-01&end=2026-04-30"
```

`GET /income-statement?start=YYYY-MM-DD&end=YYYY-MM-DD`. Amounts are strings with two decimals. Response (truncated):

```json
{"company":"Northwind Coffee Roasters","currency":"USD",
 "start":"2025-12-01","end":"2026-04-30",
 "revenue":{"lines":[
   {"account":"4000","name":"Product Revenue","amount":"49750.75"},
   {"account":"4100","name":"Subscription Revenue","amount":"3000.00"},
   {"account":"4900","name":"Sales Returns & Discounts","amount":"-800.25"}],
  "total":"51950.50"},
 "costOfGoodsSold":{ ... }, "grossProfit":"37677.75",
 "operatingExpenses":{ ... }, "operatingIncome":"...",
 "otherIncome":{ ... }, "netIncome":"-30380.14"}
```

Invalid input (missing or malformed dates, start after end) returns 400 with a plain-text message.

## Layout

Packages under `src/main/java/com/campfire/takehome`:

- `ledger`: data access and general accounting rules (accounts, account types and the sign rule, posted lines, date range, the `LedgerRepository` interface and its JSON implementation).
- `statement`: the income statement (controller, result model, calculator).
- `config`: wiring (repository bean, money serialization).

Design points:

- Money is `BigDecimal` throughout and is serialized as a two-decimal string, so no floating-point values reach the client.
- `LedgerRepository` is an abstraction with a shared contract test, so another implementation (for example a database) can be checked against the same behavior.
- `IncomeStatementCalculator` is pure logic over the repository.
- Data is loaded once at startup from `src/main/resources/data.json`.

See `NOTES.md` for assumptions, verification and next steps, and `DECISIONS.md` for the decision log.
