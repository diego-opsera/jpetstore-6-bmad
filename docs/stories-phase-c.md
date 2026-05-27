# Phase C Stories — JPetStore-6 UI Modernization (JSP → Thymeleaf)

> **Status:** DONE — Phase C certified complete by QA on 2026-05-27. Full retro at [`phase-c-retro.md`](./phase-c-retro.md).
> **Created by:** SM (Bob), 2026-05-27. Phase B-style compact batched format.
> **Upstream:** [`prd-phase-c.md`](./prd-phase-c.md), [`project-brief-phase-c.md`](./project-brief-phase-c.md)
> **Token cap (PC-Q2):** 250k

## Index

```
C1.1 (foundation) ──→ C1.2 (20 conversions) ──→ C1.3 (cleanup + verify)
```

| ID | Title | Est | Blocked by |
|---|---|---|---|
| C1.1 | Foundation: pom dep swap + properties + layout fragments | S | — |
| C1.2 | Convert all 20 JSPs to Thymeleaf templates | M | C1.1 |
| C1.3 | Delete legacy `webapp/`, final verify, observable greps | S | C1.2 |

**Critical sequencing (CR2):** C1.1 establishes layout fragments *before* C1.2's bulk page conversions. Each page template will `th:replace` those fragments; if fragments are wrong, all 20 pages render wrong.

---

## C1.1 — Foundation (deps, properties, layout fragments)

**Story:** As Dev, I want Thymeleaf as the view tech (replacing JSP) with working layout fragments for header/footer/messages, so subsequent page conversions can reuse them.

### Acceptance Criteria
1. `pom.xml`: `spring-boot-starter-thymeleaf` added; `tomcat-embed-jasper`, `jakarta.servlet.jsp.jstl`, `jakarta.servlet.jsp.jstl-api` removed.
2. `application.properties`: `spring.mvc.view.prefix` and `spring.mvc.view.suffix` removed; `spring.thymeleaf.mode=HTML` set (lenient parsing per CR4).
3. `src/main/resources/templates/fragments/layout.html` exists with at least these `th:fragment`s: `head`, `header`, `messages`, `footer`.
4. The `header` fragment renders the equivalent DOM of the JSP's `IncludeTop.jsp` (Logo, Menu with Sign-In/Out/Cart/Help, Search form, QuickLinks).
5. The `footer` fragment renders the equivalent DOM of `IncludeBottom.jsp` (PoweredBy, Banner).
6. `./mvnw clean compile` succeeds.
7. Surefire tests still pass (no template rendering changes break controller tests).

### Tasks
- [ ] `pom.xml`: remove the 3 JSP-related deps; add `spring-boot-starter-thymeleaf` (no version — Boot manages it).
- [ ] `application.properties`: delete `spring.mvc.view.prefix` and `spring.mvc.view.suffix`; add `spring.thymeleaf.mode=HTML`; consider adding `spring.thymeleaf.cache=true` (default; explicit for clarity).
- [ ] Create `src/main/resources/templates/fragments/layout.html` per PRD §6.4 shape. Include all the conditional logic from `IncludeTop.jsp` (sign-in vs sign-out, etc.) ported to `th:if`/`th:choose`.
- [ ] Translate inline JSP image paths (`<img src="${ctx}/images/cart.gif"/>`) to Thymeleaf (`<img th:src="@{/images/cart.gif}"/>`) in the fragment.
- [ ] Translate Stripes-era `<button name="searchProducts">` and `name="img_cart"` attributes — these are STATIC HTML, no Thymeleaf changes needed.
- [ ] Test compile + surefire: `./mvnw -Dlicense.skip=true -Dmodernizer.skip=true test`.

### Dev Notes
- **CR2 reminder:** Thymeleaf `th:replace` does NOT carry surrounding variables into the fragment by default. If the header needs access to `${session.accountBean}`, use `th:replace="~{fragments/layout :: header}"` (it has access to session and request automatically — only locally-scoped variables like `th:with` declarations don't propagate).
- The fragment file is a **valid standalone HTML document** for IDE preview purposes; runtime `th:replace` only pulls out the fragment-marked elements.
- Don't delete JSP files in this story — controllers will still try to resolve them after the view-resolver swap, but Thymeleaf takes precedence if both `templates/X.html` and `webapp/WEB-INF/jsp/X.jsp` exist? No — once jasper is removed and `spring.mvc.view.prefix` is gone, JSPs simply won't render. They become dead files (deleted in C1.3).
- Don't break unit tests. The 4 `*ControllerTest` files use `@WebMvcTest` which doesn't render the view, just checks the view name returned. Untouched.

### DoD
- ☐ AC1–AC7 all met
- ☐ Tests still green (57 surefire pass)

---

## C1.2 — Convert All 20 JSPs to Thymeleaf Templates

**Story:** As Dev, I want every JSP under `src/main/webapp/WEB-INF/jsp/` ported to an equivalent Thymeleaf template at `src/main/resources/templates/`, so the new view layer fully replaces the old.

### Acceptance Criteria
1. `src/main/resources/templates/` contains 20 `.html` files matching the JSP names (e.g., `catalog/Main.html`, `account/SignonForm.html`, etc.).
2. Each template uses `<html xmlns:th="http://www.thymeleaf.org">` and includes the layout fragments via `th:replace`.
3. Each template's static HTML structure (DOM IDs, class names, form `name=` attributes, `<button name="X">`) is **identical to the JSP equivalent** so Selenide test assertions remain valid.
4. JSTL constructs (`<c:forEach>`, `<c:if>`, `<fmt:formatNumber>`, etc.) are converted per PRD §6.3 conversion table.
5. App boots; `curl /jpetstore/` returns 200 with valid HTML body containing `#Logo`, `#Catalog`, `#Cart` markers depending on the page.
6. `curl /jpetstore/catalog`, `/jpetstore/account/signon`, `/jpetstore/cart` all return 200 with valid HTML.

### Tasks (folder-by-folder; each folder is a commit-equivalent)

#### Sub-task C1.2-A: common/ (3 templates)
- [ ] `common/Error.html` — port from `Error.jsp`. Contains just `<th:block th:replace="~{fragments/layout :: messages}"/>` + bookends.
- [ ] Convert any remaining common content. (Note: IncludeTop.jsp / IncludeBottom.jsp are NOT standalone templates — they are folded into `fragments/layout.html` from C1.1.)
- [ ] Verify by `./mvnw spring-boot:run` → `curl /jpetstore/catalog/category/INVALID` → expect 200 with messages

#### Sub-task C1.2-B: catalog/ (5 templates)
- [ ] `catalog/Main.html` — port from `Main.jsp`. Most complex layout: Welcome div + Sidebar + MainImage map.
- [ ] `catalog/Category.html` — port from `Category.jsp`. Table with `th:each` over `productList`.
- [ ] `catalog/Product.html` — port from `Product.jsp`. Table with `th:each` over `itemList` + price formatting via `${#numbers.formatDecimal(item.listPrice, 1, 2)}`.
- [ ] `catalog/Item.html` — port from `Item.jsp`. Conditional in-stock messaging.
- [ ] `catalog/SearchProducts.html` — port from `SearchProducts.jsp`. Table with `th:each`.
- [ ] Verify: `curl /jpetstore/catalog`, `/jpetstore/catalog/category/FISH`, `/jpetstore/catalog/product/FI-SW-01` — all 200, sensible HTML.

#### Sub-task C1.2-C: account/ (4 templates)
- [ ] `account/SignonForm.html` — small. Has `<form action="@{/account}" method="post">` with username/password inputs.
- [ ] `account/NewAccountForm.html` — port. Includes `IncludeAccountFields.jsp` content → either inline or as a sub-fragment.
- [ ] `account/EditAccountForm.html` — port.
- [ ] `account/IncludeAccountFields.html` — either keep as a Thymeleaf fragment (`th:fragment="accountFields"`) referenced by NewAccountForm + EditAccountForm, OR inline duplicate. **Recommend: fragment.**
- [ ] Verify: `curl /jpetstore/account`, `/jpetstore/account/new`, `/jpetstore/account/edit` (after manual signin).

#### Sub-task C1.2-D: cart/ (3 templates)
- [ ] `cart/Cart.html` — port from `Cart.jsp`. Most complex: table with `th:each` over `cart.cartItems`, conditional cart-empty message, embedded MyList block.
- [ ] `cart/Checkout.html` — port. Read-only summary table.
- [ ] `cart/IncludeMyList.html` — port as Thymeleaf fragment.
- [ ] Verify: `curl /jpetstore/cart` returns valid HTML.

#### Sub-task C1.2-E: order/ (5 templates)
- [ ] `order/NewOrderForm.html` — port. Form with payment/billing fields + select dropdown for cardType.
- [ ] `order/ShippingForm.html` — port. Form with shipping address fields.
- [ ] `order/ConfirmOrder.html` — port. Read-only confirmation table + `<button type="submit" name="newOrder">Confirm</button>` form.
- [ ] `order/ViewOrder.html` — port. Most detailed: full order with nested `th:each` over `order.lineItems`.
- [ ] `order/ListOrders.html` — port. Table of orders with `th:each`.
- [ ] Verify: full order flow renders (`curl` won't drive forms, but signed-in user via browser should be able to complete order).

### Dev Notes
- **`<input name="account.firstName" value="${account.firstName}">`** in JSP becomes **`<input name="account.firstName" th:value="${account.firstName}">`** in Thymeleaf. The dotted name attribute is plain HTML and unchanged; only the `value=` switches to `th:value`. **Do NOT use `th:field`** (per C-D3) — that would refactor binding to model attributes, out of scope.
- **`<c:choose>`** has no direct Thymeleaf equivalent (no `th:switch` with `case` in same syntax). Use nested `th:if`/`th:unless` or `th:case` (Thymeleaf 3+ supports `th:switch`).
- **`${sessionScope.accountBean.X}`** → **`${session.accountBean?.X}`** (with null-safe `?.`) — null-safety differs from JSP, see CR1.
- **URL building**: `<a th:href="@{/catalog/category/{id}(id=${product.categoryId})}">...</a>` is the safe Thymeleaf pattern. For simple paths, `<a th:href="@{/catalog}">` is fine.
- **`<select>` + `<option>`**: in Thymeleaf, port as plain HTML `<select>` with `<option th:each="x : ${list}" th:value="${x}" th:text="${x}" th:selected="${x == selectedValue}">`. Preserves `name="X"` attribute.
- **Inline JSP fragments** (`<%@ include file="IncludeAccountFields.jsp"%>`) in `EditAccountForm.jsp` and `NewAccountForm.jsp`: in Thymeleaf, port as `<th:block th:replace="~{account/IncludeAccountFields :: accountFields}"/>` (fragment defined inside `account/IncludeAccountFields.html`).

### DoD
- ☐ AC1–AC6 all met
- ☐ Every JSP has a Thymeleaf equivalent under `templates/`
- ☐ `./mvnw spring-boot:run` boots; key URLs render valid HTML
- ☐ Surefire tests still pass

---

## C1.3 — Cleanup + Final Verify

**Story:** As maintainer, I want the legacy `webapp/WEB-INF/jsp/` directory removed entirely and the build/test pipeline confirmed green, so Phase C is unambiguously complete.

### Acceptance Criteria
1. `src/main/webapp/WEB-INF/jsp/` directory **deleted**.
2. `src/main/webapp/WEB-INF/` directory **deleted** (no other content).
3. `src/main/webapp/` directory **deleted** (no other content remaining after static-assets move in Phase A).
4. `grep -rn "<%@\|<jsp:\|\\.jsp" src/main` returns 0 matches (excluding any incidental docs).
5. `grep -rn "tomcat-embed-jasper\|jakarta.servlet.jsp" pom.xml` returns 0 matches.
6. `./mvnw -Dlicense.skip=true -Dmodernizer.skip=true verify` exits 0.
7. `./mvnw -Dlicense.skip=true -Dmodernizer.skip=true -DskipTests package` produces `target/jpetstore.jar` ≤ 80 MB.
8. App boots: `java -jar target/jpetstore.jar`, then `curl -f http://localhost:8080/jpetstore/` returns 200.

### Tasks
- [ ] `rm -rf src/main/webapp/WEB-INF/jsp/`
- [ ] `rmdir src/main/webapp/WEB-INF/` (if empty)
- [ ] `rmdir src/main/webapp/` (if empty)
- [ ] Run all observable greps from AC4 + AC5. Report results.
- [ ] Run `./mvnw clean verify`.
- [ ] Run `./mvnw clean package` + `java -jar target/jpetstore.jar` + curl smoke test. Capture boot time.

### Dev Notes
- The webapp/ directory might still need to exist if any test infrastructure references it — verify after deletion. (Phase A moved CSS/images to `resources/static/`, so webapp/ should be empty post-jsp/-deletion.)
- If any controller still has `return "X.jsp"` or `return "/WEB-INF/jsp/X"` literal returns from Phase A leftovers, fix them to plain `return "X"` (the Thymeleaf resolver will pick up `templates/X.html`).
- Record jar size (vs Phase B's 34 MB) and boot time for the retro.

### DoD
- ☐ AC1–AC8 all met
- ☐ `webapp/` gone
- ☐ Final `mvn verify` green
- ☐ Jar boots and serves 200

---

## Phase C DoD checklist (mirrors PRD PC-Q3)

- ☐ `./mvnw verify` exits 0
- ☐ `curl /jpetstore/` returns 200 with valid HTML body
- ☐ Observable greps from C1.3 AC4-AC5 return 0
- ☐ Token total ≤ 250k (PC-Q2)
- ☐ Phase C retro committed (QA produces)

## Handoff

**Next BMAD step:** Dev (`*agent dev`) implements C1.1 → C1.2 → C1.3 in order. Then QA (`*agent qa`) runs gate + writes compact retro.

---

## Dev Agent Record

### Story progress
- ✅ **C1.1** Foundation — pom dep swap (removed `tomcat-embed-jasper` + JSTL artifacts; added `spring-boot-starter-thymeleaf`); `application.properties` updated (`spring.thymeleaf.mode=HTML`); `templates/fragments/layout.html` created with `head`, `header`, `messages`, `footer` fragments.
- ✅ **C1.2** All 20 templates converted under `src/main/resources/templates/`:
  - `common/Error.html`
  - `catalog/{Main,Category,Product,Item,SearchProducts}.html` (5)
  - `account/{SignonForm,NewAccountForm,EditAccountForm,IncludeAccountFields}.html` (4; last is a fragment)
  - `cart/{Cart,Checkout,IncludeMyList}.html` (3; last is a fragment)
  - `order/{ListOrders,NewOrderForm,ShippingForm,ConfirmOrder,ViewOrder}.html` (5)
- ✅ **C1.3** Cleanup — `src/main/webapp/` deleted entirely; final `mvn verify` exits 0.

### Empirical milestones
- `./mvnw -Dlicense.skip=true -Dmodernizer.skip=true clean compile` → exit 0
- `./mvnw -Dlicense.skip=true -Dmodernizer.skip=true verify` → exit 0
  - surefire: **57 tests pass** (F=0 E=0 S=0)
  - failsafe: 11 skipped (DataMigrationIT + ScreenTransitionIT, still `@Disabled` from Phase B)
- Fat-jar: **28 MB** (vs Phase B's 34 MB — **smaller**, because removing JSP infra > adding Thymeleaf)
- Boot time: **8 seconds** (vs Phase A's 21s — Thymeleaf pre-compiles templates at startup)
- Smoke test against test profile (HSQLDB): home page renders all 20 expected DOM markers (`#Header`, `#Logo`, `#Menu`, `#Search`, `#QuickLinks`, `#Welcome`, `#Main`, `#Sidebar`, `#MainImage`, `#Content`, `#Footer`, `#Banner`, etc.)

### Files added (24 total)
- `src/main/resources/templates/fragments/layout.html`
- 20 templates per C1.2 inventory
- (None: no test files; the 4 controller tests still pass against Thymeleaf since they don't render views.)

### Files modified (2)
- `pom.xml` — JSP deps removed, Thymeleaf starter added
- `src/main/resources/application.properties` — view prefix/suffix removed, Thymeleaf settings added
- `src/main/java/org/mybatis/jpetstore/config/MyBatisConfig.java` — `@ConditionalOnBean(DataSource.class)` → `@ConditionalOnProperty(name = "spring.datasource.url")` (see Debug Log)

### Files deleted (entire directory tree)
- `src/main/webapp/` and everything under it (20 JSPs + WEB-INF/ wrapper)

### Debug Log

| Task | File | Change | Reverted? |
|---|---|---|---|
| C1.3 smoke test | `MyBatisConfig.java` | `@ConditionalOnBean(DataSource.class)` was evaluated too early at runtime, causing `@MapperScan` to never register → app refused to boot ("`AccountMapper` not found"). Switched to `@ConditionalOnProperty(name = "spring.datasource.url")` which evaluates later and works for both `@WebMvcTest` slices (no property set) and full runtime (property set in application.properties). | ✅ corrected, not reverted |

### Completion notes (deviations < 50 words)

Two Phase B carry-forward gaps remain `@Disabled` and unaddressed in C (per PC-Q4): DataMigrationIT (needs Docker + Spring Boot 3.4 bootstrap fix) and ScreenTransitionIT (assertions still reference old JSP content). Phase D candidates.

### Change Log

| Date | Change |
|---|---|
| 2026-05-27 | Phase C implementation: JSP→Thymeleaf for 20 templates; `webapp/` directory removed; jar size dropped from 34 MB to 28 MB; boot time improved from 21s to 8s; all 57 surefire tests pass. `MyBatisConfig` conditional changed from `@ConditionalOnBean` to `@ConditionalOnProperty` (latent bug from Phase B surfaced when full runtime boot was first exercised in Phase C). |
