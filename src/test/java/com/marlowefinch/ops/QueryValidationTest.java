package com.marlowefinch.ops;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.greaterThan;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/**
 * Validation of query parameters on the /api endpoints (TODO-232). Each acceptance criterion
 * has at least one test here, and the edge cases the ticket names are covered too.
 *
 * The pinned "today" is 2026-09-21 (see ClockConfig), so the default range is 2026-08-22 to 2026-09-21.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("demo")
class QueryValidationTest {

    private static final String KPIS = "/api/kpis";
    private static final String ON_TIME = "/api/deliveries/on-time";
    private static final String LATE = "/api/deliveries/late";
    private static final String BY_CATEGORY = "/api/tickets/by-category";

    private static final String BAD_FROM = "from must be an ISO date (YYYY-MM-DD)";
    private static final String BAD_TO = "to must be an ISO date (YYYY-MM-DD)";
    private static final String FROM_AFTER_TO = "from must be on or before to";
    private static final String TOO_LONG = "the range from from to to may span at most 366 days";
    private static final String BAD_LIMIT = "limit must be an integer between 1 and 500";

    @Autowired
    private MockMvc mvc;

    // AC-1: from and to must be valid ISO dates

    @Test
    void malformedToReturnsA400NamingTo() throws Exception {
        request(KPIS, "to", "next-tuesday")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_TO)));
    }

    @Test
    void nonIsoDateFormatIsRejectedEvenWhenItLooksLikeADate() throws Exception {
        request(KPIS, "from", "21/09/2026")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_FROM)));
        request(KPIS, "from", "2026-9-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_FROM)));
    }

    @Test
    void impossibleCalendarDateIsRejected() throws Exception {
        request(KPIS, "to", "2026-02-30")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_TO)));
    }

    // AC-2: from on or before to, span at most 366 days, defaults still apply

    @Test
    void fromAfterToOnAKpisRequestReturnsA400() throws Exception {
        request(KPIS, "from", "2026-09-21", "to", "2026-09-01")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(FROM_AFTER_TO)));
    }

    @Test
    void fromEqualToToIsAOneDayRangeAndAccepted() throws Exception {
        request(KPIS, "from", "2026-09-21", "to", "2026-09-21")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-09-21"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    @Test
    void aRangeOf366DaysCountingBothEndsIsAccepted() throws Exception {
        // 2026-01-01 to 2027-01-01 is 365 days apart, so 366 counting both ends.
        request(KPIS, "from", "2026-01-01", "to", "2027-01-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-01-01"))
                .andExpect(jsonPath("$.to").value("2027-01-01"));
    }

    @Test
    void aRangeOf367DaysCountingBothEndsIsRejected() throws Exception {
        // 2026-01-01 to 2027-01-02 is 366 days apart, so 367 counting both ends.
        request(KPIS, "from", "2026-01-01", "to", "2027-01-02")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(TOO_LONG)));
    }

    @Test
    void theSpanRuleAppliesToEveryRangeEndpoint() throws Exception {
        for (String path : new String[] {KPIS, ON_TIME, LATE, BY_CATEGORY}) {
            request(path, "from", "2026-01-01", "to", "2027-01-02")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors", contains(TOO_LONG)));
        }
    }

    @Test
    void theDateRulesAppliedToEveryRangeEndpoint() throws Exception {
        for (String path : new String[] {KPIS, ON_TIME, LATE, BY_CATEGORY}) {
            request(path, "from", "next-tuesday")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors", contains(BAD_FROM)));
            request(path, "from", "2026-09-21", "to", "2026-09-01")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors", contains(FROM_AFTER_TO)));
        }
    }

    @Test
    void missingFromUsesTheDefaultStartWhenToIsGiven() throws Exception {
        request(KPIS, "to", "2026-09-10")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-10"));
    }

    @Test
    void missingToUsesTodayWhenFromIsGiven() throws Exception {
        request(KPIS, "from", "2026-09-01")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-09-01"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    @Test
    void blankDateParametersFallBackToTheDefaults() throws Exception {
        request(KPIS, "from", "", "to", "   ")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    @Test
    void noParametersAtAllStillReturnsTheDefaults() throws Exception {
        request(KPIS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-08-22"))
                .andExpect(jsonPath("$.to").value("2026-09-21"));
    }

    // AC-3: limit must be an integer from 1 to 500, default 20

    @Test
    void limitZeroReturnsA400() throws Exception {
        request(LATE, "limit", "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_LIMIT)));
    }

    @Test
    void limit501ReturnsA400() throws Exception {
        request(LATE, "limit", "501")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_LIMIT)));
    }

    @Test
    void negativeAndHugeLimitsReturnA400() throws Exception {
        request(LATE, "limit", "-1")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_LIMIT)));
        request(LATE, "limit", "99999999")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_LIMIT)));
        request(LATE, "limit", "99999999999")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(BAD_LIMIT)));
    }

    @Test
    void nonIntegerLimitsReturnA400() throws Exception {
        for (String raw : new String[] {"abc", "2.5", "10abc", "1e3"}) {
            request(LATE, "limit", raw)
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errors", contains(BAD_LIMIT)));
        }
    }

    @Test
    void limitOneIsTheLowestAcceptedValue() throws Exception {
        request(LATE, "from", "2026-09-14", "to", "2026-09-21", "limit", "1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
    }

    @Test
    void limit500IsTheHighestAcceptedValue() throws Exception {
        request(LATE, "limit", "500")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(greaterThan(20))))
                .andExpect(jsonPath("$", hasSize(lessThanOrEqualTo(500))));
    }

    @Test
    void aMissingOrBlankLimitUsesTheDefaultOf20() throws Exception {
        request(LATE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(20)));
        request(LATE, "limit", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(20)));
    }

    // AC-4: several problems give several entries, and the shape is { "errors": [...] }

    @Test
    void severalProblemsInOneRequestAreAllReported() throws Exception {
        request(LATE, "from", "next-tuesday", "to", "bogus", "limit", "0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasSize(3)))
                .andExpect(jsonPath("$.errors", contains(BAD_FROM, BAD_TO, BAD_LIMIT)));
    }

    @Test
    void fromAfterToAndABadLimitAreBothReported() throws Exception {
        request(LATE, "from", "2026-09-21", "to", "2026-09-01", "limit", "501")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", contains(FROM_AFTER_TO, BAD_LIMIT)));
    }

    @Test
    void theErrorBodyHasOnlyTheErrorsKey() throws Exception {
        request(KPIS, "from", "next-tuesday")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors").isArray())
                .andExpect(jsonPath("$.length()").value(1));
    }

    // Success path: valid input still returns 200 on every endpoint

    @Test
    void validRequestsStillReturn200OnEveryEndpoint() throws Exception {
        request(KPIS, "from", "2026-07-01", "to", "2026-07-31")
                .andExpect(status().isOk());
        request(ON_TIME, "from", "2026-07-01", "to", "2026-07-31")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)));
        request(LATE, "from", "2026-09-14", "to", "2026-09-21", "limit", "5")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));
        request(BY_CATEGORY, "from", "2026-07-01", "to", "2026-07-31")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(5)));
    }

    /** Sends a GET with the given name/value pairs, e.g. {@code request(path, "from", "2026-01-01")}. */
    private ResultActions request(String path, String... nameValuePairs) throws Exception {
        var builder = get(path);
        for (int i = 0; i < nameValuePairs.length; i += 2) {
            builder.param(nameValuePairs[i], nameValuePairs[i + 1]);
        }
        return mvc.perform(builder);
    }
}
