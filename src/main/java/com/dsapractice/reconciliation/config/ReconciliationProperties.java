package com.dsapractice.reconciliation.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "reconciliation")
public record ReconciliationProperties(
        long amountToleranceMinor,
        long timestampToleranceMinutes,
        double confidenceThreshold,
        int maxRetries,
        int tokenBudget,
        String provider,
        Anthropic anthropic,
        String sqlitePath,
        String outDir
) {
    public record Anthropic(String apiKey, String model, String workspaceId) {}
}
