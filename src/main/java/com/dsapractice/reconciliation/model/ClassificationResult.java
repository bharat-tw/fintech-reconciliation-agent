package com.dsapractice.reconciliation.model;

import java.util.List;

public record ClassificationResult(
        Classification classification,
        double confidence,
        String reasoning,
        List<String> evidence,
        int tokensIn,
        int tokensOut
) {}
