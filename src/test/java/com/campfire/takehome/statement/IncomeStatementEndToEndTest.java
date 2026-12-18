package com.campfire.takehome.statement;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Real server, real HTTP, real data.json. Every test pins a whole statement, so a wrong sign,
 * a counted void/draft entry, a missed boundary day or a dropped account changes some number.
 * Amounts are compared as the exact strings on the wire.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
class IncomeStatementEndToEndTest {

    @LocalServerPort
    private int port;

    private final HttpClient http = HttpClient.newHttpClient();
    private final JsonMapper json = JsonMapper.builder().build();

    // ---- helpers -------------------------------------------------------------------------------

    private JsonNode fetch(String start, String end) throws Exception {
        URI uri = URI.create("http://localhost:" + port + "/income-statement?start=" + start + "&end=" + end);
        HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return json.readTree(response.body());
    }

    /** Flattens the response to e.g. "revenue.4000" -> "35650.75", "revenue.total" -> "37850.50", "netIncome" -> "...". */
    private Map<String, String> amounts(JsonNode root) {
        Map<String, String> result = new TreeMap<>();
        for (String section : new String[] {"revenue", "costOfGoodsSold", "operatingExpenses", "otherIncome"}) {
            for (JsonNode line : root.path(section).path("lines")) {
                result.put(section + "." + line.path("account").asString(), line.path("amount").asString());
            }
            result.put(section + ".total", root.path(section).path("total").asString());
        }
        for (String key : new String[] {"grossProfit", "operatingIncome", "netIncome"}) {
            result.put(key, root.path(key).asString());
        }
        return result;
    }

    /** The whole statement in report order; the two single-line sections reuse their line as the total. */
    private Map<String, String> expected(
            String product4000, String subscription4100, String returns4900, String totalRevenue,
            String cogs5000, String grossProfit,
            String salaries6000, String rent6100, String software6200, String marketing6300, String totalOpex,
            String operatingIncome, String interest7000, String netIncome) {
        Map<String, String> result = new TreeMap<>();
        result.put("revenue.4000", product4000);
        result.put("revenue.4100", subscription4100);
        result.put("revenue.4900", returns4900);
        result.put("revenue.total", totalRevenue);
        result.put("costOfGoodsSold.5000", cogs5000);
        result.put("costOfGoodsSold.total", cogs5000);
        result.put("grossProfit", grossProfit);
        result.put("operatingExpenses.6000", salaries6000);
        result.put("operatingExpenses.6100", rent6100);
        result.put("operatingExpenses.6200", software6200);
        result.put("operatingExpenses.6300", marketing6300);
        result.put("operatingExpenses.total", totalOpex);
        result.put("operatingIncome", operatingIncome);
        result.put("otherIncome.7000", interest7000);
        result.put("otherIncome.total", interest7000);
        result.put("netIncome", netIncome);
        return result;
    }

    // ---- Q1 2026: UNDERSTANDING.md section 4 ---------------------------------------------------

    @Test
    void q1_2026_matchesTheWorkedAnswerLineByLine() throws Exception {
        JsonNode root = fetch("2026-01-01", "2026-03-31");

        assertThat(root.path("company").asString()).isEqualTo("Northwind Coffee Roasters");
        assertThat(root.path("currency").asString()).isEqualTo("USD");
        assertThat(root.path("start").asString()).isEqualTo("2026-01-01");
        assertThat(root.path("end").asString()).isEqualTo("2026-03-31");

        assertThat(amounts(root)).isEqualTo(expected(
                "35650.75", // 4000: 12450.75 + 8200.00 + 15000.00 (void JE-009 excluded)
                "3000.00",  // 4100: 3 x 1000.00
                "-800.25",  // 4900: -(650.25 + 150.00)
                "37850.50", // revenue total
                "14272.75", // 5000: 4980.30 + 3280.00 + 6012.45
                "23577.75", // gross profit
                "55500.00", // 6000: 3 x 18500.00 (draft bonus excluded)
                "9000.00",  // 6100
                "1099.97",  // 6200: 1199.97 - 100.00
                "2500.10",  // 6300 (inactive, still counted)
                "68100.07", // opex total
                "-44522.32", // operating income
                "42.18",    // 7000
                "-44480.14")); // net income
    }

    @Test
    void accountNamesAreIncluded() throws Exception {
        JsonNode root = fetch("2026-01-01", "2026-03-31");
        assertThat(root.path("revenue").path("lines").get(2).path("name").asString()).isEqualTo("Sales Returns & Discounts");
        assertThat(root.path("operatingExpenses").path("lines").get(3).path("name").asString()).isEqualTo("Marketing (legacy)");
    }

    // ---- independent hand-derived ranges (from data.json, not from the Q1 answer) -------------

    @Test
    void february2026_voidDuplicateSaleIgnoredAndOnlyTheOneThousandSubscriptionRecognised() throws Exception {
        // Posted entries dated 2026-02-01..2026-02-28:
        //   JE-010 (02-03) credit 4000 8200.00           (JE-009 is a void duplicate: ignored)
        //   JE-011 (02-03) debit 5000 3280.00
        //   JE-012 (02-14) debit 4900 650.25             -> -650.25 (JE-013 is balance sheet only)
        //   JE-014 (02-28) credit 4100 1000.00           (the 12000.00 billing JE-004 is Jan 10, deferred revenue)
        //   JE-015 (02-28) debit 6000 18500.00
        // Revenue = 8200.00 + 1000.00 - 650.25 = 8549.75
        // Gross profit = 8549.75 - 3280.00 = 5269.75
        // Operating income = 5269.75 - 18500.00 = -13230.25 (no rent, software, marketing, interest this month)
        // Net income = -13230.25 + 0.00
        assertThat(amounts(fetch("2026-02-01", "2026-02-28"))).isEqualTo(expected(
                "8200.00", "1000.00", "-650.25", "8549.75",
                "3280.00", "5269.75",
                "18500.00", "0.00", "0.00", "0.00", "18500.00",
                "-13230.25", "0.00", "-13230.25"));
    }

    @Test
    void singleDayMarch31_boundaryDayIsIncluded() throws Exception {
        // Posted entries dated 2026-03-31: JE-021 credit 4100 1000.00, JE-022 debit 6000 18500.00,
        // JE-023 credit 7000 42.18 (the cash/deferred-revenue lines are balance sheet).
        // Revenue = 1000.00; COGS = 0.00; Gross profit = 1000.00
        // Operating income = 1000.00 - 18500.00 = -17500.00
        // Net income = -17500.00 + 42.18 = -17457.82
        assertThat(amounts(fetch("2026-03-31", "2026-03-31"))).isEqualTo(expected(
                "0.00", "1000.00", "0.00", "1000.00",
                "0.00", "1000.00",
                "18500.00", "0.00", "0.00", "0.00", "18500.00",
                "-17500.00", "42.18", "-17457.82"));
    }

    @Test
    void singleDay2025_12_15_onlyTheDecemberSale() throws Exception {
        // Only JE-001: credit 4000 5000.00 (debit side is Accounts Receivable, ignored).
        // Revenue = 5000.00 = gross profit = operating income = net income (no other activity).
        assertThat(amounts(fetch("2025-12-15", "2025-12-15"))).isEqualTo(expected(
                "5000.00", "0.00", "0.00", "5000.00",
                "0.00", "5000.00",
                "0.00", "0.00", "0.00", "0.00", "0.00",
                "5000.00", "0.00", "5000.00"));
    }

    @Test
    void march18_onlyAVoidBalanceSheetEntry_everythingIsZero() throws Exception {
        // 2026-03-18 holds only JE-025: void, cash/AR lines. (Draft JE-019 is 03-15, vendor credit JE-020 is 03-20.)
        assertThat(amounts(fetch("2026-03-18", "2026-03-18"))).isEqualTo(expected(
                "0.00", "0.00", "0.00", "0.00",
                "0.00", "0.00",
                "0.00", "0.00", "0.00", "0.00", "0.00",
                "0.00", "0.00", "0.00"));
    }

    @Test
    void draftBonusDay_march15_salariesStayZero() throws Exception {
        // 2026-03-15 holds only draft JE-019 (6000 debit 5000.00): a draft must not reach the report.
        assertThat(amounts(fetch("2026-03-15", "2026-03-15")).get("operatingExpenses.6000")).isEqualTo("0.00");
    }

    @Test
    void fullRange_december2025ThroughApril2026() throws Exception {
        // Everything posted. Differences from Q1: JE-001 (+5000.00 to 4000) and JE-024 (+9100.00 to 4000).
        // 4000 = 5000.00 + 12450.75 + 8200.00 + 15000.00 + 9100.00 = 49750.75
        // Revenue = 49750.75 + 3000.00 - 800.25 = 51950.50
        // Gross profit = 51950.50 - 14272.75 = 37677.75
        // Opex = 55500.00 + 9000.00 + 1099.97 + 2500.10 = 68100.07
        // Operating income = 37677.75 - 68100.07 = -30422.32
        // Net income = -30422.32 + 42.18 = -30380.14
        assertThat(amounts(fetch("2025-12-01", "2026-04-30"))).isEqualTo(expected(
                "49750.75", "3000.00", "-800.25", "51950.50",
                "14272.75", "37677.75",
                "55500.00", "9000.00", "1099.97", "2500.10", "68100.07",
                "-30422.32", "42.18", "-30380.14"));
    }
}
