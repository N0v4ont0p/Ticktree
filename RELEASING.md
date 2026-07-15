# Releasing TickTree

The process for cutting a release, for future-you (or anyone else with push access). See
PLAN.md §11 (versioning strategy) and §12 (distribution) for the full rationale — this is the
condensed checklist.

## 1. Pre-tag checklist

Everything below must be true **before** pushing a tag. `./gradlew build` (the same command CI
runs) is the gate for most of it — it now fails if any test fails **or** if `ticktree-core`'s
JaCoCo coverage drops below the bar (≥90% line / ≥85% branch — `ticktree-ftc` is exempt per
PLAN §10.5).

- [ ] `./gradlew build` is green (tests + coverage gate) on a clean checkout.
- [ ] Version bumped in the root `build.gradle` (`allprojects { version = '...' }`) — see
      §2 below for what number to use.
- [ ] `CHANGELOG` entry (see §4) describing what's in the release.
- [ ] **`publishToMavenLocal` + scratch-consumer sanity check** (§3) — do this for every tag,
      not just the first one. It is the only check that actually proves a real consumer can
      resolve both artifacts the way JitPack will serve them; `./gradlew build` alone does not
      catch a multi-module publishing regression (this is exactly the class of bug PLAN §12.1
      cites from JitPack's own issue tracker).

✅ **As of Round 15, the coverage gate is GREEN** — `ticktree-core` measured 100.00% line / 100.00%
branch (see `ticktree-core/build/reports/jacoco/test/html/index.html` after running
`./gradlew :ticktree-core:jacocoTestReport`). The Round 14 gap (89%/80%, `StatefulActionNode` at 0%)
was closed with real, targeted tests — no padding, no bar adjustment. This is no longer a pre-tag
blocker; keep it green going forward (a coverage regression on a future PR should be treated the
same way this one was: identify the specific uncovered line/branch from the JaCoCo report and either
write a real test for it or, if — and only if — an invariant elsewhere in the code provably makes a
branch unreachable, simplify the code rather than write a contrived test to hit it).

## 2. Version number

SemVer, per PLAN §11. While the API is 0.x, a MINOR bump may still contain breaking changes
(document them in the CHANGELOG). Bump PATCH for pure bug fixes, MINOR for anything additive or
breaking pre-1.0. The 1.0 promotion criteria (API frozen, both bridges validated on-robot,
coverage bar met, docs complete, used in a real match) are listed in full in PLAN §11 — don't
tag `1.0.0` until every item on that list is checked, not just this file's shorter pre-tag list.

## 3. The publishToMavenLocal + scratch-consumer ritual

This is cheap (a few minutes) and it is the thing that actually catches multi-module publishing
regressions before a real team hits them. Steps (see Round 14 for the first full run):

1. `rm -rf ~/.m2/repository/com/github/N0v4ont0p` (start clean, don't let a stale local publish
   mask a regression).
2. `./gradlew publishToMavenLocal`.
3. Inspect the **generated** `ticktree-ftc-<version>.pom` and `.module` in
   `~/.m2/repository/com/github/N0v4ont0p/ticktree/ticktree-ftc/<version>/` — confirm
   `ticktree-core` appears with Maven `<scope>compile</scope>` in the POM, and appears in an
   `...Api...` variant in the `.module` file. If it doesn't (e.g. it shows up only in a runtime
   variant, or is missing), the `api` vs `implementation` dependency in `ticktree-ftc/build.gradle`
   has regressed — this is the exact JitPack multi-module gotcha PLAN §12.1 warns about.
4. Build a throwaway Android-library scratch project (outside this repo) that depends on
   `mavenLocal()` + **only** `ticktree-ftc` at the new version (deliberately do *not* declare
   `ticktree-core`). Write a few lines that build and tick a small tree. It must compile and run
   without the scratch project declaring `ticktree-core` itself — that's the proof the `api`
   dependency is really transitive for a real consumer, not just correct on paper.
5. Separately, confirm a class from FTCLib/SolversLib/the FTC SDK does **NOT** resolve in that
   same scratch project unless the scratch project adds that dependency itself — proving
   `compileOnly` non-transitivity still holds (so a team must supply their own command library,
   exactly as the docs say).
6. Only after both checks pass, tag and push.

## 4. Release notes

No formal `CHANGELOG.md` exists yet — this repository has had one continuous line of development
(Rounds 1–14) without a prior release to diff against. Starting at the **first** tag, use GitHub
Releases (the release notes attached to each tag on GitHub) as the source of truth, summarizing
what changed since the previous tag; a `CHANGELOG.md` can be introduced later if the GitHub
Releases page stops being sufficient (e.g. once there's enough history that a single browsable
file is more useful than paging through tags).

## 5. Tag format

Plain SemVer, no `v` prefix inconsistency — use `v0.1.0`, `v0.1.1`, `v0.2.0`, etc. (JitPack reads
the tag verbatim as the version string consumers depend on, so pick the format once and keep it
consistent — `com.github.N0v4ont0p.ticktree:ticktree-core:v0.1.0`, not a mix of `0.1.0` and
`v0.1.0` across tags).

## 6. After tagging

- Confirm the tag actually built on JitPack (check `https://jitpack.io/com/github/N0v4ont0p/ticktree/<tag>/build.log`
  after requesting the artifact once — JitPack builds on first request, not automatically on tag push).
- This is also the point where the docs Pages workflow and any community posting (Chief Delphi,
  Discord — see PLAN §14) happen, **after** confirming the JitPack build succeeded for real, not
  before.
