# ADR 001: Deterministic-First Reconciliation

## Decision

Use Spring Boot and Java 21 for a deterministic reconciliation pipeline with a replaceable classifier provider. LangGraph-style state is represented as explicit service steps rather than an external agent runtime.

## Rationale

- Exact matches should never require model inference.
- Spring JDBC and SQLite provide portable idempotent checkpointing.
- A provider interface keeps mock, Anthropic, Bedrock, and Vertex implementations isolated.
- Pydantic-equivalent safety is provided by Java records and Jackson/validation guards.

## Consequences

Ambiguous cases require provider configuration. The mock provider enables local development and deterministic tests. Anthropic API credentials must be supplied separately.
