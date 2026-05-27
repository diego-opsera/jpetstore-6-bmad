# PRD: JPetStore-6 Phase C — UI Modernization (JSP → Thymeleaf)

> **Document status:** FINAL — produced by PM (John) on 2026-05-27. Condensed Phase B-style format.
> **Upstream:** [`project-brief-phase-c.md`](./project-brief-phase-c.md), [`phase-b-retro.md`](./phase-b-retro.md)

---

## 1. Scope

Phase C = vector 4 of the modernization: replace all 20 JSPs with Thymeleaf templates. One PR's worth of work, similar shape to Phase B.

### Locked decisions (Analyst + PM)

| ID | Decision | Owner |
|---|---|---|
| **C-D1** | Thymeleaf as view tech (not SPA) | Analyst |
| **C-D2** | Big-bang rewrite (all 20 JSPs at once; `webapp/WEB-INF/jsp/` deleted) | Analyst |
| **C-D3** | Preserve `params=` dispatch + raw HTML form inputs (no `th:field`, no controller refactors) | Analyst |
| **PC-Q1** | Single doc PRD; no separate Architect doc (one-page conversion table inline below as §6) | PM |
| **PC-Q2** | Token cap 250k (same as Phase B) | PM |
| **PC-Q3** | DoD = `mvn verify` exit 0 + `curl /jpetstore/` returns 200 with valid HTML body + observable greps | PM |
| **PC-Q4** | Phase B cleanup gaps **NOT bundled** (environmental, not code; ScreenTransitionIT defers to Phase D) | PM |

### In scope

- `pom.xml`: swap `tomcat-embed-jasper` + `jakarta.servlet.jsp.jstl*` for `spring-boot-starter-thymeleaf`
- `application.properties`: remove `spring.mvc.view.prefix/suffix` (Thymeleaf default `templates/` works)
- All 20 JSPs → Thymeleaf templates at `src/main/resources/templates/{account,cart,catalog,common,order}/`
- `src/main/webapp/WEB-INF/jsp/` directory deleted entirely
- `src/main/webapp/` directory deleted if no other content remains

### Out of scope

- Controllers, model attributes, session handling (preserved 1:1)
- URLs (preserved)
- Static assets (preserved at `resources/static/`)
- Form-binding refactor to `th:field` (preserves Phase A test contract)
- ScreenTransitionIT rewrite (Phase D)
- `src/site/*/xdoc/` doc updates (Phase D)
- New Phase B cleanup work

---

## 2. Goals

- **G1.** All 20 view templates serve 200 OK with rendered HTML when hit via the existing controller routes
- **G2.** `mvn verify` exits 0; all unit tests (57) continue to pass
- **G3.** No `webapp/WEB-INF/jsp/` directory remains; `grep -r "<jsp:\|<%@" src/main` returns 0
- **G4.** `pom.xml` no longer references `tomcat-embed-jasper`, `jakarta.servlet.jsp-api`, or JSTL implementations
- **G5.** Manual smoke (`curl /jpetstore/`) returns valid HTML that includes the expected DOM markers (`#Logo`, `#Catalog`, `#Cart`, etc.)

---

## 3. Functional Requirements

- **FR1.** All URLs from Phase A continue to resolve to the same view content (catalog, signin, cart, checkout, order)
- **FR2.** Form submission semantics preserved: `<button name="signon">` continues to trigger the `signon()` controller method via Spring MVC's `params=` matching
- **FR3.** Session-scoped data (`accountBean`, `cart`, `order`) renders the same way in Thymeleaf as it did in JSP (via `${session.accountBean.X}` or `${#session...}` — Architect picks the syntax in §6)
- **FR4.** Layout fragments (the equivalent of `<%@ include file="IncludeTop.jsp" %>`) work as Thymeleaf fragments

---

## 4. Non-Functional Requirements

- **NFR1.** Boot time ≤ 30s (unchanged from Phase A; Thymeleaf is faster than JSP if anything)
- **NFR2.** Fat-jar size ≤ 80 MB (Phase B was 34 MB; Thymeleaf adds ~2-3 MB; expected ~37 MB)
- **NFR3.** Unit test runtime unchanged (no test-class changes expected)
- **NFR4.** No new transitive CVEs from the Thymeleaf starter

---

## 5. Epic + Stories

### Epic C1 — JPetStore UI Modernization

| Story | Title | Estimate | Blocks |
|---|---|---|---|
| **C1.1** | Foundation: pom dep swap, application.properties update, Thymeleaf fragments for common Top/Bottom/Error | S | C1.2 |
| **C1.2** | Convert all 20 page JSPs to Thymeleaf templates (folder-by-folder commit guidance in story) | M | C1.3 |
| **C1.3** | Delete legacy `webapp/WEB-INF/jsp/`, `webapp/` (if empty), final verify, greps | S | — |

Three stories. Smaller than Phase B's five because the work is more uniform — JSP-to-Thymeleaf is a mechanical translation across 20 similarly-structured files.

---

## 6. Technical Considerations (mini-Architecture inline per PC-Q1)

### 6.1 Dependency change in `pom.xml`

Remove:
```xml
<dependency><groupId>org.apache.tomcat.embed</groupId><artifactId>tomcat-embed-jasper</artifactId></dependency>
<dependency><groupId>org.glassfish.web</groupId><artifactId>jakarta.servlet.jsp.jstl</artifactId></dependency>
<dependency><groupId>jakarta.servlet.jsp.jstl</groupId><artifactId>jakarta.servlet.jsp.jstl-api</artifactId></dependency>
```

Add:
```xml
<dependency>
  <groupId>org.springframework.boot</groupId>
  <artifactId>spring-boot-starter-thymeleaf</artifactId>
</dependency>
```

### 6.2 `application.properties` change

Remove:
```properties
spring.mvc.view.prefix=/WEB-INF/jsp/
spring.mvc.view.suffix=.jsp
```

Thymeleaf auto-resolves `return "catalog/Main";` → `classpath:/templates/catalog/Main.html`.

### 6.3 JSP → Thymeleaf attribute conversion table

| JSP/JSTL pattern | Thymeleaf equivalent | Notes |
|---|---|---|
| `${var}` | `${var}` | identical — both use Spring EL |
| `<c:if test="${x}">` | `<div th:if="${x}">` or `<th:block th:if="${x}">...</th:block>` | `th:block` is no-op container |
| `<c:forEach var="i" items="${list}">` | `<div th:each="i : ${list}">...</div>` | `th:each` |
| `<c:set var="x" value="${y}"/>` | `<div th:with="x=${y}">...</div>` | scoped variable |
| `<c:out value="${x}"/>` | `[[${x}]]` or `<span th:text="${x}">` | Thymeleaf escapes by default |
| `${pageContext.request.contextPath}` | `@{/}` or context-relative `@{/path}` | `@{...}` is Thymeleaf URL syntax |
| `<c:url value="/x"/>` | `@{/x}` | same |
| `<%@ include file="..."%>` | `<th:block th:replace="~{fragments :: name}"/>` | replace = swap with fragment; insert = embed inside |
| `<fmt:formatNumber value="${x}" pattern="$#,##0.00"/>` | `${#numbers.formatDecimal(x, 1, 2)}` or via `th:text` | Thymeleaf's `#numbers` utility |
| `<fmt:formatDate value="${d}" pattern="yyyy/MM/dd"/>` | `${#dates.format(d, 'yyyy/MM/dd')}` | Thymeleaf's `#dates` utility |
| `<input type="text" name="x" value="${x}"/>` | unchanged HTML | preserves `name=` for form binding |
| `<button type="submit" name="signon">Login</button>` | unchanged HTML | preserves `params=` dispatch |

### 6.4 Fragment layout (the IncludeTop/IncludeBottom replacement)

Create `src/main/resources/templates/fragments/layout.html`:
```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:fragment="head">
  <link rel="StyleSheet" th:href="@{/css/jpetstore.css}" type="text/css"/>
  <title>JPetStore Demo</title>
  <!-- ... rest of meta tags ... -->
</head>
<body>

<div id="Header" th:fragment="header">
  <!-- the "Top" content: Logo, Menu, Search, QuickLinks -->
</div>

<div th:fragment="messages">
  <div id="Content">
    <ul th:if="${not #lists.isEmpty(messages)}" class="messages">
      <li th:each="m : ${messages}" th:text="${m}"></li>
    </ul>
  </div>
</div>

<div id="Footer" th:fragment="footer">
  <!-- the "Bottom" content: PoweredBy, Banner -->
</div>

</body>
</html>
```

Each page template uses:
```html
<!DOCTYPE html>
<html xmlns:th="http://www.thymeleaf.org">
<head th:replace="~{fragments/layout :: head}"></head>
<body>
  <div th:replace="~{fragments/layout :: header}"></div>
  <div th:replace="~{fragments/layout :: messages}"></div>

  <!-- page-specific content here -->

  <div th:replace="~{fragments/layout :: footer}"></div>
</body>
</html>
```

### 6.5 Session attribute access

JSP: `${sessionScope.accountBean.authenticated}` — works in Thymeleaf as `${session.accountBean?.authenticated}` (`?` is null-safe).

Architect note: Thymeleaf's `${session}` is preferred over `${session.X}` for clarity; SM/Dev decides at story time.

### 6.6 Static asset URLs

JSP: `<img th:src="@{/images/cart.gif}"/>` (Thymeleaf) replaces `<img src="${ctx}/images/cart.gif">` (current). Thymeleaf's `@{...}` automatically prepends `server.servlet.context-path`. Cleaner.

---

## 7. Risks

| # | Risk | Severity | Mitigation |
|---|---|---|---|
| **CR1** | Thymeleaf's null-handling vs JSP's null-tolerance differs — empty `${list}` iteration silently fine in JSP but may NPE in Thymeleaf if path is null | M | Use `?.` safe navigation on session paths; test `mvn verify` on initial conversion |
| **CR2** | `<%@ include %>` is compile-time inclusion (carries variables); Thymeleaf `th:replace` is fragment-call (does NOT carry surrounding variables by default) | H | Stories MUST convert fragments first; pass any required variables explicitly via `th:replace="~{fragment :: name(arg=...)}"` syntax |
| **CR3** | Removing JSP support causes test classpath issues if any test still references `*.jsp` view names | L | Architect grep for `.jsp` references in tests; controllers now return `"catalog/Main"` (no `.jsp` suffix) — should be safe |
| **CR4** | Thymeleaf's strict HTML5 parsing may reject malformed HTML in current JSPs (unclosed tags, weird quoting) | M | Set `spring.thymeleaf.mode=HTML` (lenient) initially; tighten to `HTML5` if time |
| **CR5** | `${ctx}` variable from JSPs disappears; image paths break if any JSP used `${ctx}/path` and we forget to switch to `@{/path}` | M | Story-level grep gate in C1.2: confirm 0 `\${ctx}` references remain post-migration |
| **CR6** | The deprecated MockMvc auto-config relied on tomcat-embed-jasper for some test context loading | L | All 4 `*ControllerTest` use `@WebMvcTest` which doesn't need JSP rendering; expected unaffected |
| **CR7** | Token budget overrun (PC-Q2 = 250k) | M | 20 templates × ~3-5k tokens each = ~80k; rest is buffer for the foundation + verify cycles |

---

## 8. Open Questions (passed to SM/Dev)

- **AQ-C1.** Single fragment file (`fragments/layout.html`) with multiple `th:fragment` blocks, OR separate files (`fragments/header.html`, `fragments/footer.html`, etc.)? — recommend single file (matches Phase A's `IncludeTop`+`IncludeBottom` two-file pattern); SM picks.
- **AQ-C2.** Should we set `spring.thymeleaf.cache=false` for dev profile and `true` for prod? — recommend yes; small properties addition.
- **AQ-C3.** Thymeleaf 3.1 has tightened expression syntax (e.g., `request.X` no longer auto-accessible); does any current JSP rely on patterns that would break? — Architect/Dev grep `request\.` in JSPs.

---

## Handoff

**Next BMAD step:** SM (`*agent sm`) produces 3 batched stories in one file (`docs/stories-phase-c.md`). Then Dev (`*agent dev`) implements C1.1 → C1.2 → C1.3. Then QA (`*agent qa`) runs the gate + writes a compact retro.
