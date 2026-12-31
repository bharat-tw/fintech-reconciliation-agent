package com.dsapractice.reconciliation.provider;

import com.dsapractice.reconciliation.model.Classification;
import com.dsapractice.reconciliation.model.ClassificationResult;
import com.dsapractice.reconciliation.model.GatewayRecord;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MockClassifierTest {
    @Test
    void classifiesMissingLedger() {
        GatewayRecord gateway = new GatewayRecord("1003", 80000, "INR",
                java.time.Instant.parse("2026-12-31T10:10:00Z"), "failed", "");
        ClassificationResult result = new MockClassifier().classify(gateway, null);
        assertEquals(Classification.MISSING_IN_LEDGER, result.classification());
    }
}
