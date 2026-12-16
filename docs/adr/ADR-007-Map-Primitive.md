# ADR-007 — Map primitive

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 2 — Node processing |
| **BPMN equivalent** | Service Task, Script Task, Business Rule Task |

## Decision

**Structure:** 1 incoming edge, 1 outgoing edge, no state, no correlation.

**Semantics:** Pure function transformation — `Input → Output`. The handler receives a typed input extracted from the envelope payload, returns a typed output. The processor adds the output as a new attribute on the payload (additive enrichment per ADR-002) and publishes the enriched envelope downstream.

**Handler interface:**
```java
@FunctionalInterface
interface TaskHandler<I, O> {
    O handle(I input);
}
```

**Processor lifecycle:**
1. Receive envelope from incoming Kafka topic.
2. Extract typed input from payload.
3. Call handler: `input → output`.
4. Produce enriched payload: original payload + output attribute.
5. Advance the hash chain (ADR-028).
6. Publish the completion event: the outgoing envelope goes to the target topic and the audit row is persisted asynchronously (ADR-025, ADR-027).
7. Commit the incoming offset.

**Process definition:**
```yaml
- id: credit-check
  type: map
  handler: CreditCheckHandler
  input: application
  output: creditScore
  edges:
    incoming: application-validated
    outgoing: credit-checked
```

## Consequences

Map is the most common node type. Because the handler is a pure function, it is unit-testable without infrastructure and deterministic by design — making it compatible with Audit Certification Mode (ADR-030).

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Implemented |

**Evidence**

- `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/MapProcessor.java:12-50`: extract, handle, insert, advance hash chain, publish, commit.
