# Audit payload store (design, not implemented)

Status: design note. The implemented audit schema is described in [ADR-027](../adr/ADR-027-Audit-Storage.md). This note keeps the design for the parts that are not built yet: payload storage, retention classification and GDPR erasure. The earlier full SQL schema is in [audit-payload-store.sql](audit-payload-store.sql).

## Why a payload store

The immutable envelope (ADR-002) carries the full accumulated payload at every node. By node 10 of a 10-node process, the payload may contain every attribute added so far. Storing the full payload at each step is redundant.

Estimate without deduplication: a 10-node process with a 1 KB base payload grows to about 2 KB by node 10. Storing the full payload at every step gives about 14 KB per instance. At 1 million instances a year that is about 14 TB with about 75 % redundancy.

## Content-addressable attributes

- Deduplication key: `SHA-256(attrKey || serialisedAttrValue)`.
- Large attributes (starting at about 256 bytes) are stored once in `payload_attributes` and referenced by hash. Small attributes are stored inline. The threshold is a heuristic.
- An attribute that stays unchanged across 10 node transitions is stored once, with 10 hash references.
- Attributes are immutable once written. A modified attribute becomes a new hash entry.
- Reconstructing a payload for debugging joins the event table with `payload_attributes`.

## Retention classification

Retention metadata is encoded as bit fields so that multi-flag queries and policy evaluation need no JSON parsing.

| Field | Type | Values |
|---|---|---|
| classification | 32-bit | `TECHNICAL`, `ACCOUNTING`, `AML`, `CONTRACTUAL`, `PII`, `SPECIAL_CATEGORY` (Art. 9 GDPR), `FINANCIAL`, `AUDIT_LOG`, `TAX`, `LEGAL`, `INSURANCE`, `HEALTHCARE`. Bits 24–31 are reserved for custom extensions. |
| security | 16-bit | `PUBLIC`, `INTERNAL`, `CONFIDENTIAL`, `STRICTLY_CONFIDENTIAL` |
| anchor | 16-bit | when retention starts: `EVENT_TIME` (default), `CONTRACT_END`, `RELATIONSHIP_END`, `FISCAL_YEAR_END`, `TRANSACTION_DATE` |
| lifecycle | 16-bit | `ACTIVE`, `LEGAL_HOLD`, `PENDING_DELETION`, `REDACTED`, `ANONYMISED` |

Classification belongs to the attribute type (key and process definition), not to the value. The earlier schema normalises it into `attribute_classifications`, filled by `ops` when a process definition is deployed. Lifecycle stays on the value, because `REDACTED` is set per value during erasure.

The audit event tables of the implemented schema already contain classification, security, anchor, lifecycle and jurisdiction columns with defaults.

## Retention policy

The retention duration is not hardcoded. A `RetentionPolicyProvider` SPI maps classification flags, jurisdiction and anchor to a retention period. Every resolution is logged to a `retention_decisions` table (who deleted what, under which policy). When flags conflict (for example `ACCOUNTING | PII`), a configurable rule decides. By default the longer retention wins.

Requirements behind it: multi-jurisdictional retention (for example DE 10 years accounting, UK 6 years contracts, US 7 years financial), legal hold, a retention anchor other than the event time, and an audit trail of retention decisions.

## GDPR erasure

PII attributes carry the `PII` classification. Erasure sets `REDACTED` in the lifecycle flags and replaces the attribute value with a tombstone token. The hash, the row structure and the timestamps stay, so the shape of the audit trail is intact and only the values are gone.

## Nodes that start sub-processes, and durable nodes

A planned node starts parallel sub-processes (working name LISTEN). For a node declared `durable`, the complete state is written (not only hashes and metadata). Open points are listed in ADR-045: where the full state is stored (audit tables, payload store or correlation store) and how erasure applies to it.
