---
description: Static review of contracts, SQL efficiency and dead code
argument-hint: "[branch, default: current against main]"
disable-model-invocation: true
---
Review the branch `$ARGUMENTS` (empty: the current one, `git diff main...HEAD` plus uncommitted changes) statically and
exhaustively without live infrastructure: no database, no Kafka, no tests. Change nothing, only read.

Focus on:
1. Contracts across boundaries: `protocol/` (JSON schemas, `topic-naming.md` with `topic-naming-vectors.json`,
   OpenAPI draft, `conformance/` cases, `audit-event-schema.sql`) against the Java kit (`api`, `runtime-api`, runtime,
   adapters) and `ops` (`ops-model`, `ops-compiler`). In particular: the copy of the audit schema in
   `persistence-timescale` equals `protocol/audit-event-schema.sql`, and the writers insert exactly the columns the
   schema has; envelope fields, headers and canonicalization match `envelope-schema.json` and ADR-028; the runtime
   manifest reader matches `runtime-manifest.schema.json`; error enums and codes are used consistently. Include unused
   fields, columns and headers.
2. SQL efficiency: needless round trips, missing batching in the audit writers, queries without a fitting index,
   anything that puts the database back on the hot path.
3. Strictly "Nothing left to remove": dead code, unused constants, discarded fields, commented-out blocks, TODOs and
   speculative architecture.

Format the result as a compact checklist sorted by file and line, with no introductory filler.
