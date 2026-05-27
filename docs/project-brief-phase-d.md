# Phase D Brief — JPetStore-6 CI/CD + Observability (Maximalist)

> **Document status:** FINAL — produced by Analyst (Mary) on 2026-05-27. Maximalist scope per user choice (option 3). This is a deliberate experimental probe of the retro hypothesis at higher decision density.
> **Upstream:** [`project-brief.md`](./project-brief.md) §3 vectors 7+8, [`phase-c-retro.md`](./phase-c-retro.md)

## 1. Problem

Phase A+B+C delivered a working, modern Spring Boot 3 app. But it's still **production-illegible**:
- No CI quality gates beyond "build passes" (no SBOM, no CVE scanning, no coverage threshold)
- No license-header enforcement (we've been running `-Dlicense.skip=true` since Phase A — accumulating tech debt)
- No structured logs (slf4j-simple writes plain text to stdout)
- No metrics endpoint, no health check, no traces — operators can't observe what the app is doing
- The 2 `@Disabled` ITs from Phase B (DataMigrationIT, ScreenTransitionIT) still defer real verification

For a "credible modern Spring Boot reference," these are visible omissions. Phase D closes them — **maximally**, not minimally.

## 2. Solution — CI/CD vector (decisions locked)

| ID | Decision | Rationale |
|---|---|---|
| **D-D1** | **Combined CI/CD + Observability in one phase** | Both are operational hygiene; one PRD, two epics. Atomic bundle. |
| **D-D2** | Add **OWASP `dependency-check-maven` plugin** with CVSS threshold = 9 (fail build on critical only) | Real CVE gate without false-positive overload. Threshold defensible for a demo. |
| **D-D3** | Add **CycloneDX Maven plugin** for SBOM generation | CycloneDX > SPDX for ecosystem support in 2026; emits `target/bom.json` for CI consumption. |
| **D-D4** | Add **JaCoCo plugin** for code coverage; **fail build if coverage < 50%** for *production* code (currently ~50% via mapper/service tests) | Real gate without forcing demo-app gold-plating. |
| **D-D5** | Add **`.github/dependabot.yml`** for Maven + GitHub Actions ecosystem updates | Free supply-chain hygiene from GitHub. |
| **D-D6** | **Re-enable mycila license-maven-plugin** by adding `.gitignore`/exclude for non-source files; remove `-Dlicense.skip=true` from all build invocations | Recovers Phase A tech debt. |
| **D-D7** | **GitHub Actions workflow review** — verify CI runs `mvn verify` with no skips, uploads SBOM as artifact | Closes the loop on what CI actually validates. |

## 3. Solution — Observability vector (decisions locked)

| ID | Decision | Rationale |
|---|---|---|
| **D-D8** | Add **`spring-boot-starter-actuator`** with endpoints: `health`, `info`, `metrics`, `prometheus`, `loggers`, `env`, `mappings`, `beans` | Boot's batteries-included observability foundation. |
| **D-D9** | Add **Micrometer + Prometheus registry** (`micrometer-registry-prometheus`) | Scraping endpoint at `/actuator/prometheus`. Modern, standard. |
| **D-D10** | Add **OpenTelemetry SDK** (`opentelemetry-spring-boot-starter` if available, else manual SDK config) for traces+logs+metrics | Full OTel signals, not just one. |
| **D-D11** | **OTLP exporter** as default, pointing at `${OTEL_EXPORTER_OTLP_ENDPOINT}` env var; **fall back to no-op exporter** if unset | Demo-friendly: works locally with no infra; production-friendly: works with any collector. |
| **D-D12** | Add **Logback JSON structured logging** via `logback-spring.xml` + `logstash-logback-encoder`; **dual mode**: human-readable in `test`/`local` profile, JSON in default profile | Operators get JSON; devs get readable. |
| **D-D13** | Add **MDC for request-tracing** via Spring's `RequestLoggingFilter` — request ID propagates into logs | Connects logs to traces. |
| **D-D14** | Add **`docker-compose.yaml` service for OTel collector** (`otel/opentelemetry-collector-contrib`) configured to receive OTLP and dump to console | Demo-grade local observability stack. |

## 4. Solution — Phase B/C cleanup bundle (story D1.0)

| ID | Decision | Rationale |
|---|---|---|
| **D-D15** | Bundle Phase B's 2 `@Disabled` ITs into story **D1.0** per established pattern | Last chance. Phase C retro flagged Phase D as the right home. |
| **D-D16** | **DataMigrationIT**: investigate the Spring Boot 3.4 + Testcontainers + Mockito annotation-merging issue; either resolve or document the workaround in code | Empirical investigation, not just deletion. |
| **D-D17** | **ScreenTransitionIT**: rewrite all CSS-selector and text assertions to match current Thymeleaf-rendered HTML; either re-enable in CI or document why it still fails | If it can't run, kill it cleanly with rationale. |

## 5. Risks

| # | Risk | Sev | Mitigation |
|---|---|---|---|
| **R1** | OWASP dep-check downloads NVD database (~500 MB first run) — CI cold-start slow | M | Cache NVD database in CI; documented but acceptable. |
| **R2** | License plugin re-enable may flag dozens of files Phase A+B+C added without headers | H | Story D1.x runs `mvn license:format` (auto-add) before re-enabling check. |
| **R3** | JaCoCo 50% threshold may not be met if Phase A+B+C added uncovered code | M | Audit before committing to threshold; either lower to 40% or add minimal tests. |
| **R4** | Full OTel SDK setup is more invasive than expected — multiple dependencies + configuration files + collector | H | Use `opentelemetry-spring-boot-starter` (auto-configures most of it) if Boot 3.4 compatible. |
| **R5** | OTel + Boot 3.4 compatibility — the Spring Boot integration may not exist for this version | H | Architect spike to confirm; fall back to manual OpenTelemetry SDK setup if needed. |
| **R6** | Token budget overrun — maximalist scope ≈ Phase A territory, but the methodology should be cheaper-per-decision now | M | Apply Phase B/C lessons (locked decisions, condensed format). Realistic estimate: ~500k tokens, *between* Phase A and Phase B/C. |
| **R7** | Maximalist scope discovers Phase B/C latent bugs (similar to Phase C catching `@ConditionalOnBean` issue) | M-L | This is *valuable*; treat any findings as part of the deliverable, not interruptions. |
| **R8** | DataMigrationIT fix may not converge in this phase (depends on whether the SBT-3.4-Testcontainers issue has a clean fix) | M | Time-box at 30 minutes; if no fix, document and re-`@Disable` with a clearer message. |

## 6. Open questions (for PM)

- **PC-Q1 → PD-Q1**: Single PRD with two epics (D1 = CI/CD, D2 = Observability) or two separate PRDs? *Recommend single PRD; D-D1 already bundles.*
- **PD-Q2**: Token cap? *Recommend 500k — maximalist scope, but methodology should be more efficient than Phase A's per-decision cost.*
- **PD-Q3**: Definition of Done? *Recommend: green `mvn verify` (no `-Dlicense.skip`!) + observable greps for SBOM existence + actuator endpoints respond 200 + `/actuator/prometheus` returns Prometheus-format metrics + `docker compose up` includes otel-collector container.*

## Handoff

**Next BMAD step:** PM (`*agent pm`) produces PRD. Given 17 locked Analyst decisions + ~3 PM decisions = ~20 decisions, the methodology pattern would predict a "full ceremony" Phase A-style footprint. The experiment will measure whether the pattern's per-decision cost has actually dropped phase-over-phase, or whether decision count is the dominant variable.
