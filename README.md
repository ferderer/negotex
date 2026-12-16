# Negotex

**Orchestrator-free BPMN workflow engine for compliance-heavy industries.**

Negotex compiles BPMN process definitions directly to message topologies — each edge becomes a Kafka topic, each node a stateless stream processor. No central coordinator. No database polling. No single point of failure.

> **Status:** Active development — Java runtime substantially implemented, `ops` compiler started. Not yet production-ready. See [Build](#build) for the current build prerequisites and known issues.

---

## The core idea

Traditional workflow engines (Camunda, Temporal, Conductor) share an architectural pattern: a central orchestrator polls a database and dispatches tasks. That orchestrator is both the bottleneck and the single point of failure.

Negotex takes a different path. A BPMN process definition compiles to a message topology:

| BPMN concept | Negotex concept |
|---|---|
| Sequence Flow (edge) | Kafka topic |
| Task / Gateway (node) | Stateless stream processor |
| Token | `Envelope<T>` message |
| Process instance | Correlated message group |

Each node type scales independently. The messaging backend owns durability. The hot path never touches a database.

---

## Nine primitives

Negotex covers the full BPMN execution model with a minimal, orthogonal set of primitives:

| Primitive | BPMN equivalent | Behaviour |
|---|---|---|
| **Map** | Service Task | `Input → Output`, pure handler function |
| **Fork** | Parallel Gateway (split) | Fans out to all branches simultaneously |
| **Join** | Parallel Gateway (join) | Waits for all expected branches, verifies origin hash |
| **Choice** | Exclusive Gateway (split) | Routes to exactly one branch via condition |
| **Merge** | Exclusive Gateway (join) | Passes the first-arriving envelope, no synchronisation |
| **Filter** | Inclusive Gateway (split) | Activates 0–N outgoing branches via predicate |
| **Wait** | Intermediate Catch Event | Suspends until external signal or timer |
| **Trigger** | Start Event | Creates the initial envelope — entry point for the process |
| **Terminate** | End Event | Ends the process instance, writes the compliance record |

---

## Key properties

**No orchestrator.** The process graph *is* the message topology. Processors are stateless and independently scalable.

**Compliance-first.** Envelope hash chains produce a tamper-evident audit trail without external systems or blockchain overhead:

```
EnvelopeHash = SHA-256(previousHash § executionResult § timestamp § handlerVersion)
```

`executionResult` is canonicalised deterministically (sorted map keys at all levels, stable types), so the same inputs always yield the same hash. `handlerVersion` is persisted on every audit record. The audit tables do not yet keep every hash input, so the planned Audit Verifier cannot recompute the chain from them alone (ADR-028). Neither Camunda nor Temporal offer native cryptographic chaining.

**Handlers are pure functions.** Business logic has zero infrastructure dependencies — `Input → Output`. The node processor handles all infrastructure concerns: Kafka consumption, Valkey state, TimescaleDB writes, metrics.

**Transport metadata stays out of the payload.** Delivery metadata (incoming edge, retry count) is passed to processors via `ReceivedEnvelope(Envelope, DeliveryContext)` — never written into the business payload. Join merges are never poisoned by transport keys.

**Stateful nodes fail safely.** `JoinProcessor` and `WaitProcessor` implement `StatefulProcessor` — a marker interface that routes them directly to DLQ on failure. Retrying a stateful node while a correlation claim is live would silently discard the envelope; this is prevented structurally, not by configuration.

**Zero-downtime versioning.** Each process version gets isolated topics. Live processes drain while new versions go live — no coordinated cutover required.

**Execution contracts.** Every node declares its consistency model (`deterministic` or `eventual`) and every handler declares its runtime capabilities. Violations are caught at deployment, not at runtime.

---

## When to use Negotex

**Good fit**

- Organisations that must document and audit their processes, often in BPMN because a regulator or the organisation itself expects it: public administration, banking, insurance.
- Processes that need a tamper-evident audit trail and scale per process step rather than as a whole.
- Architectures that are already event-driven or already run Kafka.

**Not a fit**

- Workflows that need synchronous, strongly consistent queries of the current state.
- Workflows dominated by human tasks with complex user interfaces; specialised tools serve them better.
- Teams that do not want to adopt an event-driven architecture.

**Trade-offs**

| Trade-off | Implication |
|---|---|
| One topic per edge | A process with 50 edges creates 50 edge topics per version, plus one DLQ topic per node (ADR-026, ADR-042). Kafka handles this, but operations must plan for it. |
| Kafka in production | The Standard stack needs Kafka (or Redpanda). The Micro stack runs in one JVM without a broker, but does not cover Kafka semantics such as partition ordering and redelivery (ADR-003). |
| Asynchronous state | Audit and instance state are written off the hot path (ADR-004). "Where is this instance now?" can be slightly behind execution. |
| At-least-once delivery | A handler can run again after a failure. Handlers declared `eventual` must be idempotent (ADR-030). |
| Correlation state for Join and Wait | Join and Wait keep state in Valkey (in memory on Micro). A branch that never arrives is a failure mode to monitor (arc42, section 11). |

---

## Runtime stack

| Component | Role |
|---|---|
| Kafka 4+ (KRaft) | Edge transport — one topic per process edge |
| TimescaleDB | Audit trail — `handler_version` and `envelope_hash` on every record |
| Valkey | Correlation state for Join/Wait |
| VictoriaMetrics | Observability |
| Java 21+ | Runtime — Virtual Threads for processor pools |

Redpanda is a supported drop-in for Kafka in lighter deployments.

---

## Module structure

The Maven build has 13 Java kit modules under `kits/java/` plus the `ops` engine:

```
kits/java/
  api                          negotex-api                    — public handler interfaces (TaskHandler, ChoiceHandler, …)
  runtime-api                  negotex-runtime-api            — Envelope, Publisher, EnvelopeTransport, EnvelopeEvent,
                                                                HashChainStep, ExecutionResultCanonicalizer, DeliveryContext
  annotation-processor         negotex-annotation-processor   — @NegotexHandler processing
  runtime                      negotex-runtime                — nine node processors, ProcessorStarter, DefaultPublisher
  adapter/transport-kafka      negotex-transport-kafka        — KafkaEnvelopeTransport (AcknowledgingMessageListener)
  adapter/transport-inprocess  negotex-transport-inprocess    — InProcessEnvelopeTransport (no broker)
  adapter/persistence-timescale negotex-persistence-timescale — TimescaleDB writer, canonical DDL
  adapter/persistence-h2       negotex-persistence-h2         — H2 writer for local dev, same schema as Timescale
  adapter/persistence-noop     negotex-persistence-noop       — no-op writer for PoC / CI
  adapter/correlation-valkey   negotex-correlation-valkey     — ValkeyCorrelationStore (Lua atomic claim)
  adapter/correlation-inmemory negotex-correlation-inmemory   — InMemoryCorrelationStore (claim expiry, 300s TTL)
  starter/standard             negotex-starter-standard       — Kafka + TimescaleDB + Valkey (production)
  starter/micro                negotex-starter-micro          — in-process transport + H2 + in-memory correlation (no Docker)
ops/
  ops-model                    negotex-ops-model              — process definition model, identifiers, topic names, diagnostics
  ops-compiler                 negotex-ops-compiler           — structure validation (more compiler stages planned, ADR-041)
protocol/                      language-neutral contracts: JSON schemas, topic naming + test vectors, OpenAPI draft,
                               conformance cases, audit event schema
docs/                          arc42, ADRs, designs not built yet
```

---

## Build

Prerequisites: JDK 21 or newer (the root POM compiles with `release` 21; verified 2026-11-09 with JDK 25), Maven 3.9+, and Guard4j in the local Maven repository: `dev.guard4j:guard4j-api:1.0.0` is not on Maven Central (the build does not need `guard4j-spring-boot-starter`).

```bash
# ops engine and its tests (63 tests)
mvn -pl ops/ops-model,ops/ops-compiler -am verify

# whole reactor, including the 13 annotation-processor invoker projects
mvn verify
```

All modules build and the 13 invoker projects pass. The Java kit has few tests so far: `HashChainProofTest`, and a Timescale writer integration test that runs when `NEGOTEX_TEST_TIMESCALE_JDBC_URL` points to a TimescaleDB. Most tests (63) are in `ops`.

---

## Handler example (Java)

```java
@NegotexHandler
public class CreditCheckHandler implements TaskHandler<LoanApplication, CreditResult> {

    @Override
    public CreditResult handle(LoanApplication application) {
        // Pure function — no Kafka, no DB, no framework imports
        var score = CreditScoring.evaluate(application);
        return new CreditResult(score, score >= 650);
    }
}
```

Process definition wires it up:

```yaml
nodes:
  - { id: validate,     type: map, handler: ValidateHandler }
  - { id: credit-check, type: map, handler: CreditCheckHandler }
edges:
  - { from: validate, to: credit-check }
```

Handlers are unit-testable without any mocking of infrastructure. The same handler runs identically in the test micro stack and the production Kafka stack.

---

## Deployment

**OSS (Docker Compose)** — standard runtime image + handler JAR on the classpath. No Docker rebuild for handler changes.

```yaml
services:
  negotex-runtime:
    image: negotex/java-runtime:latest
    volumes:
      - ./handlers/loan-app.jar:/handlers/loan-app.jar
    environment:
      NEGOTEX_HANDLERS_PATH: /handlers/loan-app.jar
      NEGOTEX_PROCESS_CONFIG: /config/loan-app.yaml
      KAFKA_BROKERS: kafka:9092
      TIMESCALEDB_URL: jdbc:postgresql://timescaledb:5432/negotex
      VALKEY_URL: valkey:6379
```

**Enterprise** — Kubernetes + Enterprise Control Plane (Rust). Each node type scales independently as a separate Deployment. The ECP Operator manages `NegotexRuntime` CRDs, sidecar injection, and topic lifecycle. GitOps-compatible: every UI action produces a CRD that can be authored as a manifest.

---

## Multilanguage handlers

Handlers are not limited to Java. Negotex is building processor kits for:

| Kit | Phase | Target |
|---|---|---|
| `negotex-java` | Current | Enterprise Java shops |
| `negotex-fsharp` | Phase 2 | Financial markets, quant, risk |
| `negotex-rust` | Phase 3 | Systems-level, security-critical nodes |

F# is prioritised for Phase 2 because of its dominance in financial services domain modelling — algebraic types and discriminated unions are a natural fit for regulated domains where invalid states must be unrepresentable.

Each language kit communicates directly with Kafka using native clients. There is no External Task polling pattern — no language is a second-class citizen.

---

## Open-core model

| | Community (Apache 2.0) | Enterprise |
|---|---|---|
| Workflow execution engine | ✅ Full | ✅ |
| All nine primitives | ✅ | ✅ |
| Envelope hash chains | ✅ | ✅ |
| Execution contracts | ✅ | ✅ |
| Consistency contracts | ✅ | ✅ |
| OSS console | ✅ | ✅ |
| Multi-cluster management | — | ✅ |
| Blue/green deployments | — | ✅ |
| Process replay debugging | — | ✅ |
| Compliance reporting | — | ✅ |
| Kubernetes Operator | — | ✅ |
| SLA + support | — | ✅ |

The community edition is complete and production-ready — not a teaser. Any team can run Negotex in production without a commercial licence.

Pricing is per-cluster, not per-execution. No metering surprises as process volume grows.

---

## Project status

- [x] Architecture Decision Records (published ADRs, see [`docs/ADRs.md`](./docs/ADRs.md))
- [x] arc42 system architecture document
- [x] Java runtime — 13 kit modules (see [Build](#build) for known build issues)
- [x] All nine node primitives (Map, Fork, Join, Choice, Merge, Filter, Wait, Trigger, Terminate)
- [x] Envelope hash chains — ADR-028 compliant (`HashChainStep`, `ExecutionResultCanonicalizer`)
- [x] Audit persistence — `handler_version` + `envelope_hash` on all TimescaleDB / H2 records
- [x] Transport abstraction — `DeliveryContext`, `ReceivedEnvelope`, `StatefulProcessor`
- [x] Retry-topic pattern for stateless nodes; stateful nodes fail directly to DLQ
- [x] `negotex-starter-micro` — in-process transport, H2, in-memory correlation (no Docker)
- [ ] First integration test (Trigger → Map → Terminate, micro stack)
- [ ] `TriggerProcessor` REST endpoint
- [x] `ops/` structure validation and protocol contracts (schemas, topic-naming vectors, conformance cases)
- [ ] `ops/` compiler stages beyond structure validation, apply, project generator, CLI
- [ ] OSS console (Svelte 5 + Texivia, ADR-040)
- [ ] `negotex-fsharp` processor kit
- [ ] Enterprise Control Plane (Rust)

---

## Documentation

- [`/docs/adr/`](./docs/adr/) — Architecture Decision Records; index in [`/docs/ADRs.md`](./docs/ADRs.md)
- [`/protocol/`](./protocol/) — topic naming, JSON schemas, OpenAPI draft, conformance cases
- [`/docs/arc42.md`](./docs/arc42.md) — System architecture (arc42 format)
- [`/kits/java/adapter/persistence-timescale/src/main/resources/db/audit-event-schema.sql`](./kits/java/adapter/persistence-timescale/src/main/resources/db/audit-event-schema.sql) — Canonical TimescaleDB DDL

---

## License

Community edition: [Apache 2.0](LICENSE)  
Enterprise Control Plane: Commercial — contact for licensing.
