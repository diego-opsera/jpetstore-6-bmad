# Architecture: JPetStore-6 Phase A — Foundation Modernization

> **Document status:** FINAL — produced by the Architect (Winston) on 2026-05-27 as the handoff artifact to the SM phase of the BMAD-METHOD workflow. Accepted by user as-drafted (option 2 of post-draft refinement choices).
> **Template:** `brownfield-architecture-tmpl` (BMAD)
> **Upstream:** [`docs/prd-phase-a.md`](./prd-phase-a.md), [`docs/project-brief.md`](./project-brief.md)
> **Scope:** Phase A only — Foundation slice (vectors 1, 2, 3, 6).

---

## 1. Story A1.1 Audit — Findings

This section is the deliverable of PRD story A1.1 (Baseline measurement & dependency audit). All downstream stories (A1.2–A1.8) are sized against these numbers.

### 1.1 ActionBean inventory (catalog for story A1.3)

| ActionBean | Lines | @SessionScope | @SpringBean count | Event handlers (methods returning `Resolution`) |
|---|---|:-:|:-:|---|
| `AbstractActionBean` | 52 | — | 0 | (base class; holds `ActionBeanContext` + `setMessage` helper) |
| `CatalogActionBean` | 219 | ✅ | 1 | `viewMain` *(@DefaultHandler)*, `viewCategory`, `viewProduct`, `viewItem`, `searchProducts`, `clear` |
| `AccountActionBean` | ~190 | ✅ | 2 | `signonForm` *(@DefaultHandler)*, `signon`, `signoff`, `newAccountForm`, `newAccount`, `editAccountForm`, `editAccount` |
| `CartActionBean` | ~150 | ✅ | 1 | `addItemToCart`, `removeItemFromCart`, `updateCartQuantities`, `viewCart`, `checkOut` |
| `OrderActionBean` | ~180 | ✅ | 1 | `listOrders`, `newOrderForm`, `newOrder`, `viewOrder` |

**Totals:** 4 functional ActionBeans + 1 base. **~22 event handlers** to translate to Spring MVC controller methods.

Stripes-specific annotations in use: `@SessionScope`, `@DefaultHandler`, `@Validate(required, on={...})`, `@SpringBean`. No `@HandlesEvent` explicit annotations — events are conventionally named methods returning `Resolution`.

### 1.2 Stripes JSP-tag prevalence (resolves brief §2 R2)

- **20 JSPs** total under `src/main/webapp/WEB-INF/jsp/`
- **19 JSPs** use `<stripes:*>` tags (95% of view tier)
- **~127 individual tag usages**, distribution:

| Tag | Count |
|---|---|
| `<stripes:link>` | 40 |
| `<stripes:text>` | 36 |
| `<stripes:param>` | 25 |
| `<stripes:submit>` | 7 |
| `<stripes:form>` | 7 |
| `<stripes:select>` | 3 |
| `<stripes:options>` | 3 |
| `<stripes:checkbox>` | 3 |
| `<stripes:messages>` | 2 |
| `<stripes:password>` | 1 |

**Verdict on R2 severity:** **High**. Stripes taglibs are pervasive (95% of JSPs). This is not a "few isolated tags to fix" — it's a systematic view-tier rewrite. Story A1.3 scope is firmly larger than A1.2.

### 1.3 `javax.servlet` usage

4 files reference the old namespace:
- `src/main/webapp/WEB-INF/web.xml` — `javax.servlet.jsp.jstl.fmt.localizationContext` context-param
- `src/main/java/.../actions/CartActionBean.java`
- `src/main/java/.../actions/OrderActionBean.java`
- `src/main/java/.../actions/AccountActionBean.java`

The blast radius for the import rewrite is small in Java land. The big lift is in the framework dep + the JSP taglib namespaces.

### 1.4 Current Spring/web configuration inventory (input to AQ6)

- **`web.xml`** (~50 lines): defines `ContextLoaderListener`, `StripesFilter` (action package = `org.mybatis.jpetstore.web`, Spring integration via `Extension.Packages`), `StripesDispatcher` servlet mapped to `*.action`
- **`applicationContext.xml`** (~50 lines): `jdbc:embedded-database` (HSQLDB), `DataSourceTransactionManager`, `<context:component-scan base-package="org.mybatis.jpetstore.service" />`, `<tx:annotation-driven />`, `SqlSessionFactoryBean`, `<mybatis:scan base-package="org.mybatis.jpetstore.mapper" />`
- **`beans.xml`**: empty CDI marker (`bean-discovery-mode="all"`) — can be **deleted**
- **`StripesResources.properties`**: file exists, header-only, **no actual translations** — can be **deleted**

### 1.5 Test coverage of user flows (resolves A1 — "tests = behavioral spec")

`src/test/java/org/mybatis/jpetstore/ScreenTransitionIT.java` contains **10 integration tests** covering:

| Test | User flow covered |
|---|---|
| `testOrder` | Full order: home → enter → signin → search → select → cart → checkout → ship → confirm → submit → view orders → sign out |
| `testUpdateProfile` | Signin → My Account → edit profile |
| `testRegistrationUser` | Register new user → re-signin with new credentials |
| `testSelectItems` | Catalog navigation: top → category → product → item → back |
| `testViewCart` | Anonymous cart view |
| `testViewHelp` | Help page access |
| `testSidebarContentOnTopPage` | All 5 category sidebar links |
| `testQuickLinks` | All 5 quicklink categories |
| `testMainImageContentOnTopPage` | Image-map clickable areas |
| `testLogoContent` | Logo navigation |

Plus unit tests: 7 mapper tests, 3 service tests, 4 ActionBean tests, 2 domain tests = **16 unit tests**.

**Verdict on A1 (tests = behavioral spec):** **adequate coverage of golden paths**. Gaps: no negative-path tests (invalid login, expired session, empty cart checkout, ESI behavior). For Phase A, the existing tests are sufficient as a regression net; if Phase B/C introduces new behaviors, that PRD adds tests.

**Critical caveat for test migration:**
- `ScreenTransitionIT.baseUrl = "http://localhost:8080/jpetstore"` — requires the context path `/jpetstore`. Boot defaults to `/`. **Architecture decision: preserve context path via `server.servlet.context-path=/jpetstore`** in `application.properties` so tests pass unchanged.
- The 4 ActionBean unit tests (e.g., `CatalogActionBeanTest`) test ActionBean methods directly with mocked `ActionBeanContext`. **These will be rewritten as Controller tests using `MockMvc`.** This adds non-trivial work to story A1.3 — flagged in §6.4.

### 1.6 Dependency / CVE notes (story A1.1 deliverable)

I do not run live CVE scans in this environment. Notable known-risk dependencies that the Phase A migration deprecates:

| Dependency | Version | Notes |
|---|---|---|
| `net.sourceforge.stripes:stripes` | 1.6.0 (2015) | Unmaintained for ~10 years. No CVEs of record but no security updates either. **Removed in A1.3.** |
| `org.springframework:spring-web` | 5.3.39 | Several historical CVEs in 5.x line; staying on 5.3 indefinitely is unsafe. **Upgraded to 6.x in A1.2.** |
| `taglibs-standard-spec/impl` | 1.2.5 | Old JSTL 1.2; jakarta variants exist. **Upgraded in A1.2.** |
| `jakarta.servlet-api` (despite name) | 4.0.4 | This is the *javax-namespace* version (Java EE 8). **Upgraded to ≥ 6.0 in A1.2.** |
| `htmlunit3-driver` | 4.43.0 | Test scope only; current. No action. |

**Recommendation:** add `mvn dependency-check:check` (OWASP) or equivalent to CI in Phase D; Phase A scope is "deprecate the worst offenders," not "run a full audit pass."

### 1.7 `mvn verify` baseline runtime

**Not measured by Architect.** Running `./mvnw verify` from this environment would download dependencies and run Selenide tests against a launched server — long-running and potentially flaky. **Dev pre-flight task:** before story A1.2 begins, Dev runs `./mvnw verify` once, records the wall-clock time, and pins it as the NFR4 baseline (≤ 2× this number post-migration).

---

## 2. Target Architecture (post Phase A)

### 2.1 High-level component map

```
┌─────────────────────────────────────────────────────────┐
│  Browser / Selenide                                     │
└─────────────────┬───────────────────────────────────────┘
                  │ HTTP
┌─────────────────▼───────────────────────────────────────┐
│  Embedded Tomcat (Boot 3.x)                             │
│   server.servlet.context-path = /jpetstore              │
├─────────────────────────────────────────────────────────┤
│  Spring MVC 6 — DispatcherServlet (auto-configured)     │
│   ├── CatalogController                                 │
│   ├── AccountController       @SessionAttributes("account")
│   ├── CartController          @SessionAttributes("cart")
│   ├── OrderController                                   │
│   └── Static resources from classpath:/static/          │
├─────────────────────────────────────────────────────────┤
│  JSP view resolution (InternalResourceViewResolver)     │
│   prefix=/WEB-INF/jsp/  suffix=.jsp                     │
├─────────────────────────────────────────────────────────┤
│  Service layer (unchanged)                              │
│   ├── AccountService  @Service @Transactional           │
│   ├── CatalogService                                    │
│   └── OrderService                                      │
├─────────────────────────────────────────────────────────┤
│  MyBatis 3.5 + mybatis-spring-boot-starter              │
│   @MapperScan("org.mybatis.jpetstore.mapper")           │
├─────────────────────────────────────────────────────────┤
│  HSQLDB (embedded, Boot auto-configured DataSource)     │
│   Schema/data SQL run via SqlInitializer                │
└─────────────────────────────────────────────────────────┘
```

### 2.2 Package layout (after Phase A)

```
org.mybatis.jpetstore
├── JPetStoreApplication.java          [NEW — @SpringBootApplication entry point]
├── config/
│   ├── WebMvcConfig.java              [NEW — JSP resolver, content negotiation]
│   ├── DataSourceConfig.java          [NEW — replaces applicationContext.xml]
│   └── MyBatisConfig.java             [NEW — typeAliases, SqlSessionFactory tuning]
├── domain/                            [UNCHANGED]
├── mapper/                            [UNCHANGED]
├── service/                           [UNCHANGED — already @Service / @Transactional]
└── web/
    └── controller/                    [NEW — replaces web/actions/*]
        ├── CatalogController.java
        ├── AccountController.java
        ├── CartController.java
        └── OrderController.java
```

**Deletions:**
- `org.mybatis.jpetstore.web.actions.*` (all 5 classes)
- `src/main/webapp/WEB-INF/web.xml`
- `src/main/webapp/WEB-INF/applicationContext.xml`
- `src/main/webapp/WEB-INF/beans.xml`
- `src/main/resources/StripesResources.properties` (header-only, no content)
- All cargo-maven plugin profiles in `pom.xml`

### 2.3 Build & runtime topology

- **Build:** `./mvnw clean package` → `target/jpetstore.jar` (fat-jar via `spring-boot-maven-plugin`)
- **Run locally:** `java -jar target/jpetstore.jar` → reachable at `http://localhost:8080/jpetstore`
- **Container:** Multi-stage Dockerfile, runtime image FROM `eclipse-temurin:17-jre`, runs `java -jar` directly. Total image ≤ 400 MB target (NFR3).

---

## 3. Migration Design — Resolving AQ1–AQ6

### 3.1 AQ1 — Controller mapping strategy

**Decision: 1:1 ActionBean → Controller.** Five ActionBeans collapse to four `@Controller` classes (drop `AbstractActionBean` — there is no controller infrastructure to inherit; the `setMessage` helper becomes a `Model.addAttribute("message", ...)` call inline).

| Old ActionBean | New Controller | Class-level mapping |
|---|---|---|
| `CatalogActionBean` | `CatalogController` | `@RequestMapping("/catalog")` |
| `AccountActionBean` | `AccountController` | `@RequestMapping("/account")` |
| `CartActionBean` | `CartController` | `@RequestMapping("/cart")` |
| `OrderActionBean` | `OrderController` | `@RequestMapping("/order")` |

**Rationale:** Preserves the conceptual map of the existing codebase (anyone who knew where `CatalogActionBean.viewCategory()` lived can find `CatalogController.viewCategory()`). Doesn't require any consolidation discussion. Drop `AbstractActionBean` because the inheritance was Stripes-driven plumbing, not domain logic.

### 3.2 AQ1.5 — URL strategy & button-name dispatch

This is the trickiest decision in the entire migration. The Selenide tests rely on Stripes' "button name → method dispatch" pattern: `<button name="signon">` submits a form, and Stripes routes to the `signon()` method based on which button was clicked.

**Decision: use Spring MVC's `params` matching condition.**

```java
@PostMapping(value = "/account", params = "signon")
public String signon(@RequestParam String username, @RequestParam String password, ...) { ... }

@PostMapping(value = "/account", params = "newAccount")
public String newAccount(@ModelAttribute AccountForm form, ...) { ... }
```

Spring routes the same `POST /account` to different methods based on which `name="..."` button was clicked (the button's name appears as a request parameter when submitted).

**Why this approach:**
- ✅ **JSPs barely change.** Each form keeps its single `action` attribute (the URL); button `name` attributes are preserved verbatim. Selenide tests pass unchanged.
- ✅ **Cleanly maps to existing event-method pattern.** Each event handler becomes a method annotated with `params="<eventName>"`.
- ✅ **No custom `HandlerMapping`** or weird filter.
- ⚠️ **Idiomatic only-ish.** Spring devs more commonly use distinct URLs per action; the `params` approach is fully supported but slightly out of fashion. Acceptable trade-off given test-contract preservation goal.

**For pure GET-style read methods** (e.g., `viewCategory`, `viewProduct`), use path variables: `@GetMapping("/catalog/category/{categoryId}")`.

### 3.3 AQ2 — Form binding & validation

Mixed approach by complexity:

| Pattern | Use for | Example |
|---|---|---|
| `@RequestParam String username, String password` | Simple inputs (login, search) | `signon()`, `searchProducts()` |
| `@ModelAttribute("account") Account account, BindingResult br` | Complex forms with multiple fields | `newAccount()`, `editAccount()` |
| `@SessionAttributes` on controller class + `@ModelAttribute` method | Session-persisted form objects (Account, Cart) | `AccountController`, `CartController` |

**Stripes' `@Validate(required=true, on={...})` mapping:**
Replace with **Jakarta Bean Validation 3.0** (`jakarta.validation.constraints.*`) annotations on a form DTO **or** on the `Account` domain itself. Spring's `@Valid` + `BindingResult` triggers validation.

```java
// Old (Stripes on Account fields):
@Validate(required = true, on = { "signon", "newAccount", "editAccount" })
private String username;

// New (Bean Validation on form DTO, group-based for "on"):
@NotBlank(groups = {Signon.class, NewAccount.class, EditAccount.class})
private String username;
```

Validation groups (`Signon.class` etc.) reproduce Stripes' `on={...}` semantics. Acceptable but adds boilerplate; SM may choose to skip groups and just trust per-method `@Validated(...)` declarations.

### 3.4 AQ3 — Interceptors / filters

The current `web.xml` has **only** Stripes-specific filters (StripesFilter, StripesDispatcher) + Spring's `ContextLoaderListener`. No custom auth, no custom logging, no audit filter.

**Decision: no custom Spring MVC interceptors in Phase A.** Boot's default DispatcherServlet replaces StripesDispatcher; Spring's auto-config replaces ContextLoaderListener. The `web.xml` is deleted in story A1.4 (Boot introduction).

Authentication (signin tracking) currently lives in `AccountActionBean`'s session state — replicated in `AccountController` via `@SessionAttributes("account")`. **Not a security upgrade** — Phase A preserves behavior, full stop. Hardening auth is post-Phase-D work if ever.

### 3.5 AQ4 — Session / cart storage

**Decision: Spring MVC `@SessionAttributes` + HTTP session.**

```java
@Controller
@RequestMapping("/cart")
@SessionAttributes("cart")
public class CartController {
  @ModelAttribute("cart")
  public Cart cart() { return new Cart(); }
  ...
}
```

This replicates Stripes' `@SessionScope` for the ActionBean (which stored the whole bean — including the `Cart` field — in session).

**Why:** keeps the implementation simple and behaviorally identical. Spring Session + Redis is wildly out of scope for Phase A (it's a Phase D / production-shape decision).

**Cart object scope:** Each user gets their own `Cart` in their HTTP session. Concurrent users → concurrent sessions. Same as today.

### 3.6 AQ5 — Static resources

**Decision: move webapp static dirs to `src/main/resources/static/`.**

```
src/main/webapp/css/   → src/main/resources/static/css/
src/main/webapp/images/ → src/main/resources/static/images/
```

Boot serves `/static/**` automatically. JSP references like `<img src="<c:url value='/images/foo.gif'/>" />` continue to work because the URL path doesn't change — only the file location on disk.

**JSPs stay** at `src/main/webapp/WEB-INF/jsp/` (Boot's JSP support requires this WAR-like layout). This is the only reason `src/main/webapp/` survives Phase A.

### 3.7 AQ6 — Configuration migration

Replace XML configs with Java config + `application.properties`:

**`src/main/resources/application.properties`:**
```properties
server.port=8080
server.servlet.context-path=/jpetstore   # CRITICAL — preserves ScreenTransitionIT.baseUrl

spring.mvc.view.prefix=/WEB-INF/jsp/
spring.mvc.view.suffix=.jsp

# MyBatis (mybatis-spring-boot-starter auto-configures most of this)
mybatis.type-aliases-package=org.mybatis.jpetstore.domain

# DataSource — Boot's auto-config will detect HSQLDB on classpath
spring.datasource.url=jdbc:hsqldb:mem:jpetstore
spring.datasource.username=sa
spring.datasource.password=

# Schema initialization (replaces jdbc:embedded-database)
spring.sql.init.mode=always
spring.sql.init.schema-locations=classpath:database/jpetstore-hsqldb-schema.sql
spring.sql.init.data-locations=classpath:database/jpetstore-hsqldb-dataload.sql

spring.application.name=jpetstore
```

**Java config classes replace `applicationContext.xml`:**
- `DataSourceConfig` becomes mostly unnecessary — Boot handles it. Optional: `@Bean PlatformTransactionManager` if non-default needed (it isn't).
- `MyBatisConfig` becomes a no-op — `mybatis-spring-boot-starter` auto-configures `SqlSessionFactory` + `MapperScanner`.
- **Add `@MapperScan("org.mybatis.jpetstore.mapper")`** on `JPetStoreApplication`.

**`@SpringBootApplication` does:**
- Component scan from `org.mybatis.jpetstore` (catches `@Service` in `service/`)
- Auto-config for Spring MVC, JSP, MyBatis, HSQLDB, transactions

**Net result:** ~120 lines of XML config replaced by ~15 lines of `application.properties` + 1 `@SpringBootApplication` class.

---

## 4. ActionBean → Controller mapping table (complete)

Story A1.3's implementation reference. All ~22 event handlers mapped:

### CatalogController

| Old method | New mapping | Notes |
|---|---|---|
| `viewMain()` @DefaultHandler | `GET /catalog` (or `GET /`) | Returns `forward:/WEB-INF/jsp/catalog/Main.jsp` |
| `viewCategory()` | `GET /catalog/category/{categoryId}` | Path var replaces `?categoryId=` |
| `viewProduct()` | `GET /catalog/product/{productId}` | |
| `viewItem()` | `GET /catalog/item/{itemId}` | |
| `searchProducts()` | `POST /catalog`, `params="searchProducts"` | Preserves `<button name="searchProducts">` |
| `clear()` | (private helper, not a route) | Inline into other methods if still needed |

### AccountController @SessionAttributes("account")

| Old method | New mapping | Notes |
|---|---|---|
| `signonForm()` @DefaultHandler | `GET /account/signon` | |
| `signon()` | `POST /account`, `params="signon"` | Preserves test: `By.name("signon").click()` |
| `signoff()` | `POST /account/signoff` (or GET, since it's link-driven) | |
| `newAccountForm()` | `GET /account/new` | |
| `newAccount()` | `POST /account`, `params="newAccount"` | |
| `editAccountForm()` | `GET /account/edit` | |
| `editAccount()` | `POST /account`, `params="editAccount"` | |

### CartController @SessionAttributes("cart")

| Old method | New mapping | Notes |
|---|---|---|
| `viewCart()` | `GET /cart` | |
| `addItemToCart()` | `POST /cart/add` (or `params="addItemToCart"`) | |
| `removeItemFromCart()` | `POST /cart`, `params="removeItemFromCart"` | |
| `updateCartQuantities()` | `POST /cart`, `params="updateCartQuantities"` | Preserves `By.name("updateCartQuantities")` |
| `checkOut()` | `POST /cart/checkout` | |

### OrderController @SessionAttributes("order")

| Old method | New mapping | Notes |
|---|---|---|
| `listOrders()` | `GET /order/list` | |
| `newOrderForm()` | `GET /order/new` | |
| `newOrder()` | `POST /order`, `params="newOrder"` | Preserves `By.name("newOrder")` — used multiple times in tests |
| `viewOrder()` | `GET /order/{orderId}` | |

**Open SM/Dev question:** the `params=` approach is consistent for buttons-on-forms. For *links* (e.g., `<stripes:link>` generating something like `/account.action?signoff=`), the natural Spring equivalent is a distinct path (`GET /account/signoff`). SM decides whether to drive every action via `params` (uniform but odd for GETs) or use paths-for-links and params-for-buttons (mixed but idiomatic). **Recommend the mixed approach** as shown above.

---

## 5. Story-by-story implementation guidance

The PRD defined stories A1.1–A1.8. The audit above completes A1.1. The remaining stories are detailed below for SM consumption.

### A1.2 — Jakarta namespace migration

**Architect-recommended atomic commits within this story:**

1. **`pom.xml` dependency bump** (single commit): bump `spring-web` 5.3.39 → 6.2.18; replace `jakarta.servlet-api:4.0.4` with `:6.0.0`; replace `jakarta.servlet.jsp-api:2.3.6` with `:3.1.1`; replace `taglibs-standard-*:1.2.5` with jakarta variants (`org.glassfish.web:jakarta.servlet.jsp.jstl:3.0.1`).
2. **Java import rewrite** (single commit, automated): replace `import javax.servlet.` → `import jakarta.servlet.` across the 3 ActionBean files.
3. **JSP taglib URI updates** (single commit): in every JSP, update `<%@ taglib uri="http://java.sun.com/jsp/jstl/core" %>` → `<%@ taglib uri="jakarta.tags.core" %>` (and similar for `fmt`).
4. **`web.xml` namespace bump**: change `javax.servlet.jsp.jstl.fmt.localizationContext` → `jakarta.servlet.jsp.jstl.fmt.localizationContext`.

**Story DoD:** `./mvnw clean compile` succeeds; `./mvnw verify` still passes under existing `-P tomcat9` profile (i.e., the app still works as a WAR, just on jakarta).

**Risk:** Stripes 1.6 likely doesn't support jakarta servlet 6 — this commit may break the build. **TA8 invariant exception:** if Stripes blocks jakarta upgrade, A1.2 and A1.3 must be combined into one story. SM decides.

### A1.3 — Stripes → Spring MVC 6 rewrite (largest story)

**Sub-deliverables:**

1. New `web/controller/` package with 4 controllers (per §4 mapping table).
2. Delete `web/actions/` package entirely (5 classes).
3. JSP rewrites — every `<stripes:*>` tag swapped:

   | Old | New |
   |---|---|
   | `<stripes:link beanclass="...Action">` | `<a href="<c:url value='/path'/>">` |
   | `<stripes:form beanclass="...Action">` | `<form:form action="/path" modelAttribute="...">` (or plain `<form action="...">`) |
   | `<stripes:text name="foo">` | `<form:input path="foo">` (or plain `<input>`) |
   | `<stripes:password name="foo">` | `<form:password path="foo">` |
   | `<stripes:select / options>` | `<form:select>` + `<form:options>` |
   | `<stripes:checkbox>` | `<form:checkbox>` |
   | `<stripes:submit name="foo" value="...">` | `<button type="submit" name="foo">...</button>` |
   | `<stripes:messages>` | Custom: iterate `${messages}` from Model |
   | `<stripes:param>` | URL query-param construction inline |

4. Rewrite 4 ActionBean unit tests as Controller tests using `MockMvc`.
5. Remove `net.sourceforge.stripes` and `mockito-junit-jupiter` config tweaks if any reference Stripes.
6. Update `pom.xml` — delete Stripes dependency.

**Story DoD:** all G3, G4 grep-verifications return zero; `./mvnw verify` passes; `mvn dependency:tree` shows no `net.sourceforge.stripes`.

**This is the largest story.** Estimated effort: ~50% of Phase A. SM may split into A1.3a (controllers + Java tests) and A1.3b (JSP rewrite) if needed.

### A1.4 — Spring Boot 3 introduction

**Sub-deliverables:**

1. New `JPetStoreApplication` class with `@SpringBootApplication` + `@MapperScan("org.mybatis.jpetstore.mapper")`.
2. New `src/main/resources/application.properties` (per §3.7).
3. New `WebMvcConfig` for JSP view resolution (or `application.properties` if `spring.mvc.view.prefix/suffix` suffices).
4. Delete `applicationContext.xml`, `beans.xml`.
5. Convert `web.xml` to Java config or delete entirely (Boot replaces it). **Decision: delete entirely; Boot's DispatcherServlet auto-registers.**
6. `pom.xml`: add `spring-boot-starter-web`, `mybatis-spring-boot-starter` (3.x for Boot 3), `spring-boot-starter-test`, `tomcat-embed-jasper` (for JSP).
7. Remove `spring-batch-infrastructure` if osgi-issue mitigation is no longer needed (Liberty is being deleted).

**Story DoD:** `./mvnw spring-boot:run` starts the app; can hit `http://localhost:8080/jpetstore/` and see the home page; `./mvnw verify` passes.

### A1.5 — Fat-jar packaging

**Sub-deliverables:**

1. `pom.xml`: change `<packaging>war</packaging>` → `<packaging>jar</packaging>`.
2. Remove `maven-war-plugin` configuration.
3. Configure `spring-boot-maven-plugin` (added in A1.4).
4. Move static resources: `src/main/webapp/css|images` → `src/main/resources/static/css|images`.
5. **Keep** `src/main/webapp/WEB-INF/jsp/` (Boot JSP requirement).
6. Test: `java -jar target/jpetstore.jar` boots, app reachable.

**Story DoD:** G1 (boot < 30s), NFR2 (jar < 80 MB). May require excluding dev tooling from packaging.

### A1.6 — Cargo & app-server profile deletion

**Sub-deliverables:**

1. Delete from `pom.xml`: `cargo-maven3-plugin` references in `<pluginManagement>` and `<build>` (already commented out per source); cleanup commented blocks.
2. Delete profiles: `tomcat9`, `tomee80`, `wildfly26`, `liberty-ee8`, `jetty`, `glassfish5`, `payara5`, `resin`.
3. Delete `cargo.maven.containerId`-related properties.
4. Update `README.md` "Run on Application Server" section → "Run the fat-jar" section.

**Story DoD:** G5 (no profiles in `pom.xml`); README example commands work.

### A1.7 — Container redesign

**Multi-stage Dockerfile:**

```dockerfile
# Build stage
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw mvnw.cmd pom.xml ./
RUN ./mvnw dependency:go-offline
COPY src ./src
RUN ./mvnw clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/jpetstore.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
```

**`docker-compose.yaml`** update: build context = `.`; ports `8080:8080`; healthcheck on `/jpetstore/`.

**Story DoD:** G6 (multi-stage), G7 (`docker compose up` reaches 200 within 60s), NFR3 (image ≤ 400 MB).

### A1.8 — Phase A verification & QA gate

**Deliverables:**

1. Run full DoD checklist from PRD §3.3 — every box checked.
2. Capture verify-skill walkthrough evidence (screenshot or transcript) for the golden paths in DoD §3.3.
3. Capture `/cost` total for Phase A.
4. Commit Phase A retrospective notes to `docs/phase-a-retro.md` (free-form, what worked / didn't).

**Story DoD:** PRD §3.3 fully ticked; retro committed; `/cost` recorded.

---

## 6. Risks (architecture-surface)

| # | Risk | Severity | Mitigation |
|---|---|---|---|
| AR1 | Stripes 1.6 cannot coexist with jakarta.servlet 6 → A1.2 can't leave a green build | High | Combine A1.2 + A1.3 if confirmed at A1.2 start (architect already permitted via TA8 exception) |
| AR2 | `params=` mapping condition has edge cases when multiple buttons share a URL | Medium | Test each form individually during A1.3; fall back to distinct paths if conflicts arise |
| AR3 | JSP support in Boot 3 is "not recommended" — surprise integration issues possible | Medium | `tomcat-embed-jasper` is officially supported; Phase C replaces JSPs anyway |
| AR4 | `server.servlet.context-path=/jpetstore` may interact oddly with static resource paths | Medium | Test static resource serving early in A1.4; adjust `<c:url>` usage in JSPs if needed |
| AR5 | The 4 ActionBean unit tests are a hidden cost — full MockMvc rewrite | Medium | Flagged in A1.3 sub-deliverables; SM should size this explicitly |
| AR6 | Validation groups (replicating `on={...}`) add boilerplate; SM may underspec | Low | Architect recommendation: skip groups, use per-method `@Validated` |
| AR7 | `StripesResources.properties` was empty — no i18n migration needed, but a downstream phase shouldn't assume that's intentional | Low | Document in retro |

---

## 7. Open questions to SM / Dev

1. **SQ1.** Should `@DefaultHandler` methods (e.g., `viewMain`) map to a *path-only* URL (`GET /catalog`) or also serve from the root (`GET /`)? **Architect recommendation:** root (`GET /` → forward to `/catalog`) to preserve current "home page" behavior tested by `ScreenTransitionIT.testOrder`.
2. **SQ2.** Should the 4 ActionBean unit tests be **rewritten** as Controller `MockMvc` tests, or **deleted** (relying on integration tests as the regression net)? **Architect recommendation:** rewrite. They cover individual handler logic that integration tests would only exercise via expensive Selenide.
3. **SQ3.** A1.2 vs. A1.2+A1.3 combined — final call belongs to SM after a 30-min spike: does Stripes 1.6 compile against jakarta.servlet 6? If no → combine.

---

## 8. Handoff

**Next BMAD phase:** SM (`*agent sm`) takes this architecture + the PRD and produces ready-for-dev stories (A1.2 through A1.8) with:
- Acceptance criteria
- Sub-task breakdown
- Effort estimates (T-shirt sizes or points)
- Dependency callouts (e.g., A1.4 depends on A1.3)

**After SM:** Dev (`*agent dev`) implements story by story.

**Don't forget:** capture `/cost` at end of Architect phase for the BMAD experiment.
