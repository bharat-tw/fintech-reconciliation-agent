package com.dsapractice.reconciliation.model;

import java.time.Instant;

public record GatewayRecord(
        String txnId,
        long amountMinor,
        String currency,
        Instant createdAt,
        String status,
        String description
) {}
