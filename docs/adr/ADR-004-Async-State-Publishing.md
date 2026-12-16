# ADR-004 — Async state publishing

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 1 — Fundamental architecture |
| **Relates to** | ADR-025 (Publisher interface), ADR-027 (Audit storage), ADR-044 (write modes) |

## Context

Every node transition generates an audit event (completion, failure or termination, ADR-027) that must be persisted to TimescaleDB. If this write is synchronous — blocking the processor before it publishes the next envelope — the database becomes the throughput bottleneck for the entire system. This negates the horizontal scaling benefit of the orchestrator-free design.

## Decision

State events are published asynchronously by default (write mode `async`, ADR-044). The processor does not wait for the write to complete before publishing the outgoing envelope. Where persistence and transport share a transaction, the write mode is `transactional` instead: the event is written in the step's transaction, without lag. Processes with `auditCertification` (ADR-030) require `transactional`.

The audit trail in TimescaleDB may lag behind the actual execution position by a small, bounded interval. This is acceptable because:

- Kafka provides at-least-once delivery guarantees on the execution path.
- The audit trail is used for compliance queries, monitoring, and debugging — not for routing decisions. No processor reads from TimescaleDB during execution.
- The lag of the asynchronous audit write is a monitored metric; excessive lag triggers an alert (metrics are not built yet, see the validation).

## Consequences

**Positive:**
- Database writes do not block the hot path.
- Throughput is bounded by Kafka partition count and processor count, not by TimescaleDB write latency.
- The Publisher can batch and buffer audit writes internally.

**Negative:**
- Eventual consistency on state queries. A process that has already advanced three nodes may still show as being at node one in the audit trail.
- State lag must be monitored and alerted on.
- Payload at the time of each event must be captured at publish time (before the envelope is mutated by subsequent nodes), not at write time.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Partial |

**Evidence**

- The Publisher persists after sending (`kits/java/runtime/src/main/java/dev/negotex/runtime/publisher/DefaultPublisher.java:38`).

**Deviations and proposed changes**

- The audit write is not asynchronous: `TimescaleEnvelopeEventWriter` carries `@Async`, but `@EnableAsync` is absent from `kits/`, so the write runs on the hot path. Neither write mode of ADR-044 is implemented.
- No `transactional` write mode exists (ADR-044, ADR-047).
- Lag of the audit write is not measured or alerted on: searched `kits/` for Micrometer / `MeterRegistry`, no hits. Proposed: expose writer lag as a metric.
