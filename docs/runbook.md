# Operations Runbook

## Run

```bash
mvn spring-boot:run -Dspring-boot.run.arguments="--gateway=DATA.csv --ledger=LEDGER.csv --run-id=RUN"
```

## Resume

Use the same `--run-id` after an interruption. Completed `(run_id, record_id)` pairs are loaded from SQLite and not processed again.

## API Failure

Set `RECONCILIATION_PROVIDER=mock` to continue without external inference. The Anthropic provider requires `ANTHROPIC_API_KEY`. API failures remain explicit and must be investigated; the POC does not silently return a fabricated classification.

## Budget

`reconciliation.token-budget` defaults to 200,000 tokens. When exceeded, new classifications become `UNCLASSIFIED` and the partial report is written.

## Outputs

- `out/audit_trail.json`
- `out/reconciliation_report.csv`
- `out/summary.html`
- `out/checkpoints.db`
