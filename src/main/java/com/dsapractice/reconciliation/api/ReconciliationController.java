package com.dsapractice.reconciliation.api;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.core.DiscrepancyClassifier;
import com.dsapractice.reconciliation.model.Classification;
import com.dsapractice.reconciliation.model.ClassificationResult;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashSet;
import java.util.Set;

@RestController
@RequestMapping("/api/reconciliation")
public class ReconciliationController {
    private final DiscrepancyClassifier classifier;
    private final ReconciliationProperties properties;

    public ReconciliationController(DiscrepancyClassifier classifier,
                                    ReconciliationProperties properties) {
        this.classifier = classifier;
        this.properties = properties;
    }

    @PostMapping("/classify")
    public ClassificationResult classify(@Valid @RequestBody ClassificationRequest request) {
        ClassificationResult result = classifier.classify(request.gateway(), request.ledger());
        Set<String> validEvidence = new HashSet<>();
        validEvidence.add(request.gateway().txnId());
        if (request.ledger() != null) validEvidence.add(request.ledger().ledgerId());

        Classification classification = result.classification();
        if (result.confidence() < properties.confidenceThreshold()) {
            classification = Classification.NEEDS_HUMAN_REVIEW;
        }
        if (result.evidence().stream().anyMatch(id -> !validEvidence.contains(id))) {
            classification = Classification.UNCLASSIFIED;
        }
        return new ClassificationResult(classification, result.confidence(), result.reasoning(),
                result.evidence(), result.tokensIn(), result.tokensOut());
    }

    public record ClassificationRequest(
            @NotNull GatewayRecord gateway,
            LedgerRecord ledger
    ) {}
}
