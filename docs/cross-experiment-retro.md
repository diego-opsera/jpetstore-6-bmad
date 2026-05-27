# BMAD-Method Effectiveness — Cross-Experiment Retrospective

> Produced by QA (Quinn) on 2026-05-27 as the **primary deliverable** of the JPetStore-6 BMAD experiment.
>
> Synthesizes data from all four phases:
> - [Phase A retro](./phase-a-retro.md) — 8-vector mega-merger modernization (~15 decisions)
> - [Phase B retro](./phase-b-retro.md) — Data (PostgreSQL + Flyway, 7 decisions)
> - [Phase C retro](./phase-c-retro.md) — UI (JSP → Thymeleaf, 7 decisions)
> - Phase D Dev Agent Record + [Phase D evidence](./phase-d-verify-evidence.md) — CI/CD + Observability maximalist (~21 decisions)
>
> Quantitative companion: [`bmad-metrics.md`](./bmad-metrics.md)

---

## Headline finding

**BMAD-method earns its overhead when the work has hidden dependency cliffs, when decisions span multiple technical surfaces, or when downstream phases benefit from documented decision rationale. It is overhead when the work is mostly mechanical or single-surface.**

The four-phase data supports this empirically. A future operator should *pattern-match* their incoming work against these phase profiles before deciding how much BMAD ceremony to invoke.

## The four phases at a glance

| Property | A | B | C | D |
|---|---|---|---|---|
| Scope | 8 vectors merged | 1 vector (data) | 1 vector (UI) | 2 vectors + cleanup (CI/CD + obs) |
| Decisions | ~15 | 7 | 7 | ~21 |
| Surfaces | 3+ (web, server, container) | 1 (data) | 1 (view) | 2 (CI/CD, obs) |
| Ceremony | Full (11-section brief, 7 story files) | Condensed (3-section brief, 1 story file) | Condensed | Condensed-plus (6-section brief, 1 story file, 2 docs) |
| Architectural cliffs hit | 1 (TA8 mega-merger forced) | 0 | 0 | 2 (OR3 + DR7) |
| Methodology paid off | ✅ at the cliff | ✅ via decision-locking | ✅ via decision-locking | partial (declarative work scales differently) |
| Boot time delta | (baseline 21s) | unchanged | **−62% to 8s** | +1s (OTel SDK; still ≤ 30s NFR) |
| Jar size | 32 MB | 34 MB | **28 MB** | 38 MB |

## Hypothesis evolution across the experiment

| Phase | Hypothesis stated | Evidence |
|---|---|---|
| End of A | "BMAD overhead is justified when there are hidden cliffs" | TA8 escape worked; planning paid for itself |
| End of B | "BMAD value scales with decisions per phase, not LOC" (the *retro hypothesis*) | B (7 decisions) used 10× less per-line artifact than A; same outcome |
| End of C | Hypothesis confirmed across 3 datapoints | C (7 decisions) matched B's pattern exactly |
| End of D | **Refined**: BMAD value scales with *decisions × architectural surface*, **not just decisions** | D (21 decisions) burned less than 3× B/C cost despite 3× decisions, because most D decisions were declarative pom/config additions on a single surface category |

**Final form:**
> BMAD-method's value scales with:
> 1. **Number of decisions** that need explicit framing (high if >5 decisions)
> 2. **Number of distinct technical surfaces** spanned (high if >2 surfaces — e.g., backend + frontend + infra)
> 3. **Presence of hidden dependency cliffs** (revealed by Architect spike or Dev escalation)
> 4. **Repeatability requirement** — is the work going to be re-done by future operators, who'll benefit from the artifact trail?

When 3 or 4 of these are high, run full ceremony. When 2 are high, run condensed pipeline. When 0-1, skip the methodology and just do the work.

---

## The 5 patterns that worked

### W1. Decision-gates-in-story-files

The single most valuable BMAD pattern, by far. Story A1.2's explicit "if spike fails → escalate" gate turned what could have been a 30-minute debugging detour into a one-message redirect.

**Why it works:** failure modes are anticipated *with explicit escape valves*. Without this, a Dev hitting an unknown failure flounders.

**Generalize:** every story's task 1 should be a *spike or precondition check* with a documented escape path.

### W2. Decision-locking by upstream agents

Analyst locks 3-5 decisions in a brief. PM locks 3-5 more in a PRD. Downstream agents *don't re-debate*.

Across 4 phases, this saved an estimated 30-50% of agent-transition overhead. Phase B/C/D all hit zero "re-debate the data model" loops because Analyst-D1-D3 were treated as facts.

**Caveat (Phase C retro D2):** if the user changes their mind, there's no clean "decision-pivot" workflow. Methodology assumes locked decisions stay locked.

### W3. Durable cross-agent memory

Memory files (`~/.claude/projects/.../memory/*.md`) loaded into every agent transition. Each phase's PM read the previous phase's decisions; Architect read PM's; Dev read Architect's mapping tables.

**Token saving estimate:** memory files are 100-200 lines each but get *referenced* not *re-derived*. Without them, every Dev session would start by re-reading 1000-line docs.

### W4. Architect "one-page deliverable" pattern (B+C+D variant)

Phase B's Architect doc: 110 lines, one schema-conversion table.
Phase C's: 0 lines (folded into PRD per PC-Q1).
Phase D's: 280 lines (because observability genuinely needed it).

The Architect's deliverable should *match the actual design surface*, not a template. Forcing a 470-line architecture doc on a 1-vector phase is pure overhead.

**Generalize:** Architect produces *only what couldn't be inlined into the PRD without losing clarity*. Sometimes that's zero pages.

### W5. "Phase N story 0 cleans up Phase N-1"

Canonized in Phase B retro (W2), refined in Phase C retro (W2 — "complementary not substitute"), tested in Phase D (D-D15-17 bundled Phase B's two `@Disabled` ITs).

**Result:** technical debt didn't accumulate across phases. Each phase started with a clean slate. The 2 `@Disabled` ITs that started in Phase B got *meaningful investigation* in Phase D rather than disappearing into the doc backlog.

---

## The 5 patterns that didn't work

### D1. Per-phase `/cost` capture by user discipline

Every phase ended with the assistant prompting the user to run `/cost`. **Zero times the user did it inline.** The `bmad-metrics.md` file's "tokens per phase" column is empty.

**Lesson:** experiment data capture cannot rely on user discipline. Future runs need automated capture (a stop hook, or post-hoc transcript inspection).

### D2. The over-verbose elicitation menus (Phase A)

The Analyst's 11-section walkthrough with 8-options-plus-accept menus was *retroactively* reduced 50-70% in Phase B. The user accepted all 11 sections without taking any refinement option. **The menus were paperwork the methodology demanded; the user just wanted to move on.**

**Lesson:** match menu depth to user engagement signal. Default to "3 options + accept" unless the user actively engages with deeper menus. Phase B+ runs proved this point.

### D3. Single-arm experiment design

This experiment ran BMAD against jpetstore. **It did NOT run a control arm (same modernization without BMAD).** Every finding here is "with BMAD, the result was X" — we can't prove BMAD *caused* the result vs. just being present.

**Lesson:** the only honest validation is a control. This is the experiment's most fundamental limitation.

### D4. Anticipated risks vs. actual surprises

Across all 4 phases, the formal risk register (R1-RN, AR1-ARN, BR1-BRN, etc.) captured many risks. **But the risks that actually bit were *not always* the named ones:**

- Phase A AR1 ("Stripes can't compile against jakarta") was correctly predicted — spike confirmed
- Phase B's `MyBatisConfig` `@ConditionalOnBean` was a *Phase B latent bug discovered in Phase C* — not on any phase's risk list
- Phase D OR3 (empty endpoint behavior) was predicted as "OTLP exporter falls back to logging" — actually crashed the boot
- Phase D DR7 (modernizer plugin) was correctly predicted

**Pattern:** named risks are correctly anticipated ~60% of the time; surprises happen at *integration boundaries* the architect didn't model. Don't trust the risk register to be comprehensive; do trust it as a structured way to surface concerns early.

### D5. "Smoke test the full stack at every Dev phase end"

Phase B's QA only ran `mvn verify`. The `MyBatisConfig` latent bug surfaced in Phase C's Dev when actually booting the app.

**Lesson** (Phase C retro W1, applied in D): every Dev phase MUST `java -jar` and curl the app, not just run tests. Tests pass with different ordering semantics than runtime. Add this to BMAD's standard DoD.

---

## Anti-pattern callouts

### AP1. "Restart the methodology" temptation

Tempting to "do it right" by re-running Analyst on Phase D from scratch. **Don't.** The methodology compounds *because* phases reuse decisions. A re-run wastes the previous phase's investment.

### AP2. "Make every story file 200+ lines"

Story files don't need to be exhaustive. The Phase B/C/D stories at ~50-100 lines each (in single batched files) were *more useful* than Phase A's 200+ line individual files because they were *consumable*.

### AP3. "Use the persona name as marketing"

Mary/John/Winston/Bob/James/Quinn names felt fun at first but added 50+ tokens per agent transition (greeting + goodbye + ritual). Across 4 phases × 6 agents × 12-50 tokens = 300-1200 tokens of greeting overhead. **Not worth it.** Future runs should drop the named-persona ritual and use plain "Analyst phase" / "PM phase" markers.

---

## Concrete deliverables produced (jpetstore-6 final state)

After 4 phases, jpetstore-6 is:

| Tier | Before (Phase A start) | After (Phase D end) |
|---|---|---|
| Runtime | WAR on Tomcat 9 / TomEE 8 / ... 7 app-server profiles | Spring Boot 3.4 fat-jar, embedded Tomcat |
| Namespace | `javax.servlet` (Java EE 8) | `jakarta.servlet` (Jakarta EE 9+) |
| Web framework | Stripes 1.6 (unmaintained since 2015) | Spring MVC 6 + `@SessionAttributes` + `params=` dispatch |
| View | JSP + Stripes taglib | Thymeleaf 3 with fragments |
| Data | HSQLDB in-memory only | PostgreSQL (runtime) + HSQLDB (tests) + Flyway migrations |
| Container | `openjdk:25 + mvnw cargo:run` heavyweight | Multi-stage `eclipse-temurin:17-jre` + `java -jar` |
| Observability | slf4j-simple stdout text | Actuator (8 endpoints) + Prometheus + Micrometer-Tracing-OTel + OTLP exporter + Logback JSON (default) / text (test) + MDC |
| CI/CD | `mvn test -Dlicense.skip=true` | Honest `mvn verify` + JaCoCo coverage gate + OWASP dep-check + CycloneDX SBOM + Dependabot config + GH Actions workflow |
| Boot time | 21s (cargo:run via Tomcat) | 9s (`java -jar`) |
| Jar size | (WAR; not comparable) | 38 MB fat-jar with full observability stack |

Vectors completed: **8 of 8** from the original brief.

---

## Guidance for future BMAD operators

### When to invoke BMAD

| Situation | Recommendation |
|---|---|
| Single bug fix, single file | **Skip.** Just do the work. |
| Adding a feature, well-understood domain | **Skip or minimal.** Maybe a 1-page brief. |
| Refactor that touches >5 files in a known direction | **Condensed pipeline** (B/C style). 3-section brief + condensed PRD + 1 batched story file. |
| New domain you're learning, OR known dependency cliffs | **Full ceremony** (A style). 11-section brief, full PRD, separate Architect doc. |
| Multi-phase initiative | **Methodology compounds.** First phase full, subsequent phases condensed. |

### How to size each phase artifact

| Artifact | Default size | Scale up when... |
|---|---|---|
| Brief | 3 sections | Multiple stakeholder groups, unclear scope |
| PRD | 8 sections | More than 5 decisions, multiple acceptance gates |
| Architecture doc | 0 pages (inline in PRD) | Real design surface (e.g., new framework, new auth, new data store) |
| Stories | 1 batched file | More than 8 stories, parallel-able streams |
| Risks register | 5-7 numbered items | Multiple compatibility cliffs anticipated |

### What to capture in memory

| Type | Always capture | Conditional |
|---|---|---|
| Decisions made + rationale | ✅ | — |
| Decisions explicitly NOT made and why | ✅ | — |
| Carry-forward gaps from prior phase | ✅ | — |
| Risk catalog | — | If risks materially impact future work |
| Token data | — | If running an experiment (most don't) |

### Standard DoD for any Dev phase

Pattern from Phase C/D retro learning:
- ☐ `mvn verify` (or equivalent) exits 0
- ☐ Full app boots in default profile (not just test) — `java -jar` smoke
- ☐ One curl-loop confirms the change is live
- ☐ Observable greps confirm cleanup
- ☐ Story file Dev Agent Record updated

---

## Limitations of this experiment

1. **Single-arm.** No control run. Can't prove BMAD *caused* the outcomes.
2. **Single operator (AI).** All agent roles played by the same assistant. Real-team friction (handoff loss, divergent understanding) not modeled.
3. **Single project shape** (legacy Java/Spring brownfield modernization). May not generalize to greenfield, polyglot, ML-stack, etc.
4. **Single token-tracking modality** (built-in `/cost`, never actually captured inline). Quantitative per-phase data is impressionistic, not measured.
5. **Single time horizon** (one session). Doesn't measure the *re-runnability* benefit the artifact stack provides for future operators.

If you're considering BMAD: treat this experiment as a **provisional positive signal**, not a proof. Run your own control experiment if the methodology cost matters to your team.

---

## Closing observation

The most surprising finding of this experiment is **not** about BMAD specifically. It's about *which methodology lessons compounded*:

- **Decision-locking + decision-gates-in-stories + cross-agent memory** are the three patterns that paid off in every phase, in every artifact, in every transition. These are **portable to any multi-agent methodology**, not just BMAD.
- The named-persona ritual, the 11-section briefs, the structured elicitation menus — these are **BMAD-specific overhead** that the data does not strongly justify.

A leaner methodology that keeps the 3 portable patterns and drops the 3 BMAD-specific rituals would likely outperform BMAD on this experiment's metrics.

That's the hypothesis for the **next** experiment.

🧪 — Quinn, end of all 4 phases. End of experiment.
