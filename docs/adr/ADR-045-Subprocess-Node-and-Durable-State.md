# ADR-045 — Sub-process node and durable nodes

| | |
|---|---|
| **Status** | Proposed |
| **Implementation** | Not implemented |
| **Level** | 2 — Node processing |
| **Relates to** | ADR-006 (node primitives), ADR-009 (Join), ADR-013 (Wait), ADR-027 (audit storage), ADR-028 (hash chains) |

## Context

The nine primitives (ADR-006) have no node that starts parallel sub-processes. Fork duplicates an envelope into branches of the same process instance; a sub-process is an instance of its own process definition with its own instance ID, its own topics and its own hash chain.

Some nodes must survive the loss of the infrastructure that holds their state. For these, hashes and metadata in the audit tables (ADR-027) are not enough: the complete state is needed.

## Decision

1. A node type that starts parallel sub-processes is added. The working name is LISTEN. Whether it becomes a tenth primitive or a configuration of an existing one is open (see below). ADR-006 changes only when this ADR is accepted.
2. A node can be declared `durable` in the process definition. For a `durable` node the complete state is written, not only hashes and metadata. Where this state is stored is open.

## Open points (TODO, to be decided with the maintainer)

- Semantics of LISTEN: how it starts the sub-processes, how many, how it waits for them or not, and how results come back (Join, Wait, completion event).
- How the sub-process relates to the parent in the hash chain (ADR-028) and in the audit tables (ADR-027), for example a parent instance ID column.
- What "complete state" contains for a `durable` node and where it is written: audit tables, the payload store ([design](../design/audit-payload-store.md)) or the correlation store. How GDPR erasure applies.
- Whether `durable` applies only to the new node or to every stateful node (Join, Wait).
- Naming: LISTEN suggests waiting for events; the node starts sub-processes.

## Consequences

Not yet assessed. The decision affects the node primitive table (ADR-006), the process schema (`protocol/process-definition.schema.json`), `ops` validation and the audit schema.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Not implemented |

**Evidence**

- No sub-process node in `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/` (nine processors) and no `durable` attribute in `protocol/process-definition.schema.json` (searched for `durable` in `kits/`, `ops/`, `protocol/`: no hits).
