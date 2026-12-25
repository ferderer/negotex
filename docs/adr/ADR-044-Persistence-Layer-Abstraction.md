# ADR-044 — Persistence layer abstraction and audit write modes

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-004 (state publishing), ADR-027 (audit storage), ADR-030 (consistency contracts), ADR-043 (transport layer abstraction), ADR-046 (guarantees and resolution), ADR-047 (PostgreSQL adapter) |

## Context

ADR-027 mandates TimescaleDB for audit event persistence. Like the transport layer (ADR-043), this creates implicit vendor lock-in. Organisations with existing Oracle, PostgreSQL, or other RDBMS infrastructure may require a different persistence backend. The compliance requirements (retention classification, GDPR erasure, legal hold) are schema-level concerns — they do not mandate a specific database engine.

The `EnvelopeEventWriter` interface was already introduced during runtime implementation. This ADR formalises the abstraction, the module structure, and the factory pattern.

## Decision

`EnvelopeEventWriter` is defined in `negotex-runtime-api`. Concrete implementations ship as separate Maven modules. The Runtime has no compile-time dependency on any persistence implementation.

### Event model

A sealed hierarchy of envelope processing events drives the persistence contract:

```java
public sealed interface EnvelopeEvent
        permits EnvelopeEvent.Completion,
                EnvelopeEvent.Failure,
                EnvelopeEvent.Termination,
                EnvelopeEvent.Suspension {

    record Completion(Envelope envelope, String nodeId, String handlerVersion,
                      List<String> targetTopics, long durationMs)
            implements EnvelopeEvent {}

    record Failure(Envelope envelope, String nodeId, String handlerVersion,
                   Exception error, int retryCount,
                   int maxRetries, String outcome)
            implements EnvelopeEvent {}

    record Termination(Envelope envelope, String terminalNodeId,
                       String handlerVersion, long durationMs)
            implements EnvelopeEvent {}

    // Suspension (a Wait node parked an envelope): logged, not persisted — Wait state lives in the correlation store.
}
```

### Interface

```java
public interface EnvelopeEventWriter {
    void write(EnvelopeEvent event);
}
```

### Write modes

The audit write has two modes. Which one a deployment gets follows from the resolved providers (ADR-046); it is not configured separately.

| Mode | Guarantee | Available when |
|---|---|---|
| `async` | The audit trail may lag behind execution and does not block the hot path. Events of one process instance are still written in order, otherwise the hash chain (ADR-028) breaks. Events in flight can be lost on a crash. | always |
| `transactional` | The audit event is written in the same transaction as the step. If it is not written, the step is not complete. No lag, no gap in the chain. | persistence and transport share a `txResource` (for example PostgreSQL in both roles, ADR-047) |

`auditCertification: true` (ADR-030) requires `transactional`. `ops compile` and the runtime reject a certified process on a deployment that offers only `async`.

How `async` is implemented (bounded queue, batching, single writer per instance, or a subscriber on the transport) is a decision of each provider, within the guarantee above. Spring `@Async` alone does not meet it: it neither keeps the order per instance nor bounds the queue.

### Providers

Each persistence module ships one `EnvelopeEventWriterFactory` provider with a stable `id()` and declares its guarantees. Several persistence providers may be on the classpath; the runtime resolves the one to use per ADR-046.

### Event routing

The `EnvelopeEventWriter` implementation routes events to the appropriate table via switch pattern-matching on the sealed hierarchy:

| Event type | Table |
|---|---|
| `Completion` | `node_completions` |
| `Failure` | `node_failures` |
| `Termination` | `process_terminations` |

### Module structure

| Module | Provider ID | Description |
|---|---|---|
| `negotex-postgres` | `postgres` | Canonical implementation (ADR-047): three audit tables with the hash chain (ADR-027, ADR-028), plain PostgreSQL with native partitioning; TimescaleDB hypertables by default (`timescale: true`), switchable off. Missing extension with `timescale: true` fails the startup. |
| `negotex-persistence-h2` | `h2` | H2 in memory, used by the Micro preset (ADR-003) |
| `negotex-persistence-noop` | `noop` | No-op, logs at DEBUG. Testing. |

There is one audit schema file, packaged as a resource of `negotex-postgres`. Implementations for other databases must honour the three-table structure and the event type semantics.

## Consequences

**Positive:**
- Infrastructure-agnostic persistence. The provider is chosen per deployment, independently of transport and correlation.
- The sealed `EnvelopeEvent` hierarchy guarantees exhaustive handling in all implementations — the compiler enforces that every event type is handled.
- The no-op implementation enables PoC deployments and integration testing without a database.
- The write mode follows from the composition, so whether a deployment can carry `auditCertification` is computed, not asserted.

**Negative:**
- Implementations must faithfully reproduce the retention classification semantics (ADR-027) and hash chain storage (ADR-028) for compliance guarantees to hold. A naive implementation that drops classification metadata silently breaks regulatory compliance.
- `async` mode on Kafka-based compositions can lose events in flight on a crash; such deployments cannot be certified.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Partial |

**Evidence**

- `kits/java/runtime-api/src/main/java/dev/negotex/persistence/EnvelopeEvent.java:13-16`, `EnvelopeEventWriter.java:16`, `EnvelopeEventWriterFactory.java:21`, modules `persistence-timescale`, `persistence-h2`, `persistence-noop`.

**Deviations and proposed changes**

- Neither write mode is implemented as specified. `TimescaleEnvelopeEventWriter` carries `@Async`, but nothing in `kits/` enables it (`@EnableAsync` is absent), so the write runs synchronously on the hot path, outside the step's transaction. The H2 writer has no async either.
- `TimescaleEnvelopeEventWriterFactory` and `H2EnvelopeEventWriterFactory` use `DriverManagerDataSource`, a new connection per event.
- `negotex-postgres` does not exist; `persistence-timescale` requires TimescaleDB.
- There are three copies of the audit schema (`protocol/audit-event-schema.sql`, the copy in the Timescale adapter, H2's inline DDL).
- Factories have no `id()` and no guarantee declarations (ADR-046).
