# Architecture: Phase B — HSQLDB → PostgreSQL Schema Conversion

> **Document status:** FINAL — produced by Architect (Winston) on 2026-05-27. Single-page deliverable per PRD PB-Q4.
> **Upstream:** [`prd-phase-b.md`](./prd-phase-b.md). **No full architecture doc by design.**

## Source files scanned

- `src/main/resources/database/jpetstore-hsqldb-schema.sql` (165 lines, 13 tables) — **canonical schema**
- `src/main/resources/database/jpetstore-hsqldb-dataload.sql` (117 lines) — **canonical seed data**
- `src/main/resources/database/jpetstore-hsqldb-data.sql` (268 lines) — **duplicate / legacy** schema+data combined into one file; **safe to delete** (see §3)
- 7 `*Mapper.xml` files under `src/main/resources/org/mybatis/jpetstore/mapper/` — scanned for DB-specific patterns

## 1. PG-incompatibility findings

The HSQLDB schema is **remarkably portable**. Only **one real syntax incompatibility** identified:

| # | Issue | File | Impact | Fix |
|---|---|---|---|---|
| **C1** | Column named `TIMESTAMP` in `orderstatus` table | `jpetstore-hsqldb-schema.sql:99`, `OrderMapper.xml:105` | `TIMESTAMP` is reserved in PG; unquoted column reference rejected | **Rename column** to `ts` in both schema and `OrderMapper.xml`'s `insertOrderStatus` SQL. (Quoting `"TIMESTAMP"` is the alternative but creates case-sensitive ID hell.) |

That's it. Everything else maps 1:1.

## 2. Type & syntax mapping (HSQLDB → PG, all 1:1)

| HSQLDB | PG | Notes |
|---|---|---|
| `varchar(N)` | `varchar(N)` | identical |
| `int` | `integer` | identical |
| `decimal(10,2)` | `decimal(10,2)` (or `numeric`) | identical |
| `date` | `date` | identical |
| `constraint pk_X primary key (col)` | (same) | identical |
| `foreign key (col) references T (col)` | (same) | identical |
| `create index X on T (col)` | (same) | identical |

**Auto-increment / sequences:** the app uses a custom `sequence` table managed by `SequenceMapper` (read `nextid`, increment, write back). **Not** DB-native — no `IDENTITY`, no `SERIAL`, no `CREATE SEQUENCE`. Zero conversion needed.

**Reserved word check** (PG reserved/keyword list scanned against the schema column names):
- `state` — keyword, allowed unquoted ✅
- `status` — non-reserved ✅
- `name`, `descn`, `phone`, `email`, `city`, `country`, `zip`, `category`, `quantity`, `price`, `userid`, `password`, etc. — all safe ✅
- `timestamp` — **reserved** ⚠️ → C1 above

**Table name `orders`** — `ORDER` is reserved in PG but `ORDERS` (plural) is fine unquoted. ✅

## 3. Recommended Flyway migration content

### `V1__initial_schema.sql`

Identical to existing `jpetstore-hsqldb-schema.sql` with these edits:
1. Rename `timestamp` column → `ts` in the `orderstatus` table definition (C1)
2. Remove the legacy `jpetstore-hsqldb-data.sql` file from the build classpath — it duplicates schema definitions and could confuse Boot/Flyway if either picks it up

### `V2__seed_data.sql`

Identical to existing `jpetstore-hsqldb-dataload.sql`. No changes needed — `INSERT INTO X VALUES (...)` with single-quoted strings is fully PG-compatible.

### Mapper change required

In `src/main/resources/org/mybatis/jpetstore/mapper/OrderMapper.xml:105`:

```diff
-    INSERT INTO ORDERSTATUS (ORDERID, LINENUM, TIMESTAMP, STATUS)
+    INSERT INTO ORDERSTATUS (ORDERID, LINENUM, TS, STATUS)
```

The `#{orderDate,jdbcType=TIMESTAMP}` parameter binding (line 106) does **not** change — `jdbcType=TIMESTAMP` is a JDBC SQL type identifier, not the column name.

## 4. Open questions resolved

- **AQ-B1** (schema conversion table) → ✅ above
- **AQ-B2** (PG version pin) → `postgres:16-alpine` — current stable, small image
- **AQ-B3** (init.sql vs Flyway-only) → **Flyway-only**. Volume's empty DB → Flyway runs V1+V2. No `init.sql` needed.
- **AQ-B4** (connection pool defaults) → Boot's HikariCP defaults (10 connections) — sufficient for demo

## 5. Risks specific to data migration

| # | Risk | Mitigation |
|---|---|---|
| **DR1** | C1 (`timestamp` column) missed → Flyway V1 fails on PG | Testcontainers IT (B1.4) catches this on first run |
| **DR2** | The legacy `jpetstore-hsqldb-data.sql` file (268 lines, duplicate schema+data) confuses Boot's `spring.sql.init` if accidentally referenced | Story B1.1 explicitly **deletes** this file as part of migration prep |
| **DR3** | PG date format strictness vs. HSQLDB date format strictness might affect `orderdate` inserts | Existing data uses literal dates in INSERT (not in this file's lines, but in `dataload.sql`); PG accepts the same `'YYYY-MM-DD'` syntax. Should be safe. |
| **DR4** | Application boots faster than PG container ready → connection failures on cold start | `docker-compose.yaml` `depends_on: postgres: condition: service_healthy` (already in PRD §6.3) |

## Handoff

**Next BMAD step:** SM (`*agent sm`) produces 5 stories in one batched file (per PB-Q4-derived guidance). With this Architecture pinned to **C1 (rename), DR2 (delete legacy SQL)**, and the migration file content prescribed in §3, Dev's work is bounded.

🏗️ Total architecture surface for Phase B: **2 changes** (1 schema rename, 1 file deletion). Phase A had 22 mapped handlers; Phase B's design surface is 11× smaller. The PRD's atomic-bundle prediction was correct.
