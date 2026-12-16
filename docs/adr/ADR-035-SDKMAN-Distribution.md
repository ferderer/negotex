# ADR-035 — SDKMAN distribution

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Not implemented |
| **Level** | 7 — Tooling |

## Decision

SDKMAN is the primary distribution channel for the Negotex CLI (project generator, process validator, deployment tool). A Docker image is provided as an alternative for CI/CD environments and non-SDKMAN users.

## Consequences

Java developers already use SDKMAN for JDK management — the installation path is familiar. Version management (install, use, list) is handled by SDKMAN. Limited reach outside SDKMAN users; the Docker image covers the remainder.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Not implemented |

**Evidence**

- Searched the repository for SDKMAN configuration and a CLI distribution: no hits. The CLI does not exist yet.
