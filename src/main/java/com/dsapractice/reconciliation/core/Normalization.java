package com.dsapractice.reconciliation.core;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;

public final class Normalization {
    private Normalization() {}

    public static String canonicalTxnId(String value) {
        if (value == null) return "";
        String canonical = value.trim().toLowerCase();
        canonical = canonical.replaceAll("^(stripe_|razorpay_|pay_|txn[_]?)", "");
        canonical = canonical.replaceAll("^(stripe_|razorpay_|pay_|txn[_]?)", "");
        return canonical;
    }

    public static long toMinorUnits(String amount, String currency) {
        int fractionDigits = "JPY".equalsIgnoreCase(currency) ? 0 : 2;
        return new BigDecimal(amount.trim())
                .movePointRight(fractionDigits)
                .setScale(0, RoundingMode.HALF_UP)
                .longValueExact();
    }

    public static Instant parseUtc(String value) {
        String trimmed = value.trim();
        if (trimmed.endsWith("Z")) {
            return Instant.parse(trimmed);
        }
        if (trimmed.matches("^\\d{4}-\\d{2}-\\d{2}T.*[+-]\\d{2}:?\\d{2}$")) {
            return java.time.OffsetDateTime.parse(trimmed).toInstant();
        }
        if (trimmed.matches("^\\d{4}-\\d{2}-\\d{2}T.*")) {
            return Instant.parse(trimmed.replace(" ", "T"));
        }
        return java.time.OffsetDateTime.parse(
                trimmed,
                DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss XXX")
        ).withOffsetSameInstant(ZoneOffset.UTC).toInstant();
    }
}
