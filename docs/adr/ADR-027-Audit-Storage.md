# ADR-027 — Audit storage: three event tables

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-002 (immutable envelope), ADR-004 (async publishing), ADR-028 (hash chains), ADR-044 (persistence abstraction) |

## Context

Every node transition must be persisted for compliance, debugging and process replay. The events differ in their lifetime:

- A failure is operational. It is acted on now and can be pruned once resolved.
- A node completion is diagnostic. It carries the hash chain and supports performance analysis, and it is prunable.
- The end of a process instance is the compliance record. It is kept as long as the retention rules of the jurisdictions involved require.

A single wide event table cannot express this. Most of its columns would apply to only one event type, and the different retention periods cannot be represented.

## Decision

### Hot path and cold path

The hot path (Kafka topics and Valkey) carries the full payload and never touches the audit database during envelope processing. The cold path writes audit events through the Publisher (ADR-004). In write mode `async` a slow or failed audit write never blocks envelope processing; in write mode `transactional` the event is part of the step's transaction (ADR-044).

### Three tables

TimescaleDB hypertables, partitioned by time (`protocol/audit-event-schema.sql`):

| Table | Written when | Lifetime |
|---|---|---|
| `node_completions` | a node has processed an envelope and forwarded it. A Filter that drops an envelope writes none. | diagnostic, prunable |
| `node_failures` | a handler throws. Carries `error_type`, `error_message`, `retry_count`, `max_retries` and `outcome` (`RETRYING` or `DLQ`). | operational, short |
| `process_terminations` | a Terminate node ends a process instance | compliance, long (`anchor_reference_id` allows retention to start at e.g. contract end) |

There is **no ENTERED event**. The position of an instance comes from the correlation store, the duration from the entry timestamp, and stuck instances from consumer lag.

Every row carries `handler_version` and `envelope_hash`. These identify the handler version and recorded hash, but are not enough to recompute the chain (ADR-028). The audit timestamps are writer timestamps, not the exact hash inputs.

Each table has columns for retention classification (`classification_flags`, `security_flags`, `anchor_flags`, `lifecycle_flags`, `jurisdictions`). They keep their defaults until the retention features are built.

### Nodes that start sub-processes and durable nodes

A node that starts parallel sub-processes (working name LISTEN) is planned. For nodes declared `durable`, the complete process state is written, not only hashes and metadata. How that state is stored is specified together with the node (ADR-045); see also the [audit payload store](../design/audit-payload-store.md).

### Not part of this decision

Content-addressable payload deduplication, bit-field retention classification, the retention policy SPI and GDPR erasure are designed but not implemented. The design is in [docs/design/audit-payload-store.md](../design/audit-payload-store.md). The tables above are compatible with it.

## Consequences

**Positive:**
- Each event type has the columns it needs. Retention and pruning are set per table.
- The compliance record (`process_terminations`) is small and can be kept long without keeping diagnostic data.
- The hot path is independent of database availability.

**Negative:**
- Reconstructing the path of an instance joins three tables.
- Asynchronous writes can be lost on a crash. A gap breaks hash chain verification until it is filled (ADR-028).
- Without payload storage, the audit tables hold hashes and metadata but not the payload values.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Partial |

**Evidence**

- Three tables and their hypertables: `protocol/audit-event-schema.sql` (identical to the schema in the Timescale adapter); writer `kits/java/adapter/persistence-timescale/src/main/java/dev/negotex/persistence/TimescaleEnvelopeEventWriter.java:53,81,112`.
- `node_failures.error_type` is the code of the error (`payload-attribute-missing`), `error_message` its message (ADR-048); tests `H2EnvelopeEventWriterTest`, `TimescaleEnvelopeEventWriterTest`. The error's log context is logged, not stored.

**Deviations and proposed changes**

- The write is synchronous on the hot path: `@Async` on the writer has no effect without `@EnableAsync`. Write modes are specified in ADR-044.
- The schema initializes new databases. It does not migrate an existing table to the composite primary key required for its hypertable.
- Set `NEGOTEX_TEST_TIMESCALE_JDBC_URL` to a test database with the TimescaleDB extension installed in `public` to run the writer integration test. The test creates and removes an isolated schema.
- Retention classification columns stay at their defaults; payload store, retention policy and erasure are not built ([design](../design/audit-payload-store.md)).
