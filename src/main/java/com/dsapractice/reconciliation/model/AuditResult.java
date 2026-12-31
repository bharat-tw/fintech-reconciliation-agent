package com.dsapractice.reconciliation.model;

import java.time.Instant;
import java.util.List;

public record AuditResult(
        String recordId,
        String traceId,
        Classification classification,
        double confidence,
        String reasoning,
        List<String> evidence,
        boolean llmUsed,
        int tokensIn,
        int tokensOut,
        long latencyMs,
        Instant processedAt
) {}
