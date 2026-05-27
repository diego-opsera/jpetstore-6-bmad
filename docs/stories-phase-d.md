# Phase D Stories — JPetStore-6 CI/CD + Observability (Final phase of the experiment)

> **Status:** DONE — Phase D certified complete by QA on 2026-05-27 with documented gaps. Full retro at [`phase-d-verify-evidence.md`](./phase-d-verify-evidence.md). **Cross-experiment retro (primary experiment deliverable)** at [`cross-experiment-retro.md`](./cross-experiment-retro.md).
> **Created by:** SM (Bob), 2026-05-27. Same compact-batched format as Phase B/C.
> **Upstream:** [`prd-phase-d.md`](./prd-phase-d.md), [`architecture-phase-d-observability.md`](./architecture-phase-d-observability.md), [`project-brief-phase-d.md`](./project-brief-phase-d.md)
> **Token cap (PD-Q2):** 500k

## Index

```
D1.0 (cleanup) and D1.1 (CI/CD) are independent — can parallelize
D1.2 (Actuator) ──→ D1.3 (OTel + Logback) ──→ D1.4 (collector + verify)
```

| ID | Title | Est | Blocked by |
|---|---|---|---|
| D1.0 | Phase B/C cleanup: DataMigrationIT + ScreenTransitionIT | M | — |
| D1.1 | CI/CD foundation: license + JaCoCo + OWASP + CycloneDX + Dependabot + GH Actions | M | — |
| D1.2 | Observability foundation: Actuator + Prometheus | S | — |
| D1.3 | OTel SDK + Logback JSON + MDC (3 sub-tasks per Architect) | L | D1.2 |
| D1.4 | docker-compose otel-collector + final verify | S | D1.3 |

---

## D1.0 — Phase B/C Cleanup Bundle

**Story:** As maintainer, I want the 2 `@Disabled` ITs from Phase B/C either fixed or cleanly killed with rationale, so the test suite stops carrying ambiguous deferred state.

### Acceptance Criteria
1. `DataMigrationIT.java`: either the Spring Boot 3.4 + Testcontainers + Mockito annotation-merging issue is resolved (test runs in Docker-capable env), OR the test is `@Disabled` with a specific diagnostic note and reference to a tracked workaround.
2. `ScreenTransitionIT.java`: each test method's CSS-selector and text assertions are rewritten to match current Thymeleaf-rendered HTML, OR each individual test method is `@Disabled` with the specific assertion-mismatch reason.
3. `mvn verify` failsafe summary distinguishes "skipped intentionally" vs "errored": both ITs report 0 errors.
4. Story D1.0 produces a `docs/test-deferred.md` listing each test method, why it's deferred (if applicable), and the conditions under which it should re-enable.

### Tasks
- [ ] **DataMigrationIT spike (timebox 30 min):**
  - Try `@SpringBootTest(classes = JPetStoreApplication.class, properties = "spring.profiles.active=pg-it")` (already in place but failed) — confirm exact annotation-merging error stack
  - Try alternative: `@JdbcTest` or manual `@ContextConfiguration` to skip Boot's full context
  - If converges → re-enable; if not → tighten `@Disabled` message
- [ ] **ScreenTransitionIT methodical rewrite (or systematic disable):**
  - Boot app via `spring-boot:run -Dspring.profiles.active=test`
  - For each `testX()` method: try to run manually; capture which assertion fails
  - Either fix the assertion (e.g., update `"Welcome to JPetStore 6"` to whatever Main.html actually renders) OR per-method `@Disabled("expected Y, got Z")`
- [ ] Create `docs/test-deferred.md` documenting each deferred test, condition, and re-enable trigger

### Dev Notes
- Per PRD R8/DR8, this story can timebox: if 30 min on DataMigrationIT spike doesn't produce a fix, accept the `@Disabled` resolution.
- ScreenTransitionIT has 10 tests; **per-method `@Disabled` is fine** — partial passing is better than all-or-nothing.
- The class-level `@Disabled` Phase C added can stay if rewriting all 10 tests doesn't fit budget; in that case clarify with a per-method TODO comment in `docs/test-deferred.md`.

### DoD
- ☐ All ACs met
- ☐ `mvn verify` failsafe summary clean (no errors; only skipped)
- ☐ `docs/test-deferred.md` exists

---

## D1.1 — CI/CD Foundation

**Story:** As maintainer, I want `mvn verify` to actually verify quality (license, coverage, CVEs, SBOM) — and to do so without any `-Dskip` flags — so CI gates meet professional Spring Boot project standards.

### Acceptance Criteria
1. `pom.xml` has: `jacoco-maven-plugin`, `dependency-check-maven`, `cyclonedx-maven-plugin`. Versions pinned per PRD §6.1.
2. JaCoCo: line coverage on `BUNDLE` ≥ 50% (gate enforced).
3. OWASP dep-check: build fails on CVSS ≥ 9 in non-test scope.
4. `target/bom.json` produced by `mvn package`, listing all runtime deps.
5. `.github/dependabot.yml` exists with Maven + GitHub Actions weekly updates.
6. License plugin re-enabled: `mvn verify` runs WITHOUT `-Dlicense.skip=true`; all source files have the Apache 2.0 header.
7. `mvn verify` exit 0 with `-Dlicense.skip=true` and `-Dmodernizer.skip=true` BOTH removed (i.e., honest run).
8. Existing GitHub Actions workflow file (if any under `.github/workflows/`) reviewed; documented in `docs/ci-audit.md` what it currently does + what changes/notes (if no workflow exists, document that fact).

### Tasks

#### Sub-task D1.1-A: License plugin reactivation
- [ ] `git init` in project root (PRD §6.3.a) — required for mycila license-maven-plugin's git-discovery
- [ ] Verify `LICENSE_HEADER` file content matches the standard header format (already present)
- [ ] Run `./mvnw license:format` — auto-prepends headers to any missing files (Phase A/B/C may have left some)
- [ ] Run `./mvnw -Dmodernizer.skip=true verify` (NO `-Dlicense.skip`) — confirm 0 license violations

#### Sub-task D1.1-B: JaCoCo coverage
- [ ] Add JaCoCo plugin per PRD §6.1
- [ ] Run `./mvnw -Dlicense.skip=true -Dmodernizer.skip=true verify` — observe coverage report at `target/site/jacoco/`
- [ ] If coverage < 50%: lower threshold to actual − 5% (with explicit comment in pom: "raise after Phase E test additions") OR add 1-2 minimal additional tests to bump number
- [ ] Confirm gate enforces

#### Sub-task D1.1-C: OWASP dep-check
- [ ] Add plugin per PRD §6.1
- [ ] First run will download NVD database (~500 MB, slow). Run in background.
- [ ] Confirm threshold works: at CVSS 9, only critical CVEs fail; high/medium pass
- [ ] If a critical CVE is found in current deps, pin it or suppress via `<suppression>` file (escalate to PM if needed)

#### Sub-task D1.1-D: CycloneDX SBOM
- [ ] Add plugin per PRD §6.1
- [ ] Run `./mvnw package`
- [ ] Verify `target/bom.json` exists and is valid JSON listing >0 components

#### Sub-task D1.1-E: Dependabot config
- [ ] Create `.github/dependabot.yml` per PRD §6.2
- [ ] Validate YAML syntax (`yq` if available)

#### Sub-task D1.1-F: GitHub Actions audit
- [ ] List `.github/workflows/*.yaml` files
- [ ] For each: document what it runs, whether it uses `-Dlicense.skip`/`-Dmodernizer.skip`, whether it uploads artifacts
- [ ] If issues found: either fix inline (small) or escalate to PM (large)
- [ ] Output: `docs/ci-audit.md`

### Dev Notes
- **DR2 (license plugin debt):** running `mvn license:format` BEFORE `mvn license:check` is critical. The format goal auto-fixes; the check goal verifies.
- **DR7 (mvn verify other accumulated debt):** if removing `-Dmodernizer.skip=true` reveals violations, list them in story output; PM decides fix-now vs pin-version.
- The NVD download is one-time; CI must cache `~/.m2/repository/org/owasp/dependency-check-data/` for performance.

### DoD
- ☐ All 8 ACs met
- ☐ All 6 sub-tasks done
- ☐ Single command `./mvnw verify` (no skip flags!) exits 0

---

## D1.2 — Observability Foundation (Actuator + Prometheus)

**Story:** As an operator, I want standard Spring Boot Actuator endpoints exposing health, info, metrics (Prometheus format), and other operational data, so the app is minimally observable without extra integration.

### Acceptance Criteria
1. `pom.xml` includes `spring-boot-starter-actuator` + `micrometer-registry-prometheus`.
2. `/actuator/health` returns `{"status":"UP"}` with 200 OK.
3. `/actuator/prometheus` returns Prometheus-format metrics with 200 OK (includes JVM metrics like `jvm_memory_used_bytes`, HTTP metrics like `http_server_requests_seconds_count`).
4. `/actuator/info`, `/actuator/metrics`, `/actuator/loggers`, `/actuator/env`, `/actuator/mappings`, `/actuator/beans` all return 200.
5. `management.endpoints.web.exposure.include=*` set in `application.properties` (demo posture per AQ-D6).
6. `management.endpoint.health.show-details=always` set (visible health detail in demo).
7. Surefire tests still 57/57.

### Tasks
- [ ] Add `spring-boot-starter-actuator` to `pom.xml`
- [ ] Add `io.micrometer:micrometer-registry-prometheus` (no version; managed by Boot BOM)
- [ ] Append to `application.properties`:
  ```properties
  management.endpoints.web.exposure.include=*
  management.endpoint.health.show-details=always
  # Production note: change include to "health,info,metrics,prometheus"
  # and secure /env, /loggers, /mappings, /beans behind Spring Security
  ```
- [ ] Boot app; curl all 7 endpoints listed in AC2-AC4; confirm 200s
- [ ] Run `./mvnw test` — confirm surefire still green

### Dev Notes
- Actuator is the foundation for D1.3's tracing. Sequence matters.
- The 4 controller `@WebMvcTest` tests should keep passing — Actuator's auto-config is excluded from `@WebMvcTest` slices.

### DoD
- ☐ All ACs met
- ☐ All 7 endpoints respond 200 in a live boot
- ☐ Tests still green

---

## D1.3 — OpenTelemetry + Logback JSON + MDC

**Story:** As an operator, I want full observability signals (traces, structured logs, metrics) exportable to any OTLP collector, with trace context flowing into MDC for log correlation.

### Acceptance Criteria
1. `pom.xml` has: `micrometer-tracing-bridge-otel`, `io.opentelemetry:opentelemetry-exporter-otlp`, `io.opentelemetry.instrumentation:opentelemetry-logback-appender-1.0`, `net.logstash.logback:logstash-logback-encoder:8.0`.
2. `application.properties` includes the tracing config from Architecture doc AQ-D1 (`management.tracing.sampling.probability=1.0`, `management.otlp.tracing.endpoint=${OTEL_EXPORTER_OTLP_ENDPOINT:}`, etc.).
3. `src/main/resources/logback-spring.xml` exists with TWO `<springProfile>` blocks: text encoder for `test|local|!default`, JSON encoder for `default` (per Architecture doc AQ-D4 shape).
4. Boot in default profile → log lines are JSON, one event per line, include `traceId` and `spanId` fields when a request is in-flight.
5. Boot in test profile → log lines are human-readable text format with `traceId`/`spanId` shown in MDC pattern.
6. When `OTEL_EXPORTER_OTLP_ENDPOINT` is unset, app boots without errors (no-op exporter).
7. When `OTEL_EXPORTER_OTLP_ENDPOINT=http://anywhere:4317` is set and the endpoint is unreachable, app boots without crashing (exporter logs warnings but doesn't fail boot — OR3 risk mitigation).
8. Surefire tests still 57/57 (text profile means tests don't depend on JSON format).

### Tasks

#### Sub-task D1.3-A: Tracing dependencies
- [ ] Add `micrometer-tracing-bridge-otel` (no version)
- [ ] Add `io.opentelemetry:opentelemetry-exporter-otlp` (no version)
- [ ] Append tracing config to `application.properties`:
  ```properties
  management.tracing.sampling.probability=1.0
  management.otlp.tracing.endpoint=${OTEL_EXPORTER_OTLP_ENDPOINT:}
  management.otlp.metrics.export.enabled=${OTEL_METRICS_EXPORT_ENABLED:false}
  ```
- [ ] Boot app; verify no errors when `OTEL_EXPORTER_OTLP_ENDPOINT` unset
- [ ] Boot app with `OTEL_EXPORTER_OTLP_ENDPOINT=http://localhost:14317` (unreachable) — verify warnings but no crash

#### Sub-task D1.3-B: Logback JSON
- [ ] Add `net.logstash.logback:logstash-logback-encoder:8.0`
- [ ] Create `src/main/resources/logback-spring.xml` per Architecture doc AQ-D4
- [ ] Boot in default profile; verify log lines are JSON
- [ ] Boot in test profile (or `mvn test`); verify log lines are text and tests pass

#### Sub-task D1.3-C: Logs-as-spans (optional)
- [ ] Add `io.opentelemetry.instrumentation:opentelemetry-logback-appender-1.0` (version 2.10.0)
- [ ] Boot with full stack; if logs appear in OTel collector logs (after D1.4), this completes
- [ ] If complications arise (transitive dep version conflicts), document and defer to D1.4 verification

### Dev Notes
- **Architect refinement vs PRD:** drop the explicit `RequestLoggingFilter` (PRD D-D13). Micrometer Tracing populates MDC automatically.
- The `logstash-logback-encoder` 8.0 is current; if it pulls a Logback version incompatible with Boot 3.4's bundled 1.5.12, downgrade to 7.4.
- Profile-based logging is the load-bearing trick. In `mvn test` mode, tests get text logs (readable on CI). In production, JSON.
- For D1.3-C, if it surfaces complications, treat as low-priority — the trace+metrics signals are the main observability win.

### DoD
- ☐ All 8 ACs met
- ☐ All 3 sub-tasks done (D1.3-C may have caveat)
- ☐ Tests still green

---

## D1.4 — docker-compose otel-collector + Final Verify

**Story:** As an operator, I want `docker compose up` to launch the full stack — jpetstore + postgres + otel-collector — with traces flowing from jpetstore through the collector to its stdout.

### Acceptance Criteria
1. `docker-compose.yaml` has an `otel-collector` service using `otel/opentelemetry-collector-contrib:latest`.
2. `./otel-collector-config.yaml` exists at project root (the collector's config) per Architecture doc AQ-D5.
3. The `jpetstore` service has `OTEL_EXPORTER_OTLP_ENDPOINT=http://otel-collector:4317` in its `environment`.
4. `docker compose config` validates the YAML (no syntax errors).
5. `docker compose up -d` starts all 3 services; `docker compose ps` shows all healthy.
6. After hitting the app (e.g., `curl http://localhost:8080/jpetstore/catalog`), `docker compose logs otel-collector` shows OTLP trace data (debug exporter output).
7. **Full Phase D DoD**: `./mvnw clean verify` (no skip flags) exits 0; `target/jpetstore.jar` is built; the app boots; all observable greps pass.
8. `docs/phase-d-verify-evidence.md` committed with the above verifications.

### Tasks
- [ ] Add `otel-collector` service to `docker-compose.yaml` per Architecture doc shape
- [ ] Create `./otel-collector-config.yaml` per Architecture doc AQ-D5 shape (receivers: otlp; exporters: debug)
- [ ] Add `OTEL_EXPORTER_OTLP_ENDPOINT` to `jpetstore` service env
- [ ] Add `depends_on: otel-collector: condition: service_started` to `jpetstore`
- [ ] Run `docker compose config` to validate YAML
- [ ] If Docker available locally: `docker compose up -d` + curl + collector log check; if not, defer this smoke to QA
- [ ] Run full final `./mvnw verify` (no skip flags) — confirm green
- [ ] Run all observable greps from PRD §3 G1-G7
- [ ] Produce `docs/phase-d-verify-evidence.md` with all evidence captured

### Dev Notes
- The collector won't display traces until D1.3 is fully working AND the OTLP exporter actually reaches the collector. If traces don't show up, debug order: (1) check app logs for OTel exporter errors, (2) verify network reachability inside Docker (`docker exec jpetstore curl otel-collector:4317`), (3) check collector config for receiver port mismatch.
- If Docker isn't available in this env, document the smoke test as DEFERRED in verify-evidence (similar to Phase B's IT deferrals).

### DoD
- ☐ All 8 ACs met (some Docker-dependent ones may defer)
- ☐ `mvn verify` honest-run exits 0
- ☐ verify-evidence doc committed

---

## Phase D DoD checklist (mirrors PRD PD-Q3)

- ☐ `./mvnw verify` exits 0 **without** `-Dlicense.skip` or `-Dmodernizer.skip` flags
- ☐ `target/bom.json` exists and is valid CycloneDX SBOM JSON
- ☐ `target/site/jacoco/index.html` shows ≥ 50% line coverage (or pom threshold matches actual)
- ☐ All actuator endpoints respond 200 (live boot)
- ☐ `/actuator/prometheus` returns Prometheus text format
- ☐ Default-profile log lines are valid JSON
- ☐ Test-profile log lines are human-readable text
- ☐ `docker compose up` includes otel-collector; (if Docker available) traces visible in collector logs
- ☐ Token total ≤ 500k (PD-Q2)
- ☐ Phase D retro + final cross-experiment synthesis committed (QA produces)

## Handoff

**Next BMAD step:** Dev (`*agent dev`) implements D1.0+D1.1 (independent) → D1.2 → D1.3 → D1.4 sequentially. Then QA (`*agent qa`) runs final gate + writes the **final cross-experiment retro** synthesizing all 4 phases' methodology data.
