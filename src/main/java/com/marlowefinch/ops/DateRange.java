package com.marlowefinch.ops;

import java.time.LocalDate;

/**
 * A closed date range for the query endpoints.
 *
 * Both bounds default to "the last 30 days ending today". Parsing and range rules live in
 * {@link QueryValidator}, so this record stays a plain value that the repositories can trust.
 */
public record DateRange(LocalDate from, LocalDate to) {

    public static final int DEFAULT_DAYS = 30;

    /** Maximum number of days in a range, counting both ends (TODO-232). */
    public static final int MAX_DAYS = 366;
}
