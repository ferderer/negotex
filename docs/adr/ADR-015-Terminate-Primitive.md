# ADR-015 — Terminate primitive

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 2 — Node processing |
| **BPMN equivalent** | End Event |

## Decision

**Structure:** 1 incoming edge, 0 outgoing edges, optional handler.

**Semantics:** Ends the process instance. Hashes the canonical final payload into the hash chain (ADR-028) and publishes the termination event, which is written to `process_terminations` (the long-retention compliance record per ADR-027). Optionally calls a `TerminateHandler` for cleanup side effects.

**Handler interface (optional):**
```java
@FunctionalInterface
interface TerminateHandler {
    void onTerminate(Map<String, Object> finalPayload);
}
```

A process may have multiple Terminate nodes representing different outcomes:
```yaml
- id: end-approved
  type: terminate
  edges:
    incoming: approval-granted

- id: end-rejected
  type: terminate
  handler: RejectionNotificationHandler
  edges:
    incoming: approval-denied
```

## Consequences

The termination record carries the final chain hash and is the primary record for compliance queries. Correlation state of Join and Wait nodes is cleaned up by those nodes when they complete (ADR-009, ADR-013); a TTL handles cases where a process never completes (e.g. process timeout or crash).

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Implemented |

**Evidence**

- `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/TerminateProcessor.java:10`: optional `TerminateHandler`, final payload hashed into the chain, termination event persisted to `process_terminations`.
