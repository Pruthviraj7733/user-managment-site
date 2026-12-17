package com.nexora.util;

import java.time.*;
import java.time.format.DateTimeParseException;
import java.util.Map;

/** Normalizes a single submitted value for each field. */
public record Fields(Map<String,String[]> values) {
    public String get(String key) {
        String[] v = values.get(key);
        if (v==null) return "";
        if (v.length!=1) throw new IllegalArgumentException("Duplicate form field.");
        return v[0];
    }

    public String text(String key, int max) {
        String v = get(key).strip();
        if (v.length()>max || v.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Check the text length and remove control characters.");
        return v;
    }

    public long id(String key) {
        try {
            long value = Long.parseLong(get(key));
            if (value>0) return value;
        } catch (NumberFormatException ignored) {}
        throw new IllegalArgumentException("Choose a valid record.");
    }

    public Long optionalId(String key) { return get(key).isBlank()?null:id(key); }

    public LocalDate date(String key) {
        try {
            LocalDate d = LocalDate.parse(get(key));
            if (d.getYear()>=1900 && d.getYear()<=9999) return d;
        } catch (DateTimeParseException ignored) {}
        throw new IllegalArgumentException("Choose a valid date.");
    }

    public OffsetDateTime time(String key) {
        try {
            return LocalDateTime.parse(get(key)).atOffset(ZoneOffset.UTC);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Enter a valid date and time.");
        }
    }
}
