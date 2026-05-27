# GitHub Actions CI Audit (Phase D, story D1.1-F)

> Produced by Dev (James) on 2026-05-27.

## Workflow inventory

| File | Trigger | Was running | Phase D action |
|---|---|---|---|
| `ci.yaml` | push, PR, workflow_dispatch | `./mvnw test -Dlicense.skip=true` (matrix: Java 21/25/26-ea × macOS/Ubuntu/Windows) | **Updated** to `./mvnw verify` (no skip) + SBOM artifact upload |
| `cleanup.yaml` | (TBD — not inspected) | — | No change in Phase D |
| `codeql.yaml` | (TBD) | GitHub CodeQL scanner | No change — codeql is Phase D-adjacent CI/CD vector but already wired |
| `coveralls.yaml` | (TBD) | Coverage upload to Coveralls.io | No change — orthogonal to local JaCoCo gate |
| `site.yaml` | (TBD) | Maven site publish | No change |
| `sonar.yaml` | (TBD) | SonarCloud scan | No change |
| `sonatype.yaml` | (TBD) | Maven Central release | No change |

## Findings

1. **`ci.yaml` was running `mvn test` not `mvn verify`** — never ran the failsafe IT phase or the new JaCoCo coverage check, OWASP dep-check, CycloneDX SBOM gen.
2. **`-Dlicense.skip=true` was a copy-paste from local dev workarounds** — never re-evaluated. Phase D removes it; the license plugin now requires a git repo (which CI has by default).
3. **No SBOM artifact uploaded** — even when CycloneDX was eventually added, CI would silently generate-and-discard.

## Changes applied in `ci.yaml`

- `mvn test` → `mvn verify` (full verify lifecycle)
- Removed `-Dlicense.skip=true` (honest run)
- Added `actions/upload-artifact@v4` step to upload `target/bom.json` (CycloneDX SBOM)
- Restricted SBOM upload to Java 21 / Ubuntu (one row of matrix only; SBOM is the same for all OS × JDK)

## Caveats / known issues

- **NVD database download for OWASP dep-check is slow on cold CI runs** (~500 MB). The matrix runs 9 times (3 JDK × 3 OS); each will download separately unless cached. Story D1.1 didn't update the cache key explicitly; recommend follow-up to add `actions/cache@v4` for `~/.m2/repository/org/owasp/dependency-check-data/` keyed by month.
- **JaCoCo threshold may not be met by all matrix combinations** if any JDK-specific test skips happen — monitor first run.
- The matrix `26-ea` (early access) JDK may surface new compatibility issues; treat first-run failures on `26-ea` as informational, not blocking.

## Other workflows unchanged

The other 6 workflows (cleanup, codeql, coveralls, site, sonar, sonatype) are out of Phase D scope — they handle release publishing, code-quality dashboards, and docs site. Phase D's mandate was the build gate, not the full CI/CD topology.

## Recommendation for future cleanup

Phase E (if any) could:
- Add NVD database caching to `ci.yaml`
- Reconcile Coveralls vs JaCoCo (currently both report coverage; pick one)
- Reconcile Sonar vs OWASP (both do dep checks; clarify which is authoritative)
