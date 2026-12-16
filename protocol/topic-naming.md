# Topic naming

Normative for every implementation (Java kit, ops, future F#/Rust kits, Enterprise Control Plane).
Decisions: ADR-026, ADR-042. Machine-checkable test vectors: [`topic-naming-vectors.json`](topic-naming-vectors.json).

## Identifiers

| Identifier | Rule |
|---|---|
| Process ID, node ID | `[a-z0-9]+(-[a-z0-9]+)*` — lower-case segments separated by single hyphens, no dots, no underscores |
| Version | `MAJOR.MINOR.PATCH`, numeric |
| Edge ID | `{sourceNodeId}-to-{targetNodeId}` |

No hyphen-separated segment of a node ID may equal `to`. Checking only for the substring `-to-` is not enough:
an edge from `a` to `to-do` and an edge from `a-to` to `do` would both yield `a-to-to-do`.
At most one edge may exist per `(source, target)` pair.

## Topics

```
{processId}-v{version}.edge.{edgeId}      edge topic, one per edge
{processId}-v{version}.dlq.{nodeId}       dead-letter topic, one per node (ADR-042)
```

Examples:

```
loan-app-v1.3.0.edge.start-to-validate
loan-app-v1.3.0.dlq.credit-check
```

Because IDs contain no dots, the kind segment (`edge`, `dlq`) can never collide with a node name.
A topic name is parsed with:

```
^([a-z0-9]+(?:-[a-z0-9]+)*)-v(\d+\.\d+\.\d+)\.(edge|dlq)\.([a-z0-9]+(?:-[a-z0-9]+)*)$
```

and, for `edge`, the last group must split at its first `-to-` into two valid node IDs without a `to` segment.
For `dlq`, the last group must be a valid node ID without a `to` segment.

Kafka limits topic names to 249 characters; the process compiler rejects longer names.

## Retry topics

Not specified here yet. ADR-042 reserves `{processId}-v{version}.retry.{nodeId}`; the name used by the
Java kit's `sendRetry` must be aligned with it before this section is completed.

## Partition key

`processInstanceId` — all envelopes of one process instance keep their order within a topic.

## Retention

| Topic | Retention |
|---|---|
| Edge | Short TTL, 1–24 h, configurable. Transit storage only; TimescaleDB is the audit trail. |
| DLQ | Default 14 days, configurable per process (ADR-042). |

## Consumer groups

```
{processId}-v{version}.{nodeId}
```

One group per node, so every node scales independently through partition assignment.

## Dead-letter messages (ADR-042)

The message is the original envelope, unchanged, with the original partition key. Failure information
travels in headers only:

| Header | Content |
|---|---|
| `x-negotex-origin-topic` | Edge topic the envelope was consumed from |
| `x-negotex-node-id` | Node that failed |
| `x-negotex-reason` | `HANDLER_EXHAUSTED`, `CONDITION_FAILED`, `DESERIALIZATION`, `MIGRATION_TIMEOUT` |
| `x-negotex-error-class` | Exception class |
| `x-negotex-error-message` | Message, truncated to 1 KB |
| `x-negotex-attempts` | Attempts made |
| `x-negotex-failed-at` | ISO-8601 timestamp |
| `x-negotex-redrive-count` | Earlier redrives; absent on first failure |

## Topic lifecycle

Topics are created at deployment time by `ops` (ADR-041) with the configured partition count and
replication factor. Processors never create topics at startup.
