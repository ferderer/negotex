# ADR-025 — Publisher interface

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-004 (async publishing) |

## Decision

The Publisher is the only outbound interface of a node processor. It has two methods:

```java
void publish(EnvelopeEvent event);
void commit();
```

`publish` takes the event of the node transition (`Completion`, `Failure`, `Termination` or `Suspension`, ADR-044):
- For a `Completion`: send the envelope to each target topic through the transport, then persist the event asynchronously.
- For the other events: persist only.

`commit` acknowledges the current delivery to the transport (Kafka: offset commit, in-process: no-op). The transport owns the acknowledgement state, so processors never touch it. A processor publishes, cleans up correlation state (Join, Wait), and then commits.

Node processors have no direct dependency on Kafka, TimescaleDB or the transport implementation. Throughput and latency metrics for VictoriaMetrics are planned and are not part of the Publisher yet.

## Consequences

The Publisher interface is trivially mockable in tests — two methods with no return value. The Publisher implementation is complex, but that complexity is isolated and does not leak into handler or processor code. Changes to routing logic, topic naming, or audit format require no changes to processors.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Implemented |

**Evidence**

- `kits/java/runtime-api/src/main/java/dev/negotex/publisher/Publisher.java:37` (`publish(EnvelopeEvent)`, `commit()`), `kits/java/runtime/src/main/java/dev/negotex/runtime/publisher/DefaultPublisher.java:38` (send through the transport, then persist).

**Deviations and proposed changes**

- The text described `publish(Envelope, List<String>)`, Fork counter updates and metrics; it was corrected on this date. Metrics are not emitted (searched `kits/` for Micrometer, no hits).
