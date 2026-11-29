package com.nexora.ui;

import java.time.Instant;
import java.time.format.DateTimeParseException;

/** Human-readable quiz labels, following the Dashboard's date-selection rule. */
final class QuizStatusText {
    private QuizStatusText() {}

    /** Use the scheduled time when present; otherwise use the deadline. */
    static String effectiveDate(String scheduledAt, String deadlineAt) {
        if (scheduledAt != null && !scheduledAt.isBlank() && !scheduledAt.equalsIgnoreCase("null")) {
            return scheduledAt;
        }
        return deadlineAt == null ? "" : deadlineAt;
    }

    static String status(boolean completed, String scheduledAt, String deadlineAt) {
        return statusAt(completed, scheduledAt, deadlineAt, Instant.now());
    }

    /** Explicit 'now' makes date comparisons easy to test without changing system time. */
    static String statusAt(boolean completed, String scheduledAt, String deadlineAt, Instant now) {
        if (completed) return "COMPLETED";
        String effective = effectiveDate(scheduledAt, deadlineAt);
        if (effective.isBlank() || effective.equalsIgnoreCase("null")) return "NOT SCHEDULED";
        try {
            return Instant.parse(effective).isBefore(now)
                    ? "PAST DATE · NOT MARKED COMPLETE" : "UPCOMING";
        } catch (DateTimeParseException ignored) {
            return "DATE NEEDS REVIEW";
        }
    }
}
