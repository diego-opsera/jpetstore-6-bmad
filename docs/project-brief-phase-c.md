# Phase C Brief — JPetStore-6 UI Modernization

> **Document status:** FINAL — produced by Analyst (Mary) on 2026-05-27. Condensed format per Phase B retro hypothesis (single-decision-cluster phase ⇒ condensed methodology footprint).
> **Upstream:** [`project-brief.md`](./project-brief.md) §3 vector 4, [`phase-b-retro.md`](./phase-b-retro.md)
> **Phase B status:** complete. See [`docs/phase-b-retro.md`](./phase-b-retro.md).

## 1. Problem

Phase A modernized the runtime (Boot 3 + jakarta + Spring MVC) but **the view layer is still JSP**. Specifically:
- 20 JSPs under `src/main/webapp/WEB-INF/jsp/` with JSTL `<c:forEach>`, `<c:if>`, `${...}` expression language
- JSP is Boot's [explicitly "not recommended"](https://docs.spring.io/spring-boot/docs/current/reference/htmlsingle/#features.developing-web-applications.embedded-container) tech — requires `tomcat-embed-jasper` workarounds, no fat-jar JSP support in Jetty/Undertow, no hot-reload, awkward template caching
- JSP is a hiring/maintenance liability — most Spring devs in 2026 learned Thymeleaf, not JSP
- This blocks the project from being a credible "modern Spring Boot reference"

## 2. Solution (3 decisions locked)

| # | Decision | Rationale |
|---|---|---|
| **C-D1** | **Thymeleaf** as view tech (NOT SPA) | (1) Existing JSPs are 95% server-rendered HTML — Thymeleaf is a near-1:1 port; (2) Token-economy: SPA would be ~3× the work; (3) JSP→Thymeleaf is the canonical Boot path; (4) SPA is a different project — splits the codebase |
| **C-D2** | **Big-bang rewrite** (all 20 JSPs converted in one PR; webapp/WEB-INF/jsp/ deleted) | Maintaining JSP+Thymeleaf in parallel adds an artificial tax for 20 files. Architect's risk-eval will validate. |
| **C-D3** | **Preserve `params=` button dispatch + raw HTML form inputs** | Phase A's test contract (`By.name("signon").click()`) stays unchanged. Thymeleaf attributes only on dynamic bits; static HTML untouched. NO controller refactors. |

### What changes

- `pom.xml`: replace `tomcat-embed-jasper` + `jakarta.servlet.jsp.jstl` + `jakarta.servlet.jsp.jstl-api` with `spring-boot-starter-thymeleaf`
- `application.properties`: remove `spring.mvc.view.prefix/suffix` (Thymeleaf auto-resolves from `templates/`)
- All 20 JSPs → Thymeleaf templates under `src/main/resources/templates/` (same logical paths)
  - `<c:forEach var="x" items="${list}">` → `<th:block th:each="x : ${list}">`
  - `<c:if test="${cond}">` → `<th:block th:if="${cond}">`
  - `${pageContext.request.contextPath}` → `@{/path}` URL syntax
  - `<%@ include file="..." %>` → `<th:block th:replace="~{fragments :: name}"/>`
  - `<c:url value='/x'/>` → `@{/x}`
  - `<fmt:formatNumber>`, `<fmt:formatDate>` → Thymeleaf utility objects (`#numbers.formatDecimal`, `#dates.format`)
- `src/main/webapp/WEB-INF/jsp/` directory **deleted** entirely (C-D2 big-bang)
- `src/main/webapp/` directory likely **deletable too** (no remaining WAR-style content)

### What does NOT change

- Controllers, model attributes, session attributes, `params=` dispatch — all preserved
- URLs — identical
- CSS, images, static-asset paths
- All `<button name="X">` and `<input name="Y">` semantics — preserved 1:1

## 3. Risks

| # | Risk | Mitigation |
|---|---|---|
| **R1** | Thymeleaf's URL-rewriting (`@{...}`) for context-path differs subtly from JSP's `${pageContext.request.contextPath}` — image/css paths might break | Architect audits how URLs are constructed in current JSPs; tests will catch regressions |
| **R2** | JSP's `<%@ include %>` is *compile-time*; Thymeleaf's `th:replace` is *runtime fragment*. Variables in includes may need explicit passing | Convert `IncludeTop.jsp` and `IncludeBottom.jsp` to Thymeleaf fragments first; verify before bulk JSP migration |
| **R3** | Form inputs with dotted names (`account.firstName`) — JSP just emits as-is; Thymeleaf MIGHT try to interpret as `th:field` if mishandled | Use only `name="..."` attribute, never `th:field` — preserves Phase A's binding behavior |
| **R4** | The disabled `ScreenTransitionIT` from Phase A has assertions tied to JSP-era content; will continue to fail after Thymeleaf migration unless rewritten | Out of Phase C scope (was deferred to Phase D); flag for re-evaluation post-migration |
| **R5** | `tomcat-embed-jasper` removal may cascade dependency-tree changes | Standard mvn dependency:tree validation |
| **R6** | Phase C token budget overrun (Phase B was ~250k cap) | Same 250k cap; 20 file conversions ≈ 20× the per-JSP token cost in Phase A's Stripes rewrite |

## Handoff

**Next BMAD step:** PM (`*agent pm`) produces a condensed Phase C PRD (single doc, like Phase B). Outstanding for PM:
- **PC-Q1**: Single PRD or merge in a small Architect schema-conversion-style addendum?
- **PC-Q2**: Token budget cap (recommend 250k same as Phase B; the conversion is repetitive but mechanical)
- **PC-Q3**: Definition of Done (recommend: unit tests + `mvn verify` green + `curl /jpetstore/` returns 200 with valid HTML + observable greps)
- **PC-Q4**: Bundle Phase B cleanup gaps? (Mary's view: skip — Phase B's gaps are environmental, not code; ScreenTransitionIT rewrite belongs in Phase D)
