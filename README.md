# Fintech Reconciliation Agent POC

Spring Boot POC for deterministic-first financial transaction reconciliation. It normalizes gateway and ledger CSV files, performs exact matching without an LLM, validates ambiguous classifications, checkpoints results in SQLite, and creates JSON, CSV, and HTML reports.

## Run

```bash
make build
mvn spring-boot:run
```

The local API listens on `http://localhost:8080`. To process the sample CSV files and generate reports:

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--gateway=data/sample_gateway.csv --ledger=data/sample_ledger.csv --run-id=demo"
```

Reports are written to `out/`. Restart with the same `--run-id` to verify checkpoint resume.

Classify a sample pair over HTTP:

```bash
curl -X POST http://localhost:8080/api/reconciliation/classify \
  -H 'Content-Type: application/json' \
  -d '{
    "gateway": {
      "txnId": "1001",
      "amountMinor": 125000,
      "currency": "USD",
      "createdAt": "2026-12-31T10:00:00Z",
      "status": "succeeded",
      "description": "sample payment"
    },
    "ledger": {
      "ledgerId": "ledger_001",
      "orderRef": "1001",
      "amountMinor": 125000,
      "currency": "USD",
      "bookedAt": "2026-12-31T10:01:00Z",
      "remarks": "booked"
    }
  }'
```

## Docker

```bash
docker compose up --build
```

## Anthropic API

The default provider is Anthropic. Set an API key before making model-backed classifications:

```bash
export ANTHROPIC_API_KEY='your-rotated-key'
export ANTHROPIC_WORKSPACE_ID='your-workspace-id'
make run
```

For an API key that is not scoped to a workspace, `ANTHROPIC_WORKSPACE_ID` is required. Workspace-scoped keys can leave it unset.

To run offline with the deterministic mock classifier, explicitly set:

```bash
RECONCILIATION_PROVIDER=mock make run
```

Claude Code credentials are for the Claude Code CLI; this POC requires an Anthropic API key or a Bedrock/Vertex-backed provider.

## Tests

```bash
make test
make eval
```
