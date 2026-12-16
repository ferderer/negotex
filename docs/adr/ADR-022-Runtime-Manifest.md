# ADR-022 — Runtime manifest

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 3 — Multilanguage & runtime |

## Decision

`ops` (ADR-041) generates a Runtime Manifest per runtime instance at deployment time. The manifest contains everything the runtime needs to start:

| Section | Content |
|---|---|
| `process` | Process ID, version, node definitions |
| `runtime` | Language, handler artifact location |
| `handlers` | Handler reference → implementation mapping |
| `infrastructure` | Kafka brokers, Valkey URL, TimescaleDB URL, VictoriaMetrics URL |
| `topics` | Incoming and outgoing topic name per node |
| `secrets` | References only (names/paths) — never values |

Secrets are resolved by the runtime itself from Vault or environment variables at startup. The manifest is delivered via Kubernetes ConfigMap or mounted volume.

## Consequences

A single document contains everything needed to start a runtime instance — no runtime coordination with `ops` after startup. The manifest is debuggable (inspectable YAML/JSON). Secret values never appear in the manifest, preserving security properties of secret management systems.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Partial |

**Evidence**

- `kits/java/runtime-api/src/main/java/dev/negotex/manifest/RuntimeManifest.java` and `kits/java/runtime/src/main/java/dev/negotex/runtime/manifest/ManifestLoader.java:37` load the manifest from a YAML file at startup. Secrets are references only: `kits/java/runtime-api/src/main/java/dev/negotex/manifest/InfrastructureManifest.java:7-8,39`; `kits/java/adapter/persistence-timescale/src/main/java/dev/negotex/persistence/TimescaleEnvelopeEventWriterFactory.java` resolves them from the environment.

**Deviations and proposed changes**

- Generating the manifest is the compile stage of `ops`, which does not exist yet (ADR-041). ConfigMap delivery belongs to the Enterprise operator (ADR-037).
