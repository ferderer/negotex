# Decisions on the open questions of the architecture review

Decided by the maintainer on 2026-12-12. The questions are numbered as in section 5 of the [architecture review](architecture-review.md). Until the affected ADRs are rewritten, this file takes precedence over ADR text that contradicts it.

## From the review

### 1. The JSON schema is the authoritative manifest format

The manifest is the interface between `ops` and every kit, and kits in other languages are planned, so the contract has to be language-neutral. The schema is rewritten from `RuntimeManifest.java`, because the record describes what actually runs, and its infrastructure part is role-based from the start (ADR-046, decision 17). A conformance test loads the schema examples into the record.

Affects: ADR-022, `protocol/runtime-manifest.schema.json`, `RuntimeManifest.java`.

### 2. Capabilities live only in the YAML policy

Two sources of truth drift apart; ADR-029 rejects them for that reason. A capability is a permission and belongs to the YAML contract. The handler descriptor loses `capabilities`; it may carry `mode`, which is a fact about the handler's code.

Affects: `protocol/handler-descriptor.schema.json`, ADR-041, arc42 8.3.

### 3. `runtimes` belong in `deployment.yaml`

`process.yaml` says what runs, `deployment.yaml` says where and with what. The same process can be distributed differently. The deployment schema is created together with the role blocks of decision 17.

Affects: ADR-020, `protocol/process-definition.schema.json`, new deployment schema.

### 4. A default edge on a Filter fires if and only if no other edge is active

The BPMN inclusive gateway has a default flow and Filter is its counterpart; forbidding the default edge would leave a gap in BPMN import. "Zero active edges is valid" holds only for a Filter without a default edge. The runtime implements this; a conformance case covers it.

Affects: ADR-012, `FilterProcessor`, `protocol/conformance/`.

### 5. Choice and Filter with conditions only are rejected until the runtime can run them

A validator that accepts what the runtime cannot execute moves the error into operation. The validator reports an error until ADR-016 is implemented, then the check is lifted. The specification stays as it is.

Affects: `StructureValidator`, ADR-010, ADR-012, ADR-016.

### 6. ADR-041 is Accepted

`ops` is being built on it. What is still open is listed as open points in the ADR, as in ADR-045, not expressed by the status.

### 7. `protocol/` holds only contracts that something tests

The OpenAPI draft moves to `docs/design/`. The manifest schema stays in `protocol/` once it is rewritten (decision 1) and covered by the conformance test; until then it is a draft as well.

### 8. `ops apply` applies the database schema; the runtime only checks its version

Public-sector deployments often grant applications no DDL rights. The schema is a set of versioned SQL files with timestamp versions (`VyyyyMMddHHmmss__name.sql`) and a version table, without Flyway. `ops apply` applies them; a DBA can apply the same files by hand. The runtime checks the schema version at startup and fails on a mismatch.

Affects: ADR-041, ADR-047, the PostgreSQL module.

### 9. "Unique Selling Points" moves to the private repository `internal`

It is labelled "internal reference". The 10x throughput claim is removed until benchmark family C measures it.

### 10. The branch `feature/ops` is split into three pull requests

One topic per PR:

1. `ops` (model, validator, conformance cases, topic vectors),
2. baseline (Java 21, Guard4j move),
3. documentation (ADR rewrite, architecture review, ADR-046, ADR-047, this file).

The audit write is not fixed in this branch; it is implemented with ADR-044 and ADR-047.

## From the decisions of 2026-12-12

### 11. Retry and DLQ on the PostgreSQL transport use the queue table

The queue row gets the columns `attempt` and `not_before`; workers take only rows with `not_before <= now()`. The dead letter is a row in the same table with the edge ID `dlq.{nodeId}`, mirroring the topic naming of ADR-026. Redrive sets the edge ID back. No additional table.

Affects: ADR-042, ADR-047.

### 12. No outbox for DIRTY handlers now

An outbox would require the handler API to return intents instead of calling out. ADR-030 classifies such handlers as `eventual`, idempotency is the author's responsibility. If an outbox is needed later, it comes as a dedicated outbound node, not as a change of the handler API.

Affects: ADR-047 (open point closed).

### 13. Lock per edge and instance: `pg_try_advisory_xact_lock`

A transaction-level advisory lock on a hash of (edge, instance) needs no extra table and ends with the transaction; it works with PgBouncer in transaction mode, session-level advisory locks would not. If the lock is taken, the row is skipped. The alternative, taking only the head row per key with `DISTINCT ON`, is measured against it in benchmark family C.

Affects: ADR-047 (open point closed).

### 14. The CLI defaults to `postgres` for all three roles

PostgreSQL offers the strongest guarantees with one component, and the generated Docker Compose brings it along. The Micro preset is chosen explicitly for tests.

Affects: ADR-034.

### 15. Images: PostgreSQL preset first, built with GitHub Actions and published to GHCR

Order: PostgreSQL (public sector, small, certifiable), then Micro, then Standard once benchmark family C has measured Kafka. The repository is public on GitHub, so the images are built with GitHub Actions and published to the GitHub Container Registry.

Affects: ADR-003.

### 16. `persistence-noop` is removed

H2 in memory covers the same use; "persist nothing" adds nothing of its own.

Affects: ADR-044, the guarantees matrix.

### 17. Role blocks reference named resources; `txResource` is derived

`deployment.yaml` has a top-level `resources` block with named DataSources (URL, user, `passwordRef` as today). Each role has a block `{provider, resource, config}`. `txResource` is not configured by hand: a provider that runs its role on a transactional resource reports the referenced resource as its `txResource` (Kafka, Valkey and the in-memory providers report `none`). Two roles therefore share a transaction resource if and only if they reference the same resource. The runtime manifest takes the structure over one to one.

```yaml
resources:
  main:
    type: jdbc
    url: jdbc:postgresql://db:5432/negotex
    user: negotex
    passwordRef: ${NEGOTEX_DB_PASSWORD}

roles:
  transport:   { provider: postgres, resource: main }
  correlation: { provider: postgres, resource: main }
  persistence: { provider: postgres, resource: main, config: { timescale: true } }
```

Affects: ADR-046, decision 1, the deployment schema.
