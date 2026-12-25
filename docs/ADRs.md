# Architecture Decision Records — Index

The published decisions of Negotex. Each ADR states the decision as it stands today; a decision that no longer holds is rewritten or removed, not kept as superseded.

**Status** is the state of the decision: *Accepted* or *Proposed*. **Implementation** is the state of the code, validated against the repository (see the Validation section of each ADR): Implemented, Partial, Not implemented, Contradicted by code, Not verifiable.

## Level 1 — Fundamental architecture

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-001](adr/ADR-001-No-Central-Orchestrator.md) | No central orchestrator | Accepted | Implemented |
| [ADR-002](adr/ADR-002-Immutable-Envelope.md) | Immutable envelope with map-based payload | Accepted | Implemented |
| [ADR-003](adr/ADR-003-Infrastructure-Stacks.md) | One runtime, composable adapters | Accepted | Partial |
| [ADR-004](adr/ADR-004-Async-State-Publishing.md) | Async state publishing | Accepted | Partial |

## Level 2 — Node processing

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-005](adr/ADR-005-Handlers-As-Pure-Functions.md) | Handler model and execution modes | Accepted | Partial |
| [ADR-006](adr/ADR-006-Node-Primitives.md) | Nine node primitives | Accepted | Partial |
| [ADR-007](adr/ADR-007-Map-Primitive.md) | Map primitive | Accepted | Implemented |
| [ADR-008](adr/ADR-008-Fork-Primitive.md) | Fork primitive | Accepted | Implemented |
| [ADR-009](adr/ADR-009-Join-Primitive.md) | Join primitive | Accepted | Partial |
| [ADR-010](adr/ADR-010-Choice-Primitive.md) | Choice primitive | Accepted | Partial |
| [ADR-011](adr/ADR-011-Merge-Primitive.md) | Merge primitive | Accepted | Implemented |
| [ADR-012](adr/ADR-012-Filter-Primitive.md) | Filter primitive | Accepted | Partial |
| [ADR-013](adr/ADR-013-Wait-Primitive.md) | Wait primitive | Accepted | Partial |
| [ADR-014](adr/ADR-014-Trigger-Primitive.md) | Trigger primitive | Accepted | Partial |
| [ADR-015](adr/ADR-015-Terminate-Primitive.md) | Terminate primitive | Accepted | Implemented |
| [ADR-016](adr/ADR-016-Conditions-As-Plugins.md) | Conditions as plugins | Accepted | Not implemented |
| [ADR-017](adr/ADR-017-Handler-Plugin-Architecture.md) | Handler plugin architecture | Accepted | Not implemented |
| [ADR-045](adr/ADR-045-Subprocess-Node-and-Durable-State.md) | Sub-process node and durable nodes | Proposed | Not implemented |

## Level 3 — Multilanguage and runtime

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-018](adr/ADR-018-Multilanguage-Node-Processors.md) | Multilanguage node processors | Accepted | Partial |
| [ADR-019](adr/ADR-019-FSharp-Prioritisation.md) | F#/.NET prioritisation | Accepted | Not implemented |
| [ADR-020](adr/ADR-020-Runtime-Assignment-Validation.md) | Runtime assignment and handler validation | Accepted | Partial |
| [ADR-021](adr/ADR-021-Handler-Packaging.md) | Handler packaging and deployment modes | Accepted | Partial |
| [ADR-022](adr/ADR-022-Runtime-Manifest.md) | Runtime manifest | Accepted | Partial |
| [ADR-023](adr/ADR-023-Zero-Downtime-Versioning.md) | Zero-downtime versioning | Accepted | Not implemented |
| [ADR-048](adr/ADR-048-Errors.md) | Errors with Guard4j | Accepted | Implemented |

## Level 4 — Infrastructure

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-024](adr/ADR-024-Java-Kafka-Baseline.md) | Java 21+ and Kafka 4 (KRaft) baseline | Accepted | Implemented |
| [ADR-025](adr/ADR-025-Publisher-Interface.md) | Publisher interface | Accepted | Implemented |
| [ADR-026](adr/ADR-026-Kafka-Topic-Configuration.md) | Kafka topic naming and configuration | Accepted | Implemented |
| [ADR-027](adr/ADR-027-Audit-Storage.md) | Audit storage: three event tables | Accepted | Partial |
| [ADR-041](adr/ADR-041-Ops-Engine.md) | `ops`: process compiler and deployment engine | Proposed | Partial |
| [ADR-042](adr/ADR-042-Retry-and-DLQ-Topics.md) | Retry, dead-letter topics and redrive | Proposed | Contradicted by code |
| [ADR-043](adr/ADR-043-Transport-Layer-Abstraction.md) | Transport layer abstraction | Accepted | Partial |
| [ADR-044](adr/ADR-044-Persistence-Layer-Abstraction.md) | Persistence layer abstraction and audit write modes | Accepted | Partial |
| [ADR-046](adr/ADR-046-Adapter-Catalogue-and-Guarantees.md) | Adapter catalogue, guarantees and resolution per role | Accepted | Not implemented |
| [ADR-047](adr/ADR-047-PostgreSQL-Adapter.md) | PostgreSQL adapter for transport, correlation and persistence | Accepted | Not implemented |

## Level 5 — Compliance features

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-028](adr/ADR-028-Envelope-Hash-Chains.md) | Envelope hash chains | Accepted | Implemented |
| [ADR-029](adr/ADR-029-Execution-Contracts.md) | Execution contracts | Proposed | Partial |
| [ADR-030](adr/ADR-030-Consistency-Contracts.md) | Node-level consistency contracts | Proposed | Partial |

## Level 6 — Business and product

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-031](adr/ADR-031-Open-Core-Model.md) | Open-core model and enterprise separation | Accepted | Not verifiable |
| [ADR-032](adr/ADR-032-OSS-Console-vs-Enterprise-CP.md) | OSS console vs Enterprise Control Plane | Accepted | Not implemented |
| [ADR-037](adr/ADR-037-Kubernetes-Operator.md) | Kubernetes Operator as Enterprise Control Plane component | Accepted | Not verifiable |
| [ADR-038](adr/ADR-038-Infrastructure-Provisioning-Split.md) | Infrastructure provisioning split | Accepted | Not verifiable |

## Level 7 — Tooling

| ADR | Title | Status | Implementation |
|---|---|---|---|
| [ADR-034](adr/ADR-034-Project-Generator.md) | Project generator from BPMN | Accepted | Not implemented |
| [ADR-035](adr/ADR-035-SDKMAN-Distribution.md) | SDKMAN distribution | Accepted | Not implemented |
| [ADR-039](adr/ADR-039-ECP-UI-CLI-Distribution.md) | ECP UI and CLI functional distribution | Accepted | Not verifiable |
| [ADR-040](adr/ADR-040-Console-UI-Svelte-Texivia.md) | Console UI: Svelte 5 and Texivia | Proposed | Not implemented |
