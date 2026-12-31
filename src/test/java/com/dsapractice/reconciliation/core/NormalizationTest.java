package com.dsapractice.reconciliation.core;

import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NormalizationTest {
    @Test
    void canonicalizesTransactionIds() {
        assertEquals("1001", Normalization.canonicalTxnId("Stripe_txn1001"));
    }

    @Test
    void convertsAmountsToMinorUnits() {
        assertEquals(125000L, Normalization.toMinorUnits("1250.00", "USD"));
        assertEquals(800L, Normalization.toMinorUnits("800", "JPY"));
    }

    @Test
    void parsesUtcTimestamp() {
        assertEquals(Instant.parse("2026-12-31T10:00:00Z"),
                Normalization.parseUtc("2026-12-31T10:00:00Z"));
    }
}
