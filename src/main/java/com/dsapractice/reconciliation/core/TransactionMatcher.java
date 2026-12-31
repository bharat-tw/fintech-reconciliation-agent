package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Component
public class TransactionMatcher {
    private final ReconciliationProperties properties;

    public TransactionMatcher(ReconciliationProperties properties) {
        this.properties = properties;
    }

    public MatchResult findMatch(GatewayRecord gateway, List<LedgerRecord> ledger) {
        Optional<LedgerRecord> exact = ledger.stream()
                .filter(item -> Normalization.canonicalTxnId(item.orderRef()).equals(gateway.txnId()))
                .filter(item -> item.amountMinor() == gateway.amountMinor())
                .filter(item -> item.currency().equals(gateway.currency()))
                .findFirst();
        if (exact.isPresent()) return MatchResult.exact(exact.get());

        List<LedgerRecord> candidates = new ArrayList<>();
        for (LedgerRecord item : ledger) {
            boolean amountClose = Math.abs(item.amountMinor() - gateway.amountMinor())
                    <= properties.amountToleranceMinor();
            boolean currencyMatches = item.currency().equals(gateway.currency());
            long minutes = Math.abs(Duration.between(gateway.createdAt(), item.bookedAt()).toMinutes());
            boolean timeClose = minutes <= properties.timestampToleranceMinutes();
            boolean idClose = Normalization.canonicalTxnId(item.orderRef()).equals(gateway.txnId());
            if (currencyMatches && (idClose || (amountClose && timeClose))) {
                candidates.add(item);
            }
        }
        return MatchResult.candidates(candidates);
    }

    public record MatchResult(LedgerRecord exact, List<LedgerRecord> candidates) {
        public static MatchResult exact(LedgerRecord record) {
            return new MatchResult(record, List.of(record));
        }
        public static MatchResult candidates(List<LedgerRecord> candidates) {
            return new MatchResult(null, candidates);
        }
    }
}
