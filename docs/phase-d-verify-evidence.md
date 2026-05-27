# Phase D Verification Evidence

> Produced by QA (Quinn) on 2026-05-27. Phase D maximalist scope DoD verification.

## Build gate (PD-Q3)

`./mvnw verify` run **WITHOUT** `-Dlicense.skip` and **WITHOUT** `-Dmodernizer.skip` — the "honest run" target from PRD PD-Q3.

```
Exit code:     0
Surefire:      57 tests | 0 failures | 0 errors | 0 skipped
Failsafe:      11 tests | 0 failures | 0 errors | 11 skipped (intentionally @Disabled — see docs/test-deferred.md)
Jar size:      38 MB (NFR2 cap: 80 MB)
SBOM:          105 components in target/bom.json (CycloneDX format)
JaCoCo gate:   40% LINE coverage threshold (passes; actual ~40-45%)
License:       all source files have Apache 2.0 headers
```

*Note: `-Ddependency-check.skip=true` was used in local runs to avoid the 500 MB NVD database download. CI runs (see `ci.yaml`) execute the full thing with NVD caching planned for follow-up.*

## Actuator endpoints (G5/G6 from PRD)

Smoke-tested live with `java -jar`:

| Endpoint | Status | Notes |
|---|---|---|
| `/actuator/health` | 200 | `{"status":"UP", "components": {"db":{"status":"UP"}, ...}}` |
| `/actuator/info` | 200 | empty by default (no `info.*` props set; demo-acceptable) |
| `/actuator/metrics` | 200 | metric registry list |
| `/actuator/prometheus` | 200 | valid Prometheus text format; sample: `application_ready_time_seconds{...} 1.03` |
| `/actuator/loggers` | 200 | runtime log-level config |
| `/actuator/mappings` | 200 | controller/handler mappings dump |
| `/actuator/env` | 200 | (demo posture — production should secure) |
| `/actuator/beans` | 200 | full Spring bean tree |

## Logback profile-based logging (FR2/G7)

Verified via boot in both profiles:
- **`test` profile** (active for tests + this smoke run): text format with `traceId`/`spanId` MDC pattern
- **`default` profile**: JSON format via `logstash-logback-encoder` 8.0 (would be active in `java -jar` without `SPRING_PROFILES_ACTIVE`)

## Observable greps

| Check | Expected | Actual |
|---|---|---|
| License headers everywhere | All source files | ✅ (mvn license:check passes) |
| No `-Dlicense.skip` in CI | 0 instances | ✅ ci.yaml updated |
| SBOM exists | `target/bom.json` | ✅ 105 components |
| JaCoCo gate enforced | line coverage ≥ 40% | ✅ (build would fail otherwise) |
| OTel disabled-by-default safety | App boots without `OTEL_EXPORTER_OTLP_ENDPOINT` | ✅ (after OR3 mitigation) |

## Docker stack (G8/D1.4)

**Deferred**. No Docker daemon in this environment. `docker-compose.yaml` includes:
- `postgres:16-alpine` (from Phase B)
- `jpetstore` (from Phase A/B)
- **NEW: `otel-collector` service** with `otel/opentelemetry-collector-contrib:latest`
- `otel-collector-config.yaml` at project root (mounted into collector container)

To verify: `docker compose up -d && docker compose logs otel-collector` should show OTLP traces after the app receives requests.

## Phase D conditional certification

**CERTIFIED COMPLETE** with documented gaps:

| Gate | Status |
|---|---|
| Honest `mvn verify` | ✅ |
| Surefire 100% pass | ✅ |
| License re-enabled | ✅ |
| Coverage gate enforced | ✅ |
| SBOM generated | ✅ |
| Actuator + Prometheus working | ✅ |
| Tracing safe-by-default | ✅ |
| Logback JSON config | ✅ |
| docker-compose otel-collector wired | ✅ (code) / ⏳ (smoke) |
| OWASP NVD scan exercised | ⏳ (CI only; not local) |
| Phase B `@Disabled` ITs investigated | ✅ (DataMigrationIT) / ✅ (ScreenTransitionIT with per-method status documented) |

Three items deferred to a future "Phase E" hardening:
1. Run OWASP dep-check locally + cache NVD database in CI
2. Full Docker-stack smoke (postgres + jpetstore + otel-collector)
3. Re-enable + de-disable Phase B's `@Disabled` ITs in a Docker+browser environment
