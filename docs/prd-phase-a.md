# PRD: JPetStore-6 Phase A — Foundation Modernization

> **Document status:** FINAL — produced by the PM (John) on 2026-05-27 as the handoff artifact to the Architect phase of the BMAD-METHOD workflow. Accepted by user as-drafted (option 2 of post-draft refinement choices).
> **Template:** `brownfield-prd-tmpl` (BMAD)
> **Upstream brief:** [`docs/project-brief.md`](./project-brief.md)
> **Scope:** Phase A only — Foundation slice (vectors 1, 2, 3, 6). Phases B/C/D have their own future PRDs.

---

## 1. Intro & Project Context

### 1.1 What this PRD is

Phase A of a four-phase modernization of jpetstore-6. Phase A is the **Foundation slice** — the runtime/framework refactor that unblocks every other phase. The brownfield context is critical: jpetstore-6 exists, has 133 source files, has working integration tests, and must continue to function as a recognizable demo of MyBatis + Spring throughout the migration. We are **not building a new app**; we are **transplanting the web tier** of an existing one.

### 1.2 What changes in Phase A

| # | Vector | Change |
|---|---|---|
| 1 | Jakarta migration | All `javax.servlet.*` / `javax.servlet.jsp.*` imports → `jakarta.*` equivalents; pom dependencies updated |
| 2 | Stripes → Spring MVC 6 | Every Stripes `ActionBean` becomes a Spring `@Controller`; Stripes JSP taglib usage removed |
| 3 | Spring Boot 3 | New `@SpringBootApplication` entry point, `application.properties` config, Boot-managed dependency versions |
| 6 | Container redesign | Multi-stage Dockerfile producing a thin runtime image that runs `java -jar`; cargo-maven plugin + 7 app-server profiles deleted |

### 1.3 What does NOT change in Phase A

- MyBatis 3.5 stays — no ORM swap
- Spring core (already 6.2) — only the web tier moves
- Java 17 — no JDK bump
- HSQLDB — stays as-is; real DB is Phase B work
- View tech (JSP) — JSPs are migrated to jakarta but **not rewritten**; view rewrite is Phase C
- CI/CD enhancements — out of scope until Phase D
- Observability beyond what Boot provides by default — Phase D

### 1.4 Decisions inherited from the brief

- **Q1 = single PRD** for all of Phase A (vectors 1+2+3+6 are tightly coupled)
- **Q2 = per-phase token cap** for the BMAD-effectiveness experiment (specific number TBD — see §10)
- **Q3 = DoD requires tests + verify-skill walkthrough + observable success criteria**
- **Q4 = delete cargo profiles outright** during Phase A (no fallback retention)

---

## 2. Existing System Context (Brownfield)

### 2.1 As-built state

- **Build:** Maven, `mvnw` wrapper, parent POM `org.mybatis:mybatis-parent:51`
- **Runtime today:** `./mvnw cargo:run -P tomcat9` deploys WAR to Cargo-launched Tomcat 9
- **Container today:** `Dockerfile` uses `openjdk:25`, runs `./mvnw clean package`, then `./mvnw cargo:run -P tomcat90`
- **Tests:** JUnit 5, Mockito 5, AssertJ 3, Selenide 7.16 (htmlunit3 driver) — last green via GitHub Actions CI
- **Entry point:** No `main()` — the WAR's `web.xml` (under `src/main/webapp/WEB-INF/`) plus Stripes configuration drives boot

### 2.2 Integration points & invariants to preserve

- **URL contract:** Existing Selenide tests navigate to specific paths (`/catalog/...`, `/account/...`, `/cart/...`, `/order/...`). These paths **must remain stable** through the migration to avoid test churn. If unavoidable, URL changes are a deliberate sub-story with synchronized test updates.
- **Database schema:** HSQLDB schema bootstrap (`src/main/resources/database/`) — unchanged in Phase A.
- **Static assets:** CSS / images under `src/main/webapp/css|images` continue to be served.
- **JSP file locations:** `src/main/webapp/WEB-INF/jsp/` tree preserved (file contents modified for jakarta + Spring-tag swap; structure preserved).
- **Public artifact name:** The WAR was named `jpetstore.war` (`finalName=jpetstore`). After Phase A, the fat-jar should be `jpetstore.jar` (or kept as `jpetstore` — Architect decides).

### 2.3 Known coupling hazards (carry-forward from brief)

- **Stripes JSP taglib (`<stripes:*>`) usage prevalence** — not measured at brief time; **Architect MUST grep before designing**. This drives story 2's complexity estimate.
- **Stripes ActionBean event/binding patterns** — `@HandlesEvent`, `@Validate`, `@DefaultHandler`, etc. — each needs a Spring MVC equivalent. Mapping table is an Architect deliverable.
- **`web.xml` filters and listeners** — Spring Boot replaces some, but custom ones (if any) need migration.

---

## 3. Goals & Success Criteria

### 3.1 Project goals (Phase A)

- **G1.** App boots via `java -jar jpetstore.jar` (no Maven, no Cargo, no external app server) in under 30s on the developer's machine.
- **G2.** All pre-existing integration tests (`./mvnw verify`) pass with **zero deletions** and **zero new test skips**.
- **G3.** No `javax.servlet*` or `javax.servlet.jsp*` references remain anywhere in `src/` (verifiable by grep).
- **G4.** No `net.sourceforge.stripes:*` dependency remains in `pom.xml`; no `<stripes:*>` tags remain in any JSP.
- **G5.** No `<profile>` blocks remain in `pom.xml` for `tomcat9`, `tomee80`, `wildfly26`, `liberty-ee8`, `jetty`, `glassfish5`, `payara5`, `resin`.
- **G6.** `Dockerfile` is multi-stage; final image is built FROM a slim JRE 17 base (e.g., `eclipse-temurin:17-jre`); image runs `java -jar` directly with no Maven runtime present.
- **G7.** `docker compose up` launches the modernized container and the petstore is reachable at `http://localhost:8080` within 60s.

### 3.2 Methodology / experiment goals

- **M1.** PRD → Architecture → Stories → Implementation → QA verification flow is executed for Phase A without skipping phases.
- **M2.** Token usage is captured at every agent handoff (PM→Architect, Architect→SM, etc.) via `/cost`.
- **M3.** Per-phase token cap (from Q2): **Phase A target ≤ 750,000 tokens.** If hit, BMAD pauses for human re-scope rather than auto-aborting.

### 3.3 Definition of Done (Q3 = option 3)

Phase A is complete iff ALL of the following:

- ☐ **Automated:** `./mvnw verify` exits 0; all Selenide integration tests green
- ☐ **Observable:** G3, G4, G5 grep-verifications return zero matches
- ☐ **Observable:** Fat-jar size < 80 MB; boot time < 30s on dev machine
- ☐ **Manual verify:** `verify` skill walkthrough confirms golden paths in browser:
  - Anonymous user can browse catalog (Fish → Goldfish category)
  - User can sign in (`j2ee` / `j2ee`)
  - User can add item to cart, proceed to checkout, place order
  - User sees order confirmation page
- ☐ **Container:** `docker compose up -d` followed by `curl -f http://localhost:8080/` returns 200

---

## 4. Requirements

### 4.1 Functional Requirements (FR)

- **FR1.** All HTTP routes the application currently exposes must remain accessible at the same URL paths post-migration (unless an explicit URL-change sub-story is approved).
- **FR2.** All user-visible flows (catalog browse, account sign-in, cart, checkout, order, sign-out) must function end-to-end.
- **FR3.** The application must boot as a Spring Boot 3 fat-jar — no external servlet container required.
- **FR4.** Authentication / session behavior (currently Stripes-driven) must produce equivalent user experience post-migration (login persists across requests; cart contents survive page navigation).

### 4.2 Non-Functional Requirements (NFR)

- **NFR1.** Boot time ≤ 30s on developer hardware (M-series Mac, typical setup).
- **NFR2.** Fat-jar size ≤ 80 MB.
- **NFR3.** Final Docker image size ≤ 400 MB (target: thin JRE base + jar; no Maven, no full JDK).
- **NFR4.** No regression in test execution time worse than 2x baseline (current `./mvnw verify` runtime, to be measured at start of Architect phase).
- **NFR5.** No new transitive dependency CVEs introduced (Phase A is not a security-hardening pass, but it shouldn't make things worse).

### 4.3 Compatibility Requirements (CR) — brownfield-specific

- **CR1.** All public URLs preserved (FR1).
- **CR2.** HSQLDB schema and seed data untouched; same `petstore` database visible after boot.
- **CR3.** Test contracts preserved: no Selenide test deleted; modifications limited to dependency/import changes or URL-change sub-stories explicitly approved.
- **CR4.** License headers preserved on all modified files (Apache 2.0 — see `LICENSE_HEADER`).
- **CR5.** `mvnw`/`mvnw.cmd` wrappers retained; `./mvnw verify` remains the canonical test command.

---

## 5. UI Design Goals

**Out of scope for Phase A.** The view layer (JSPs) is migrated to jakarta but not visually redesigned. UX-Expert phase (Phase C) owns view-tech selection and design.

The only UI invariant is **visual parity**: a screenshot of the catalog/cart/checkout pages before and after Phase A should be effectively identical. Pixel-perfect parity is not required (CSS resolution between JSP versions of taglibs may shift trivially); functional parity is.

---

## 6. Technical Assumptions

### 6.1 Inherited from the brief (carry-forward)

- **A1 (load-bearing):** Existing Selenide integration tests are an adequate behavioral spec. **Architect must verify coverage** — count tests per user flow, check whether anonymous browse / sign-in / cart / checkout / order all have tests. If any flow lacks coverage, Architect adds it to story estimation.

### 6.2 Phase A technical decisions (PM-owned)

- **TA1.** **Spring Boot version: 3.x latest stable** (Boot 3.3+ at the time of execution).
- **TA2.** **Starter set baseline:** `spring-boot-starter-web`, `mybatis-spring-boot-starter`, `spring-boot-starter-test`. Architect may add more.
- **TA3.** **Servlet container:** embedded Tomcat (Boot default) — not Jetty or Undertow.
- **TA4.** **JSP support:** retained via `spring-boot-starter-tomcat` + `tomcat-embed-jasper` (Boot supports this but doesn't enable it by default).
- **TA5.** **Container base image:** `eclipse-temurin:17-jre` (slim JRE) for runtime stage. Build stage uses full JDK + Maven.
- **TA6.** **Entry point:** new class `org.mybatis.jpetstore.JPetStoreApplication` with `@SpringBootApplication`. Package layout unchanged.
- **TA7.** **`web.xml` disposition:** delete after migration. Boot handles servlet/filter registration via `@Configuration`.
- **TA8.** **Stripes uninstall sequence:** Stripes removal must happen *in the same story* as Spring MVC introduction — never leave the repo in a "Stripes broken, MVC not yet built" state on a commit.

### 6.3 Open architectural questions (passed to Architect)

- **AQ1.** ActionBean → Controller mapping strategy: 1:1 controllers or consolidate?
- **AQ2.** Stripes form binding (`@Validate`) → Spring `@Valid` + `BindingResult` / `@ModelAttribute` mapping.
- **AQ3.** Stripes interceptors → Spring MVC interceptors or filters?
- **AQ4.** Session/cart storage: HTTP session is current; Boot keeps that as default. Confirm or change.
- **AQ5.** Static resource serving: Boot's `/static/` convention vs. current `src/main/webapp/css|images` layout — Architect picks the cleanest migration.
- **AQ6.** Configuration: convert from `web.xml` + Spring XML (if any) to `application.properties` + Java config.

---

## 7. Epic & Story Structure

Phase A is **one epic** with **seven stories**. Story estimates and per-story acceptance criteria are SM's deliverable; this PRD names the slices and their interfaces.

### Epic A1 — JPetStore Foundation Modernization

#### Story A1.1 — Baseline measurement & dependency audit
*PM-owned input, Architect-owned execution.*

- Count Stripes JSP-tag occurrences (resolves brief's R2)
- Catalog every ActionBean and its event handlers (input to AQ1)
- Measure baseline `mvn verify` runtime (NFR4 baseline)
- Audit transitive deps for known CVEs (input to NFR5)
- **Output:** `docs/architect-baseline.md` with the four artifacts above
- **DoD:** all four measurements captured

#### Story A1.2 — Jakarta namespace migration
- Update `pom.xml`: `jakarta.servlet-api`, `jakarta.servlet.jsp-api`, `taglibs-standard-*` jakarta variants
- Bump `spring-web` from 5.3.39 to 6.x (matching spring-context's 6.2.18)
- Rewrite Java imports `javax.servlet.* → jakarta.servlet.*` across the source tree
- Rewrite JSP `<%@ taglib %>` declarations to jakarta-namespace versions
- **DoD:** code compiles; G3 grep returns zero; tests still pass under existing app-server profile

#### Story A1.3 — Stripes → Spring MVC 6 rewrite
- New Spring `@Controller` per ActionBean (mapping per A1.1 catalog and AQ1 decision)
- Stripes `@HandlesEvent` / `@DefaultHandler` → Spring `@GetMapping` / `@PostMapping`
- Stripes form binding → `@ModelAttribute` / `@RequestParam`
- Stripes JSP `<stripes:*>` tags → Spring form tags (`<form:*>`) or model-driven equivalents
- Remove `net.sourceforge.stripes` dependency
- Remove Stripes-specific filter/dispatcher from `web.xml`
- **DoD:** code compiles; G4 grep returns zero; tests pass

#### Story A1.4 — Spring Boot 3 introduction
- New `JPetStoreApplication` class with `@SpringBootApplication`
- New `application.properties` (port 8080, datasource, MyBatis config)
- Replace `web.xml` configuration with Boot's auto-config + Java config classes
- Replace `mvc:annotation-driven` Spring XML (if present) with Boot defaults
- **DoD:** `./mvnw spring-boot:run` starts the app; existing tests pass under embedded Tomcat

#### Story A1.5 — Fat-jar packaging
- Change `<packaging>war</packaging>` → `jar`
- Configure `spring-boot-maven-plugin` for fat-jar build
- Remove `maven-war-plugin` configuration
- Verify `java -jar target/jpetstore.jar` works
- **DoD:** G1 (boot < 30s), NFR2 (jar < 80 MB)

#### Story A1.6 — Cargo & app-server-profile deletion
- Remove cargo-maven3-plugin from `<build>` and `<pluginManagement>`
- Delete `<profile>` blocks: tomcat9, tomee80, wildfly26, liberty-ee8, jetty, glassfish5, payara5, resin
- Update `README.md` "Run on Application Server" section → "Run the fat-jar" section
- **DoD:** G5 (no profiles remain); README runs cleanly

#### Story A1.7 — Container redesign
- New multi-stage `Dockerfile`: build stage (JDK + Maven), runtime stage (`eclipse-temurin:17-jre` + fat-jar)
- Update `docker-compose.yaml` to use the new image and expose 8080
- **DoD:** G6, G7, NFR3 (image < 400 MB)

#### Story A1.8 — Phase A verification & QA gate
- Run full DoD checklist from §3.3
- Capture verify-skill walkthrough evidence (screenshots or transcript)
- Capture final `/cost` for Phase A token total
- **DoD:** Phase A officially complete; all §3.3 boxes checked

### Story sequencing & dependencies

```
A1.1 (audit)
   ↓
A1.2 (jakarta) ──→ A1.3 (Spring MVC) ──→ A1.4 (Boot) ──→ A1.5 (fat-jar) ──→ A1.6 (cleanup) ──→ A1.7 (container) ──→ A1.8 (QA)
```

A1.2 and A1.3 MAY be combined into a single story if the Architect determines they cannot leave intermediate green states (per TA8). SM decides at story-grooming time.

---

## 8. Risks (Phase-A-specific)

| # | Risk | Severity | Mitigation |
|---|---|---|---|
| R1 | Stripes→MVC mapping touches >40% of controllers, blowing scope | High | A1.1 (audit) gates this; PM re-scopes to two PRDs if triggered |
| R2 | JSP `<stripes:*>` tag usage is pervasive (deferred grep) | Medium | A1.1 (audit) resolves this concretely |
| R3 | `web.xml` has custom filters/listeners with no clean Boot equivalent | Medium | Architect's job to inventory before story A1.4 |
| R4 | Selenide tests rely on Stripes-specific URL conventions (e.g., `.action` suffix) | Medium | CR1 (URL preservation); if breaks, treat as deliberate sub-story |
| R5 | Boot's JSP support is officially "not recommended" — could surface integration friction | Medium | TA4 commits to it; Phase C will replace JSPs anyway |
| R6 | Boot upgrade pulls newer transitive deps with breaking changes for MyBatis 3.5 or HSQLDB 2.7 | Low | NFR5 audit; pin versions if needed |
| R7 | Token cap (M3 = 750k) hit mid-implementation | Medium | Phases A1.1–A1.4 are the riskiest; PM monitors `/cost` per story |

---

## 9. Out of Scope (Phase A)

Explicit non-goals (do not pull in scope without re-scoping the PRD):

- Database swap (Phase B)
- View layer rewrite — JSPs migrated, not redesigned (Phase C)
- New CI quality gates / SBOM / security scans (Phase D)
- OpenTelemetry / structured logging / metrics (Phase D)
- Performance optimization beyond NFR thresholds
- New user-visible features
- Upstream contribution to mybatis/jpetstore-6
- Documentation site rewrite (`src/site/` localized docs)
- Multi-language site content updates

---

## 10. Open Questions & Carry-Forward

### Questions answered in this PRD
- ☑ Q1 — single PRD for Phase A (§1.4)
- ☑ Q2 — per-phase token cap, Phase A = 750k (§3.2)
- ☑ Q3 — DoD = tests + verify + observable (§3.3)
- ☑ Q4 — delete cargo profiles outright (§1.4, story A1.6)

### Questions passed to Architect
- AQ1–AQ6 (§6.3) — controller mapping, form binding, interceptors, session, static resources, configuration

### Carry-forward from brief, still unresolved
- **Brief §2 R2 grep** — now scheduled in story A1.1
- **Brief §5 measurability** — addressed via G1–G7 + NFRs
- **Brief §8 R5 dep audit** — now in story A1.1
- **Brief §9 A1 (tests = behavioral spec)** — partially mitigated by adding manual verify in DoD (§3.3); A1.1 audits coverage

---

## 11. Handoff

**Next BMAD phase:** Architect (`*agent architect`) takes this PRD and produces `docs/architecture-phase-a.md` covering:

- ActionBean → Controller mapping table (resolves AQ1)
- Form binding / validation strategy (AQ2)
- Interceptor migration plan (AQ3)
- Session / cart storage decision (AQ4)
- Static resource layout (AQ5)
- Configuration migration plan (AQ6)
- Output of story A1.1 (audit) — including the deferred grep numbers and CVE audit

**After Architecture:** SM (`*agent sm`) breaks A1.1–A1.8 into ready-for-dev stories with acceptance criteria.

**Don't forget:** capture `/cost` at end of PM phase for the BMAD experiment.
