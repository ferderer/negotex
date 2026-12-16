# Adapter guarantees matrix

The guarantees each provider declares (ADR-046) and the evaluation of existing providers and candidates. A new candidate is added as a row and evaluated before a module is written.

**Rule for candidates (principle "nothing left to remove"):** a candidate earns a module only if it makes possible a combination of guarantees, or a target environment, that no existing provider covers. "Another broker" is not a reason.

Values marked *unverified* have not been checked against code or documentation and must be verified before anyone relies on them. Throughput and resource figures are only entered when measured (benchmark family C); until then they read *not measured*.

## Guarantees

| Provider ID | Module | Roles | `durable` | `ordering` | `multiNode` | `txResource` | Status |
|---|---|---|---|---|---|---|---|
| `kafka` | `transport-kafka` | transport | yes | per-instance (partition key `processInstanceId`) | yes | none | exists |
| `inprocess` | `transport-inprocess` | transport | no (heap queues) | per-instance (one FIFO queue and one listener per edge) | no | none | exists |
| `postgres` | `postgres` (ADR-047) | transport, correlation, persistence | yes | per-instance (lock per edge and instance) | yes | `jdbc:<datasource-id>`, shared by all roles | planned |
| `valkey` | `correlation-valkey` | correlation | depends on Valkey persistence configuration (AOF/RDB) | – | yes | none | exists |
| `inmemory` | `correlation-inmemory` | correlation | no | – | no | none | exists |
| `timescale` | `persistence-timescale` | persistence | yes | – | – | none (own `DriverManagerDataSource`) | exists, replaced by `postgres` (ADR-047) |
| `h2` | `persistence-h2` | persistence | no (`jdbc:h2:mem:`) | – | – | none | exists |
| `noop` | `persistence-noop` | persistence | no (writes nothing) | – | – | none | exists |

Redpanda is not a provider of its own: it is used through `kafka` (ADR-003).

## Derived guarantees of the presets

| Preset | Transport | Correlation | Persistence | Transactional audit | Atomic Wait | `auditCertification` possible |
|---|---|---|---|---|---|---|
| Micro | `inprocess` | `inmemory` | `h2` | no | no | no |
| Standard | `kafka` | `valkey` | `postgres` (Timescale) | no | no | no |
| PostgreSQL | `postgres` | `postgres` | `postgres` | yes | yes | yes |

## Evaluation

A verdict is a proposal until an ADR confirms it.

| Provider / candidate | Components at runtime | Minimum resources | Throughput | Available in target environments (public sector, OKD, managed cloud) | Licence | New guarantee or environment it enables | Verdict |
|---|---|---|---|---|---|---|---|
| `kafka` | broker (KRaft) | not measured | not measured | managed offerings widespread; often not offered on public-sector clusters | Apache 2.0 | high throughput, partition scaling | keep (Standard) |
| `inprocess` | none | not measured | not measured | everywhere (inside the JVM) | – | zero infrastructure for development and tests | keep (Micro) |
| `postgres` | PostgreSQL | not measured | not measured | almost always available, including plain PostgreSQL on OKD | PostgreSQL Licence; TimescaleDB: Apache 2.0 core, compression and policies under the Timescale Licence (*unverified*) | transactional audit, atomic Wait, single-component deployment | build (ADR-047) |
| `valkey` | Valkey | not measured | not measured | *unverified* | BSD-3-Clause | correlation next to Kafka without a database round trip | keep (Standard) |
| `inmemory` | none | not measured | not measured | everywhere | – | zero infrastructure for development and tests | keep (Micro) |
| `h2` | none | not measured | not measured | everywhere | MPL 2.0 / EPL 1.0 | persistence without a database server for development and tests | keep (Micro) |
| `noop` | none | – | – | everywhere | – | none beyond `h2` | candidate for removal: `h2` in memory covers the same use |
| `timescale` | TimescaleDB | – | – | – | – | none once `postgres` exists | remove (ADR-047) |
