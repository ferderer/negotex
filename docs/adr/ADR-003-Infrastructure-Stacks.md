# ADR-003 — One runtime, composable adapters

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 1 — Fundamental architecture |
| **Relates to** | ADR-024 (Java/Kafka baseline), ADR-034 (project generator), ADR-043 (transport abstraction), ADR-044 (persistence abstraction), ADR-046 (adapter catalogue and guarantees), ADR-047 (PostgreSQL adapter) |

## Context

Deployment profiles with different code paths lower the barrier for local development but cost more than they give:

- Two code paths for transport and state — bugs manifest only in one profile.
- Local behaviour diverges from production behaviour.
- Every new feature has to be tested across all profiles and backend combinations.
- A purely in-process transport cannot replicate Kafka's ordering, partition and consumer group semantics, so tests against it alone give false confidence.

At the same time, deployments differ widely. Some need Kafka-scale throughput; others, above all in the public sector, are best served by a single PostgreSQL and nothing else. Fixed stacks cannot serve both without forcing infrastructure on someone who does not need it.

## Decision

There is **one runtime and one code path**. Processors, publisher, hash chain and retry logic are identical in every deployment. What differs are the providers behind the three roles of `runtime-api`: transport, correlation and persistence (ADR-043, ADR-044). There are no deployment profiles and no `@ConditionalOnProperty` switches.

Providers are **composed freely per role**. The CLI (ADR-034) takes one switch per role, generates the project with exactly the chosen modules and writes the choice into `deployment.yaml`. The runtime resolves each role at startup and checks the combination against the requirements of the processes (ADR-046).

Some combinations are **presets**: they are published as images and tested end to end.

| Preset | Transport | Correlation | Persistence | Use |
|---|---|---|---|---|
| **Micro** | in-process | in-memory | H2 | Development and handler tests; embedding in a single JVM. Behaviour that depends on Kafka semantics is not covered. |
| **Standard** | Kafka 4+ (KRaft) | Valkey | PostgreSQL with TimescaleDB | High throughput, scaling by replica count and partition count. VictoriaMetrics for metrics. |
| **PostgreSQL** | PostgreSQL | PostgreSQL | PostgreSQL (TimescaleDB by default, switchable off) | Minimal installation with one component; the preset that meets `auditCertification` (ADR-030). |

Redpanda is a supported drop-in for Kafka where a lighter Kafka-compatible broker is preferred.

## Consequences

**Positive:**
- Handlers and processors behave identically in every combination; only providers differ.
- A deployment carries only the infrastructure it needs, down to one PostgreSQL.
- Developers run the process graph without Docker; CI runs the same process against the presets.

**Negative:**
- Each provider has to pass the contract tests of its role (ADR-046). Combinations outside the presets are not tested end to end.
- The Micro preset gives no confidence about Kafka-specific behaviour.

## Validation

| | |
|---|---|
| **Date** | 2026-12-12 |
| **Classification** | Partial |

**Evidence**

- `kits/java/starter/standard/pom.xml:30-38` (Kafka, Timescale, Valkey), `kits/java/starter/micro/pom.xml:31-39` (in-process, H2, in-memory).
- No `@ConditionalOnProperty` in `kits/` (searched).

**Deviations and proposed changes**

- Composition is still by starter: the two starters fix one provider per role, and the runtime accepts only one provider per role (ADR-046). The starters are removed once the CLI generates the composition.
- The PostgreSQL preset does not exist (ADR-047).
- Contract test suites per role do not exist yet.
