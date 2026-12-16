# ADR-034 — Project generator from BPMN

| | |
|---|---|
| **Status** | Accepted |
| **Implementation** | Not implemented |
| **Level** | 7 — Tooling |
| **Relates to** | ADR-003 (composable adapters), ADR-046 (guarantees and resolution) |

## Decision

A CLI generator reads a BPMN file and produces a Maven project containing:
- Handler stub classes for every Service Task / node with a handler
- Test templates per handler (JUnit 5, input/output fixtures)
- Process definition YAML derived from the BPMN
- Deployment artefacts (Dockerfile, Docker Compose, Kubernetes manifests)
- `deployment.yaml` with the resolved provider for every role

### Composition of the infrastructure

The CLI takes one switch per role: `--transport`, `--correlation`, `--persistence`, each with a provider ID (ADR-046). It adds exactly the modules of the chosen providers to the generated POM, writes the choice for every role into `deployment.yaml`, and checks the derived guarantees against the requirements of the processes (ADR-046). A combination that violates a requirement is an error; a combination that is not a preset (ADR-003) is generated with a note that it is not tested end to end. Any combination can be generated, not only the presets published as images.

The generator is the primary on-ramp for new Negotex projects. It eliminates the boilerplate of creating handler stubs and wiring up the process definition manually.

## Consequences

Fast project start from an existing BPMN diagram. Consistent project structure across teams. The generator must track process definition schema evolution.

## Validation

| | |
|---|---|
| **Date** | 2026-11-09 |
| **Classification** | Not implemented |

**Evidence**

- Searched `ops/` and `kits/` for a project generator and BPMN import: no hits. `ops` currently has the model and the structure validation.
