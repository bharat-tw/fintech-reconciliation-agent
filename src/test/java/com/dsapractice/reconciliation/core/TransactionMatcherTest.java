package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransactionMatcherTest {
    @Test
    void findsExactMatch() {
        ReconciliationProperties properties = new ReconciliationProperties(
                1, 30, 0.7, 2, 200000, "mock",
                new ReconciliationProperties.Anthropic("", "test"),
                "out/test.db", "out");
        TransactionMatcher matcher = new TransactionMatcher(properties);
        GatewayRecord gateway = new GatewayRecord("1001", 125000, "USD",
                Instant.parse("2026-12-31T10:00:00Z"), "succeeded", "");
        LedgerRecord ledger = new LedgerRecord("ledger_1", "txn1001", 125000, "USD",
                Instant.parse("2026-12-31T10:01:00Z"), "");

        assertNotNull(matcher.findMatch(gateway, List.of(ledger)).exact());
    }
}
