package com.marlowefinch.ops;

import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks the query parameters of the /api endpoints in one place (TODO-232).
 *
 * Problems are collected rather than thrown one at a time, so a request with several bad
 * parameters gets all of them back. Read the parameters, then call {@link #throwIfInvalid()}
 * before using the results. The returned values are only meaningful when no error was recorded.
 */
final class QueryValidator {

    static final int MIN_LIMIT = 1;
    static final int MAX_LIMIT = 500;

    private final Clock clock;
    private final List<String> errors = new ArrayList<>();

    QueryValidator(Clock clock) {
        this.clock = clock;
    }

    /**
     * Resolves {@code from} and {@code to}, applying the defaults when they are missing or blank.
     * When one bound is missing, its default is compared with the other bound as usual.
     *
     * @return the range, or {@code null} if a bound was malformed or the range was invalid
     */
    DateRange dateRange(String from, String to) {
        LocalDate today = LocalDate.now(clock);
        LocalDate start = parseDate("from", from, today.minusDays(DateRange.DEFAULT_DAYS));
        LocalDate end = parseDate("to", to, today);
        if (start == null || end == null) {
            return null;
        }
        if (start.isAfter(end)) {
            errors.add("from must be on or before to");
            return null;
        }
        if (ChronoUnit.DAYS.between(start, end) + 1 > DateRange.MAX_DAYS) {
            errors.add("the range from from to to may span at most " + DateRange.MAX_DAYS + " days");
            return null;
        }
        return new DateRange(start, end);
    }

    /**
     * Reads {@code limit}, applying the default when it is missing or blank.
     *
     * @return the limit, or {@code fallback} if the value was not an integer in range
     */
    int limit(String raw, int fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            int value = Integer.parseInt(raw);
            if (value >= MIN_LIMIT && value <= MAX_LIMIT) {
                return value;
            }
        } catch (NumberFormatException ignored) {
            // fall through to the error below
        }
        errors.add("limit must be an integer between " + MIN_LIMIT + " and " + MAX_LIMIT);
        return fallback;
    }

    /** @throws InvalidRequestException carrying every problem found, if there were any */
    void throwIfInvalid() {
        if (!errors.isEmpty()) {
            throw new InvalidRequestException(List.copyOf(errors));
        }
    }

    private LocalDate parseDate(String name, String raw, LocalDate fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        try {
            return LocalDate.parse(raw);
        } catch (DateTimeParseException e) {
            errors.add(name + " must be an ISO date (YYYY-MM-DD)");
            return null;
        }
    }
}
