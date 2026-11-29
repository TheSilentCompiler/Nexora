package com.nexora.ui;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Locale;

/** Converts student-friendly local AM/PM times to the UTC format expected by Nexora's API. */
final class LocalTimeFormat {
    private static final DateTimeFormatter FRIENDLY = DateTimeFormatter
        .ofPattern("dd MMM uuuu, hh:mm a", Locale.ENGLISH)
        .withResolverStyle(ResolverStyle.STRICT);

    private LocalTimeFormat() {}

    static String show(String raw) {
        if (raw == null || raw.isBlank() || raw.equalsIgnoreCase("null")) return "—";
        try {
            return FRIENDLY.format(Instant.parse(raw).atZone(ZoneId.systemDefault()));
        } catch (DateTimeParseException ex) {
            return raw;
        }
    }

    static String toIso(String text) {
        if (text == null || text.isBlank()) return "";
        String value = text.trim();
        // Older records/forms might still contain valid UTC ISO values.
        try { return Instant.parse(value).toString(); }
        catch (DateTimeParseException ignored) { }
        try {
            LocalDateTime local = LocalDateTime.parse(value, FRIENDLY);
            ZonedDateTime localZoned = local.atZone(ZoneId.systemDefault());
            return localZoned.toInstant().toString();
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Enter the date and time like 30 Nov 2026, 08:00 PM");
        }
    }

    static String source(String entityType) {
        return switch (entityType) {
            case "ASSIGNMENT" -> "Assignment";
            case "PERSONAL_TASK" -> "Personal task";
            case "QUIZ" -> "Quiz";
            default -> entityType == null || entityType.isBlank() ? "Unknown" : entityType;
        };
    }

    static String message(String raw) {
        if (raw == null) return "";
        int separator = raw.lastIndexOf(" — ");
        if (separator < 0) return raw;
        String datePart = raw.substring(separator + 3).trim();
        String friendlyDate = show(datePart);
        return friendlyDate.equals(datePart) ? raw : raw.substring(0, separator + 3) + friendlyDate;
    }
}
