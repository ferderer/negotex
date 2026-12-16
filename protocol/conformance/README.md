# Conformance cases

Each directory holds one case:

| File | Content |
|---|---|
| `process.yaml` | Input, canonical form (`../../process-definition.schema.json`) |
| `expected-diagnostics.json` | Findings the structure validation must report: `severity`, `code`, `subject` |

Comparison is **order-insensitive** and ignores the `message` text, so implementations in other languages
need not reproduce wording or ordering. `[]` means the process must be clean.

Every case is schema-valid; the findings are structural (the rules the JSON Schema cannot express).
Codes are defined in `ops-compiler` (`StructureValidator`, `NTX-S*`) and never change meaning.

Runners: `ops-compiler` (`ConformanceStructureTest`). Other kits and the ECP are expected to run the same cases.
