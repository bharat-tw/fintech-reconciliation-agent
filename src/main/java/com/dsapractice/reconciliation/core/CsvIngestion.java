package com.dsapractice.reconciliation.core;

import com.dsapractice.reconciliation.model.GatewayRecord;
import com.dsapractice.reconciliation.model.LedgerRecord;
import com.opencsv.CSVReaderHeaderAware;
import org.springframework.stereotype.Component;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Component
public class CsvIngestion {
    public List<GatewayRecord> readGateway(Path path) throws Exception {
        try (Reader reader = Files.newBufferedReader(path)) {
            CSVReaderHeaderAware csv = new CSVReaderHeaderAware(reader);
            List<GatewayRecord> records = new ArrayList<>();
            Map<String, String> row;
            while ((row = csv.readMap()) != null) {
                String txnId = required(row, "txn_id", path);
                String amount = required(row, "amount", path);
                String currency = required(row, "currency", path).toUpperCase();
                records.add(new GatewayRecord(
                        Normalization.canonicalTxnId(txnId),
                        Normalization.toMinorUnits(amount, currency),
                        currency,
                        Normalization.parseUtc(required(row, "created_at", path)),
                        value(row, "status"),
                        value(row, "description")
                ));
            }
            return records;
        }
    }

    public List<LedgerRecord> readLedger(Path path) throws Exception {
        try (Reader reader = Files.newBufferedReader(path)) {
            CSVReaderHeaderAware csv = new CSVReaderHeaderAware(reader);
            List<LedgerRecord> records = new ArrayList<>();
            Map<String, String> row;
            while ((row = csv.readMap()) != null) {
                String amount = required(row, "amount_minor", path);
                String currency = required(row, "currency", path).toUpperCase();
                String ledgerId = required(row, "ledger_id", path);
                records.add(new LedgerRecord(
                        ledgerId,
                        value(row, "order_ref"),
                        Long.parseLong(amount),
                        currency,
                        Normalization.parseUtc(required(row, "booked_at", path)),
                        value(row, "remarks")
                ));
            }
            return records;
        }
    }

    private static String required(Map<String, String> row, String key, Path path) {
        String value = value(row, key);
        if (value.isBlank()) throw new IllegalArgumentException(
                "Missing required column value '" + key + "' in " + path
        );
        return value;
    }

    private static String value(Map<String, String> row, String key) {
        String value = row.get(key);
        return value == null ? "" : value.trim();
    }
}
