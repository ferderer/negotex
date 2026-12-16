# ADR-012 — Filter primitive

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 2 — Node processing |
| **BPMN equivalent** | Inclusive Gateway (diverging) |

## Decision

**Structure:** 1 incoming edge, N outgoing edges, 0–N activated, Valkey state.

**Semantics:** Conditional multi-path activation (OR split). The handler evaluates the payload and returns the set of edges to activate. Zero edges is valid — the envelope is consumed and dropped. The set of activated edges is stored in Valkey so that a paired Join node knows how many branches to wait for.

**Handler interface:**
```java
@FunctionalInterface
interface FilterHandler {
    Set<String> selectEdges(Map<String, Object> payload);
}
```

**Process definition:**
```yaml
- id: apply-notifications
  type: filter
  edges:
    incoming: decision-made
    outgoing:
      - id: email-notification
        condition: "notifications.contains('email')"
      - id: sms-notification
        condition: "notifications.contains('sms')"
    default: email-notification
```

## Consequences

A downstream Join paired with a Filter reads the activated-edges record from Valkey to determine its expected branch count (rather than using a fixed `expectedBranches` value). The `processInstanceId + filterNodeId` key is the correlation handle. TTL rules follow the same pattern as Join state.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Partial |

**Evidence**

- `kits/java/api/src/main/java/dev/negotex/handler/FilterHandler.java:12`, `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/FilterProcessor.java:13`: handler returns the edge set, zero edges is valid and nothing is sent.

**Deviations and proposed changes**

- The activated-edges record in Valkey and the Join that reads it are not implemented: `FilterProcessor` uses no correlation store, and `ops/ops-compiler/.../StructureValidator.java:23` states that split/join pairing is not covered. TODO (maintainer, 2026-11-09, to be reviewed carefully): implement the pairing, or change the ADR to a stateless Filter.
