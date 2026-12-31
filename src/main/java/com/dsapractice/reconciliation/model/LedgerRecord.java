package com.dsapractice.reconciliation.model;

import java.time.Instant;

public record LedgerRecord(
        String ledgerId,
        String orderRef,
        long amountMinor,
        String currency,
        Instant bookedAt,
        String remarks
) {}
