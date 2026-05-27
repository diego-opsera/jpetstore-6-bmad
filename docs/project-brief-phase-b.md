# Phase B Brief — JPetStore-6 Data Modernization

> **Document status:** FINAL — produced by Analyst (Mary) on 2026-05-27. Condensed format per Phase A retro R1+R3 (avoid full 11-section ceremony for single-vector work).
> **Upstream:** [`project-brief.md`](./project-brief.md) §3 vector 5, [`phase-a-retro.md`](./phase-a-retro.md)
> **Phase A status:** complete (conditionally certified). See [`docs/phase-a-verify-evidence.md`](./phase-a-verify-evidence.md).

## 1. Problem

Phase A modernized the runtime/framework but left **HSQLDB in-memory** as the persistence layer. This is fine for a demo but is the single largest "production-shape" gap remaining:
- Data is lost on every restart (no real persistence)
- HSQLDB syntax accepts patterns that PostgreSQL would reject (latent portability risk)
- The app is unrunnable in any context where stable data matters (CI smoke tests, multi-user demo, fork-for-tutorial)

Phase A's `pom.xml` and `application.properties` already include HSQLDB; the schema is in `src/main/resources/database/jpetstore-hsqldb-*.sql` and is reloaded on every Boot start via `spring.sql.init.*`.

## 2. Solution (3 decisions locked)

| # | Decision | Rationale |
|---|---|---|
| **D1** | **PostgreSQL** as runtime DB | Named in original brief; widely available; richer SQL than alternatives; well-supported by Spring Boot auto-config |
| **D2** | **Dual DB: HSQLDB for tests, PostgreSQL for runtime** | Fast tests (no Docker), low CI infra requirement. One Testcontainers-driven smoke test will validate migrations against real PG |
| **D3** | **Flyway** as migration tool | Simpler than Liquibase; SQL-native (current HSQLDB schema is plain SQL); first-class Boot auto-config; standard for JVM ecosystem |

### What changes in the codebase

- `pom.xml`: add `org.postgresql:postgresql` (runtime), `org.flywaydb:flyway-core` + `flyway-database-postgresql`, `org.testcontainers:postgresql` (test)
- `src/main/resources/db/migration/V1__initial_schema.sql` — converted from existing HSQLDB schema, PG-syntax-compatible
- `src/main/resources/db/migration/V2__seed_data.sql` — converted from existing HSQLDB dataload
- `application.properties` — PostgreSQL by default, HSQLDB via profile
- `application-test.properties` (new) — HSQLDB for unit tests
- `docker-compose.yaml` — add `postgres` service alongside `jpetstore`
- `src/test/java/.../DataMigrationIT.java` (new) — Testcontainers PG smoke test validating Flyway migrations apply cleanly

### What does NOT change

- MyBatis 3.5 / mybatis-spring-boot-starter (already DB-agnostic)
- Domain layer (POJOs)
- Service layer
- Web layer (controllers, JSPs)
- Existing test classes other than the new IT

## 3. Risks

| # | Risk | Mitigation |
|---|---|---|
| **R1** | HSQLDB → PostgreSQL syntax incompatibilities in existing schema/data SQL (e.g., `IDENTITY` column syntax, sequence handling, date functions) | The Architect's job: scan the two HSQLDB SQL files, list incompatibilities, produce PG-compatible Flyway migrations. The Testcontainers IT will catch any that slip through. |
| **R2** | Existing mapper tests use `MapperTestContext` which assumes HSQLDB; switching may break unit tests | D2 (dual DB) explicitly preserves HSQLDB for tests, so mapper tests should continue to work. Test only the migration tooling, not the mapper code, against PG. |
| **R3** | Flyway runs on every Boot start — performance hit | Boot's Flyway auto-config caches migration state in `flyway_schema_history`; no measurable hit after first run. Acceptable. |
| **R4** | `docker compose up` now requires PG container to be healthy before app starts | Add `depends_on` with health check in `docker-compose.yaml`; Architect's call on details. |
| **R5** | Phase A token budget already heavy; Phase B should not be 700k+ tokens too | Phase B is a single technical vector with locked decisions; estimated 100–200k tokens for full PM→Architect→SM→Dev→QA. Much smaller than Phase A. |

## Handoff

**Next BMAD step:** PM (`*agent pm`) takes this brief and produces a Phase B PRD. Given the small scope, the PRD can be condensed too (combine PRD + Architecture into one doc? — PM decides).

**Outstanding questions for PM:**
- Single PRD or merged PRD+Architecture for this scope?
- Should the Phase A cleanup gaps (failsafe wiring, MockMvc tests) bundle into this PRD as a "Phase B-pre" cleanup?
- Token budget cap for Phase B (recommend 200k as soft target)?
