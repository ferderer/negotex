# ADR-013 — Wait primitive

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 2 — Node processing |
| **BPMN equivalent** | User Task, Manual Task, Message Intermediate Event, Timer Intermediate Event |

## Decision

**Structure:** 1 incoming edge, 1 outgoing edge, Valkey pending queue.

**Semantics:** Suspends the process instance until an external event resumes it. On receiving an envelope, the processor assigns a `taskId`, stores the envelope in Valkey, and calls `onSuspend`. The processor polls Valkey at a fixed interval for completions. When a completion arrives via the external API, `onResume` enriches the payload and the envelope is published downstream.

**Handler interface:**
```java
interface WaitHandler {
    void onSuspend(String taskId, Map<String, Object> context);
    Map<String, Object> onResume(String taskId, Map<String, Object> externalData);
}
```

**External completion:**
```
POST /api/tasks/{taskId}/complete
{ "outcome": "approved", "comment": "..." }
```

**Timer variant:** Register a TTL on the Valkey key. Expiry triggers automatic resumption with a timeout payload.

## Consequences

The `taskId` is the external handle — it must be communicated to external actors (e.g. included in an approval email or task system). Long-running tasks require Valkey persistence (AOF/RDB) to survive restarts. Uncompleted tasks accumulate in Valkey; process-level timeouts must be configured to bound this.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Partial |

**Evidence**

- `kits/java/api/src/main/java/dev/negotex/handler/WaitHandler.java:14`, `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/WaitProcessor.java:37`: suspend and resume, state in the correlation store, hash chain steps `suspend:` and `resume:`.

**Deviations and proposed changes**

- The completion endpoint `POST /api/tasks/{taskId}/complete` exists only in the OpenAPI draft (`protocol/openapi/negotex-api.yaml:51`). Searched `kits/` for `@RestController` and `@PostMapping`: no hits. The timer variant (TTL expiry resumes with a timeout payload) is not implemented.
- Defect: `ValkeyCorrelationStore.claim` is not exclusive. The Lua script runs `SET NX` on a key built from a fresh random claim token (`kits/java/adapter/correlation-valkey/src/main/java/dev/negotex/state/ValkeyCorrelationStore.java:104-111`), so it always succeeds and two concurrent claims for the same correlation id both win. The in-memory store checks existing claims per correlation id (`kits/java/adapter/correlation-inmemory/src/main/java/dev/negotex/state/InMemoryCorrelationStore.java:42-54`). Proposed: claim key per correlation id, and a contract test that runs against both adapters.
- All correlation state in Valkey has a fixed TTL of 24 hours (`ValkeyCorrelationStore.java:47`), so a Wait parked longer than that is lost.
