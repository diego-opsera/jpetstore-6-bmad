# PRD: JPetStore-6 Phase D — CI/CD + Observability (Maximalist)

> **Document status:** FINAL — produced by PM (John) on 2026-05-27. Targets Phase A-scope quality with Phase B/C-style condensed footprint. **Experimental hypothesis being tested:** does per-decision methodology cost stay flat as decision count grows?
> **Upstream:** [`project-brief-phase-d.md`](./project-brief-phase-d.md), [`phase-c-retro.md`](./phase-c-retro.md)

---

## 1. Scope

Phase D = vectors 7 + 8 of the original 8 (CI/CD modernization + Observability) + Phase B/C carry-forward cleanup. Final phase of the original modernization roadmap.

### Locked decisions (Analyst + PM)

17 Analyst decisions (D-D1 to D-D17) + 4 PM decisions (PD-Q1 to PD-Q4) = **21 locked decisions**. See [brief](./project-brief-phase-d.md) and PM table above. **Not for re-litigation** unless Architect surfaces incompatibility.

### In scope

**D0 — Carry-forward cleanup**
- DataMigrationIT (Phase B): investigate Spring Boot 3.4 + Testcontainers + Mockito annotation-merging issue; resolve OR document workaround
- ScreenTransitionIT (Phase A): rewrite all CSS-selector + text assertions against current Thymeleaf-rendered HTML; re-enable in CI OR document with a clear "what's tested by what else"

**D1 — CI/CD**
- License plugin re-enable (`mvn license:format` first, then drop `-Dlicense.skip` from all docs/CI)
- JaCoCo plugin + 50% line-coverage gate on production code
- OWASP `dependency-check-maven` plugin + CVSS-9 fail-build threshold
- CycloneDX Maven plugin → `target/bom.json` SBOM
- `.github/dependabot.yml` for Maven + GitHub Actions ecosystem
- GitHub Actions workflow audit: verify `mvn verify` runs with no skips; upload SBOM as artifact

**D2 — Observability**
- `spring-boot-starter-actuator` with endpoints: `health`, `info`, `metrics`, `prometheus`, `loggers`, `env`, `mappings`, `beans`
- `micrometer-registry-prometheus` for `/actuator/prometheus` scrape endpoint
- OpenTelemetry SDK (Spring Boot starter if available; manual SDK if not) — traces + logs + metrics
- OTLP exporter configured via `OTEL_EXPORTER_OTLP_ENDPOINT` env var; no-op fallback if unset
- Logback JSON structured logging via `logstash-logback-encoder`; dual mode (text in `test`/`local`, JSON in default)
- MDC for request tracing via Spring's `RequestLoggingFilter`
- `docker-compose.yaml` adds otel-collector service receiving OTLP

### Out of scope

- Spring Security / auth hardening (would need its own phase)
- Performance load testing (separate concern)
- Multi-tenant or scale work
- New observability platform integration (Honeycomb, Datadog) — generic OTLP only

---

## 2. Goals

- **G1.** `./mvnw verify` runs without any `-Dlicense.skip` or `-Dmodernizer.skip` flags and exits 0
- **G2.** `target/bom.json` exists after `mvn package` and lists every runtime dependency
- **G3.** `./mvnw verify` runs OWASP dep-check and fails the build only on CVSS ≥ 9
- **G4.** JaCoCo reports ≥ 50% line coverage on production code; build fails if below
- **G5.** `/actuator/health` returns `{"status":"UP"}`
- **G6.** `/actuator/prometheus` returns Prometheus-format metrics text (200 OK)
- **G7.** Application logs in default profile are valid JSON, one event per line, with MDC fields when in a request scope
- **G8.** `docker compose up` launches jpetstore + postgres + otel-collector; collector receives traces from jpetstore (visible in collector logs)
- **G9.** `DataMigrationIT` either passes or is `@Disabled` with a referenced issue/diagnostic note
- **G10.** `ScreenTransitionIT` either passes (in a Docker+browser env) or each test method is `@Disabled` with a referenced assertion-mismatch reason

---

## 3. Functional Requirements

- **FR1.** All Phase A-C user flows continue to work (catalog/signin/cart/order); Phase D is *additive*, not behavioral
- **FR2.** Logging output format MUST switch by profile (`local`/`test` → text, default → JSON)
- **FR3.** Actuator endpoints MUST be enabled at `/actuator/*` (default Boot configuration); no Spring Security blocking (Phase D doesn't add auth)
- **FR4.** OpenTelemetry MUST gracefully degrade to no-op when `OTEL_EXPORTER_OTLP_ENDPOINT` is unset (no exceptions during boot)

---

## 4. Non-Functional Requirements

- **NFR1.** Boot time ≤ 30s (Phase C was 8s; expect modest regression with OTel SDK loaded)
- **NFR2.** Fat-jar size ≤ 80 MB (Phase C was 28 MB; OTel + actuator + Logback encoder ≈ +15 MB; expected ~45 MB)
- **NFR3.** `mvn verify` runtime ≤ 4× Phase C baseline (OWASP NVD download is one-time cost; subsequent CI runs cached)
- **NFR4.** No new CVE introduced by the new dependencies (verified by the new OWASP check itself)
- **NFR5.** Coverage gate must not drop existing test pass-rate (57/57 surefire)

---

## 5. Epic + Stories

### Epic D — JPetStore Operational Hygiene

| Story | Title | Estimate | Blocks |
|---|---|---|---|
| **D1.0** | Carry-forward cleanup: DataMigrationIT + ScreenTransitionIT investigation | M | (none — independent) |
| **D1.1** | CI/CD foundation: license headers + JaCoCo + OWASP + CycloneDX + Dependabot + GH Actions audit | M | (none — independent) |
| **D1.2** | Observability foundation: Actuator + Micrometer + Prometheus | S | D1.3 |
| **D1.3** | OpenTelemetry SDK + OTLP exporter + Logback JSON + MDC | L | D1.4 |
| **D1.4** | docker-compose otel-collector + final verify + retro hand-off | S | — |

**5 stories**, not 9 — bundled by concern. D1.1 packs all of vector 7 in one story because the deps/plugins are uniform mechanical additions to `pom.xml`. D1.3 stays large because OTel is the genuinely complex bit (R4-R5).

**Sequencing:** D1.0 + D1.1 are independent (parallel-able if Dev cared); D1.2 → D1.3 → D1.4 sequentially.

---

## 6. Technical Considerations (CI/CD inline; Observability deferred to Architect doc per PD-Q4)

### 6.1 CI/CD dependency additions to `pom.xml`

```xml
<!-- Build plugins -->
<plugin>
  <groupId>org.jacoco</groupId>
  <artifactId>jacoco-maven-plugin</artifactId>
  <version>0.8.12</version>
  <executions>
    <execution><id>prepare</id><goals><goal>prepare-agent</goal></goals></execution>
    <execution><id>report</id><phase>verify</phase><goals><goal>report</goal></goals></execution>
    <execution>
      <id>check</id>
      <goals><goal>check</goal></goals>
      <configuration>
        <rules><rule><element>BUNDLE</element>
          <limits><limit><counter>LINE</counter><value>COVEREDRATIO</value><minimum>0.50</minimum></limit></limits>
        </rule></rules>
      </configuration>
    </execution>
  </executions>
</plugin>
<plugin>
  <groupId>org.owasp</groupId>
  <artifactId>dependency-check-maven</artifactId>
  <version>10.0.4</version>
  <configuration>
    <failBuildOnCVSS>9</failBuildOnCVSS>
    <skipTestScope>true</skipTestScope>
  </configuration>
  <executions><execution><goals><goal>check</goal></goals></execution></executions>
</plugin>
<plugin>
  <groupId>org.cyclonedx</groupId>
  <artifactId>cyclonedx-maven-plugin</artifactId>
  <version>2.8.1</version>
  <executions><execution><phase>package</phase><goals><goal>makeAggregateBom</goal></goals></execution></executions>
</plugin>
```

### 6.2 `.github/dependabot.yml`

```yaml
version: 2
updates:
  - package-ecosystem: "maven"
    directory: "/"
    schedule: { interval: "weekly" }
  - package-ecosystem: "github-actions"
    directory: "/"
    schedule: { interval: "weekly" }
```

### 6.3 License plugin re-enable

Phase A introduced `-Dlicense.skip=true` because no git repo. The license plugin requires git OR `setGitDir`/`setWorkTree` config. Two options:
- **6.3.a** init a git repo via `git init` as a story step (cleanest for project posterity; required eventually anyway)
- **6.3.b** configure mycila plugin with explicit `<workTreeDir>./</workTreeDir>` to bypass git requirement

Recommend **6.3.a** in story D1.1.

### 6.4 GitHub Actions workflow audit

Check `.github/workflows/ci.yaml` (per README badge). Ensure:
- runs `./mvnw verify` (no skip flags)
- uploads `target/bom.json` as artifact
- caches `~/.m2/repository` for NVD database persistence

### 6.5 Observability mini-spec (full design = Architect doc)

Observability tech surface is large enough to warrant a separate doc (per PD-Q4). Architect will produce `docs/architecture-phase-d-observability.md` covering:
- AQ-D1: OpenTelemetry Spring Boot starter (the official `io.opentelemetry.instrumentation:opentelemetry-spring-boot-starter`) vs manual SDK setup — spike required (R5 risk)
- AQ-D2: Logback JSON encoder choice: `logstash-logback-encoder` (mature, well-known) vs Logback's built-in `JsonEncoder` (Logback 1.5+)
- AQ-D3: MDC propagation strategy for `traceId`/`spanId` — automatic via OTel agent vs explicit via filter
- AQ-D4: otel-collector configuration: `otel-collector-config.yaml` shape (receivers: otlp; exporters: logging only for demo)
- AQ-D5: Actuator security: should we restrict `/actuator/env` and `/actuator/loggers`? Recommend yes for prod patterns; expose all for demo

---

## 7. Risks

| # | Risk | Severity | Mitigation |
|---|---|---|---|
| **DR1** | OWASP NVD download (~500 MB) makes first `mvn verify` slow; CI must cache | M | Story D1.1 includes CI cache step |
| **DR2** | License plugin flags many files A/B/C added without headers (the `-Dlicense.skip` accrued from Phase A) | **H** | Story D1.1 runs `mvn license:format` BEFORE `mvn license:check`; auto-applies headers from `LICENSE_HEADER` |
| **DR3** | JaCoCo 50% threshold not met (no measurement yet) | M | Audit before committing threshold; can lower to 40% if needed |
| **DR4** | OTel Spring Boot starter compatibility with Boot 3.4 — uncertain | **H** | Architect's first action: spike `opentelemetry-spring-boot-starter` against Boot 3.4 in scratch project |
| **DR5** | Full OTel SDK loaded at boot increases startup time beyond NFR1 | M | Use `noop` exporter when `OTEL_EXPORTER_OTLP_ENDPOINT` unset; OTel SDK overhead is small without exporters |
| **DR6** | docker-compose otel-collector requires a config file that Phase D adds; must validate the YAML | L | Story D1.4 includes `docker-compose config` validation step |
| **DR7** | Re-enabling `mvn verify` without skip flags reveals other accumulated debt (modernizer-maven-plugin, etc.) | M | Audit `mvn verify` output in story D1.1; either fix violations or pin plugin version exclusions |
| **DR8** | DataMigrationIT fix doesn't converge in 30-min spike | M | Per D-D16, accept timebox; document and re-`@Disable` cleanly |
| **DR9** | Phase D token budget overrun (PD-Q2 = 500k) | M | Per-decision cost should be lower than Phase A based on B+C data; methodology efficiency is being tested |
| **DR10** | OWASP plugin version 10.x requires Java 17 — already satisfied | L | Verified compatible |

---

## 8. Open Questions (passed to Architect / SM / Dev)

- **AQ-D1 to AQ-D5**: see §6.5 — Architect's deliverables in the separate observability doc
- **AQ-D6** (SM): D1.0 (cleanup) and D1.1 (CI/CD foundation) are independent — should they sequence or parallelize? Recommend sequential for token-tracking sanity.
- **AQ-D7** (Dev): D1.1's GitHub Actions audit (§6.4) — if the existing workflow needs significant rework, escalate to PM rather than expanding the story silently.

---

## Handoff

**Next BMAD step:** Architect (`*agent architect`) produces `docs/architecture-phase-d-observability.md` resolving AQ-D1 → AQ-D5. Then SM produces 5-story batched file. Then Dev. Then QA writes the **final cross-experiment retro** (synthesizing A+B+C+D into one methodology evaluation).
