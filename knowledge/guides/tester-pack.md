---
title: Tester Pack Releases
summary: Building and publishing self-updating packwiz releases (with bundled suite and Fixes jars) for playtesters, local testing, and sync troubleshooting.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/testpack.js
  - tools/testpack.json
  - tools/test-testpack.js
  - tools/dev-setup.js
  - tools/test-dev-setup.js
relates_to:
  - knowledge/decisions/0014-tester-pack-on-packwiz.md
  - knowledge/guides/git-and-prs.md
---

# Tester Pack Releases

Playtesters run a Prism Launcher instance that syncs a packwiz release before every launch ([ADR 0014](../decisions/0014-tester-pack-on-packwiz.md)). Releases publish to the public [acemagex/faetouched-testpack](https://github.com/acemagex/faetouched-testpack) repository, configured locally as `releaseDir` (`<releaseDir>`) in `tools/testpack.json`. That repository's `README.md` holds player install instructions: in Prism, Add Instance → Import, with the zip link in the [pack README](../../README.md).

> **Contributors setting up an editable dev instance:** Do not edit files inside a `faetouched-testpack` Prism instance (packwiz overwrites `kubejs/` and `config/` on launch). Instead, clone `acemagex/Faetouched` directly into Prism's `instances/` folder and run `node tools/dev-setup.js` — it syncs third-party mods in **mods-only** mode, builds and installs `Faetouched Fixes` and the `suite/` jars, and creates a starter `instance.cfg` without an auto-updater pre-launch command.

## Publishing an Update

Releases build strictly from a committed git ref (`HEAD` by default, or `--ref <commit>`), never from uncommitted working-tree files.

1. **Rebuild and install custom mods if changed:**
   - Every active mod in `suite/` (`suiteJarEntry`) and [Faetouched Fixes](../../fixes/docs/index.md) (`fixesJarEntry`) ships as a plain jar inside the release because they have no third-party download host.
   - `tools/testpack.js` enforces two release gates automatically:
     - **Source-stamp check:** Every bundled suite jar must match the commit's `suite/` tree, and the Fixes jar must match `<ref>:fixes`. Rebuild and install (`node tools/suite.js check` + `install`, `node tools/fixes.js check` + `install`) and update `reference/modlist.csv` before cutting a release.
     - **Completeness guard (`checkRequiredCustomMods`):** Refuses to build if any active suite mod (where `!notInstalled`) or Faetouched Fixes is missing from the release bundle.
2. **Commit all pack changes first** (including `reference/modlist.csv` and `minecraft/mods/.index/*.pw.toml`).
3. **Preview with `--dry-run`:**
   ```bash
   node tools/testpack.js build --dry-run [--ref <commit>] [--offline]
   ```
   Prints the release version (`<date>-<commit>`), mods swapped from CurseForge to Modrinth (skipped with `--offline`), mods remaining on CurseForge, and all added/changed/removed files. Confirm this summary with the author before writing.
4. **Build the release:**
   ```bash
   node tools/testpack.js build [--out <releaseDir>]
   ```
   Writes `pack.toml`, `index.toml`, `mods/*.pw.toml`, custom jars, and pack folders into `<releaseDir>`, recycling removed files via `tools/recycle.ps1`.
5. **Rebuild the starter instance zip if `mmc-pack.json` or memory changed:**
   ```bash
   node tools/testpack.js instance [--out <releaseDir>]
   ```
   Existing players receive loader updates through the bootstrap prompt (*"Updating MultiMC versions"* — click Update, close, and relaunch).
6. **Commit and push `<releaseDir>`:** Check `git -C "<releaseDir>" status`, commit with the release version and summary, and push. GitHub's raw cache updates within ~5 minutes.

> **Line-ending invariant:** The release repo keeps `* -text` in `.gitattributes` so `core.autocrlf=true` on Windows never alters bytes hashed into `index.toml`.

## Testing a Release Locally

Sync a scratch Prism-shaped folder (`mmc-pack.json` beside `minecraft/packwiz-installer-bootstrap.jar`) directly from `<releaseDir>` before pushing:

```bash
<prism-java.exe> -jar packwiz-installer-bootstrap.jar -g file:///<releaseDir>/pack.toml
```

- Copying jars into the scratch `minecraft/mods/` first avoids re-downloading matching hashes. `-g` runs headless and exits `1` on any error.
- After pushing any release that introduces unusual characters (`&`, `+`, parentheses) in filenames, verify one HTTPS sync against the live raw `pack.toml` URL after deleting `packwiz.json`.

## Configuration & Tests

- `tools/testpack.json` controls `include`, `exclude`, `preserve` (player-owned configs that never receive later overwrites), pack URL, `releaseDir`, instance name, and memory allocation.
- **What ships:** every mod enabled in `reference/modlist.csv`, and the tracked files of the `include` list: `config/`, `defaultconfigs/`, `kubejs/`, `datapacks/`, `resourcepacks/`, `moonlight-global-datapacks/`, `patchouli_books/`, `schematics/`, `trees/`, `ldlib2/` and `icon.png` under `minecraft/`. Dev scripts and dev mods ship too.
- **What stays out:** disabled mods, git-ignored and uncommitted files, anything outside that list (shader packs, for one), and the two files in `exclude`, which can hold credentials: `kubejs/config/web_server.json` and `config/resourceful-config-web.json`.
- **What a player keeps (`preserve`):** their Iris, Sodium, BetterF3, FTB Library client, Indigo, JEI client, Jade and World Preview settings.
- Verify the release generator with `node tools/test-testpack.js`.

## Troubleshooting Playtester Sync Failures

| Symptom | Cause & Resolution |
|---|---|
| *"Pre-Launch command failed with code 1"* | Check the bootstrap window or instance log for the failing file: offline machine, GitHub raw cache lag (wait 5 minutes after push), or a manually edited file in `<releaseDir>` (rebuild cleanly). |
| Manual download prompt | A CurseForge author disabled third-party API distribution. Playtesters can click the link and Continue; permanently fix by switching the mod to Modrinth or a URL-mode metafile. |
| *"Invalid side name"* or URL error in `.pw.toml` | `metafile()` in `tools/testpack.js` hit an unhandled Prism metafile format — fix and add a regression case in `tools/test-testpack.js`. |
| Playtester stays on older version | Choosing "Continue without updating" on a sync error launches the previously synced copy. |

## Where Testers Report

Tell testers to report crashes to us and to leave Neruina's **Report Issue** button alone (the author's call, 2026-12-30): it files a public issue with that mod's developer, and nothing is reported elsewhere before the pack is published. We need `minecraft/logs/latest.log` from them.

## Open Questions

- Confirm whether Prism 11.1.1 runs the previous loader on the first launch after `"Updating MultiMC versions"` (and whether Prism 12's Pre-Load command resolves it).
- Dedicated server distribution (`-s server` and accurate client/server side filtering) once playtesting moves to a shared server.

## Sources

- Archived v1 snapshot: [tester-pack.md](../archive/v1-snapshots/playbooks/tester-pack.md).
