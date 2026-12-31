package com.dsapractice.reconciliation.model;

public enum Classification {
    MATCHED,
    AMOUNT_MISMATCH,
    MISSING_IN_LEDGER,
    DUPLICATE,
    TIMING_DIFFERENCE,
    NEEDS_HUMAN_REVIEW,
    UNCLASSIFIED
}
