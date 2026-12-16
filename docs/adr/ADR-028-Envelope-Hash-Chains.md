# ADR-028 — Envelope hash chains

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 5 — Compliance features |
| **Relates to** | ADR-002 (immutable envelope), ADR-027 (audit storage), ADR-029 (execution contracts) |

## Context

Regulated industries (banking, insurance, healthcare) require audit trails that are not merely complete but provably tamper-evident. A database record that shows "this node processed this envelope at this time" is auditable — but can be modified by a database administrator, a storage compromise, or a migration error. Basel III, SOX, and GDPR audit requirements go further: the integrity of the audit trail itself must be verifiable.

Neither Camunda nor Temporal provide native cryptographic chaining over execution history. Blockchain-based approaches add significant infrastructure overhead and governance complexity.

## Decision

Every envelope carries a cryptographic hash that chains it to the previous transition of the process instance. Every node advances the chain once per transition:

```
EnvelopeHash = SHA-256(previousEnvelopeHash § executionResult § timestamp § handlerVersion)
```

`§` is the field delimiter; none of the fields can contain it. `timestamp` is the ISO-8601 instant of the transition, `handlerVersion` identifies the exact handler logic (for built-in nodes `builtin:<type>@<runtimeVersion>`). Both `executionResult` and `handlerVersion` are required by the type `HashChainStep`, so a processor cannot omit either.

**Execution result per primitive** (canonical, deterministic, stable across restarts):

| Node | `executionResult` |
|---|---|
| Map | canonical JSON of the handler output (sorted keys) |
| Choice | `choice:<selected edge ID>` (or `default`) |
| Filter | `filter:<sorted selected edge IDs>` |
| Fork | `fork:<sorted target topics>` |
| Merge | `merge:<incoming edge ID>` |
| Join | `join:<strategy>:<branch count>:<SHA-256 of the merged payload>` |
| Wait | `suspend:<task ID>` and `resume:<task ID>:<canonical delta>` |
| Terminate | `terminate:<canonical final payload>` |

**Genesis:** the Trigger node starts the chain with

```
EnvelopeHash₀ = SHA-256("GENESIS§" payloadHash "§" timestamp "§" processVersion)
```

where `payloadHash` is the SHA-256 of the canonical initial payload (kept in the payload as `_hash`; Join uses it for merge verification).

The chain hash is metadata of the `Envelope`. It is not part of the business payload and is not accessible to handlers. It is persisted as `envelope_hash`, together with `handler_version`, in every row of `node_completions`, `node_failures` and `process_terminations` (ADR-027).

**Verification (target):** an Audit Verifier recomputes each hash from the original inputs and follows predecessor links, not audit write order. Today the runtime can capture the exact inputs at hash generation, but the audit tables do not retain them and omit some transitions, including Wait suspension. The chain is not currently recomputable from the tables alone.

## Consequences

**Positive:**
- The audit trail is tamper-evident without external blockchain infrastructure.
- Verification is deterministic — the same inputs always produce the same hash.
- Hash chain verification is the prerequisite for Process Replay Debugging (planned Enterprise feature): the replay system can certify that the replayed execution matches the original chain.
- Differentiating — no major workflow engine competitor offers this natively.

**Negative:**
- Hash computation adds a small overhead per envelope transition (microseconds — negligible against network I/O).
- A verified chain requires that every intermediate event was captured and stored. Any gap in audit event delivery (due to async publishing lag or consumer failure) breaks verification until the gap is filled.
- `handlerVersion` must be explicitly tracked per node deployment; if it is omitted or incorrect, the chain cannot be reproduced for verification.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Implemented |

**Evidence**

- Chain step: `kits/java/runtime-api/src/main/java/dev/negotex/envelope/Envelope.java:41-50`, `HashChainStep.java`, genesis `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/TriggerProcessor.java:57`, `handlerVersion` in every audit row (`protocol/audit-event-schema.sql`).

**Deviations and proposed changes**

- `HashChainProof` is used to calculate genesis and transition hashes. `Envelope.transition(...)` returns the proof alongside the updated envelope. The proof is not sent to persistence; canonical results can contain sensitive business data.
- The Audit Verifier is not built.
