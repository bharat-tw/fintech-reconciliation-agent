package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.config.ReconciliationProperties;
import com.dsapractice.reconciliation.model.AuditResult;
import com.dsapractice.reconciliation.model.Classification;
import com.dsapractice.reconciliation.model.ClassificationResult;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Component
public class ReconciliationRunner implements ApplicationRunner {
    private final CsvIngestion ingestion;
    private final TransactionMatcher matcher;
    private final DiscrepancyClassifier classifier;
    private final CheckpointStore checkpoints;
    private final ReportWriter reports;
    private final ReconciliationProperties properties;

    public ReconciliationRunner(CsvIngestion ingestion, TransactionMatcher matcher,
                               DiscrepancyClassifier classifier, CheckpointStore checkpoints,
                               ReportWriter reports, ReconciliationProperties properties) {
        this.ingestion = ingestion;
        this.matcher = matcher;
        this.classifier = classifier;
        this.checkpoints = checkpoints;
        this.reports = reports;
        this.properties = properties;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!args.containsOption("gateway") || !args.containsOption("ledger")) {
            return;
        }
        Path gatewayPath = Path.of(args.getOptionValues("gateway").getFirst());
        Path ledgerPath = Path.of(args.getOptionValues("ledger").getFirst());
        String runId = args.containsOption("run-id")
                ? args.getOptionValues("run-id").getFirst()
                : UUID.randomUUID().toString();

        List<GatewayRecord> gatewayRecords = ingestion.readGateway(gatewayPath);
        List<LedgerRecord> ledgerRecords = ingestion.readLedger(ledgerPath);
        Set<String> validEvidence = new HashSet<>();
        gatewayRecords.forEach(record -> validEvidence.add(record.txnId()));
        ledgerRecords.forEach(record -> validEvidence.add(record.ledgerId()));

        List<AuditResult> results = new ArrayList<>();
        int tokensUsed = 0;
        for (GatewayRecord gateway : gatewayRecords) {
            var checkpoint = checkpoints.completed(runId, gateway.txnId());
            if (checkpoint.isPresent()) {
                results.add(checkpoint.get());
                continue;
            }

            long start = System.nanoTime();
            ClassificationResult result;
            boolean llmUsed;
            var match = matcher.findMatch(gateway, ledgerRecords);

            if (match.exact() != null) {
                result = new ClassificationResult(Classification.MATCHED, 1.0,
                        "Exact canonical transaction ID, amount, and currency match.",
                        List.of(gateway.txnId(), match.exact().ledgerId()), 0, 0);
                llmUsed = false;
            } else if (match.candidates().isEmpty()) {
                result = classifier.classify(gateway, null);
                llmUsed = true;
            } else {
                LedgerRecord candidate = match.candidates().getFirst();
                result = classifier.classify(gateway, candidate);
                llmUsed = true;
            }

            tokensUsed += result.tokensIn() + result.tokensOut();
            Classification classification = result.classification();
            if (result.confidence() < properties.confidenceThreshold()) {
                classification = Classification.NEEDS_HUMAN_REVIEW;
            }
            if (result.evidence().stream().anyMatch(id -> !validEvidence.contains(id))) {
                classification = Classification.UNCLASSIFIED;
            }
            if (tokensUsed > properties.tokenBudget()) {
                classification = Classification.UNCLASSIFIED;
            }

            AuditResult audit = new AuditResult(
                    gateway.txnId(),
                    runId,
                    classification,
                    result.confidence(),
                    result.reasoning(),
                    result.evidence(),
                    llmUsed,
                    result.tokensIn(),
                    result.tokensOut(),
                    (System.nanoTime() - start) / 1_000_000,
                    Instant.now()
            );
            checkpoints.save(runId, audit);
            results.add(audit);
        }
        reports.write(results);
        results.forEach(result -> System.out.printf("%s | %s | %.2f%n",
                result.recordId(), result.classification(), result.confidence()));
    }
}
