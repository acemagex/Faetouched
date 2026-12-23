# Knowledge Log

New entries go at the top. Full October–December 2026 history is preserved in [archive/log-2026-q4.md](archive/log-2026-q4.md).

## 2026-12-22

- **Old review gate retired ([ADR 0019](decisions/0019-equal-agent-parity.md)):** The review queue, the local merge gate, `commit-gate.ps1`, `commit-lines.js` and `task.js merge` are gone, and ADR 0008 is archived. `.githooks/prepare-commit-msg` refuses a Claude session's commit on `main` (`tools/test-main-guard.js`). Links to removed knowledge folders in live pages, tools and script comments point at the current or archived page; dated research and prototype records keep their old links.
- **Outsider-safe clone ([ADR 0020](decisions/0020-public-project-for-contributors.md)):** Recorded why the project is public in the author's words. The maintainer-only hooks (`mods-guard.js`, the timeline run) now need `git config faetouched.maintainer true`; the private `game-watch` plugin left the shared settings; `LICENSE-ASSETS` names the current story folders.
- **Issue board repaired:** 53 of 55 open issues had dead links or wrong labels after the migration (GitHub resolves relative links in an issue against its own site). Links and labels are fixed on GitHub, no wording changed; `tools/check-issues.js` and `.github/workflows/issues.yml` keep them that way.

## 2026-12-20

- **Knowledge v2 Rollout — Waves 1–6 COMPLETE (`ADR 0018`, `ADR 0019`):**
  - **Wave 1 (`PR #73`):** Built bounded-fractal `knowledge/world/`, active-only `knowledge/decisions/`, categorized `knowledge/lessons/` (mirrored to `.agents/rules/` + `.claude/rules/` via `tools/agents-rules.js`), and `tools/check-knowledge-v2.js` (`36 → 26` grandfathered).
  - **Wave 2 (`PR #74`):** Refactored all 8 `suite/*/docs/`, pruned inert fixes (`fixes 1.17.0` + `fixes/docs/`), consolidated `knowledge/apis/suite-*.md`, and wired GitHub Pages + tester-pack custom-mod completeness guards (`26 → 21` grandfathered).
  - **Wave 3 (`PR #75`):** Migrated `design/`, `systems/`, and `proposals/` into `knowledge/vision/` and `knowledge/gameplay/` (`198` v2 docs, `5,264` `covers:` bindings, `0` errors), reunited the set-aside professions archive, deleted 4 orphaned `numismatics*.toml` configs, and updated Pages sidebar, `llms.txt`, and `timeline.json` (`21 → 11` grandfathered).
  - **Wave 4 (`PR #76`):** Migrated `apis/`, `mods/`, and `reference/` into `knowledge/technical/` (`scripting/`, `mbd2/`, `suite-bridges/`, `mods/<group>/` — 51 curated mods across 5 groups; 7 thin stubs archived to `archive/mods-legacy/`, `mmr-structures.md` archived to `archive/apis/`, v1 monolith snapshots preserved in `archive/v1-snapshots/`) and `knowledge/generated/mod-catalog.md`; extracted all 280 enabled mods' tiers into canonical `reference/testpack-tiers.json` for `tools/testpack-list.ps1`; retired `tools/mods-index.ps1` and `tools/check-mod-coverage.ps1`; reconciled stale mod/API facts (`11 → 8` grandfathered).
  - **Wave 5 (`PR #77`, `PR #78`):** Retired `knowledge/playbooks/` into bounded-fractal `knowledge/guides/`, moved generated drop lists to `knowledge/generated/testpack-drop-lists.md`, promoted `knowledge/lessons/suite-and-testing.md`, refactored `knowledge/maintainer/` into 8 portable v2 leaves free of personal paths/IDs (`8 → 0` grandfathered), fixed 7 live tool bugs (`headless-test.js`, `testpack-list.ps1`, `visualizer/scripts/build-data.ts`, `board-lib.js`, `sources.js`, `where-said.js`, `id-check.js`), and synced `.claude/` configs.
  - **Wave 6 (`refactor/knowledge-v2-wave-6`):** Built cross-platform `tools/check-mods.js` (missing/disabled hard dependencies, `testpack-tiers.json` enabled-mod parity, `sources.json` lag, local untracked `.pw.toml` check) and wired both `check-mods.js` and `check-knowledge-v2.js` (plus `--strict` docs) into `tools/verify.js` (`11/11` checks in CI). Moved `reserve-archive.md` to `knowledge/archive/reserve-archive.md`, archived 5 obsolete v1 reserve items (`R-013`, `R-015`, `R-038`, `R-040`, `R-042`), pruned 6 superseded/built seeds from `ideas.md` (verbatim snapshot saved), split 11 gas-stub lessons out of `lessons/kubejs.md` into `lessons/gases-prototype.md` (`check-docs --strict --ci`: `0` errors, `0` warnings), and synced `README.md`, `CONTRIBUTING.md`, and `AGENTS.md`.

## 2026-12-19

- **Knowledge & GitHub Contributor Restructure (Waves 1–2 + Tooling):**
  - Added cross-platform verification suite (`tools/verify.js`, `check-docs.js`, `gen-docs-index.js`, `id-check.js`, `check-repo-hygiene.js`, `doc-health.js`) and generated `llms.txt`, `knowledge/reference/mod-catalog.md`, and `knowledge/timeline.json`.
  - Ported all 8 `suite/` Gradle subprojects to Modrinth Maven coordinates (MIT licence) and upgraded `.github/workflows/checks.yml` to run Linux CI (`verify` + `gradle`).
  - Split `AGENTS.md` into lean root + nested subsystem guides; equalized Claude/Antigravity branch-and-PR rules; added `README.md`, `CONTRIBUTING.md`, `SECURITY.md`, `CODEOWNERS`, and GitHub Issue/PR templates.
  - Losslessly moved 11 adopted proposals, 2 set-aside Profession tables (458 KB), 5 maintainer-only playbooks, 258 boilerplate/deprecated mod files, and rotated `log.md`/`now.md` snapshots into `knowledge/archive/` and `knowledge/maintainer/`.
  - Pilot ADR refactor: distilled `decisions/0010-pack-visualizer.md` from 62 KB to a concise immutable ADR and extracted the operational guide to `playbooks/pack-visualizer.md` (original build log preserved in `archive/decisions/0010-pack-visualizer-build-log.md`).
