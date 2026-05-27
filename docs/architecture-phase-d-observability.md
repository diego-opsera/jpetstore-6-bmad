# Architecture: Phase D Observability — OpenTelemetry + Logback JSON

> **Document status:** FINAL — produced by Architect (Winston) on 2026-05-27. Scope: observability stack only (CI/CD inline in [`prd-phase-d.md`](./prd-phase-d.md) §6.1).
> **Resolves:** AQ-D1 through AQ-D5 from `prd-phase-d.md` §6.5.

## AQ-D1 (load-bearing) — OTel approach: **Micrometer Tracing bridge to OTel**, NOT standalone OTel Spring Boot starter

### Spike findings

Local M2 cache inspection (a lightweight spike — full mvn spike deferred to Dev):

- ✅ `io.micrometer:micrometer-tracing-bom:1.4.0` is already pulled by Boot 3.4 (managed transitively)
- ✅ `io.opentelemetry:opentelemetry-sdk-trace`, `opentelemetry-sdk-metrics`, `opentelemetry-sdk-logs`, `opentelemetry-sdk-extension-autoconfigure` all present in cache
- ✅ Logback 1.5.12 (Boot 3.4's default) supports built-in `JsonEncoder`

**Conclusion:** Boot 3.4's Actuator dependency includes Micrometer Tracing's OTel bridge. We just need to *enable* it; no manual SDK setup required.

### Why this beats `opentelemetry-spring-boot-starter`

| | Micrometer Tracing + OTel bridge (recommended) | Standalone OTel Spring Boot starter |
|---|---|---|
| Maintained by | Spring Boot team (canonical) | OpenTelemetry instrumentation project |
| Boot 3.4 compat | ✅ First-class, in BOM | ✅ Supported, but separate version mgmt |
| Sampling, propagation, MDC | Auto-configured by Boot | Configured by OTel starter |
| Manual SDK code needed | None | Some (depending on auto-config maturity) |
| Story complexity | Low | Medium |
| Future risk | Low — backed by Boot LTS | Medium — separate release cadence |

**Decision:** use **Micrometer Tracing bridge**. Per the "boring technology where possible" principle.

### Dependency set for D1.3

```xml
<!-- Already pulled by spring-boot-starter-actuator from D1.2; listing explicitly for clarity -->
<dependency>
  <groupId>io.micrometer</groupId>
  <artifactId>micrometer-tracing-bridge-otel</artifactId>
</dependency>

<!-- OTLP exporter -->
<dependency>
  <groupId>io.opentelemetry</groupId>
  <artifactId>opentelemetry-exporter-otlp</artifactId>
</dependency>

<!-- Logs export to OTel (optional but completes the "all three signals" picture) -->
<dependency>
  <groupId>io.opentelemetry.instrumentation</groupId>
  <artifactId>opentelemetry-logback-appender-1.0</artifactId>
</dependency>
```

The first two are version-managed by Boot's BOM; the third pins to a current version (~2.10.0 as of mid-2026).

### Configuration in `application.properties`

```properties
# Tracing
management.tracing.sampling.probability=1.0
management.otlp.tracing.endpoint=${OTEL_EXPORTER_OTLP_ENDPOINT:}
# Metrics export
management.otlp.metrics.export.enabled=${OTEL_METRICS_EXPORT_ENABLED:false}
management.otlp.metrics.export.url=${OTEL_EXPORTER_OTLP_ENDPOINT:}/v1/metrics
```

When `OTEL_EXPORTER_OTLP_ENDPOINT` is unset, exporters auto-degrade to no-op. DR5 mitigation lands here.

## AQ-D2 — Logback JSON encoder: `logstash-logback-encoder`

### Tradeoff

| | `logstash-logback-encoder` (recommended) | Logback 1.5 built-in `JsonEncoder` |
|---|---|---|
| Maintained | Yes, mature (>10 years) | Yes, Logback team |
| Field flexibility | Excellent (`<pattern>`, `<providers>`, custom JSON shape) | Basic |
| MDC field inclusion | One-line config | Built-in but less flexible |
| Trace-context fields (`traceId`, `spanId`) | Automatic via providers | Manual via MDC patterns |
| Boot 3.4 compat | ✅ | ✅ |

D-D12 already locked `logstash-logback-encoder`. Confirmed appropriate.

### `pom.xml` dep

```xml
<dependency>
  <groupId>net.logstash.logback</groupId>
  <artifactId>logstash-logback-encoder</artifactId>
  <version>8.0</version>
</dependency>
```

## AQ-D3 — MDC propagation: **automatic via Micrometer Tracing**

Micrometer Tracing automatically populates MDC with `traceId` and `spanId` when a trace is active. No custom filter required. Spring's `RequestLoggingFilter` (mentioned in PRD D-D13) is *optional* — only needed for verbose request/response logging, not for trace-context propagation.

**Recommendation:** drop the explicit `RequestLoggingFilter` from D1.3 scope. Trace context flows automatically.

## AQ-D4 — `logback-spring.xml` shape

Place at `src/main/resources/logback-spring.xml`. Spring Boot picks it up automatically and exposes the `springProfile` selector.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<configuration>
  <include resource="org/springframework/boot/logging/logback/defaults.xml"/>

  <!-- Text appender for local/test profiles -->
  <springProfile name="test | local | !default">
    <appender name="CONSOLE_TEXT" class="ch.qos.logback.core.ConsoleAppender">
      <encoder>
        <pattern>%d{HH:mm:ss.SSS} %-5level [%thread] %X{traceId:-} %X{spanId:-} %logger{36} - %msg%n</pattern>
      </encoder>
    </appender>
    <root level="INFO">
      <appender-ref ref="CONSOLE_TEXT"/>
    </root>
  </springProfile>

  <!-- JSON appender for default (runtime) profile -->
  <springProfile name="default">
    <appender name="CONSOLE_JSON" class="ch.qos.logback.core.ConsoleAppender">
      <encoder class="net.logstash.logback.encoder.LogstashEncoder">
        <includeMdcKeyName>traceId</includeMdcKeyName>
        <includeMdcKeyName>spanId</includeMdcKeyName>
        <customFields>{"service":"jpetstore"}</customFields>
      </encoder>
    </appender>
    <root level="INFO">
      <appender-ref ref="CONSOLE_JSON"/>
    </root>
  </springProfile>
</configuration>
```

**Note:** the `springProfile` selector "test | local | !default" is the canonical Boot syntax for "anything except the default profile."

## AQ-D5 — `otel-collector-config.yaml` shape

Place at `./otel-collector-config.yaml` (project root, mounted into the container).

```yaml
receivers:
  otlp:
    protocols:
      grpc:
        endpoint: 0.0.0.0:4317
      http:
        endpoint: 0.0.0.0:4318

processors:
  batch:
    timeout: 5s

exporters:
  debug:
    verbosity: detailed

service:
  pipelines:
    traces:
      receivers: [otlp]
      processors: [batch]
      exporters: [debug]
    metrics:
      receivers: [otlp]
      processors: [batch]
      exporters: [debug]
    logs:
      receivers: [otlp]
      processors: [batch]
      exporters: [debug]
```

**For a demo, `debug` exporter** dumps to collector stdout. Operators can swap exporters (`otlphttp`, `prometheus`, `loki`, `jaeger`, etc.) without touching the app.

## AQ-D6 — Actuator endpoint security (bonus, not in original PRD list)

| Endpoint | Exposure for demo | Production guidance |
|---|---|---|
| `/actuator/health` | public | public (often used by load balancers) |
| `/actuator/info` | public | public |
| `/actuator/metrics` | public | restrict to scraping service |
| `/actuator/prometheus` | public | restrict to scraping service |
| `/actuator/env` | public | **restrict** — leaks config |
| `/actuator/loggers` | public | **restrict** — allows runtime log-level changes |
| `/actuator/mappings`, `beans` | public | restrict — debug-only |

For Phase D's demo posture, **expose all**. Document the production restriction recommendation in `application.properties` comments.

```properties
management.endpoints.web.exposure.include=*
management.endpoint.health.show-details=always
# Production: change to: include=health,info,metrics,prometheus
# Production: secure /env, /loggers, /mappings, /beans behind Spring Security
```

## docker-compose addition (D1.4)

```yaml
services:
  # ... existing postgres, jpetstore services ...

  otel-collector:
    image: otel/opentelemetry-collector-contrib:latest
    container_name: jpetstore-otel-collector
    command: ["--config=/etc/otel-collector-config.yaml"]
    volumes:
      - ./otel-collector-config.yaml:/etc/otel-collector-config.yaml:ro
    ports:
      - "4317:4317"   # OTLP gRPC
      - "4318:4318"   # OTLP HTTP

  jpetstore:
    # ... existing ...
    environment:
      # ... existing ...
      OTEL_EXPORTER_OTLP_ENDPOINT: http://otel-collector:4317
    depends_on:
      postgres:
        condition: service_healthy
      otel-collector:
        condition: service_started
```

## Risk register (observability-specific, supplements PRD §7)

| # | Risk | Severity | Mitigation |
|---|---|---|---|
| **OR1** | Micrometer Tracing requires `spring-boot-starter-actuator` to be on classpath | Low | D1.2 (Actuator) is sequenced before D1.3 (OTel) — already ordered correctly |
| **OR2** | Default `management.tracing.sampling.probability=1.0` may overwhelm collector in load | Low | Acceptable for demo; document for production downgrade |
| **OR3** | OTLP exporter falls back to logging if endpoint unreachable, which can spam logs | Medium | Confirm Boot's auto-degradation behavior; set explicit `management.otlp.tracing.export.enabled=false` if no endpoint |
| **OR4** | `logstash-logback-encoder` version skew with Boot's Logback | Low | Version 8.0 is current; tied to Logback 1.4-1.5 |
| **OR5** | Profile-based logging means tests run with text encoder — verify surefire output is still readable | Low | Acceptable; test profile uses text |
| **OR6** | Adding actuator endpoints with no security exposes `/actuator/env` | Medium | Documented in AQ-D6; demo-acceptable; production-doc'd |
| **OR7** | The `springProfile` "test | local | !default" syntax has had bugs in older Logback versions | Low | Logback 1.5+ supports this syntax cleanly |

## Implementation order (refines stories D1.2 → D1.3 → D1.4)

1. **D1.2:** Add `spring-boot-starter-actuator` + `micrometer-registry-prometheus`. Confirm `/actuator/prometheus` returns 200.
2. **D1.3 (sub-A):** Add `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp` deps. App should still boot (degrades to no-op).
3. **D1.3 (sub-B):** Add `logstash-logback-encoder` + create `logback-spring.xml`. Verify both profiles (`test` → text, default → JSON).
4. **D1.3 (sub-C):** Add `opentelemetry-logback-appender-1.0` (optional; logs-as-spans).
5. **D1.4:** Add otel-collector to compose; smoke test that traces appear in collector logs.

## Total architecture surface for Phase D Observability

- **5 new pom deps** (actuator, prometheus, tracing-bridge, otlp exporter, logback encoder)
- **2 new config files** (`logback-spring.xml`, `otel-collector-config.yaml`)
- **~10 lines added to `application.properties`**
- **~15 lines added to `docker-compose.yaml`**
- **Zero Java code changes** — observability is entirely declarative

Phase A had ~22 mapped controller handlers + 19 JSP rewrites. Phase D's observability surface is **2 config files + 5 deps**. Modernization compounds: each phase's deliverable is smaller in code surface despite being more operationally valuable.

## Handoff

**Next BMAD step:** SM produces 5-story batched file `docs/stories-phase-d.md`. Dev implements D1.0 → D1.1 → D1.2 → D1.3 → D1.4. QA writes the final cross-experiment retro.
