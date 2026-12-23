# Knowledge Log

New entries go at the top. Full October–December 2026 history is preserved in [archive/log-2026-q4.md](archive/log-2026-q4.md).

## 2026-12-23

- **Enchantment ledger accepted (the author's call):** all seven proposals stand. Enchanting is switched off only when knacks can be earned, Silk Touch has its knack, and armour and weapon bonuses have replacements.
- **Closing Twilight may start (the author's call):** the dimension and its four magic trees (issue 16). Materials our own designs name stay usable.
- **Station and smithing rulings (the author):** a half-worked piece is lifted off by hand, by sneaking with an empty hand; machines may feed fuel while a player works; bog iron hardens and tempers, steel with a higher best; the Leshy's gore holds a player for 1.5 seconds.
- **Create's start crash:** Faetouched Fixes 1.19.0 repairs and records it. The likely cause is a bug in Java 25 (JDK-8385993), not proven; the author's instance has the two arguments that switch that shortcut off.
- **One turn for the whole computer:** `node tools/headless-test.js whole`, after three takers of all slots had jammed the queue.
- **Merged overnight:** Heddle 0.22 (chunk holds) and 0.23 (clocks), Qualia 0.10, Cantrip 0.6.0, Trellis 0.4.0, Instinct's mind, Effluvia's groundwork and movement, and Fixes 1.20.0 (far land beside Immersive Portals).
- **Installed on 2026-12-23, about 07:35:** Heddle 0.23.1, Qualia 0.10.0, Knack 0.4.1, Stint 0.13.1, Cantrip 0.6.0, Trellis 0.4.0, Fixes 1.20.0 and the throwaway workshop trial 0.0.1 (never merged; passes AA to CC on the author's test list). The full pack starts and stops cleanly on a test server with the same versions, the trial left out.
- **Twilight closed:** no new portals, the four magic trees out, 387 items with no source hidden in EMI (pull request 155, issue 16). 21 materials our designs name need a new source.
- **Immersive Portals doesn't cause the stalls in new land:** three matched pairs; the gas script's fan scan waits for unfinished chunks (mend in pull request 161).
- **GitHub didn't read the jar rules:** Helve 0.1.0 merged with a breach that stopped the installer; mended in pull request 164, and pull request 163 adds the check.

## 2026-12-22

- **Far land stays off (the author's call, 2026-12-23):** Unium's `distantPreviews` is false in the pack and stays so. The far trees check (issue 46) waits until it is ever switched on.
- **Four mod names (the author's call):** Anneal (`anneal`) for smithing, Pollard (`pollard`) for felling Dynamic Trees, Nock (`nock`) for bows and Cotter (`cotter`) for Create compatibility.
- **Craft and station rulings (the author):** a bad smith can lose metal, not only quality; a cracked bow leaves sticks; anyone may finish half-done work at a station; the shared parts for working things by hand get a mod of their own over Heddle; the first two golem proof stages may be built once Stint is free.
- **Sessions keep their own effort:** `model-router`'s routing is off and the agents are files in `.claude/agents/` (ADR 0021). A live check found the session and all six agents on their exact model and effort.
- **Heddle 0.21 and both spellings:** single-block targets, and Qualia, Knack, Stint, Cantrip and Trellis read American and British keys (pull requests 99 and 109, issue 40).
- **Staff building becomes a workshop (the author's call):** of three ways to replace the staff menu, they chose direction C, one block for each job ([design](https://github.com/acemagex/Faetouched/pull/105)). The design is being reworked for it; nothing is built.
- **How to ask the author (their rule):** a selector menu with "other" last, one question after the other; otherwise numbered questions with lettered options. In `CLAUDE.md` and `.agents/rules/antigravity.md`.
- **Craft designs:** pages for the vein by ear, smithing by colour and bows by the bend, and an assessment of golems, opened as pull requests 92, 93, 95 and 97 (parts of issues 51, 53, 55 and 54). Nothing built.
- **Gas recordings (EFF-T):** 430 exact traces of the live gas engine, covering all 40 rules, for the Java port to match ([pull request 98](https://github.com/acemagex/Faetouched/pull/98)).
- **Four new mod shells:** Effluvia, Instinct, Hand and Hearth, and Haft and Helm are registered and build, held out of the game until they have content (pull request 94).
- **Full-pack test servers start again:** a leftover variable name in `tools/headless-test.js` had stopped them, and they now load `minecraft/trees` (pull request 101, issue 85).
- **Merge queue:** `tools/merge-train.js` merges a list of pull requests one after another (pull request 104).
- **Paused suite work released (the author's call):** "Yes, all paused work is a go." Instinct (#45) and the five hand crafts (#51–#55) are open for design and building again; frozen or shelved work that has its own ruling (the economy, dungeons, solo towers) is unchanged.
- **Hand and Hearth beside Effluvia (the author's call):** the parts that use no gas may be built beside the gas engine. This narrows the 2026-11-30 order ("Effluvia port prior to Hand and Hearth"), which still holds for the gas modes and for the switch to the Java engine.
- **Merging (the author's call):** the delegating session may merge a pull request without asking when its GitHub checks and its own tests pass. Gameplay changes and switches of live systems are still asked first.
- **Old review gate retired ([ADR 0019](decisions/0019-equal-agent-parity.md)):** The review queue, the local merge gate, `commit-gate.ps1`, `commit-lines.js` and `task.js merge` are gone, and ADR 0008 is archived. `.githooks/prepare-commit-msg` refuses a Claude session's commit on `main` (`tools/test-main-guard.js`). Links to removed knowledge folders in live pages, tools and script comments point at the current or archived page; dated research and prototype records keep their old links.
- **Outsider-safe clone ([ADR 0020](decisions/0020-public-project-for-contributors.md)):** Recorded why the project is public in the author's words. The maintainer-only hooks (`mods-guard.js`, the timeline run) now need `git config faetouched.maintainer true`; the private `game-watch` plugin left the shared settings; `LICENSE-ASSETS` names the current story folders.
- **Issue board repaired:** 53 of 55 open issues had dead links or wrong labels after the migration (GitHub resolves relative links in an issue against its own site). Links and labels are fixed on GitHub, no wording changed; `tools/check-issues.js` and `.github/workflows/issues.yml` keep them that way.
- **Git deny rules cover `git -C`:** `.claude/settings.json` also refuses force pushes, hard resets, cleans and hook-skipping commits written as `git -C <path> ...`, and a force flag after the branch name (issue 32).
- **Claude plugins on Knowledge v2:** okf-knowledge 0.13.0, model-router 0.18.0 and project-kit 0.7.0 read v2 pages, treat the pull request and CI as the gate, and take this machine's folders from two git-ignored `.claude/*.local.json` files instead of the shared settings.
- **Leftovers of the rewiring:** `.githooks/pre-commit` is executable, so the secret scan also runs on Linux and macOS, and `CONTRIBUTING.md` says how to turn the hooks on. `test-kubejs-lint.js`, `test-suite.js` and `test-agy.js` no longer depend on commits or folders the public repository doesn't have.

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
