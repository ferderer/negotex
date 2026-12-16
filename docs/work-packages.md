# Work packages

Derived from the [architecture review](architecture-review.md) of `feature/ops`, the [decisions on its open questions](architecture-review-decisions.md) and ADR-046/047. Those three documents and the two ADRs are on the branch `arch-review` and reach `main` with WP-01.

Each package is one branch and one pull request (CLAUDE.md, Git). A package that names an open point does not decide it: the agent stops and asks the maintainer.

## Overview

| ID | Package | Depends on |
|---|---|---|
| WP-01 | Split `feature/ops` into three pull requests | – |
| WP-02 | Rewrite the ADRs affected by the decisions | WP-01 |
| WP-03 | Remove documentation drift | WP-01 |
| WP-04 | Align the validator and the conformance cases | WP-01 |
| WP-05 | Run the protocol vectors and conformance cases in the kit | WP-01 |
| WP-06 | Removals from the review | WP-01 |
| WP-07 | Manifest and deployment contract | WP-02 |
| WP-08 | Provider IDs, guarantees and resolution per role | WP-07 |
| WP-09 | Contract test suites per role | WP-08 |
| WP-10 | PostgreSQL module: persistence role | WP-08 |
| WP-11 | Versioned database schema and `ops apply` | WP-10, `ops apply` (ADR-041) |
| WP-12 | PostgreSQL module: transport role | WP-10 |
| WP-13 | PostgreSQL module: correlation role and transactional write mode | WP-12 |
| WP-14 | Guarantee checks in `ops compile` and at startup | WP-08, `ops compile` (ADR-041) |
| WP-15 | CLI: composition of the project | WP-14, CLI (ADR-034) |
| WP-16 | Images: PostgreSQL preset first | WP-13 |
| WP-17 | Benchmark family C for the PostgreSQL preset | WP-13 |
| WP-18 | Kit tests for retry, commit order, idempotence and multi-node chains | WP-01 |
| WP-19 | Hash chain verifiability (ADR-028) | open points |

## WP-01 — Split `feature/ops` into three pull requests

Decision 10.

- **`ops`:** model, validator, conformance cases, topic vectors.
- **Baseline:** Java 21, Guard4j move.
- **Documentation:** ADR rewrite of the branch, architecture review, review decisions, ADR-046, ADR-047, guarantees matrix, this file.

**Done when:** three branches from current `main`, each builds and is green (`mvn verify`), the documentation PR contains no code. `feature/ops` is closed.

## WP-02 — Rewrite the ADRs affected by the decisions

Every ADR states the decision as it is today (CLAUDE.md). After this package `architecture-review-decisions.md` no longer overrides anything.

| Decision | ADRs and documents |
|---|---|
| 1, 17 | ADR-022 |
| 2 | ADR-029 (confirm), ADR-041, arc42 8.3 |
| 3 | ADR-020 |
| 4 | ADR-012 |
| 5 | ADR-010, ADR-012, ADR-016 |
| 6 | ADR-041: status Accepted, open points listed |
| 8 | ADR-041, ADR-047 |
| 11, 12, 13 | ADR-042, ADR-047: close the open points |
| 14 | ADR-034 |
| 15 | ADR-003 |
| 16 | ADR-044, guarantees matrix |
| — | ADR-028: Implementation Partial (review 1.5) |

**Done when:** no ADR contradicts the decisions; `docs/ADRs.md` shows the new statuses; the decisions file states that it is fully carried over.

## WP-03 — Remove documentation drift

The table "Documents that no longer match the code" of the review, plus:

- Move "Unique Selling Points" (`.md` and `.pdf`) to the repository `internal`; drop the 10x claim (decision 9).
- Move the OpenAPI draft to `docs/design/` (decision 7).
- Review the other loose files in `docs/` (`Kubernetes und Negotex.md`, `Negotex - Flexible Handler Plugin Architecture.md`, `Negotex_High_Value_Features.md`): published decision, design, or `internal`. **Open point:** where each one goes is decided by the maintainer.
- README: remove `@NegotexHandler`, the wrong environment variables, "production-ready" and the DLQ claim; describe composition by role once WP-15 lands.

**Done when:** every row of the review table is fixed or moved into an ADR's deviations.

## WP-04 — Align the validator and the conformance cases

- Default edge on a Filter: fires if and only if no other edge is active (decision 4). Validator, `FilterProcessor`, conformance case.
- Choice and Filter with conditions only: error until ADR-016 is implemented (decision 5).
- Move the structural cases duplicated in `StructureValidatorTest` to `protocol/conformance`; keep Java tests only for what the schema already rejects.
- Add a conformance case for each of the 22 structure codes (8 exist).
- `findingsComeInDefinitionOrderAndAreRepeatable`: assert the order, not only repeatability.

**Done when:** every structure code has a conformance case; no structural case exists twice.

## WP-05 — Run the protocol vectors and conformance cases in the kit

`TopicNames.java` and ADR-041 claim that both implementations are checked against the topic vectors; only `ops` runs them.

**Done when:** the kit's topic naming runs `topic-naming-vectors.json` in its tests; a deviation in either implementation fails the build.

## WP-06 — Removals from the review

Section 3 of the review:

1. The kit's `dev.negotex.definition` package (update the evidence in ADR-020 and ADR-029).
2. `Envelope.transition()` and the `Transition` record.
3. Unused `ops-model` API (`handlerRef()`, `conditionExpr()`, `Diagnostics.addAll()`, `errors()`, `Severity.INFO`, `NodeDefinition.config`) and `INFO` in the OpenAPI draft.
4. `conditionStrategy` in the process schema; `NTX-S063` becomes an error.
5. Duplicate edge ID parsing: `ProcessorStarter` uses `EdgeManifest.id`.
6. POM leftovers: commented-out `cli` module, notes on future `ops` modules, unused managed `ops-compiler` entry.
7. `docs/design/audit-payload-store.sql`.
8. One JSON library: move `runtime-api` from Jackson 2 to Jackson 3, as in the adapters and `ops` (principle 4).

**Open point:** the retention columns nothing writes (`*_flags`, `jurisdictions`, `anchor_reference_id`) are part of ADR-027. Removing them changes that ADR; the maintainer decides.

**Done when:** each item is removed with its references, the build is green.

## WP-07 — Manifest and deployment contract

Decisions 1, 3, 17.

- Rewrite `protocol/runtime-manifest.schema.json` from `RuntimeManifest.java`, with the role-based infrastructure part.
- New deployment schema: `resources`, `roles` (`provider`, `resource`, `config`), `runtimes`.
- `InfrastructureManifest` becomes role-based; fixed per-product fields disappear.
- Conformance test: schema examples load into the record.

**Done when:** schema and record describe the same manifest, proven by the test; `runtimes` are removed from the process schema.

## WP-08 — Provider IDs, guarantees and resolution per role

ADR-046.

- Each factory gets `id()` and its guarantees; `txResource` follows from the referenced resource (decision 17).
- `NegotexAutoConfiguration` resolves each role from all present providers: explicit choice wins, a single provider is taken, several unnamed ones fail the startup with the candidates listed.

**Done when:** two providers of one role on the classpath start correctly with an explicit choice and fail clearly without one; tests cover all three cases. The starters stay until WP-15.

## WP-09 — Contract test suites per role

ADR-046. One suite per role interface (transport, correlation, persistence) that every provider runs: acknowledgement, redelivery, ordering per instance on an edge where declared, durability where declared, write semantics of the events.

**Done when:** every existing provider passes its suite; a provider that declares a guarantee it does not keep fails.

## WP-10 — PostgreSQL module: persistence role

ADR-044, ADR-047, decisions 16, 17.

- Module `negotex-postgres` with the persistence provider. Connection pool through `spring-boot-starter-jdbc` (HikariCP, already a dependency of the JDBC adapters), no `DriverManagerDataSource`.
- One audit schema as a module resource: plain PostgreSQL with native partitioning; `timescale: true` (default) converts to hypertables; missing extension fails the startup.
- Write mode `async`: order per instance kept, bounded queue, no Spring `@Async`.
- Remove `persistence-timescale`, `persistence-noop`, the schema copies; adjust the starters.

**Done when:** the integration test runs against plain PostgreSQL and against TimescaleDB; the H2 writer also uses a pool.

## WP-11 — Versioned database schema and `ops apply`

Decision 8. SQL files with timestamp versions and a version table, no Flyway. `ops apply` applies them; the runtime checks the version at startup and fails on a mismatch.

**Done when:** a fresh database is set up by `ops apply` alone; a runtime against an outdated schema refuses to start with a message naming the expected version.

## WP-12 — PostgreSQL module: transport role

ADR-047, decisions 11, 13.

- Queue table, `FOR UPDATE SKIP LOCKED`, `pg_try_advisory_xact_lock` per (edge, instance), `LISTEN/NOTIFY` only as wake-up, polling after restart.
- Retry with `attempt` and `not_before`; dead letter as edge ID `dlq.{nodeId}`.

**Done when:** the transport passes its contract suite (WP-09), including two runtime instances sharing the work.

## WP-13 — PostgreSQL module: correlation role and transactional write mode

ADR-044, ADR-047.

- Join and Wait state tables, message correlation by name and key, buffering with deadline, atomic consumption of a waiting state.
- Write mode `transactional`: step, next envelopes, correlation change and audit event in one transaction.

**Done when:** the correlation provider passes its suite; a test kills a worker mid-step and finds neither a half-written step nor a gap in the hash chain.

## WP-14 — Guarantee checks in `ops compile` and at startup

ADR-046, ADR-030. The three rules (`auditCertification` needs transactional audit and durability, Wait needs durable correlation as a warning, several instances need `multiNode`) in `ops compile`; the runtime compares the resolved providers with the manifest.

**Done when:** each rule has a positive and a negative test in `ops`; a hand-edited POM that contradicts the manifest fails the startup.

## WP-15 — CLI: composition of the project

ADR-034, ADR-046, decision 14. Switches `--transport`, `--correlation`, `--persistence`, default `postgres`; generated POM with exactly the chosen modules; `deployment.yaml` with every role resolved; note for combinations that are not presets. The starters are removed.

**Open point:** ADR-034 lists Kubernetes manifests as generated output, against the OSS boundary of Docker Compose; the maintainer decides before the generator writes deployment files.

**Done when:** every preset and one non-preset combination are generated and start.

## WP-16 — Images: PostgreSQL preset first

Decision 15. GitHub Actions workflow building the PostgreSQL preset image and publishing it to GHCR; Micro next; Standard after WP-17 has measured Kafka.

**Done when:** a tagged build publishes the image; a Compose file with nothing but this image and PostgreSQL runs the family-A conformance process.

## WP-17 — Benchmark family C for the PostgreSQL preset

Principle 6, decision 13. In the benchmark suite (separate repository after `feature/ops`): throughput and latency of the PostgreSQL preset on 1 CPU and 1 GiB; advisory lock against `DISTINCT ON`; vacuum settings of the queue table.

**Done when:** the figures are published with their configuration and entered in the guarantees matrix; ADR-047 states the measured limit instead of an estimate.

## WP-18 — Kit tests for retry, commit order, idempotence and multi-node chains

Review section 2: no tests exist for retry and failure handling, commit order, idempotence, or a hash chain across several nodes. The Timescale test creates the writer directly and cannot see how it is wired.

**Done when:** each of the four areas has tests against the Micro preset; the writer is tested through the Spring context.

## WP-19 — Hash chain verifiability

Review 1.5: the chain cannot be recomputed from the tables, no verifier exists, the Wait suspend hash is a dead end, and the `§` separator can occur in `executionResult`. ADR-030 requires the runtime to verify the chain for `auditCertification`.

**Open points, all for the maintainer before any code:** which hash inputs are stored so the chain can be recomputed; how the Wait suspend hash connects to the resume; which encoding replaces the separator (length prefix or canonical JSON); whether verification runs after every instance or on demand.

**Done when:** decided in ADR-028, then a verifier recomputes the chain of a multi-node instance from the tables and detects a modified row.
