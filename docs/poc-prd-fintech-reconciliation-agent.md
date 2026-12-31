# POC PRD: Fintech AI Reconciliation Agent

**Document Version:** 1.0
**Author:** Bharat
**Date:** 2026-12-31
**Status:** Draft for POC
**Target Audience:** Engineering, Product, Hiring Managers / Interview Reviewers

---

## 1. Executive Summary

This POC validates whether an LLM-powered Agent can automate **multi-source financial transaction reconciliation** — a task that is currently manual, error-prone, and expensive for fintech operations teams.

The POC is designed as a **portfolio-grade production prototype**, not a demo. It must demonstrate end-to-end ownership: ingestion, Agent orchestration, evaluation, observability, cost control, and failure recovery.

**Success criteria in one sentence:** Given settlement files from two payment gateways and an internal ledger, the system produces a reconciliation report with ≥90% accuracy, full audit trail, and documented cost per run.

---

## 2. Problem Statement

Fintech operations teams reconcile transactions across:

- Payment gateway settlement files (Stripe, Razorpay, Adyen, etc.)
- Internal ledger / order database
- Bank statements

Pain points:

- Unstructured discrepancy descriptions (free-text remarks, varying formats)
- Timezone offsets and currency rounding mismatches
- Gateway retries causing duplicate entries (429 / timeout retries)
- Manual review of exceptions takes hours per day
- No audit trail of why a discrepancy was classified a certain way

**Why now:** LLMs can parse unstructured discrepancy descriptions and propose classifications, but only if wrapped in production-grade engineering: idempotency, retries, guardrails, evaluation, and cost control. This is exactly the skill gap the POC targets.

---

## 3. Goals and Non-Goals

### Goals

1. Ingest settlement files from **two sources** (mock Stripe CSV + internal ledger CSV).
2. Use an **LLM Agent** to classify discrepancies (matched / amount mismatch / missing in ledger / duplicate / timing difference).
3. Produce a **structured reconciliation report** with confidence scores and audit trail.
4. Implement **evaluation harness** with golden dataset (≥50 labeled cases).
5. Implement **observability**: trace every Agent step, tool call, token count, latency.
6. Implement **cost control**: per-run token budget, caching, batch inference where possible.
7. Implement **failure recovery**: idempotent checkpointing, retry with backoff, graceful degradation when LLM API fails.

### Non-Goals

- Real money movement or ledger writes
- Real gateway API integration (use mock/sanitized data)
- Multi-tenant production deployment
- Fine-tuning models
- UI beyond a CLI report and a simple HTML summary

---

## 4. Target Users

| User | Need |
|---|---|
| Fintech operations analyst | Reduce manual reconciliation time; trust the output via audit trail |
| Engineering reviewer (interviewer) | Assess production-grade AI engineering judgment |
| Pramir (author) | Demonstrate fintech + AI/LLM capability for SDE 3 / AI Engineer roles |

---

## 5. Scope

### In Scope (POC)

- CSV ingestion (two gateway formats + internal ledger)
- Normalization layer (timezone, currency, transaction ID canonicalization)
- LangGraph-based Agent with tools:
  - `fetch_gateway_records`
  - `fetch_ledger_records`
  - `match_transactions`
  - `classify_discrepancy`
  - `lookup_historical_pattern`
- Evaluation harness with golden set
- Observability (LangSmith or OpenTelemetry + structured logs)
- Cost tracking (token usage per run, per classification)
- Dockerized deployment
- README with ADR (Architecture Decision Record) and ops runbook

### Out of Scope

- Real-time streaming ingestion
- Human-in-the-loop UI
- Model fine-tuning
- Multi-currency FX conversion beyond normalization

---

## 6. Architecture Overview

```text
┌─────────────┐ ┌─────────────┐ ┌─────────────┐
│ Stripe CSV  │ │ Razorpay CSV│ │ Ledger CSV  │
└──────┬──────┘ └──────┬──────┘ └──────┬──────┘
       │               │               │
       └───────────────┬───────────────┘
                       ▼
┌──────────────────────────────────────┐
│ Normalization Layer                  │
│ - timezone → UTC                     │
│ - currency → minor units             │
│ - txn ID canonicalization            │
└──────────────────┬───────────────────┘
                   ▼
┌──────────────────────────────────────┐
│ Reconciliation Agent                 │
│ (LangGraph state machine)            │
│ Tools:                               │
│ - match_transactions                 │
│ - classify_discrepancy               │
│ - lookup_historical_pattern          │
└──────────────────┬───────────────────┘
                   ▼
┌──────────────────────────────────────┐
│ Guardrails & Validation              │
│ - Pydantic output schema             │
│ - confidence threshold gate          │
│ - hallucination check                │
└──────────────────┬───────────────────┘
                   ▼
┌──────────────────────────────────────┐
│ Report Generator                     │
│ - JSON audit trail                   │
│ - HTML summary                       │
│ - CLI table                          │
└──────────────────────────────────────┘
```

**Key design decision:** The Agent does **not** directly touch money or ledger writes. It only proposes classifications; deterministic code handles matching where possible, and the LLM is invoked only for ambiguous/unstructured cases. This keeps cost low and auditability high.

---

## 7. Functional Requirements

### FR-1: Ingestion

- Support CSV upload via CLI argument or mounted volume.
- Validate schema; reject malformed rows with line-level error report.

### FR-2: Normalization

- Convert all timestamps to UTC ISO-8601.
- Convert amounts to integer minor units (paise/cents).
- Canonicalize transaction IDs (strip prefixes, lowercase).

### FR-3: Deterministic Matching First

- Exact match on (canonical_txn_id, amount, currency) → auto-match, no LLM call.
- Fuzzy match on amount ± tolerance and timestamp window → candidate pair for LLM classification.

### FR-4: LLM Classification

- For unmatched/candidate pairs, invoke Agent with structured prompt.
- Output schema (Pydantic):

```json
{
  "classification": "amount_mismatch | missing_in_ledger | duplicate | timing_difference | matched",
  "confidence": 0.0,
  "reasoning": "string",
  "evidence": ["record_id_1", "record_id_2"]
}
```

Reject outputs failing schema validation; retry once with error feedback.

### FR-5: Guardrails

- Confidence < 0.7 → route to `needs_human_review` bucket.
- Reasoning must cite evidence record IDs; if not, reject.
- Max 2 retries per record; then fallback to `unclassified`.

### FR-6: Evaluation

- Golden dataset: 50+ labeled cases covering all 5 classifications.
- Metrics: accuracy, precision/recall per class, schema-valid rate, hallucination rate (evidence ID not in input).
- Eval runnable via `make eval`.

### FR-7: Observability

- Structured JSON logs per record: `trace_id`, `tokens_in`, `tokens_out`, `latency_ms`, `tool_calls`, `classification`, `confidence`.
- Optional LangSmith integration (feature-flagged).

### FR-8: Cost Control

- Per-run token budget (configurable, default 200k tokens).
- Cache LLM responses by (prompt_hash, model) for eval reruns.
- Hard stop when budget exceeded; partial report with `budget_exceeded` flag.

### FR-9: Failure Recovery

- Idempotent checkpointing: each processed record persisted to SQLite with status.
- Resume from checkpoint on restart.
- Retry with exponential backoff on LLM API 429/5xx (max 3 attempts).

### FR-10: Reporting

- JSON audit trail (full evidence chain).
- HTML summary (counts per classification, confidence distribution, cost).
- CLI table for quick review.

---

## 8. Non-Functional Requirements

| Category | Requirement |
|---|---|
| Performance | 1,000 records processed in < 5 minutes (excluding LLM latency variance) |
| Reliability | Checkpoint resume tested; no duplicate processing on restart |
| Cost | < $0.50 per 1,000 records at default model tier |
| Security | No real PII; sanitized mock data only; API keys via env vars |
| Portability | Docker Compose one-command startup |
| Maintainability | ADR document; ops runbook; type hints; ≥70% test coverage on core logic |

---

## 9. Tech Stack

| Layer | Choice | Rationale |
|---|---|---|
| Language | Python 3.11+ | Ecosystem for LLM + data |
| Agent framework | LangGraph | Explicit state machine, auditable |
| LLM | Gemini 2.5 Flash / GPT-4o-mini (configurable) | Cost-effective for classification |
| Validation | Pydantic v2 | Schema enforcement |
| Storage | SQLite (checkpoint) + CSV (input/output) | Zero-infra POC |
| Observability | Structured logs + optional LangSmith | Traceability |
| Testing | pytest + golden eval harness | Reproducibility |
| Deployment | Docker Compose | One-command startup |
| Web summary | Jinja2 HTML | Lightweight reporting |

---

## 10. Data Design

### Input schemas

Gateway CSV (Stripe-like):

```text
txn_id,amount,currency,created_at,status,description
```

Ledger CSV:

```text
ledger_id,order_ref,amount_minor,currency,booked_at,remarks
```

### Golden dataset

`eval/golden_cases.jsonl` — 50+ records with `input_pair` and `expected_classification`.

Split: 30 dev, 20 holdout (not used during prompt iteration).

### Output

- `out/audit_trail.json` — per-record full trace
- `out/summary.html` — human-readable
- `out/reconciliation_report.csv` — classification + confidence + evidence

---

## 11. Evaluation Plan

| Metric | Target | Method |
|---|---|---|
| Overall accuracy | ≥ 90% | Golden holdout set |
| Per-class recall | ≥ 85% for each of 5 classes | Confusion matrix |
| Schema-valid rate | 100% | Pydantic validation log |
| Hallucination rate | < 2% | Evidence ID not present in input |
| Cost per 1,000 records | < $0.50 | Token accounting |
| Resume correctness | 0 duplicate processing | Restart test |

Prompt iteration uses only dev split; holdout touched once at end.

---

## 12. Milestones

| Phase | Deliverable | Duration |
|---|---|---|
| M1 | Ingestion + normalization + deterministic matching | Week 1 |
| M2 | Agent + tools + Pydantic guardrails | Week 2 |
| M3 | Golden dataset + eval harness | Week 3 |
| M4 | Observability + cost control + checkpointing | Week 4 |
| M5 | Docker + README + ADR + ops runbook + holdout eval | Week 5 |

---

## 13. Risks and Mitigations

| Risk | Impact | Mitigation |
|---|---|---|
| LLM misclassifies ambiguous cases | Accuracy drop | Confidence gate + human review bucket |
| Token cost exceeds budget | Cost overrun | Budget hard stop + caching + deterministic-first matching |
| Hallucinated evidence IDs | Trust loss | Evidence validation against input; reject + retry |
| API rate limits / outages | Run failure | Backoff retry + checkpoint resume + fallback to unclassified |
| Prompt overfitting to dev set | Inflated accuracy | Holdout split untouched until final eval |

---

## 14. Success Criteria (POC Exit)

The POC is considered successful if all of the following hold on the holdout set:

- [ ] Overall accuracy ≥ 90%
- [ ] Every class recall ≥ 85%
- [ ] Schema-valid rate = 100%
- [ ] Hallucination rate < 2%
- [ ] Cost per 1,000 records < $0.50
- [ ] Restart test shows zero duplicate processing
- [ ] `docker compose up` runs end-to-end with a single command
- [ ] README, ADR, and ops runbook present and complete

---

## 15. Deliverables Checklist

- [ ] Source code repository (public)
- [ ] `docker-compose.yml` with one-command startup
- [ ] Golden dataset (`eval/golden_cases.jsonl`)
- [ ] Eval report on holdout set
- [ ] ADR document (`docs/adr-001-architecture.md`)
- [ ] Ops runbook (`docs/runbook.md`)
- [ ] Sample output: audit trail JSON, HTML summary, reconciliation CSV
- [ ] README with architecture diagram and cost/latency numbers

---

## 16. Interview Talking Points (Why This POC Matters)

This POC is designed to answer the exact questions fintech AI interviews ask:

- "How do you prevent hallucinated classifications?" → Evidence ID validation + confidence gate + Pydantic schema.
- "How do you control cost?" → Deterministic-first matching, caching, per-run token budget, batch where possible.
- "How do you handle LLM API failures?" → Idempotent checkpointing, exponential backoff, graceful unclassified fallback.
- "How do you know it works?" → Golden dataset with dev/holdout split, per-class recall, hallucination rate.
- "Why LangGraph and not a simple prompt?" → Explicit state machine, auditable tool calls, resumable checkpoints.
- "What's your latency budget?" → 1,000 records < 5 min; LLM called only for ambiguous cases.

---

## 17. Appendix: Sample Prompt Template

```text
You are a financial reconciliation classifier. You will receive:
- One gateway transaction record (JSON)
- One ledger record (JSON) or null
- Context: currency, timezone-normalized timestamps

Classify the discrepancy into exactly one of:
- matched
- amount_mismatch
- missing_in_ledger
- duplicate
- timing_difference

Rules:
- Cite evidence record IDs in the "evidence" array.
- If ledger record is null, classification must be "missing_in_ledger".
- If amounts differ by more than rounding tolerance, classification must be "amount_mismatch".
- Confidence must reflect ambiguity; below 0.7 will be routed to human review.

Return JSON only, matching the provided schema.
```

---
