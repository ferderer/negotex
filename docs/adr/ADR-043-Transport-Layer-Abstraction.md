# ADR-043 — Transport layer abstraction

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-001 (no central orchestrator), ADR-003 (one runtime, composable adapters), ADR-026 (Kafka topic configuration), ADR-046 (guarantees and resolution), ADR-047 (PostgreSQL adapter) |

## Context

Kafka is the transport of the Standard stack (ADR-003). Hard-wiring it into the runtime would create implicit vendor lock-in at the transport level. Organisations that cannot operate Kafka (regulatory constraints, existing Pub/Sub infrastructure, or Oracle Service Bus mandates) are excluded.

Additionally, a lightweight in-process transport allows Negotex to run as an embedded library within a single JVM — useful for development, tests and small deployments that do not need horizontal scaling across machines.

The core insight: the Runtime knows only three things about transport:
- Send an envelope to a named topic
- Subscribe a listener to a named topic
- Acknowledge receipt after successful processing

None of these require Kafka specifically.

## Decision

Introduce `EnvelopeTransport` as an interface in `negotex-runtime-api`. Concrete implementations ship as separate Maven modules. The Runtime has no compile-time dependency on any transport implementation.

### Interface

```java
public interface EnvelopeTransport {
    void send(Envelope envelope, String topic);
    void sendRetry(Envelope envelope, String topic, int retryCount);   // ADR-042
    Subscription subscribe(String topic, String consumerGroup, EnvelopeListener listener);
    void commit();                                                       // acknowledge the current delivery
}
```

The transport owns the acknowledgement state of the current delivery (a thread-local in the Kafka transport, a no-op in-process). Processors reach `commit()` only through the Publisher (ADR-025).

### Providers

Each transport module ships one `EnvelopeTransportFactory` provider with a stable `id()` and declares its guarantees (`durable`, `ordering`, `multiNode`, `txResource`). Several transport providers may be on the classpath; the runtime resolves the one to use per ADR-046 (explicit choice in `deployment.yaml` wins, a single provider is taken, several unnamed providers fail the startup).

### Module structure

| Module | Provider ID | Description |
|---|---|---|
| `negotex-transport-kafka` | `kafka` | Kafka 4+ (KRaft), partitioned by `processInstanceId`, idempotent producer |
| `negotex-transport-inprocess` | `inprocess` | In-process blocking queues, single JVM, no broker required |
| `negotex-postgres` | `postgres` | Queue table with `SKIP LOCKED`, also provides correlation and persistence (ADR-047) |

The modules of a deployment are chosen per role by the CLI (ADR-003, ADR-034). There are no starter modules.

### Kafka headers

The Kafka transport writes two headers per message:

| Header | Type | Purpose |
|---|---|---|
| `x-negotex-retry-count` | int (4 bytes) | Current retry attempt — read by the processor |
| `x-negotex-trace-id` | UTF-8 string | Envelope ID for distributed tracing |

## Consequences

**Positive:**
- Infrastructure-agnostic by design. Swap Kafka for Google Pub/Sub, Oracle Service Bus, or any other messaging system by implementing `EnvelopeTransportFactory` — no process definition changes, no migration scripts.
- In-process transport enables embedded use cases and zero-infrastructure testing.
- The transport is chosen per deployment, independently of correlation and persistence.
- The process graph topology (ADR-026 topic naming) is unchanged — topic names remain the canonical edge identifiers regardless of the underlying transport.

**Negative:**
- The in-process transport does not support horizontal scaling across JVMs — it is intentionally single-node.
- Consumer group semantics (Kafka partition rebalancing) have no equivalent in the in-process transport. Scaling with the in-process transport is vertical only (virtual threads).
- Third-party transport implementations must implement the full `EnvelopeTransport` contract including acknowledgement semantics — incorrect ack behaviour will cause message loss or redelivery loops.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Partial |

**Evidence**

- `kits/java/runtime-api/src/main/java/dev/negotex/transport/EnvelopeTransport.java:22-45`, `EnvelopeTransportFactory`, `kits/java/adapter/transport-kafka/src/main/java/dev/negotex/transport/KafkaEnvelopeTransport.java`, `kits/java/adapter/transport-inprocess/src/main/java/dev/negotex/transport/InProcessEnvelopeTransport.java`, starters (`kits/java/starter/*/pom.xml`).

**Deviations and proposed changes**

- Factories have no `id()` and no guarantee declarations; `NegotexAutoConfiguration` injects exactly one `EnvelopeTransportFactory`, so a second transport on the classpath fails with `NoUniqueBeanDefinitionException` (ADR-046).
- The starters `starter-standard` and `starter-micro` still fix the composition.
- The PostgreSQL transport does not exist (ADR-047).
