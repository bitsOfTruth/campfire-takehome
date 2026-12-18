package com.campfire.takehome.statement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * HTTP edge cases and JSON shape, against the real app context (so the real Jackson converters run).
 * Exact report numbers are pinned in IncomeStatementEndToEndTest; here we care about the wire format.
 */
@SpringBootTest
@AutoConfigureMockMvc
class IncomeStatementControllerTest {

    private static final String Q1_START = "2026-01-01";
    private static final String Q1_END = "2026-03-31";

    @Autowired
    private MockMvc mvc;

    // ---- helpers -------------------------------------------------------------------------------

    private ResultActions statement(String start, String end) throws Exception {
        return mvc.perform(get("/income-statement").param("start", start).param("end", end));
    }

    private String body(String start, String end) throws Exception {
        return statement(start, end).andReturn().getResponse().getContentAsString();
    }

    private void assertBadRequestMentioning(ResultActions result, String... words) throws Exception {
        result.andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_PLAIN));
        String message = result.andReturn().getResponse().getContentAsString();
        for (String word : words) {
            assertThat(message).contains(word);
        }
    }

    // ---- success shape -------------------------------------------------------------------------

    @Test
    void validRangeReturns200AndJson() throws Exception {
        statement(Q1_START, Q1_END)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void startAndEndAreEchoedAsIsoStrings() throws Exception {
        statement(Q1_START, Q1_END)
                .andExpect(jsonPath("$.start").value("2026-01-01"))
                .andExpect(jsonPath("$.end").value("2026-03-31"))
                .andExpect(jsonPath("$.company").value("Northwind Coffee Roasters"))
                .andExpect(jsonPath("$.currency").value("USD"));
    }

    @Test
    void positiveNegativeAndZeroAmountsAreStringsWithTwoDecimals() throws Exception {
        // Q1: 4000 is positive, 4900 is negative (contra revenue); 7000 in Feb is zero.
        statement(Q1_START, Q1_END)
                .andExpect(jsonPath("$.revenue.lines[0].amount").value("35650.75"))
                .andExpect(jsonPath("$.revenue.lines[2].amount").value("-800.25"))
                .andExpect(jsonPath("$.netIncome").value("-44480.14"));
        statement("2026-02-01", "2026-02-28")
                .andExpect(jsonPath("$.otherIncome.lines[0].amount").value("0.00"))
                .andExpect(jsonPath("$.otherIncome.total").value("0.00"));
    }

    @Test
    void wholeNumberAmountsKeepTheirTwoDecimals() throws Exception {
        // 4100 is exactly 3000 in Q1: must be "3000.00", not "3000" or "3E+3".
        statement(Q1_START, Q1_END).andExpect(jsonPath("$.revenue.lines[1].amount").value("3000.00"));
    }

    @Test
    void noAmountIsEverAJsonNumber() throws Exception {
        String json = body(Q1_START, Q1_END);
        // any "amount"/"total"/... key followed directly by a digit or minus sign is an unquoted number
        Pattern unquotedNumber = Pattern.compile("\"(amount|total|grossProfit|operatingIncome|netIncome)\"\\s*:\\s*-?\\d");
        assertThat(unquotedNumber.matcher(json).find()).as(json).isFalse();
    }

    @Test
    void sectionLinesAreSortedByAccountNumber() throws Exception {
        statement(Q1_START, Q1_END)
                .andExpect(jsonPath("$.revenue.lines[0].account").value("4000"))
                .andExpect(jsonPath("$.revenue.lines[1].account").value("4100"))
                .andExpect(jsonPath("$.revenue.lines[2].account").value("4900"))
                .andExpect(jsonPath("$.operatingExpenses.lines[0].account").value("6000"))
                .andExpect(jsonPath("$.operatingExpenses.lines[1].account").value("6100"))
                .andExpect(jsonPath("$.operatingExpenses.lines[2].account").value("6200"))
                .andExpect(jsonPath("$.operatingExpenses.lines[3].account").value("6300"));
    }

    @Test
    void zeroActivityInactiveAccountIsStillListed() throws Exception {
        // 6300 (inactive) has no postings in February, but still gets a line at 0.00
        statement("2026-02-01", "2026-02-28")
                .andExpect(jsonPath("$.operatingExpenses.lines[3].account").value("6300"))
                .andExpect(jsonPath("$.operatingExpenses.lines[3].name").value("Marketing (legacy)"))
                .andExpect(jsonPath("$.operatingExpenses.lines[3].amount").value("0.00"));
    }

    // ---- valid edge ranges ---------------------------------------------------------------------

    @Test
    void oneDayRangeIsValid() throws Exception {
        statement("2026-03-31", "2026-03-31")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.start").value("2026-03-31"))
                .andExpect(jsonPath("$.end").value("2026-03-31"))
                .andExpect(jsonPath("$.revenue.total").value("1000.00"));
    }

    @Test
    void futureRangeIsValidAndEveryAmountIsZero() throws Exception {
        statement("2030-01-01", "2030-12-31")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revenue.lines.length()").value(3))
                .andExpect(jsonPath("$.revenue.lines[*].amount").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("0.00"))))
                .andExpect(jsonPath("$.costOfGoodsSold.lines[0].amount").value("0.00"))
                .andExpect(jsonPath("$.operatingExpenses.lines[*].amount").value(org.hamcrest.Matchers.everyItem(org.hamcrest.Matchers.is("0.00"))))
                .andExpect(jsonPath("$.otherIncome.lines[0].amount").value("0.00"))
                .andExpect(jsonPath("$.revenue.total").value("0.00"))
                .andExpect(jsonPath("$.grossProfit").value("0.00"))
                .andExpect(jsonPath("$.operatingIncome").value("0.00"))
                .andExpect(jsonPath("$.netIncome").value("0.00"));
    }

    // ---- bad requests (plain-text 400, message names the parameter) ----------------------------

    @Test
    void missingStartIs400() throws Exception {
        assertBadRequestMentioning(mvc.perform(get("/income-statement").param("end", Q1_END)), "start");
    }

    @Test
    void missingEndIs400() throws Exception {
        assertBadRequestMentioning(mvc.perform(get("/income-statement").param("start", Q1_START)), "end");
    }

    @Test
    void malformedStartIs400() throws Exception {
        assertBadRequestMentioning(statement("abc", Q1_END), "start");
    }

    @Test
    void malformedEndIs400() throws Exception {
        assertBadRequestMentioning(statement(Q1_START, "abc"), "end");
    }

    @Test
    void impossibleCalendarDateIs400() throws Exception {
        assertBadRequestMentioning(statement("2026-13-01", Q1_END), "start");
    }

    @Test
    void startAfterEndIs400() throws Exception {
        assertBadRequestMentioning(statement("2026-03-31", "2026-01-01"), "start", "end");
    }
}
