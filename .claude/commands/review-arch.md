---
description: Review of domain logic, ADR consistency and minimalism
argument-hint: "[branch, default: current against main]"
disable-model-invocation: true
---
Review the branch `$ARGUMENTS` (empty: the current one, `git diff main...HEAD` plus uncommitted changes) from the
point of view of domain logic, architecture decisions and minimalism ("Nothing left to remove"). Change nothing, only
read.

The yardstick is `docs/ADRs.md` with the ADRs in `docs/adr/`, `docs/arc42.md`, the contracts in `protocol/` and
`CLAUDE.md`.

Check:
1. Consistency with the decisions: does the change match the ADRs (no central orchestrator, immutable additive
   payload, the nine primitives, publish/commit, audit off the hot path, hash chain)? Where code and ADR differ, is the
   deviation listed in the ADR's Validation section, or does the ADR need rewriting (never "superseded")? Do README,
   arc42 and CLAUDE.md still describe the code?
2. Test value: do the tests check real behaviour and invariants (ordering, idempotence, hash chain integrity, retry
   and failure semantics) rather than implementation details or duplicated enumerations?
3. Radical simplification: where can abstractions, duplicated lists, configuration or special cases be removed
   entirely by a simpler structure? Interfaces with a single implementation outside the exceptions in CLAUDE.md?

List open product or design decisions explicitly as short questions.
