---
description: Review by execution - concurrency, integrity, edge cases
argument-hint: "[branch, default: current against main]"
disable-model-invocation: true
---
Review the branch `$ARGUMENTS` (empty: the current one, `git diff main...HEAD` plus uncommitted changes) by actually
running things: tests, isolated containers (Kafka, TimescaleDB, Valkey), the in-process stack. How to build and test
is in `README.md` and `CLAUDE.md`.

Check specifically:
1. Concurrency and delivery: ordering per `processInstanceId`, publish before commit and the ack held in the
   transport, redelivery after a crash between publish and commit, Join and Wait state in the correlation store under
   parallel arrivals, the retry counter in `x-negotex-retry-count`.
2. Integrity: the hash chain (ADR-028) is deterministic and verifiable, canonicalization does not depend on map order
   or number formatting, a tampered or reordered audit row is detected; audit rows are complete
   (`handler_version`, `envelope_hash`); missing safeguards in scripts or tests (dropping data, required environment
   variables).
3. Runtime edge cases: empty, invalid or contradictory payloads and manifests, IDs that violate the naming rules,
   handler exceptions in PURE and DIRTY mode, poison messages.

Report only reproduced or concretely evidenced defects with reproducible proof, and end with a short merge verdict.
