# PRD: JPetStore-6 Phase B — Data Modernization

> **Document status:** FINAL — produced by PM (John) on 2026-05-27. Condensed format per Phase A retro (R1, R3).
> **Upstream:** [`project-brief-phase-b.md`](./project-brief-phase-b.md), [`phase-a-retro.md`](./phase-a-retro.md)
> **Locked decisions:** see [`memory/phase_b_scope.md`](../../../.claude/projects/-Users-diegovillafuerte-Documents-Github-jpetstore-6-master/memory/phase_b_scope.md) for Analyst's D1–D3 and below for PM's PB-Q1–PB-Q4.

---

## 1. Scope

Phase B = vector 5 of the modernization (HSQLDB → PostgreSQL) + Phase A cleanup gaps (PB-Q1). This is **one PR's worth of work**, not a multi-story epic.

### Locked decisions (Analyst + PM)

| ID | Decision | Owner |
|---|---|---|
| **D1** | PostgreSQL as runtime DB | Analyst |
| **D2** | Dual DB: HSQLDB for tests, PostgreSQL for runtime | Analyst |
| **D3** | Flyway for migrations | Analyst |
| **PB-Q1** | Bundle Phase A cleanup gaps into Phase B as story B1.0 | PM |
| **PB-Q2** | Token cap = 250k (hard pause if breached) | PM |
| **PB-Q3** | DoD = unit tests + Flyway IT + docker-compose smoke + observable greps | PM |
| **PB-Q4** | Single doc PRD; Architect produces only a follow-on schema-conversion table | PM |

### In scope

- Add PostgreSQL driver + Flyway + Testcontainers to `pom.xml`
- Convert HSQLDB schema → PG-compatible Flyway migrations under `src/main/resources/db/migration/`
- Profile config: PostgreSQL by default, HSQLDB via `test` profile
- `docker-compose.yaml` includes a `postgres` service
- Testcontainers IT validates Flyway against real PG
- **Phase A cleanup** (PB-Q1): wire `maven-failsafe-plugin` so `*IT.java` runs in `mvn verify`; add 4 minimal MockMvc tests (CatalogController, AccountController, CartController, OrderController — one happy-path test each)

### Out of scope

- View-layer changes (Phase C)
- CI/CD modernization (Phase D)
- Observability (Phase D)
- Switching MyBatis to JPA (never)
- Production deployment hardening
- Multi-tenant or read-replica setups

---

## 2. Goals

- **G1.** App boots against PostgreSQL via `docker compose up` and serves traffic identically to Phase A
- **G2.** All Flyway migrations apply cleanly to an empty PG database (validated by `DataMigrationIT` via Testcontainers)
- **G3.** Unit tests continue to use HSQLDB (no Docker required for `mvn test`)
- **G4.** `mvn verify` runs both surefire (unit) and failsafe (IT) tests; `ScreenTransitionIT` actually executes (Phase A gap resolved)
- **G5.** 4 minimal MockMvc tests exist for each Controller (Phase A AC7 partial cleanup)

---

## 3. Functional Requirements

- **FR1.** When `spring.profiles.active=test` (or in `application-test.properties`), the app uses HSQLDB in-memory.
- **FR2.** By default (no profile), the app uses PostgreSQL with connection URL from `application.properties`.
- **FR3.** Flyway runs on Boot startup and applies pending migrations.
- **FR4.** Migration content matches the existing HSQLDB schema + seed data semantically — same tables, same columns, same demo data, PG-compatible syntax.
- **FR5.** All Phase A user flows (catalog, signin, cart, order) work identically against PG runtime.

---

## 4. Non-Functional Requirements

- **NFR1.** Boot time against PG ≤ 30s (same NFR as Phase A; PG startup latency is in the container, not the app)
- **NFR2.** Testcontainers IT runtime ≤ 60s on developer hardware
- **NFR3.** `application.properties` documents required environment variables for PG (URL, user, password) with sensible defaults for local dev
- **NFR4.** No new transitive CVEs from added deps (Flyway, postgresql driver, Testcontainers)

---

## 5. Epic + Stories

### Epic B1 — JPetStore Data Modernization

| Story | Title | Estimate | Blocks |
|---|---|---|---|
| **B1.0** | Phase A gap cleanup (failsafe + MockMvc minimums) | S | B1.4 |
| **B1.1** | Add Flyway + PostgreSQL + Testcontainers deps; create initial migrations | S | B1.2 |
| **B1.2** | Profile-based DB config; HSQLDB for tests, PG for runtime | S | B1.3, B1.4 |
| **B1.3** | docker-compose.yaml adds PG service | S | B1.4 |
| **B1.4** | DataMigrationIT (Testcontainers) + full `mvn verify` green | S | — |

Five small stories. Recommend SM produces them all as a single batched file (`docs/stories-phase-b.md`) rather than 5 separate files, per retro pragmatism.

---

## 6. Technical Considerations (mini-Architecture inline)

The full Architect document will be a one-page schema-conversion table (per PB-Q4); the rest of the tech decisions are made here.

### 6.1 Flyway migration files

- `V1__initial_schema.sql` — converted from `database/jpetstore-hsqldb-schema.sql`
- `V2__seed_data.sql` — converted from `database/jpetstore-hsqldb-dataload.sql`

Existing HSQLDB SQL files remain on classpath (used by the `test` profile via `spring.sql.init.schema-locations`); they are **not** Flyway migrations.

### 6.2 Profile configuration

| Property | Default (PG) | Test profile (HSQLDB) |
|---|---|---|
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/jpetstore` | `jdbc:hsqldb:mem:jpetstore` |
| `spring.datasource.driver-class-name` | `org.postgresql.Driver` | `org.hsqldb.jdbc.JDBCDriver` |
| `spring.datasource.username` | `jpetstore` (configurable via env) | `sa` |
| `spring.flyway.enabled` | `true` | `false` |
| `spring.sql.init.mode` | `never` (Flyway handles it) | `always` |
| `spring.sql.init.schema-locations` | (unused) | `classpath:database/jpetstore-hsqldb-schema.sql` |

### 6.3 docker-compose.yaml shape

```yaml
services:
  postgres:
    image: postgres:16-alpine
    environment:
      POSTGRES_USER: jpetstore
      POSTGRES_PASSWORD: jpetstore
      POSTGRES_DB: jpetstore
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U jpetstore"]
      interval: 5s
      timeout: 5s
      retries: 10
  jpetstore:
    build: .
    depends_on:
      postgres:
        condition: service_healthy
    environment:
      SPRING_DATASOURCE_URL: jdbc:postgresql://postgres:5432/jpetstore
      SPRING_DATASOURCE_USERNAME: jpetstore
      SPRING_DATASOURCE_PASSWORD: jpetstore
    ports:
      - "8080:8080"
    healthcheck: ...
```

### 6.4 Testcontainers IT shape

```java
@SpringBootTest
@Testcontainers
class DataMigrationIT {
  @Container
  static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

  @DynamicPropertySource
  static void props(DynamicPropertyRegistry r) {
    r.add("spring.datasource.url", pg::getJdbcUrl);
    r.add("spring.datasource.username", pg::getUsername);
    r.add("spring.datasource.password", pg::getPassword);
  }

  @Test
  void migrationsApplyAndDataLoads() {
    // Boot the context → Flyway applies V1+V2 → assert key tables non-empty
  }
}
```

### 6.5 HSQLDB → PostgreSQL schema conversion (Architect produces this table)

Architect's only deliverable. Expected items:
- `IDENTITY` column syntax differences
- Sequence-vs-serial handling
- Reserved word collisions (`ORDER`, `USER` etc.)
- Date/time function names
- Length-bounded VARCHAR vs PG `TEXT`

The current HSQLDB schema (already in `src/main/resources/database/`) has ~10 tables — small enough for a one-page mapping.

---

## 7. Risks

| # | Risk | Severity | Mitigation |
|---|---|---|---|
| **BR1** | HSQLDB → PG schema syntax cliffs (sequences, identity columns, reserved words) | M | Architect's schema-conversion table (§6.5); Testcontainers IT catches missed cases |
| **BR2** | Existing mapper SQL in `*Mapper.xml` files uses HSQLDB-specific syntax not portable to PG | M | Run Testcontainers IT against full mapper test suite; fix any incompatibilities as found |
| **BR3** | Boot's Flyway auto-config conflicts with `spring.sql.init.*` configured in Phase A | L | Set `spring.sql.init.mode=never` in default profile; `always` only in test profile |
| **BR4** | Docker Compose health check timing creates flaky CI | L | Use `service_healthy` condition + generous retry counts |
| **BR5** | Failsafe wiring + 4 MockMvc tests (B1.0) discover additional Phase A regressions | M-H | Treat as carry-forward; document any new gaps in Phase B retro rather than auto-fix |
| **BR6** | Phase B exceeds 250k token cap (PB-Q2) | M | Hard pause for re-scope; common over-runs come from incompatibility surprises in BR1/BR2 |

---

## 8. Open Questions (passed to Architect)

- **AQ-B1.** Schema conversion table — what specific HSQLDB constructs in the existing SQL files need rewriting for PG?
- **AQ-B2.** PostgreSQL version pin — `postgres:16-alpine` recommended; confirm or substitute
- **AQ-B3.** Should we add a `init.sql` for first-time docker volume setup, or trust Flyway entirely?
- **AQ-B4.** Connection pool defaults — Boot uses HikariCP; PG default pool size 10; confirm sufficient for demo

---

## Handoff

**Next BMAD step:** Architect (`*agent architect`) produces **only** the schema-conversion table (per PB-Q4) — a one-pager covering AQ-B1 and any HSQLDB-isms found in existing `*Mapper.xml` files. Then SM creates 5 stories. Then Dev implements (with the cleanup gap as story B1.0 first).
