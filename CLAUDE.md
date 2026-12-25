# Negotex

Negotex is an open-core (Apache 2.0) workflow engine that works without a central orchestrator and stays BPMN-compatible. The process graph is compiled into a message topology: every edge is a Kafka topic, and every node is a stateless processor built from nine functional primitives. The audit trail is tamper-evident through envelope hash chains, aimed at regulated industries such as banking and insurance. A closed-source Rust Enterprise Control Plane is planned later.

## Principle: nothing left to remove

Something is finished when nothing more can be left out.

1. Every module, dependency, option and topic needs a reason today. "Maybe later" is not one.
2. Remove before adding. Whatever can be removed without breaking a test, a contract in `protocol/` or an ADR is
   removed.
3. No speculative architecture: no interface with a single implementation. Exceptions: the infrastructure interfaces
   in `runtime-api` (transport, persistence, correlation), the handler API in `api`, `Publisher`.
4. One solution per problem: one JSON library, one HTTP client, one way to configure something.
5. Every new dependency is justified in the ADR of the area it belongs to: what for, what it costs, why the JDK or
   an existing dependency is not enough. `ops` stays free of Spring and of the kit.
6. Measure, don't guess. Claims about throughput, latency and resources are measured (benchmarks), never estimated.
7. No dead code, no commented-out blocks, no TODOs. Comments explain the why, never the what.
8. When in doubt, the solution with less code, fewer parts and less configuration wins.

## Repository layout

- `kits/java/` — Java kit, 13 Maven modules: `api`, `runtime-api`, `annotation-processor`, `runtime`, `adapter/{transport-kafka,transport-inprocess,persistence-timescale,persistence-h2,persistence-noop,correlation-valkey,correlation-inmemory}`, `starter/{standard,micro}`.
- `ops/` — `ops-model` and `ops-compiler` (pure modules, no Spring, no kit dependency, enforced by maven-enforcer).
- `protocol/` — language-neutral contracts shared by all kits and ops: topic naming + `topic-naming-vectors.json`, JSON schemas, OpenAPI draft, `conformance/` cases, audit event schema.
- `docs/` — `arc42.md`, `ADRs.md` (index of the published ADRs with implementation status), `adr/`, `design/` (designs not built yet).
- Benchmarks (family A conformance, family B credit application, Operaton adapter) live in a separate public repository.
- Decision records, ideas, insights and the conversation history extracted from the chats, early drafts, the merge provenance, plus business decisions (pricing) and the Enterprise specs, are not in this repository: they live in the private repository `internal` (workspace sibling, never published).

## Build and test

Verified on 2026-12-25 with JDK 25 and Maven 3.9.16 (the build compiles with `release` 21). Guard4j (`dev.guard4j:guard4j-api` and, in test scope, `guard4j-archunit`, version 1.0.1) comes from Maven Central.

```bash
mvn -pl ops/ops-model,ops/ops-compiler -am verify   # ops engine, 63 tests
mvn verify -Dinvoker.skip=true                      # kit + ops
mvn verify                                          # also runs the 13 annotation-processor invoker projects
```

The kit has few tests: the invoker projects, `HashChainProofTest` in `runtime-api`, the failure, failure-analyzer and Guard4j rule tests in `runtime`, the H2 writer test, `EnvelopeSerializerTest` and the Timescale writer integration test; the ops modules have 63.

The Timescale writer integration test runs only when `NEGOTEX_TEST_TIMESCALE_JDBC_URL` points to a database with the TimescaleDB extension in `public`, e.g. `jdbc:postgresql://localhost:5432/postgres?user=postgres&password=...` against `timescale/timescaledb`; it works in an isolated, temporary schema.

## Current state

As of November 2026 the Java runtime is largely implemented under the dev.negotex package: api, annotation processor, runtime-api, runtime, starters (micro/standard) and adapters for Kafka and in-process transport, TimescaleDB/H2/noop persistence, Valkey/in-memory correlation. In place: polymorphic NodeProcessors, publisher with publish/commit, DeliveryContext, retry through `sendRetry` to the incoming topic (ADR-042 describes a different target design, see below), stateful nodes failing without retry, and the ADR-028 hash chain with HashChainStep, HashChainProof and handlerVersion. `ops` has the model and the structure validation (StructureValidator, conformance cases); resolve/compile/apply, the project generator and the CLI do not exist yet. The protocol contracts (topic-naming vectors, JSON schemas, OpenAPI draft) are in `protocol/`. The console is planned as Svelte 5 + Texivia (ADR-040, proposed) and is not implemented. A benchmark framework (families A and B, separate repository) exists with Operaton as the first external engine (96% conformance in the first run); family C is planned.

ADRs live in `docs/adr/` as `ADR-NNN-*.md`, indexed in `docs/ADRs.md`. Each ADR states the decision as it is today (rewrite or delete, never "superseded") and has an Implementation row and a Validation section with evidence. Numbers have gaps on purpose (ADR-033 is internal, ADR-036 was removed). Open deviations between ADR and code are listed in the Validation sections, the important ones: ADR-042 (retry with backoff, DLQ topics and redrive are the target; the code retries via `sendRetry` without backoff and writes nothing to a DLQ topic, so an envelope with exhausted retries is dropped), ADR-012 (Filter/Join pairing not implemented).

## Conventions and constraints

- Base package and Maven groupId are dev.negotex; domain is negotex.dev.
- Build with Maven multi-module (not Gradle); other language kits are planned with their own build systems. Minimum is Java 21 (virtual threads) and Kafka 4 KRaft; the root POM compiles with `release` 21.
- No central orchestrator: each edge is one topic named {processId}-v{version}.edge.{source}-to-{target}. DLQ topics are {processId}-v{version}.dlq.{nodeId}. The partition key is processInstanceId.
- Edge ID is always {from}-to-{to}. Node and process IDs are kebab-case [a-z0-9]+(-[a-z0-9]+)* with no dots and no hyphen segment equal to 'to'. Versions are semver.
- Use only the nine primitives: Map, Fork, Join, Merge, Choice, Filter, Wait, Trigger, Terminate. BPMN compatibility comes from import/compilation, not BPMN node types.
- YAML (process.yaml + deployment.yaml) is the single source of truth, with edges kept in one central 'edges' list. ops compiles them into one runtime-manifest.yaml per runtime instance, and the runtime reads only that manifest. `deployment.yaml` also names the provider for each infrastructure role (ADR-046).
- Payload is an immutable, additive Map<String,Object>, and attributes are never mutated. Transport metadata goes through DeliveryContext/ReceivedEnvelope and never into the payload.
- Handlers contain business logic only and run as PURE (no-arg constructor) or DIRTY (Spring-injected dependencies). The mode comes from the runtime manifest today; `@NegotexHandler` from ADR-005 does not exist yet and who declares the mode is open. DIRTY requires a YAML governance policy. Input/output mapping uses @PayloadKey/@PayloadInput/@PayloadOutput with generated extractors and inserters.
- Processors publish only via Publisher.publish(event) and commit(), with the ack held in the transport. Infrastructure interfaces live in runtime-api, implementations in kits/java/adapter/* modules. Providers are composed freely per role (transport, correlation, persistence) and resolved at startup by ID (ADR-003, ADR-046); no @ConditionalOnProperty. The code still composes by starter, see the deviations in ADR-003.
- Retry (current code): stateless nodes only, via `sendRetry` to the incoming topic with `x-negotex-retry-count`; Join and Wait do not retry. The target is ADR-042 (in-process retry with backoff, per-node DLQ topic, redrive in `ops`); implement against the ADR.
- Audit goes to node_completions, node_failures and process_terminations (no ENTERED event), in write mode `async` or `transactional` depending on the composition (ADR-044); `auditCertification` requires `transactional`. Every row carries handler_version and envelope_hash.
- Errors are exceptions based on Guard4j (NegotexError, NegotexException/NegotexHandlerException, ADR-048). Do not use result types. Add new exception classes only when they are caught separately. A fixed reason is an error constant of its own, not a generic constant with text. Context goes to `log` (identifiers only, never payload values); Negotex logs it itself. Never attach `getMessage()` of a caught exception: pass it as cause, and in payload conversion and envelope serialisation pass no cause at all, since Jackson's messages can quote payload values (`Guard4jRulesTest`).
- Database schema: plain SQL files today (`protocol/audit-event-schema.sql`, copy in the Timescale adapter); no Flyway in the code. If migrations are introduced, use timestamp versions (VyyyyMMddHHmmss__name.sql).
- Kubernetes/operator support is Enterprise-only (ECP in Rust); the OSS deployment boundary is Docker Compose. The ECP never executes workflow logic.

## Key decisions

See `docs/ADRs.md` for all ADRs. The ones to know first:

- [ADR-001](docs/adr/ADR-001-No-Central-Orchestrator.md) no central orchestrator, topic per edge
- [ADR-002](docs/adr/ADR-002-Immutable-Envelope.md) immutable envelope, additive payload
- [ADR-003](docs/adr/ADR-003-Infrastructure-Stacks.md) one runtime, composable adapters with presets Micro, Standard and PostgreSQL
- [ADR-006](docs/adr/ADR-006-Node-Primitives.md) the nine primitives
- [ADR-025](docs/adr/ADR-025-Publisher-Interface.md) Publisher: `publish(EnvelopeEvent)` and `commit()`
- [ADR-026](docs/adr/ADR-026-Kafka-Topic-Configuration.md) topic naming and ID rules
- [ADR-027](docs/adr/ADR-027-Audit-Storage.md) and [ADR-028](docs/adr/ADR-028-Envelope-Hash-Chains.md) audit tables and hash chain
- [ADR-041](docs/adr/ADR-041-Ops-Engine.md) and [ADR-042](docs/adr/ADR-042-Retry-and-DLQ-Topics.md) `ops` engine and retry/DLQ (proposed, `ops` is just starting)
- [ADR-043](docs/adr/ADR-043-Transport-Layer-Abstraction.md), [ADR-044](docs/adr/ADR-044-Persistence-Layer-Abstraction.md), [ADR-046](docs/adr/ADR-046-Adapter-Catalogue-and-Guarantees.md) and [ADR-047](docs/adr/ADR-047-PostgreSQL-Adapter.md) adapters, audit write modes, guarantees, PostgreSQL adapter

## Local development

- Development happens on Linux, macOS and Windows (Git Bash or WSL).
- Scripts are Bash only (`#!/usr/bin/env bash`, `set -euo pipefail`) and run on Linux, macOS and Git Bash. No
  PowerShell or batch files, no second version of the same script for another system.
- A script does no more than the commands documented in the README and assumes no system-specific tools (Homebrew,
  Colima, `lsof`). It lives next to what it concerns, not in a root-level `scripts/` directory.
- Defaults such as ports are the same for everyone. Whoever needs others sets environment variables or uses an
  uncommitted `compose.override.yaml`. Personal helper scripts stay local (`.git/info/exclude`).
- No secrets in Git, not even in tests or examples; `.env` is in `.gitignore`.

## Git

- **One branch per work package, always from current `main`:** `git fetch origin && git switch -c
  <initials>/<topic> origin/main`. Never branch off another feature branch, never merge `main` into the branch.
- **Stay current by rebasing:** `git fetch origin && git rebase origin/main`. Resolve conflicts in your own branch,
  not in `main`.
- **Review fixes go into the same branch and PR,** not a new branch. Each fix is a `git commit --fixup <sha>` on the
  commit it concerns; before pushing, `git rebase -i --autosquash origin/main`.
- **Pushing:** first push with `git push -u origin HEAD`, after a rebase only `git push --force-with-lease`. Never
  `--force`, never to `main` or someone else's branch.
- **Shortcut:** `/rebase-main` does fetch, rebase with autosquash and the safe push in one step.
- **Commits:** few, self-contained commits; each one builds and is green. The message is in English and says what
  changes and why. No "wip", "first try", "fix". What is not in the diff is not in the message.
- **Pull request:** one topic per PR. Before the PR run `mvn verify` and `/review-arch`, `/review-contracts`,
  `/review-runtime`; fix the findings or justify them in the PR. Merged by squash, by the maintainer only. The branch
  is deleted afterwards.

## Knowledge base

The knowledge extracted from design conversations (decision records, ideas, insights, history) is kept in the private repository `internal`, not here, together with the provenance of every imported file.
