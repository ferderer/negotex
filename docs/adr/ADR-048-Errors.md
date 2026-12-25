# ADR-048 — Errors with Guard4j

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Implemented |
| **Level** | 3 — Multilanguage and runtime |
| **Relates to** | ADR-005 (handler model), ADR-027 (audit storage), ADR-042 (retry and DLQ) |

## Context

Handlers and the runtime report failures that the processor has to classify: retry or dead letter, log level, and the entry in `node_failures`. Payload values are business data of regulated customers and must not leak into logs through error context or exception messages. Negotex has no web client and does not use the Guard4j starter, so nothing in Guard4j writes an error's context anywhere.

## Decision

Errors are exceptions based on Guard4j (`dev.guard4j:guard4j-api`), not result types.

- An error is a constant of an enum that implements `NegotexError` (`Guard4jError`, `Categorizable`, `Severable`): `HandlerError` for failures the processor raises, `NegotexRuntimeError` for startup and infrastructure, and an enum of the handler author for business failures. A fixed reason is a constant of its own, whose message carries the text.
- It is thrown as `NegotexException`, or as `NegotexHandlerException` where the processor catches it. `negotexError()` gives the error without a cast.
- Retry follows the category: `SYSTEM` and `EXTERNAL` are retryable, and the processor retries a retryable error of a stateless node until `maxRetries` (ADR-042).
- `node_failures.error_type` is the error's `code()`, `error_message` its `message()` (ADR-027).
- Context goes to `log` only; `expose` has no reader. The log context holds identifiers (node, envelope, edge, class names, file paths), never payload values. Negotex writes it itself: `NodeProcessor` appends it as `key=value` to its failure line, in the format of Guard4j's error line; `NegotexFailureAnalyzer` prints error, message and log context when a `NegotexException` stops the startup, since Guard4j keeps `toString()` free of context.
- The message of a caught exception is never attached. The exception is passed as cause instead, except where its message can quote payload values: payload conversion (`dev.negotex.runtime.payload`) and envelope serialisation (`EnvelopeSerializer`) pass no cause.

**Dependency.** `dev.guard4j:guard4j-archunit` in test scope of `negotex-runtime`. What for: `Guard4jRules.all()` and `Guard4jRules.noCauseIn("dev.negotex.runtime.payload..")` check the rules above over the bytecode of the kit; reflection does not see calls, and no existing dependency analyses bytecode. What it costs: a test dependency on ArchUnit, nothing at runtime. `negotex-runtime` is the module whose test classpath holds `api`, `runtime-api` and `runtime`; it takes the Kafka adapter in test scope as well. The starters, which hold all of them, have `pom` packaging and compile no tests.

## Consequences

- Every failure names a constant; dashboards and audits group by `error_type` without parsing messages.
- A handler author has to know that the log context is logged and that payload values do not belong there.
- `EnvelopeSerializer` shares its package with the Kafka transport, which keeps its cause, so `noCauseIn` cannot cover it; a unit test does.

## Validation

| | |
|---|---|
| **Date** | 2026-12-25 |
| **Classification** | Implemented |

**Evidence**

- Errors: `kits/java/api/src/main/java/dev/negotex/error/` (`NegotexError`, `NegotexException`, `NegotexHandlerException`, `HandlerError`), `kits/java/runtime-api/src/main/java/dev/negotex/error/NegotexRuntimeError.java`.
- Retry decision and failure line: `kits/java/runtime/src/main/java/dev/negotex/runtime/processor/NodeProcessor.java`; test `ProcessorFailureTest` (outcome of every processor failure).
- `error_type`: `TimescaleEnvelopeEventWriter`, `H2EnvelopeEventWriter`; tests `H2EnvelopeEventWriterTest`, `TimescaleEnvelopeEventWriterTest`.
- Startup failures: `NegotexFailureAnalyzer`, registered in `kits/java/runtime/src/main/resources/META-INF/spring.factories`; test `NegotexFailureAnalyzerTest`.
- Rules: `kits/java/runtime/src/test/java/dev/negotex/Guard4jRulesTest.java`; `EnvelopeSerializerTest`.

**Deviations and proposed changes**

- The payload errors (`PAYLOAD_*`) and the Choice errors are `SYSTEM` and therefore retried, although a retry with the same payload fails the same way. The categories were kept when the constants were split, so that retry behaviour did not change with the move to Guard4j 1.0; `INTERNAL` would end them in the dead letter at once.
- `NoOpEnvelopeEventWriter` logs the code instead of storing it and has no test; the module is to be removed (ADR-044).
