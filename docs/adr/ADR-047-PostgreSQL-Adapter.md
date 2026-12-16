# ADR-047 — PostgreSQL adapter for transport, correlation and persistence

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Not implemented |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-003 (presets), ADR-013 (Wait), ADR-027 (audit storage), ADR-028 (hash chains), ADR-042 (retry and DLQ), ADR-043 (transport), ADR-044 (persistence), ADR-046 (guarantees and resolution) |

## Context

A minimal installation with nothing but PostgreSQL at runtime fits small internal applications, above all in the public sector, where the cluster often offers plain PostgreSQL and nothing else. Experience from an embedded-engine project showed that a PostgreSQL table used as a queue carries the load of such applications with room to spare, and that a broker is only needed far above it. That claim is measured before it is published (principle 6), not assumed.

PostgreSQL can fill all three roles of ADR-046. When it does, transport, correlation and persistence share one transaction, and the guarantees that need atomicity come for free: transactional audit, atomic Wait, effectively exactly-once processing of a step.

## Decision

One module, `negotex-postgres`, ships three providers with the ID `postgres`: transport, correlation and persistence. Each role can be chosen on its own (ADR-046), for example PostgreSQL persistence next to Kafka transport.

### Shared resource

All `postgres` roles use **one** DataSource (connection pool, not `DriverManagerDataSource`) by default and declare the same `txResource`. Whoever configures separate connections per role separates the resources; the derived guarantees of ADR-046 then drop, and the checks report it.

### Transport

- **Queue:** one table. Each row is an envelope on an edge; the edge ID takes the place of the topic name (ADR-026 naming stays the canonical edge identifier). Workers take rows with `SELECT … FOR UPDATE SKIP LOCKED`, so several instances share the work without blocking each other.
- **Ordering per instance on an edge:** Kafka gets it from partitioning each edge topic by `processInstanceId`. Here it is built explicitly: a worker holds a lock per (edge, process instance) while it processes an envelope, so two envelopes of the same instance on the same edge are never processed concurrently or out of order. Envelopes of parallel Fork branches are on different edges and stay parallel, as with Kafka.
- **Join:** the Join state row is locked and updated in the same transaction as the step, so concurrently arriving branches cannot both complete the Join.
- **Wake-up:** `LISTEN/NOTIFY` only wakes idle workers. It is never the source of truth: notifications are lost while no connection is open, and the payload is limited to about 8 KB. The table is authoritative; after a restart it is polled.
- **Acknowledgement:** processing a step and deleting or marking its row happen in the same transaction. `commit()` (ADR-043) commits it.

### Correlation

- Join and Wait state are tables in the same database.
- Correlation of incoming messages uses an index on message name plus correlation key.
- A message that arrives before the instance waits for it is buffered with a deadline.
- Consuming a waiting state is atomic: a conditional update (`UPDATE … WHERE state = 'waiting' RETURNING`) lets only one of two concurrent inputs win.

### Persistence

- The canonical audit schema uses plain PostgreSQL with **native partitioning** by time. Retention drops partitions.
- **TimescaleDB is the default** (`timescale: true`): the tables become hypertables, compression and retention use Timescale's functions. `timescale: false` switches it off.
- If `timescale: true` and the extension is missing, startup fails with a message naming the switch. There is no silent fallback: retention and storage behave differently, and an auditor has to know what runs.
- With transport in the same `txResource`, audit is written in the same transaction as the step (ADR-044, transactional write mode).

### Module changes

`negotex-postgres` replaces `negotex-persistence-timescale`. There is one audit schema file, packaged as a resource of the module; the copies are removed (see the architecture review).

## Open points (to be decided with the maintainer)

- **Retry and DLQ (ADR-042) on this transport:** how backoff and the per-node dead letter map to the queue table (columns on the row, a separate table, or a dead-letter edge in the same table), and how redrive in `ops` reaches them.
- **Outbox for calls of DIRTY handlers:** next envelopes are already written in the same transaction as the step. Whether external calls made by DIRTY handlers also go through an outbox in that transaction is not decided; today a handler calls out directly.
- **Lock per (edge, instance):** advisory lock or a row per key with `SKIP LOCKED`. Both are possible; the choice is made with the measurements.

## Consequences

**Positive:**
- One component at runtime, multi-node, durable, and the only preset that meets `auditCertification` (ADR-030) without an outbox.
- Ordering, completeness of the hash chain and exactly-once processing of a step follow from one transaction instead of being assembled from several systems.
- Plain PostgreSQL is enough; TimescaleDB is an optimisation, not a requirement.

**Negative:**
- Throughput is bounded by one database. Where the limit lies is to be measured with benchmark family C before it is stated anywhere.
- Ordering per instance on an edge, retry delay and DLQ have to be implemented here; Kafka provides partition ordering for free.
- Queue tables churn; vacuum settings matter and have to be documented with the measurements.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Not implemented |

**Evidence**

- No PostgreSQL transport or correlation provider in `kits/java/adapter/` (modules: `transport-kafka`, `transport-inprocess`, `persistence-timescale`, `persistence-h2`, `persistence-noop`, `correlation-valkey`, `correlation-inmemory`).
- `kits/java/adapter/persistence-timescale/src/main/java/dev/negotex/persistence/TimescaleEnvelopeEventWriterFactory.java` uses `DriverManagerDataSource`, a new connection per event.

**Deviations and proposed changes**

- Everything in this ADR is still to be built.
