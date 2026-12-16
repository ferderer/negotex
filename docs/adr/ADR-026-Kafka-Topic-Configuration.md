# ADR-026 — Kafka topic naming and configuration

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-023 (versioning), ADR-025 (Publisher), ADR-041 (ops), ADR-042 (retry and DLQ) |

## Decision

**Topic naming:**
```
{processId}-v{version}.{kind}.{name}

Edge topics:
  {processId}-v{version}.edge.{sourceNodeId}-to-{targetNodeId}
  Example: loan-app-v1.3.0.edge.validate-to-credit-check

Dead-letter topics (ADR-042):
  {processId}-v{version}.dlq.{nodeId}

Reserved for future retry topics (ADR-042):
  {processId}-v{version}.retry.{nodeId}
```

The segment after `edge.` is the **edge ID**: always `{sourceNodeId}-to-{targetNodeId}`. The transport derives the edge ID from the topic name by this rule. To keep the derivation unambiguous, node IDs must match `[a-z0-9]+(-[a-z0-9]+)*` (no dots, so they cannot collide with the dot-separated `edge`/`dlq`/`retry` kind segment), and no hyphen-separated segment of a node ID may equal `to`. Checking only for the substring `-to-` is not enough: an edge from `a` to `to-do` and an edge from `a-to` to `do` would both yield `a-to-to-do`. At most one edge may exist per `(source, target)` pair. The process compiler (ADR-041) enforces these rules.

The normative text and machine-checkable test vectors are in `protocol/topic-naming.md` and `protocol/topic-naming-vectors.json`; every implementation must pass the vectors.

**Partition key:** `processInstanceId` — guarantees ordering of all envelopes belonging to the same process instance within a topic.

**Retention:** Short TTL (1–24h, configurable) for edge topics. Kafka edge topics are transit storage only. TimescaleDB is the persistent audit trail. Long Kafka retention would waste storage without compliance benefit. Dead-letter topics are the exception (default 14 days, ADR-042) because they await manual intervention.

**Topic creation:** `ops` (ADR-041) creates all topics at deployment time with the configured partition count and replication factor. Processors do not create topics at startup.

**Consumer group naming:**
```
{processId}-v{version}.{nodeId}
```

Each node type gets its own consumer group, enabling independent scaling via partition assignment.

## Consequences

The naming convention makes topic purpose immediately readable from the broker's topic list. A large process graph with many nodes produces many topics — edge topics plus one DLQ topic per node — which is expected and intentional. Topic count does not affect runtime performance; it is a management concern addressed by the topic lifecycle tooling in `ops`.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Implemented |

**Evidence**

- Naming and ID rules: `ops/ops-model/src/main/java/dev/negotex/ops/model/TopicNames.java:13`, `ops/ops-model/src/main/java/dev/negotex/ops/model/Ids.java`, test vectors `protocol/topic-naming-vectors.json` run by `ops/ops-model/src/test/java/dev/negotex/ops/model/TopicNamesVectorsTest.java`; `kits/java/adapter/transport-kafka/src/main/java/dev/negotex/transport/KafkaEnvelopeTransport.java:102` subscribes with a consumer group per node.

**Deviations and proposed changes**

- Topic creation by `ops` (`apply`) does not exist yet (ADR-041). No code produces to `dlq` or `retry` topics (ADR-042).
