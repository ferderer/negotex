# Task: move to Guard4j 1.0.0

Branch `vf/guard4j-1.0`. Delete this file in the last commit of the branch. Commits in English, without attribution
lines.

Basis: Guard4j 1.0.0 on Maven Central (`dev.guard4j:guard4j-api:1.0.0`), its `CHANGELOG.md` (migration checklist),
`docs/guide/claude-md-block.md` (rules for errors) and ADR-020 (client data and log context) in `ferderer/guard4j`.
Delete `~/.m2/repository/dev/guard4j` first, so that the build takes the artifacts from Central.

## Why

`with(String, Object)` is gone. A value on an error goes to the client (`expose`) or only to the log (`log`), and
`expose` takes only `String`, `Number`, `Boolean`, `Enum`, `Record` and collections of these. `error()`, `expose`,
`log`, `field` and `toString()` are final; `toString()` shows no context any more.

Negotex has no web client and does not use the Guard4j starter, so nothing in Guard4j writes the context anywhere.
`node_failures` stores `error_type` and `error_message` only (ADR-027, `protocol/audit-event-schema.sql`); the
`error_context` that the Javadoc of `NegotexHandlerException` promises does not exist. Today all context therefore
belongs in `log`, and Negotex has to log it itself.

## 1. `NegotexException`

- The covariant override `NegotexError error()` no longer compiles. Remove it and add `NegotexError negotexError()`
  (the constructors accept only `NegotexError`, so the cast inside is safe). Callers such as `NodeProcessor` use it
  for `isRetryable()` and `code()`.
- Javadoc of `NegotexException` and `NegotexHandlerException`: examples with `log` instead of `with`;
  `error_type` is the error code; no `error_context`; the rules from section 3.

## 2. `error_type`

The writers (`TimescaleEnvelopeEventWriter`, `H2EnvelopeEventWriter`, `NoOpEnvelopeEventWriter`) store
`getClass().getSimpleName()`, which is always `NegotexHandlerException`. The Javadoc says the error code. Check
ADR-027 and the protocol schema; if they do not say otherwise, store `negotexError().code()`. Test per writer.

## 3. Calls of `with`

| Value | New |
|---|---|
| identifiers: `nodeId`, `envelopeId`, `processInstanceId`, `conflictKey`, `selectedEdgeId`, `key`, `topic`, `handler`, `className`, `class`, `sourceType`, `targetType` | `log` |
| `path` in `ManifestLoader` (absolute file path) | `log` |
| `reason` with a fixed text | its own `NegotexError` constant, whose message carries the text; the generic constant plus `reason` disappears (rule 2 of the block) |
| `cause` with `e.getMessage()` | removed; pass the exception as cause instead |
| `cause` in `JacksonPayloadConversions` and `EnvelopeSerializer` | removed, **and no cause either**: their messages can quote payload values, which are business data of regulated customers |

The new constants keep the retry behaviour of today exactly: `isRetryable()` comes from the category (only `SYSTEM`
and `EXTERNAL`), and `NodeProcessor` retries on it. List every new constant with category and whether it is
retryable before and after; a test per processor failure checks the outcome (`RETRYING` or `DLQ`).

## 4. Logging the context

- `NodeProcessor.handleFailure`: the warning line ends with the log context as `key=value`, the same format as the
  Guard4j error line. `UNEXPECTED_FAILURE` keeps logging at ERROR with the cause.
- Errors at startup (manifest, handler loading, extractors) reach Spring Boot uncaught, and since `toString()` is
  lean, their context would be lost. Register a `FailureAnalyzer` in both starters that prints the error name, the
  message and the log context of a `NegotexException`. Report whether a generic analyzer for every
  `Guard4jException` would belong in Guard4j itself; that goes back to Guard4j as an issue, not into this branch.

## 5. Architecture rules

`dev.guard4j:guard4j-archunit:1.0.0` in test scope of a module whose test classpath covers `api`, `runtime-api`,
`runtime` and the Kafka adapter; say which and why. Rules: `Guard4jRules.all()` and
`Guard4jRules.noCauseIn("dev.negotex.runtime.payload..")`. `EnvelopeSerializer` shares its package with the Kafka
transport, which may keep its cause; a unit test covers it instead. Justify the dependency in the ADR on errors
(principle 5).

## 6. Documentation

- `CLAUDE.md`: "Build and test" (Guard4j comes from Maven Central now) and the convention on errors (what goes to
  `log`, no payload values, no cause in payload conversions).
- The ADR on errors and ADR-027: the decisions above in their Validation sections.

## Decision for Vadim (proposal in the report, do not implement)

Should `node_failures` get an `error_context` column filled from `exposed()`? It would let auditors see why a node
failed. Against it: a new column in the protocol schema and in every writer, and every handler author would have to
know that `expose` ends up in the audit trail. Without a reader today, the recommendation is no.

## Done when

- `mvn verify` is green, invoker projects included.
- No `with(` on a Guard4j exception is left, and no `getMessage()` of a caught exception is attached to one.
- The report names every new constant, the module for the architecture test and every deviation from this task.
