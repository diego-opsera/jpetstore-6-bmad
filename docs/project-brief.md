# Project Brief: JPetStore-6 Full-Scope Modernization

> **Document status:** FINAL — produced by the Analyst (Mary) on 2026-05-27 as the handoff artifact to the PM phase of the BMAD-METHOD workflow.
> **Template:** `project-brief-tmpl` (BMAD), walked through with section-by-section advanced elicitation.
> **Companion experiment:** Measure BMAD-method effectiveness via token usage (see project memory `project-goals.md`).
>
> **Elicitation notes (carried forward to next phases):**
> - Section 2 R2 (Stripes JSP-tag prevalence) — *grep deferred to Architect.*
> - Section 5 — goals are descriptive; *PM should add measurable thresholds (token caps, test-pass deltas).*
> - Section 8 R5 — *dep vulnerability audit not yet added as risk; PM/Architect to consider.*
> - Section 9 C2 vs. methodology fidelity — *unresolved tension; PM owns the budget-vs-fidelity tie-break.*
> - Section 9 A1 (tests = behavioral spec) — *flagged as load-bearing; Architect to verify coverage or add manual-verify gates.*

---

## 1. Executive Summary

JPetStore-6 is a 133-source-file demo web application originally created to showcase MyBatis + Spring + Stripes on Java EE 8. The codebase is in a half-modernized state: the language (Java 17), persistence layer (MyBatis 3.5), and Spring core (6.2) are current, but the entire **web tier remains on the pre-Jakarta `javax.servlet` namespace**, blocked by the unmaintained **Stripes 1.6** framework, deployed as a **WAR** to one of seven legacy app servers via cargo-maven3-plugin.

This project pursues a **full-scope modernization** of jpetstore-6 across eight vectors: Jakarta namespace migration, Stripes→Spring MVC, Spring Boot 3 fat-jar, view-layer rewrite, production-grade database, proper containerization, CI/CD enhancement, and observability. The modernization will be executed in four phases (Foundation → Data → UI → Ops) using the BMAD-METHOD multi-agent workflow.

A parallel **meta-goal** is to measure BMAD-method effectiveness by tracking token usage across the work, using Claude Code's built-in `/cost` command and session transcripts as the measurement instrument.

---

## 2. Problem Statement

### Current state pain points (evidence from `pom.xml` and source survey)

- **Stuck on `javax.servlet`** — `pom.xml:108` explicitly pins `spring-web` to 5.3.39 with the comment *"Keep spring-web at 5.3.39 until jakarta upgrade occurs."* Multiple `TODO: Remove after we switch to jakarta` comments litter the build.
- **Stripes 1.6 is unmaintained** — last meaningful release ~2015; no path to Jakarta EE 9+ within Stripes.
- **Seven app-server profiles** (Tomcat 9, TomEE 8, WildFly 26, Liberty EE8, Jetty 12-ee8, Payara 5, Resin) — all stuck at Java EE 8; high maintenance surface for a demo.
- **Dockerfile uses `openjdk:25` then runs `mvnw cargo:run`** — a heavyweight, unusual container pattern that builds inside the image and serves via an external server runner.
- **HSQLDB only** — in-memory embedded DB; the app cannot persist data, demonstrate real ops, or be deployed meaningfully.
- **No observability** beyond `slf4j-simple` — no metrics, no tracing, no structured logs.

### Why this matters

- For **engineers** evaluating jpetstore as a learning resource: it teaches outdated patterns (Stripes, JSP, WAR deployment) that no team builds with today.
- For the **MyBatis project** maintaining it: the half-modernized state is a perpetual blocker — every dependency bump hits the jakarta wall.
- For **us** (this experiment): jpetstore is an ideal BMAD test case because it is small enough to fully transform yet large enough to exercise every BMAD phase end-to-end.

### Why now

The pom.xml's self-flagged jakarta TODOs prove the project has been awaiting this migration for years; this work removes that debt and unlocks the rest of the modernization in one coordinated initiative rather than years of incremental drag.

---

## 3. Proposed Solution

A **four-phase modernization** delivered through the BMAD-METHOD workflow:

| Phase | Vectors | Outcome |
|---|---|---|
| **A — Foundation** | Jakarta migration (1), Stripes → Spring MVC 6 (2), Spring Boot 3 fat-jar (3), proper container (6) | App boots as `java -jar`, runs on jakarta, no app-server profiles needed |
| **B — Data** | Real DB + migrations (5) | PostgreSQL via Docker Compose, Flyway/Liquibase migrations, HSQLDB optional for tests only |
| **C — UI** | View-layer rewrite (4) | Thymeleaf or SPA — *decision pending UX-Expert input* |
| **D — Ops** | CI/CD hardening (7), Observability (8) | SBOM + security scans in CI; OpenTelemetry + structured logs |

### Key differentiators of this approach

- **Phase A is non-negotiably first** because jakarta blocks Spring 6 web, Spring Boot 3, and modern Tomcat. Other phases are sequenced for natural dependency ordering, not arbitrary preference.
- **The BMAD-METHOD itself is the delivery mechanism** — analyst → pm → architect → sm → dev → qa — applied per phase. Each phase produces its own PRD, architecture document, story set, and verified implementation.
- **Token usage is recorded per phase** to produce comparative data on BMAD's cost-effectiveness vs. ad-hoc modernization.

### Why this succeeds where prior attempts may not

The `TODO: Remove after we switch to jakarta` comments suggest prior modernization was attempted incrementally and stalled. The full-scope commitment plus BMAD's multi-agent discipline (architect designs first, dev implements against an explicit story) is intended to push through the jakarta cliff rather than chip at it.

---

## 4. Target Users

### Primary: Engineers evaluating modern Java/Spring patterns

JPetStore historically serves as a **reference demo** for MyBatis. Modernization keeps it valuable as a current-decade reference: Spring Boot 3 fat-jar, jakarta, Thymeleaf-or-SPA, real DB, container-native, observable.

### Secondary: Us — measuring BMAD effectiveness

The work itself is the artifact for a methodology experiment. The "user" of the brief, PRDs, architecture docs, and stories is the BMAD pipeline; the user of the token-usage data is the experimenter (Diego).

### Tertiary: MyBatis project maintainers (upstream)

If outcomes are clean, the changes could plausibly be upstreamed as a major version (jpetstore-7). Not a goal, but worth noting.

---

## 5. Goals & Success Metrics

### Project goals

- **G1.** Phase A complete: app runs as `java -jar`, no cargo plugin, no app-server profiles, jakarta namespace throughout, all existing integration tests passing.
- **G2.** Phase B complete: PostgreSQL persistence with migrations, ephemeral HSQLDB retained for tests only.
- **G3.** Phase C complete: view layer rewritten per UX-Expert recommendation, no JSP files remain.
- **G4.** Phase D complete: CI runs SBOM + security scan; runtime emits structured logs + at least one metric/trace exporter wired.

### Methodology / experiment goals

- **M1.** Every BMAD phase produces its declared artifact (brief, PRD, architecture doc, story set, verified implementation).
- **M2.** Token usage is captured at every agent transition via `/cost` and recorded for later analysis.
- **M3.** At project end, produce a retrospective comparing BMAD overhead vs. value: which phases were high-yield, which felt ceremonial.

### Non-goals (explicit)

- Adding new commerce features. Modernization only.
- Production deployment. Demo-quality is sufficient.
- Multi-tenant or scale work.
- Backwards compatibility with the old WAR deployment.

---

## 6. MVP Scope

**MVP = Phase A complete** (vectors 1, 2, 3, 6). That delivers:
- App runs as `java -jar jpetstore.jar` on jakarta + Spring Boot 3.
- Embedded Tomcat (no cargo, no external server).
- Multi-stage Dockerfile produces a thin runtime image.
- All existing Selenide integration tests passing.

Phases B–D are post-MVP increments. Each delivers independently shippable value.

---

## 7. Post-MVP Vision

After Phase A, the app is modernized at the runtime/framework level. The remaining phases turn it from a "modern demo" into a "production-shape demo":

- **Phase B** turns persistence from "in-memory toy" to "real DB, migrated, containerized."
- **Phase C** decides view-layer trajectory (server-rendered vs. SPA) and executes.
- **Phase D** adds the operational concerns that distinguish toy code from production-shape code.

---

## 8. Technical Considerations

### Known constraints / pinned facts

- **Language:** Java 17 (already current; no JDK bump needed).
- **Persistence ORM:** MyBatis 3.5 stays (modernization, not replacement).
- **Spring core:** already 6.2; only web tier moves.
- **Database choice (Phase B):** PostgreSQL is the assumed default; Architect to confirm.
- **View tech (Phase C):** Thymeleaf vs. SPA is an open decision — UX-Expert phase will resolve.
- **CI:** GitHub Actions exists; build atop, do not replace.

### Open architectural questions (for the Architect)

- Spring Boot 3 starter set: which starters (`web`, `mybatis-spring-boot-starter`, `actuator`, `data-jdbc`?).
- Stripes ActionBeans → Spring MVC `@Controller`s: 1:1 mapping or consolidate?
- Session/cart state: HTTP session, Spring Session + Redis, or stateless tokens?
- OpenTelemetry exporter target: console, OTLP collector, or stub for the demo?

### Risks

- **R1.** Stripes-to-Spring-MVC mapping may have surprises in form binding, validation, or interceptor patterns. (Mitigation: Architect should produce a mapping table before Dev begins.)
- **R2.** JSP tags coupled to Stripes (`<stripes:*>`) must be excised — non-trivial if pervasive. (Mitigation: grep audit during Architect phase.)
- **R3.** Selenide integration tests may break on URL/path changes from Stripes-style routing to Spring MVC. (Mitigation: keep URL contract stable where possible; update tests as a deliberate sub-story.)
- **R4.** Token cost of full-scope BMAD may exceed user's appetite mid-experiment. (Mitigation: phases are designed as independent shippable units — can stop after any phase with value delivered.)

---

## 9. Constraints & Assumptions

### Constraints

- **C1.** Single-developer execution (user + Claude Code).
- **C2.** Token-budget-aware — the experiment requires that we run BMAD properly, not shortcut it.
- **C3.** No live users; no migration windows; no compatibility obligations.

### Assumptions

- **A1.** Existing integration tests are an adequate behavioral specification — passing tests = behavior preserved.
- **A2.** Modernizing in-place is preferred over forking jpetstore-7 (will revisit if upstream contribution becomes a goal).
- **A3.** Standard open-source toolchain choices (Spring Boot 3, PostgreSQL, Flyway, Thymeleaf, OpenTelemetry) are acceptable defaults absent reason to deviate.

---

## 10. Risks & Open Questions

### Open questions for the PM phase

- **Q1.** Should we deliver Phase A as a single PRD or split it (e.g., "Jakarta+SpringMVC" then "SpringBoot+Container")?
- **Q2.** Is there a deadline or token-budget cap that should shape scoping?
- **Q3.** Definition of "done" for each phase — is it "tests pass" or "manually verified in browser via the verify skill"?
- **Q4.** Should we preserve the cargo-maven plugin app-server profiles during Phase A as a fallback, or delete them outright?

### Open questions for the Architect phase

(See section 8 — Spring Boot starters, controller mapping, session strategy, OTel target.)

### Open question for the UX-Expert phase

- **Q5.** Thymeleaf (closest port from JSP, single Java codebase) vs. SPA + REST API (modern, doubles scope and introduces a frontend stack)?

---

## 11. Appendices

### A. Evidence references (from codebase survey)

- `pom.xml:62-74` — Java 17, Spring 6.2.18, slf4j 2.0.17, hsqldb 2.7.4.
- `pom.xml:105-110` — spring-web pinned at 5.3.39 with jakarta TODO comment.
- `pom.xml:111-125` — Stripes 1.6.0 dependency.
- `pom.xml:322-552` — seven app-server profiles, multiple `TODO: Remove after we switch to jakarta` markers.
- `Dockerfile` — `openjdk:25` base, `mvnw cargo:run -P tomcat90` runtime.
- `README.md:11` — "JPetStore 6 is a full web application built on top of MyBatis 3, Spring 5 and Stripes."

### B. BMAD experiment notes

See project memory:
- `project-goals.md` — the two parallel goals
- `token-tracking-setup.md` — measurement approach (Option 1: `/cost` + transcripts)
- `modernization-scope.md` — confirmed scope (all 8 vectors)

---

## Handoff

**Next BMAD phase:** PM (`*agent pm`) to produce the **Phase A PRD** based on this brief.
**Recommended follow-on phase order:** Architect → SM → Dev → QA per phase.
**Don't forget:** capture `/cost` delta at the end of this Analyst phase.
