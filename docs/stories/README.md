# JPetStore-6 Phase A Stories

Story files for the Foundation slice of the jpetstore-6 modernization. Each file is a self-contained, ready-for-dev story with acceptance criteria, tasks, dev notes, and DoD.

## Story index

| ID | Title | Est | Status | Blocked by |
|---|---|---|---|---|
| A1.1 | Baseline audit | — | **DONE** (inline by Architect) | — |
| [A1.2](./A1.2-jakarta-namespace-migration.md) | Jakarta Namespace Migration | S | **SUPERSEDED** by A1.3 (TA8 exception) | A1.1 |
| [A1.3](./A1.3-stripes-to-spring-mvc.md) | Stripes → Spring MVC 6 Rewrite (mega) | XL | **DONE** (absorbed A1.2, A1.4–A1.7) | A1.2 |
| [A1.4](./A1.4-spring-boot-3-introduction.md) | Spring Boot 3 Introduction | M | **DONE** (rolled into A1.3) | A1.3 |
| [A1.5](./A1.5-fat-jar-packaging.md) | Fat-Jar Packaging | S | **DONE** (rolled into A1.3) | A1.4 |
| [A1.6](./A1.6-cargo-and-profile-deletion.md) | Cargo & App-Server Profile Deletion | S | **DONE** (rolled into A1.3) | A1.5 |
| [A1.7](./A1.7-container-redesign.md) | Container Redesign | S/M | **DONE** (rolled into A1.3) | A1.6 |
| [A1.8](./A1.8-phase-a-qa-gate.md) | Phase A Verification & QA Gate | S | **DONE** (conditional certification, 5 gaps documented) | A1.2–A1.7 |

## Sequencing

```
A1.1 (done)
   ↓
A1.2 (jakarta) ──→ A1.3 (Spring MVC) ──→ A1.4 (Boot) ──→ A1.5 (fat-jar) ──→ A1.6 (cleanup) ──→ A1.7 (container) ──→ A1.8 (QA)
```

## TA8 exception (per PM)

If during A1.2 Task 1's spike Stripes 1.6 cannot compile against `jakarta.servlet-api:6.0.0`, then A1.2 and A1.3 must combine into one story to honor the TA8 invariant ("main always green"). SM owns the merge decision; flag immediately.

## Upstream references

- **PRD:** [`docs/prd-phase-a.md`](../prd-phase-a.md)
- **Architecture:** [`docs/architecture-phase-a.md`](../architecture-phase-a.md)
- **Brief:** [`docs/project-brief.md`](../project-brief.md)
