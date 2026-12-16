# ADR-046 — Adapter catalogue, guarantees and resolution per role

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Not implemented |
| **Level** | 4 — Infrastructure |
| **Relates to** | ADR-003 (one runtime, composable adapters), ADR-029 (execution contracts), ADR-030 (consistency contracts), ADR-034 (project generator), ADR-043 (transport), ADR-044 (persistence), ADR-047 (PostgreSQL adapter) |

## Context

The runtime has three infrastructure roles behind the interfaces of `runtime-api`: **transport**, **correlation** and **persistence**. Until now two fixed stacks (Standard, Micro) chose one adapter per role through a starter, and the runtime accepted exactly one factory per role.

Two observations make fixed stacks too narrow:

- A minimal installation is valuable, above all in the public sector: one PostgreSQL, 1 CPU, 1 GiB, nothing else to operate. Many target clusters (OKD) offer plain PostgreSQL but no Kafka and no TimescaleDB.
- One module can fill several roles. PostgreSQL can be transport, correlation and persistence at the same time, and it is present in almost every deployment. Its persistence role is wanted next to Kafka as well, so its roles must be selectable one by one.

Some guarantees belong to a combination, not to a single adapter. A transactional audit write (ADR-044) or an atomic Wait needs transport, correlation and persistence to share one transaction. Kafka with PostgreSQL persistence cannot offer that; PostgreSQL in all three roles can.

## Decision

### Roles and providers

A module ships one SPI provider per role it can fill. A module that fills several roles ships several providers. Each provider has a stable `id()` (for example `kafka`, `postgres`, `valkey`, `inprocess`, `inmemory`, `h2`, `noop`). Several providers for the same role may be on the classpath at the same time.

### Resolution per role at startup

The runtime resolves each role on its own:

1. If `deployment.yaml` names the provider for the role, that provider is used. If it is not on the classpath, startup fails.
2. If the role is not named and exactly one provider is present, it is used.
3. If the role is not named and several providers are present, startup fails and lists the candidates.

There is no hidden precedence between providers. The CLI (ADR-034) always writes the resolved choice for every role into `deployment.yaml`, so case 3 only occurs when someone adds dependencies by hand. The resolved choice is carried into the runtime manifest, so an auditor reads it in one document.

### Guarantees

Every provider declares its guarantees. The word is *guarantees*, not *capabilities*: capabilities are what a handler is allowed to do (ADR-029), guarantees are what an adapter promises.

| Guarantee | Values | Declared by |
|---|---|---|
| `durable` | `true` / `false` | all roles |
| `ordering` | `per-instance` (envelopes of one instance on one edge are delivered in order and not concurrently) / `none` | transport |
| `multiNode` | `true` / `false` | transport, correlation |
| `txResource` | resource ID (for example `jdbc:<datasource-id>`) or `none` | all roles |

Guarantees of a combination are derived, never declared:

- **Transactional audit** (ADR-044) is available if and only if the persistence provider and the transport provider have the same `txResource` and it is not `none`.
- **Atomic Wait** is available if and only if the correlation provider and the transport provider have the same `txResource` and it is not `none`.

No matrix of pairs is maintained. Adding an adapter means declaring its guarantees; the derived guarantees follow.

### Requirements of a process and where they are checked

| Requirement | Rule | Result if violated |
|---|---|---|
| `auditCertification: true` (ADR-030) | transactional audit, and `durable` in every role | error |
| Wait node present | correlation is `durable` | warning (in-memory correlation is fine for tests) |
| more than one runtime instance | transport and correlation are `multiNode` | error |

These rules are checked in three places:

1. **CLI**, when the project is generated (immediate feedback).
2. **`ops compile`**, because processes change after generation: a process that later gets `auditCertification: true` fails against the existing deployment.
3. **Runtime at startup**: the providers actually resolved must match the manifest. Whoever edits the POM by hand does not get weaker guarantees without noticing.

### Presets and images

Any combination of providers is allowed. Some combinations are published as images and are tested end to end; see ADR-003 for the presets. The current guarantees of all providers and the evaluation of candidates are kept in the [adapter guarantees matrix](../design/adapter-guarantees.md).

### Tests

Every role interface gets a contract test suite that each provider must pass. Combinations are not tested exhaustively; only the published presets run end to end. The CLI says so when it generates a combination that is not a preset.

## Consequences

**Positive:**
- A deployment uses exactly the infrastructure it needs, down to a single PostgreSQL.
- Whether a deployment can meet `auditCertification` is computed, not documented by hand.
- A new adapter is evaluated against the same guarantees as the existing ones (see the matrix).

**Negative:**
- The runtime needs provider selection by ID; Spring can no longer simply inject the single factory of a role.
- The infrastructure part of the manifest becomes role-based. Every adapter brings its own configuration block instead of fixed fields.
- Combinations outside the presets are only as well tested as their providers are individually.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Not implemented |

**Evidence**

- `kits/java/runtime/src/main/java/dev/negotex/runtime/config/NegotexAutoConfiguration.java` injects exactly one `EnvelopeTransportFactory`, `EnvelopeEventWriterFactory` and `CorrelationStoreFactory`. Two providers for one role fail with `NoUniqueBeanDefinitionException`.
- `kits/java/runtime-api/src/main/java/dev/negotex/manifest/InfrastructureManifest.java` has fixed per-product fields (`kafkaBrokers`, `valkeyUrl`, `timescaleDbUrl`, …), no role-based selection.
- No guarantee declarations on any factory; no `deployment.yaml` schema in `protocol/`.

**Deviations and proposed changes**

- Everything in this ADR is still to be built: provider IDs and guarantee declarations, resolution per role, role-based manifest, `deployment.yaml` schema, the three checks, contract test suites per role.
