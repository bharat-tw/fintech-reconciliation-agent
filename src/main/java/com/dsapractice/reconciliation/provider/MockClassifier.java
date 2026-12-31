package com.dsapractice.reconciliation.provider;

import com.dsapractice.reconciliation.core.DiscrepancyClassifier;
import com.dsapractice.reconciliation.model.Classification;
import com.dsapractice.reconciliation.model.ClassificationResult;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;

@Component
@ConditionalOnProperty(name = "reconciliation.provider", havingValue = "mock", matchIfMissing = true)
public class MockClassifier implements DiscrepancyClassifier {
    @Override
    public ClassificationResult classify(GatewayRecord gateway, LedgerRecord ledger) {
        if (ledger == null) {
            return new ClassificationResult(Classification.MISSING_IN_LEDGER, 0.95,
                    "No ledger record exists for gateway transaction.",
                    List.of(gateway.txnId()), 0, 0);
        }
        if (!gateway.currency().equals(ledger.currency())) {
            return new ClassificationResult(Classification.AMOUNT_MISMATCH, 0.90,
                    "The gateway and ledger currencies differ.",
                    List.of(gateway.txnId(), ledger.ledgerId()), 0, 0);
        }
        if (gateway.amountMinor() != ledger.amountMinor()) {
            return new ClassificationResult(Classification.AMOUNT_MISMATCH, 0.92,
                    "Gateway and ledger amounts differ.",
                    List.of(gateway.txnId(), ledger.ledgerId()), 0, 0);
        }
        long minutes = Math.abs(Duration.between(gateway.createdAt(), ledger.bookedAt()).toMinutes());
        if (minutes > 30) {
            return new ClassificationResult(Classification.TIMING_DIFFERENCE, 0.88,
                    "The timestamp difference exceeds the reconciliation window.",
                    List.of(gateway.txnId(), ledger.ledgerId()), 0, 0);
        }
        return new ClassificationResult(Classification.MATCHED, 0.99,
                "Amounts and currencies match and timestamps are close.",
                List.of(gateway.txnId(), ledger.ledgerId()), 0, 0);
    }
}
