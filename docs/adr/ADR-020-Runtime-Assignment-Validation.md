# ADR-020 — Runtime assignment and handler validation

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Partial |
| **Level** | 3 — Multilanguage & runtime |

## Decision

Process definitions include a `runtimes` section that names the runtime instances involved in the process. Each node references a runtime by name. The handler reference format is language-specific:

| Language | Handler reference format |
|---|---|
| Java | Fully qualified class name: `com.example.CreditCheckHandler` |
| F# | `Namespace.Module.functionName` |
| Rust | `crate::module::function_name` |

`ops` (ADR-041) validates handler reference consistency at deployment time: every node's handler must exist in the runtime it references, and the runtime's language must match the handler reference format.

**Process definition excerpt:**
```yaml
runtimes:
  order-core:
    language: java
    base: negotex/java-runtime:1.0
    handlers: s3://acme/order-handlers-1.0.jar
  risk-engine:
    language: fsharp
    image: acme/risk-engine-fsharp:1.0

nodes:
  - id: validate-order
    type: map
    runtime: order-core
    handler: com.acme.order.ValidateOrderHandler
  - id: calculate-risk
    type: map
    runtime: risk-engine
    handler: Acme.Risk.RiskCalculation.evaluate
```

## Consequences

Teams can deploy different nodes in different languages within the same process. Handler validation at deployment prevents runtime failures caused by missing or misspelled handler references. The console is the single point of validation — runtimes themselves trust that the manifest they receive is correct.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Partial |

**Evidence**

- The `runtimes` section is part of the canonical schema (`protocol/process-definition.schema.json:11`) and the model (`kits/java/runtime-api/src/main/java/dev/negotex/definition/RuntimeInstanceDefinition.java`).

**Deviations and proposed changes**

- No validation of handler references against runtimes: `ops` has only the structure codes `NTX-S001`, `NTX-S002`, `NTX-S010` (searched `ops/`). Planned in `ops` (ADR-041).
