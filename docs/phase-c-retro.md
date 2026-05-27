# Phase C Retrospective — UI Modernization (JSP → Thymeleaf)

> Produced by QA (Quinn) on 2026-05-27. Even-more-compact format — assumes [`phase-a-retro.md`](./phase-a-retro.md) and [`phase-b-retro.md`](./phase-b-retro.md) as context.

## TL;DR

Phase C **was the cleanest run yet.** The 20-template conversion landed without any architectural surprises. The compounding benefits of the modernization stack started showing up in user-facing numbers (boot time, image size). One Phase-B-era latent bug surfaced *because* Phase C exercised the full runtime boot for the first time — methodology insight worth recording.

## Phase comparison (3 datapoints now)

| Dimension | Phase A | Phase B | **Phase C** |
|---|---|---|---|
| Brief lines | ~280 | ~80 | **~85** |
| PRD lines | ~330 | ~180 | **~190** |
| Architecture lines | ~470 | ~110 | **0** (inline in PRD per PC-Q1) |
| Story files | 7 | 1 | **1** |
| Story lines | ~1100 | ~370 | **~250** |
| New code files | ~25 | 11 | **24** (mostly templates) |
| Modified files | ~25 | 7 | **3** |
| Architectural cliffs hit | 1 (TA8 mega-merger) | 0 | 0 |
| Boot time delta | 21s (baseline) | 21s | **8s** ⬇️ 62% |
| Jar size | 32 MB | 34 MB | **28 MB** ⬇️ 18% |

Phase C is the first phase to *measurably reduce* the artifact (smaller jar) and *measurably improve* a user-facing metric (boot time) — entirely from removing JSP infrastructure. Modernization compounds.

## Hypothesis from Phase B retro: validated

Phase B's retro stated:
> **BMAD-method's value scales with the number of decisions per phase, not with lines of code.**

Phase C decision count: 3 Analyst (C-D1, C-D2, C-D3) + 4 PM (PC-Q1–PC-Q4) = 7. Same as Phase B (3 + 4 = 7). Result: same condensed methodology footprint, same delivery velocity, same retro length.

**The hypothesis holds across three datapoints.** Phase A (15+ decisions, full ceremony, big payoff at the cliff) and Phases B/C (~7 decisions each, condensed pipeline, no cliffs) cluster as predicted.

## New findings (Phase C-specific)

### W1. The Phase B → Phase C gap revealed a latent bug.

Phase B's QA confirmed `mvn verify` green. Phase C's Dev attempted the *first full `java -jar` runtime boot* and discovered `MyBatisConfig`'s `@ConditionalOnBean(DataSource.class)` evaluated too early at runtime — the `@MapperScan` never registered. **Tests passed; runtime failed.**

Root cause: in `mvn verify`, surefire loads the full Boot context with `application-test.properties` (DataSource pre-registered before MyBatisConfig evaluates). At pure `spring-boot:run`, DataSource is registered by Boot's auto-config, which races with MyBatisConfig's condition evaluation. Different ordering → different result.

**Lesson:** **every Dev phase should include a `java -jar` smoke test on the default profile, not just `mvn verify`.** Boot's auto-config order differs between test and runtime contexts. Add to the Phase B+ DoD: "binary smoke test on default profile."

### W2. The "story 0 cleans phase N-1 gaps" pattern needs a refinement.

Phase B's W2 canonized: "phase N's story 0 should clean up phase N-1's deferred gaps." Phase C **deliberately did NOT** bundle Phase B's two `@Disabled` ITs (per PC-Q4). The latent MyBatisConfig bug was caught *anyway* because Dev did a runtime smoke test for unrelated reasons.

**Refinement:** the bundling pattern is *complementary* to, not a *substitute* for, environmental smoke testing. Both belong.

### W3. The Architect's inline-conversion-table approach (PC-Q1) was sufficient.

Phase C produced **zero separate Architect doc** — the JSP→Thymeleaf conversion table lives in PRD §6.3. Dev consumed it directly. No re-debate. **No information was lost.** The Phase B retro's pattern of "Architect produces one-page deliverable" further compressed to "Architect's work folds into PRD" without harm.

### D1. The `@ConditionalOnBean` → `@ConditionalOnProperty` fix should be checked against future config classes.

The fix worked here. Anywhere else MyBatisConfig's pattern is repeated, the same fix may be needed. Architects of future Boot config classes should prefer `@ConditionalOnProperty` over `@ConditionalOnBean` when the conditional is on an auto-configured class.

## Empirical metrics

```
mvn verify     → exit 0
  surefire:    57/57 pass
  failsafe:    11 skipped (Phase B carry-forward @Disabled)
jar size:      28 MB
boot time:     8s
templates:     20 in src/main/resources/templates/, 0 JSPs
webapp/ dir:   deleted (entire tree)
```

### Observable greps (Phase C DoD C1.3)

- `find src -name "*.jsp"` → 0 ✅
- `grep -rn "<%@\|<jsp:" src/main` → 0 ✅
- `grep -n "tomcat-embed-jasper\|jakarta.servlet.jsp" pom.xml` → 0 ✅

## Certification

**Phase C: CERTIFIED COMPLETE.** All 3 stories DONE. `mvn verify` green. Runtime smoke test passed (DOM markers correct in rendered Thymeleaf output). Phase B's two `@Disabled` ITs remain `@Disabled` (deferred to Phase D per PC-Q4).

## Three-phase methodology summary

After Phase A + B + C, the BMAD-effectiveness experiment has produced:

| Phase | Scope | Decisions | Ceremony | Outcome |
|---|---|---|---|---|
| A | 8 vectors (mega-merger) | ~15 | Full | Modernization landed; TA8 escape paid off; planning overhead justified at the cliff |
| B | 1 vector (DB) | 7 | Condensed | Clean; no cliffs; hypothesis born |
| C | 1 vector (UI) | 7 | Condensed | Cleanest yet; hypothesis confirmed; user-visible benefits measured |

**The methodology pattern is now stable and re-runnable.** A future operator with this trail can pick up Phase D (CI/CD + observability) and apply the condensed pipeline confidently.

## Suggestions for Phase D (or experiment end)

1. **Phase D scope contains 2 vectors** (CI/CD #7 + observability #8). They're somewhat independent. PM call: 1 PRD or 2?
2. **Boot the app in default profile during every Phase's Dev** — add to standard DoD. Phase C's latent bug discovery proves the gap.
3. **Address the 2 Phase B `@Disabled` ITs** — Phase D is the natural home (they fall under "operations/CI" hygiene anyway).
4. **OR: end experiment now.** Three phases is rich data. The methodology pattern is empirically characterized. Diminishing returns on Phase D for the experiment's stated goal.

🧪 — Quinn, end of Phase C.
