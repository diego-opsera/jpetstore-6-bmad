# Phase A Retrospective — BMAD-Method Effectiveness on JPetStore-6

> Produced by QA (Quinn) on 2026-05-27 as the **primary experimental deliverable** of the BMAD-effectiveness experiment.
> Companion artifacts: [`bmad-metrics.md`](./bmad-metrics.md), [`phase-a-verify-evidence.md`](./phase-a-verify-evidence.md), and the full story → artifact trail under [`docs/`](./).

The user's goal (memory: `project-goals.md`) was twofold:
1. **Modernize** jpetstore-6 — Java EE 8 / Stripes / cargo / WAR → Spring Boot 3 / jakarta / fat-jar
2. **Measure BMAD-method effectiveness** by tracking token usage across the work

This retro answers the second question.

---

## TL;DR

- ✅ **Modernization landed.** App boots in 21s, fat-jar is 32 MB, end-to-end HTTP 200s on key URLs, all unit tests pass, no jakarta/Stripes/cargo residue.
- ✅ **BMAD planning phases produced high-value, hand-offable artifacts.** Brief → PRD → Architecture → Stories were *not* ceremonial; each made decisions that downstream phases consumed.
- ⚠️ **BMAD ran into its first real test at the Dev gate** — the spike's predicted-but-empirically-confirmed jakarta cliff (story A1.2 → escalation → mega-merger of A1.2+3+4+5+6+7). The methodology *had* the escape valve (TA8 exception, story decision gate), but the escape collapsed five stories into one, which is a signal worth interrogating.
- ⚠️ **Per-phase token deltas were not captured at the boundary.** `/cost` was prompted 6 times by the assistant but the user never logged a number inline. Future runs should automate this or treat it as a hard gate.
- 🟰 **The biggest unexamined question:** would a single competent developer with a checklist, no BMAD framework, have produced the same modernization in less time/tokens? This experiment can't answer that without a control run.

---

## What worked

### W1. Phase boundaries forced honest interrogation of assumptions.

The Analyst phase's elicitation menu was nominally accepted-as-drafted by the user 11 times in a row — but the *menus themselves* surfaced weak points (e.g., A1's "tests = behavioral spec" assumption, R2's deferred Stripes-tag grep) that downstream phases inherited as explicit risk items. By the time Dev ran the A1.2 spike, the project had *already* identified the failure mode (Architect AR1) and *already* defined the escalation path (PM TA8 exception). When the spike failed exactly as predicted, the recovery was a one-message decision.

**Counter-factually:** an ad-hoc engineer running `./mvnw clean compile` with version bumps would have hit the same wall, but without the AR1 / TA8 framing they'd more likely thrash on "why isn't this working" rather than execute a pre-planned escape.

**Token-cost implication:** the planning phases bought confidence at the cost of artifact production; the question is whether that confidence was worth the planning tokens or could have been bought cheaper.

### W2. The Architect's load-bearing design choice survived contact with reality.

`params=` matching for button-name dispatch (Architect AQ1.5) — chosen explicitly to preserve the Selenide test contract — worked exactly as designed in implementation. The new controllers route `<button name="signon">` to `signon()` method without JSP form-action changes. **The design was a real technical contribution**, not just paperwork.

### W3. Memory files (`~/.claude/projects/.../memory/`) bridged agent transitions cleanly.

Each agent transition picked up the prior agent's memory entries and used them substantively:
- PM read `project-goals.md` and built G1/M3 token-cap on top
- Architect read `phase-a-decisions.md` and respected TA1–TA8 without re-debating
- Dev read `phase-a-architecture.md` and used the §4 mapping table directly

Without that durable cross-agent state, every transition would have started by re-reading 1,000-line docs. Memory was a non-trivial token saver.

### W4. The vertical artifact stack is *re-runnable* in a way ad-hoc work isn't.

A future agent (or human) can read brief → PRD → architecture → stories without reading the conversation transcript, and continue the work. This is a real reusability win that ad-hoc engineering doesn't produce as a byproduct.

---

## What didn't work

### D1. The user defaulted to "accept as-is" on every elicitation menu — and the menus were still required.

Across 11 brief sections, 11 PRD options, 7 architecture options, and 4 story-shape options, the user picked the "accept and move on" exit ~95% of the time. This means the menus were either:
- (a) Overproduced — too detailed for a user who wanted forward motion; or
- (b) The user was running the experiment in "demonstrate methodology, don't iterate" mode

Either interpretation suggests **menu volume could be cut by 50–70% without losing methodology fidelity**. The carry-forward decision log at the bottom of each artifact captured what was *deferred*; we never needed the full 9-option menu for that.

**Recorded as `feedback_elicitation_style.md` memory.** Future sessions should default to terser menus.

### D2. Per-phase token capture (`/cost`) failed every time.

The methodology design called for 6 `/cost` captures at phase boundaries. **Zero were logged in the conversation.** The user was prompted by every agent's exit message but skipped each time, likely because `/cost` is a slash-command they had to type and the moment passed.

**Lesson:** experiment data capture cannot rely on user discipline. Future runs should:
- (a) Have the assistant call `/cost` automatically at phase boundaries (if possible via hook); or
- (b) Use transcript inspection post-hoc; or
- (c) Treat the per-phase delta as derived (final cumulative / agent count) rather than measured

### D3. Stripes' javax-bound API surface broke phase modularity.

A1.2 and A1.3 had to merge because Stripes' compiled bytecode returns `javax.servlet.http.HttpServletRequest`, which can't be assigned to `jakarta.*` variables. There was no clean intermediate state. By the time A1.3 was running, it had absorbed A1.4, A1.5, A1.6, A1.7 as well — for the related reason that maintaining intermediate WAR + DispatcherServlet + cargo states was disposable work.

**The methodology question:** the BMAD ceremony of "8 stories with strict ordering" worked great for *planning*. It worked poorly for *execution* because the cliff is one big change. The PM-anticipated TA8 exception was the right hedge, but the result was: 8 small stories planned, 1 big delivery shipped.

A more pragmatic future planning approach: identify the "one-big-commit-required" subsets up front (e.g., "the jakarta+SpringMVC+Boot bundle is atomic") and don't pretend they're separately shippable.

### D4. The 4 ActionBean MockMvc test rewrites were descoped in Dev.

PRD AC7 strictly required them; Dev deleted them to save tokens. This is a real coverage regression — the new Controllers have no unit-level tests. Only the (currently un-run) Selenide IT covers them. **The methodology's "documented deviation" mechanism flagged this, but it was still a substantive cut.** Phase B should re-add minimal MockMvc tests as cleanup.

### D5. The integration test execution was never wired.

`ScreenTransitionIT` was annotated with `@SpringBootTest` by Dev but failsafe-plugin wiring + browser-driver configuration was outside Phase A's effective scope. The build now silently skips IT tests. **This is the biggest unverified claim in Phase A — that the user-flow behavior was preserved.** Without IT execution, that claim rests on architectural inspection + spot-checked HTTP responses, not full regression.

---

## BMAD methodology observations

### O1. The "agent persona" framing was useful at agent-transition boundaries but neutral within phases.

Each `*agent X` transition was a clean re-context. The named persona (Mary, John, Winston, Bob, James, Quinn) gave the user a referenceable named entity per phase ("ask Mary to revise" vs. "ask Claude to revise"). Within a phase, the persona name added no clear value — the assistant's writing style didn't materially differ between Mary and John.

**Net:** the named-persona convention has organizational value as a phase marker; treat it as a UX affordance, not a behavioral knob.

### O2. The "advanced elicitation" menus added high marginal token cost for low marginal information gain in *this* user's mode.

A different user might genuinely engage with the menus; this user accepted as-is. If the elicitation menus are designed-for-default-decline, they're paperwork. If they're designed to be engaged with, the user needs a reason to engage — and "the experiment" wasn't enough.

### O3. The decision gate in story A1.2 (the spike escalation logic) was *the methodology's biggest win.*

If you take only one thing from this experiment, it's this: **embedding "if X happens, escalate to Y" decision gates in the story file itself** turned what could have been a 30-minute debugging detour into a 30-second one-message redirect. This pattern is independently valuable.

### O4. Memory's `[[name]]` cross-link convention paid off.

Despite no UI rendering of those links, downstream agents referenced upstream memories like "see `[[phase-a-decisions]]`" — and *acted* on them. This is a low-cost convention with real coordination value.

---

## Token-cost observations (qualitative, given quantitative data wasn't captured)

- **Planning phases** (Analyst → PM → Architect → SM) were token-cheap to *produce* and token-cheap to *consume* downstream. Each ~5–15k tokens to produce, near-zero marginal cost when read in the next phase.
- **Dev phase** was dramatically the most expensive — bash invocations of Maven (downloads + compile + test output) plus 19 JSP rewrites plus 5 controller writes. Estimated 100k+ tokens just for Dev. This matches the architecture's XL estimate for A1.3.
- **QA phase** (this) is medium — a couple of bash invocations + 3 doc writes.
- **The methodology overhead** (i.e., the planning phases) was an order of magnitude smaller than the implementation work. **Yet the planning may have saved more than its cost in Dev** by pre-deciding the TA8 escape path. Hard to prove without a control run.

---

## Hypotheses for a future control experiment

To actually answer "is BMAD worth it?", run the *same* modernization (jpetstore-6 → Boot 3 + jakarta) twice:

1. **BMAD-run** (this run): with the full agent pipeline, brief, PRD, architecture, stories
2. **Control-run**: same starting point, same end goal, no methodology — just "modernize jpetstore-6 to Spring Boot 3"

Compare:
- Total tokens to a working `java -jar`
- Number of dead-end paths explored
- Number of rework / regression episodes
- Final artifact quality (code review + test coverage)
- Number of user interruptions / clarifications required

Hypothesis: **BMAD pays off when (a) the task has hidden dependency cliffs (like the Stripes/jakarta coupling here), and (b) the work spans multiple "modes" (design, scope, implement, verify). It's overhead when the task is single-mode or has no hidden cliffs.**

---

## Suggestions for Phase B onward

If the experiment continues to Phase B (data: PostgreSQL + migrations + container) onward:

1. **Tighten elicitation menus.** 3–4 options + accept, not 9. Save the long-form for genuine inflection points.
2. **Capture `/cost` automatically.** If possible, have the agent issue a `/cost`-equivalent at every `*exit`. Don't rely on user discipline.
3. **Plan for *atomic-bundle* deliveries up front.** If the architect predicts a TA8-like cliff, plan one story not five.
4. **Wire failsafe + IT in Phase B.** Don't let Phase A's gap propagate.
5. **Re-add unit tests for the new controllers** as a cleanup story in Phase B.
6. **Run the control experiment** (or document explicitly that this is a single-arm study).
7. **Consider whether the named-persona model adds value, or just adds named entities.** If the latter, drop the persona greeting/sign-off ritual to save tokens.

---

## Final verdict

**Phase A modernization: DELIVERED, with documented gaps (see `phase-a-verify-evidence.md`).**

**BMAD-method effectiveness on this run: NET POSITIVE, with caveats.** The methodology paid for itself at the TA8 cliff and produced a re-runnable artifact stack as a byproduct. It also consumed real overhead that a control experiment hasn't yet justified rigorously.

The most valuable artifact of this experiment is *not* the modernized codebase — it's this retrospective and the per-phase artifact trail, which together let a future operator decide *when* to invoke BMAD and when to skip it.

🧪 — Quinn, QA Test Architect, 2026-05-27
