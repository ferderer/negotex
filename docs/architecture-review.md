# Architecture review: `feature/ops` against `main` (12 commits, 127 files)

The `ops` model and validator are clean, pure and small, and the hash calculation now lives in one place. **I would not merge yet:** the audit write isn't actually asynchronous, and two new contracts contradict the code or an accepted ADR. Beyond that, a fair amount can be removed.

I changed no source files. The `ops` and `runtime-api` tests pass. I did not run the full `mvn verify` or the Timescale integration test.

## 1. Consistency with the decisions

### Fix before merge

1. **The audit write runs on the hot path.**
   - `@Async` is at [TimescaleEnvelopeEventWriter.java:46](kits/java/adapter/persistence-timescale/src/main/java/dev/negotex/persistence/TimescaleEnvelopeEventWriter.java#L46), but nothing in `kits/` has `@EnableAsync`, so Spring ignores it. The H2 writer has no async at all.
   - The Timescale and H2 factories use `DriverManagerDataSource`, which opens a new connection for every event.
   - This predates the branch, but the branch newly cites `@Async` as evidence in ADR-004 and ADR-027.
   - **Resolved by decision (2026-12-12):** enabling `@Async` is not the fix; it neither keeps the order per instance nor bounds the queue. ADR-044 now defines two write modes (`async`, `transactional`), ADR-046 derives the mode from the composition, ADR-047 adds the PostgreSQL adapter that offers `transactional`. The code is listed as a deviation there. For this branch: remove the `@Async` evidence from ADR-004 and ADR-027 (done on `arch-review`); the implementation is a separate work package and does not block merging `ops`.

2. **The runtime manifest schema does not describe the manifest the kit reads.**
   - [runtime-manifest.schema.json](protocol/runtime-manifest.schema.json) has nested `process`, `handlers` and `topics`, with nodes and edges as arrays.
   - [RuntimeManifest.java](kits/java/runtime-api/src/main/java/dev/negotex/manifest/RuntimeManifest.java) has flat `processId`, maps keyed by ID, `runtimeInstance`, `defaultMaxRetries` and database credentials.
   - The schema description only says "align before relying on it". ADR-022 does not list the deviation.

3. **The handler descriptor contradicts ADR-029.** [handler-descriptor.schema.json](protocol/handler-descriptor.schema.json) requires `capabilities` per handler, and ADR-041 and arc42 8.3 agree. ADR-029 rejects handler-side capabilities because they create two sources of truth.

4. **The topic vectors do not protect the kit.** [TopicNames.java:11](ops/ops-model/src/main/java/dev/negotex/ops/model/TopicNames.java#L11) and ADR-041 say both implementations are checked against them. Only `ops` runs them.

5. **ADR-028 is marked Implemented but should be Partial.**
   - The chain cannot be recomputed from the tables, and no verifier exists.
   - The Wait suspend hash is a dead end: resume continues from the envelope parked before that step.
   - The claim that no field can contain `§` is wrong, because `executionResult` holds business data.

### Documents that no longer match the code

| Document | Problem |
|---|---|
| [README.md:62](README.md#L62), [:255](README.md#L255) | Says failures go to the DLQ. Nothing writes to a DLQ topic, so the envelope is dropped. |
| [README.md:119](README.md#L119), [:159](README.md#L159) | Uses `@NegotexHandler`, which does not exist, so the example does not compile. |
| [README.md:196](README.md#L196) | Uses `NEGOTEX_HANDLERS_PATH` and `NEGOTEX_PROCESS_CONFIG`. The runtime reads `NEGOTEX_MANIFEST_PATH`. |
| [README.md:240](README.md#L240) | "Production-ready" contradicts line 7. |
| [arc42.md:64](docs/arc42.md#L64) | "No in-process fallback" contradicts ADR-003 (Micro stack). |
| [arc42.md:193](docs/arc42.md#L193), [:589](docs/arc42.md#L589) | Describes the old one-method Publisher, against section 5.3 and ADR-025. |
| [arc42.md:224](docs/arc42.md#L224) | Shows `Envelope<T>`. The record is not generic (ADR-002). |
| [arc42.md:480](docs/arc42.md#L480), [:561](docs/arc42.md#L561) | Presents backoff, DLQ and drain-and-switch as existing. |
| ADR-006, arc42 5.2 | Choice and Filter handler "Required". ADR-010 and the validator also allow conditions. |
| ADR-007, -008, -009, -010, -012, -015 | Still show the nested `edges` form that ADR-041 dropped. |
| ADR-020 | Lists 3 structure codes. There are 22. |
| ADR-003, ADR-044 | Mention "no unit tests at all" and a Timescale writer defect. Both are outdated. |
| ADR-014, ADR-028 | Cite `TriggerProcessor.java:57` for the genesis hash. It is now at line 49. |
| [README.md:89](README.md#L89), [:128](README.md#L128), [:181](README.md#L181), [:256](README.md#L256) | Describe the two fixed stacks and starters. Correct for the code today, but not for ADR-003 and ADR-046 (composable adapters). Update when the CLI composes the project. |
| ADR-034 | Lists Kubernetes manifests as generated artefacts. The OSS deployment boundary is Docker Compose; Kubernetes is Enterprise-only (ADR-037). |
| [Unique Selling Points.md:35](docs/Unique%20Selling%20Points.md#L35) | Says the chain is "verifiable on-demand". It is not. |

## 2. Test value

- **Good:** the topic vectors, the conformance cases (exact set comparison), and the fixed hash values in `HashChainProofTest`.
- **Duplicated:** all 9 conformance cases are repeated in [StructureValidatorTest.java](ops/ops-compiler/src/test/java/dev/negotex/ops/compiler/StructureValidatorTest.java), mostly with a weaker "contains this code" check. Only 8 of 22 codes have a conformance case. Move the structural cases to `protocol/conformance` and keep Java tests only for what the schema already rejects.
- **No real check:** `findingsComeInDefinitionOrderAndAreRepeatable` (line 299) compares the validator with itself and never checks the order.
- **Blind spot:** the Timescale test creates the writer directly, so it cannot notice that `@Async` has no effect.
- **Missing:** there are no tests for retry and failure handling, commit order, idempotence, or a chain across several nodes.

## 3. What can be removed

1. **The kit's `dev.negotex.definition` package** (10 files, 832 lines). Nothing outside it uses it, it models the dropped nested form, and `ops-model` replaces it. ADR-020 and ADR-029 cite it as evidence and need updating.
2. **`Envelope.transition()` and the `Transition` record.** Their stated purpose is "future audit capture", and only `enterNode` and a test use them.
3. **Unused `ops-model` API:** `handlerRef()`, `conditionExpr()`, `Diagnostics.addAll()`, `errors()`, `Severity.INFO` and `NodeDefinition.config`. `INFO` is also in the OpenAPI draft.
4. **`conditionStrategy` in the process schema.** The presence of a handler or conditions already says the same, and the validator ignores the field. `NTX-S063` could then become an error.
5. **One audit schema instead of three.** There are two identical SQL files plus H2's inline DDL. README and ADR-044 each called a different file canonical. Decided: one schema, packaged as a resource of `negotex-postgres` (ADR-044, ADR-047).
6. **Retention columns that nothing writes** (`*_flags`, `jurisdictions`, `anchor_reference_id`). H2 already leaves them out.
7. **[audit-payload-store.sql](docs/design/audit-payload-store.sql)** (291 lines). Its own note calls it the "earlier" schema.
8. **Duplicate edge ID parsing** in `ProcessorStarter` and `KafkaEnvelopeTransport`. `ProcessorStarter` can use `EdgeManifest.id`.
9. **POM leftovers:** the commented-out `cli` module, the notes on future `ops` modules, and the managed `ops-compiler` entry nobody uses.
10. **A second JSON library.** `runtime-api` uses Jackson 2, and this branch adds another Jackson 2 module there. The adapters and `ops` use Jackson 3.

I found no new interface with a single implementation.

The branch also mixes several topics (`ops`, Guard4j move, Java 21, audit fix, ADR rewrite), against "one topic per PR".

## 4. Decisions taken (2026-12-12)

- Infrastructure is composed freely per role (transport, correlation, persistence); presets Micro, Standard and PostgreSQL are published as images (ADR-003).
- Providers declare guarantees; combined guarantees are derived from a shared `txResource`; resolution per role at startup, explicit choice in `deployment.yaml` wins, several unnamed providers fail the startup (ADR-046). Current values and the evaluation of candidates: [adapter guarantees matrix](design/adapter-guarantees.md).
- Audit write modes `async` and `transactional`; `auditCertification` requires `transactional` (ADR-044, ADR-030).
- One PostgreSQL module for all three roles; TimescaleDB is the default for persistence and can be switched off; native partitioning is the base (ADR-047).
- The adapter selection lives in `deployment.yaml` (part of former question 3).

## 5. Open decisions

All seventeen were decided on 2026-12-12: see [architecture review decisions](architecture-review-decisions.md). The questions stay listed here for reference.

From the review:

1. Which manifest format is authoritative: the schema or the Java record? ADR-046 makes the infrastructure part role-based, so both change anyway.
2. Do handlers declare capabilities, or only the YAML policy (ADR-029 against the handler descriptor schema, ADR-041 and arc42 8.3)?
3. Do `runtimes` belong in `process.yaml` (schema, ADR-020) or `deployment.yaml` (CLAUDE.md)? The adapter selection is in `deployment.yaml`; there is no deployment schema yet.
4. What does a default edge on a Filter mean? The validator allows one, the runtime ignores it, and ADR-012 says zero active edges is valid.
5. Should the validator accept Choice and Filter with conditions only, while the runtime can only run handlers?
6. Is ADR-041 now Accepted? Code is being built on a Proposed decision.
7. Should the OpenAPI draft and the manifest schema stay in `protocol/` before anything implements them, or move to `docs/design/`?
8. Who applies the database schema? Only the test runs it today.
9. Should "Unique Selling Points", labelled "internal reference", be in the public repository? It also claims 10x throughput without a measurement.
10. Should the branch be split by topic (`ops`, Guard4j move, Java 21, audit fix, ADR rewrite) before merging?

From the decisions of 2026-12-12:

11. Retry and DLQ on the PostgreSQL transport (ADR-047, open points).
12. Outbox for external calls of DIRTY handlers (ADR-047, open points).
13. Lock per edge and instance on the PostgreSQL transport: advisory lock or row lock (ADR-047, decided with measurements).
14. Default providers of the CLI when a switch is omitted (ADR-034).
15. Which presets are published as images first, and where the images are built.
16. Removal of `persistence-noop` (proposed in the matrix: `h2` in memory covers the same use).
17. Configuration format of the role blocks in `deployment.yaml` and the runtime manifest, including the shared DataSource (ADR-046, ADR-047).
