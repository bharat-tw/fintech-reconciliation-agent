package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.model.ClassificationResult;
import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;

public interface DiscrepancyClassifier {
    ClassificationResult classify(GatewayRecord gateway, LedgerRecord ledger);
}
