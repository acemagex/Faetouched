---
title: Refreshing Reference Data
summary: Post-mod-change workflow for regenerating modlist.csv, Prism .pw.toml indexes, registry dumps, mod-meta.json, testpack tiers, source clones, and docs indexes.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/modlist.ps1
  - tools/mod-meta.ps1
  - tools/import-dumps.ps1
  - tools/sources.js
  - tools/test-sources.js
  - reference/modlist.csv
  - reference/sources.json
relates_to:
  - knowledge/guides/testing/test-packs.md
  - knowledge/guides/reading-mod-jars.md
  - knowledge/guides/curated-mod-notes.md
---

# Refreshing Reference Data

Run this pipeline in order whenever mods are added, removed, updated, enabled, or disabled in `minecraft/mods/`.

**Run the scripts of steps 1 and 2, and `mod-meta.ps1`, in the Prism instance itself.** They read the jars and dumps of the folder they lie in, and a task worktree has none: `modlist.ps1` stops there with an error. Then carry the changed files over to the branch.

## 1. Mod List & Prism Indexes

```powershell
powershell -ExecutionPolicy Bypass -File tools\modlist.ps1
```

Rewrites `reference/modlist.csv` (name, mod IDs, version, enabled, loader `neoforge|fabric|jarjar|datapack`, side, source, project ID, jar filename).

- **Commit Prism `.pw.toml` indexes in the same change:** Check `git status --short minecraft/mods/.index/`. `tools/testpack.js` reads `.pw.toml` files from git and refuses releases missing index metadata for enabled third-party jars.
- **Verify `neoforge.mods.toml` dependencies directly:** Modrinth pages occasionally omit hard dependencies (e.g., LDLib2) or list already-bundled jars (`META-INF/jarjar/`). Check `node tools/jar.js read <jar> META-INF/neoforge.mods.toml` for every `type = "required"` entry before launching.
- **Prism toggles:** Disabling a mod in Prism renames it to `.jar.disabled` without touching tracked files — re-run `tools\modlist.ps1` before trusting `enabled` flags.
- **Say why a mod is off:** one line in `reference/mods-off.json` with the day and the reason, taken out again when the mod comes back. `node tools/check-mods.js` fails without it, and the [catalog of mods](../generated/mod-catalog.md) shows it. Don't guess: ask whoever switched it off.
- **Search every page for the mod's name,** not only its own, whenever one is added, removed, switched on or off: `node tools/where-said.js <name>`. Other pages go on calling it "disabled" or build on it.
- **After an update, a mod's note was still read in the old jar.** Read again what the note claims, or leave its "read in `<version>`" line as it stands. Never put the new version there unread.

### Reviewing Mod Update Changelogs

Compare changed `.pw.toml` files against `HEAD` (`git diff --name-only -- minecraft/mods/.index`, `git show HEAD:<file>`):

- **Modrinth:** `https://api.modrinth.com/v2/project/<id>/version?loaders=["neoforge"]&game_versions=["1.21.1"]` (use a generic User-Agent; always filter loader and game version together so search facets do not cross-match separate builds).
- **CurseForge:** `https://www.curseforge.com/api/v1/mods/<project-id>/files` and `.../files/<file-id>/change-log` (read `changelogBody`, not `data`; CurseForge search refuses scripted calls with 403).
- **New errors after an update:** compare them with the log of the last launch on the old jars, not with an empty log. Many lines were there before.
- **First-launch config diffs:** Review any config rewritten at startup (`Configuration file ... is not correct. Correcting` in `latest.log`) so renamed keys do not silently drop pack customizations.

## 2. Registry Dumps

1. **Generate fresh JSON dumps:** Load any world or run `/reload` in game (`minecraft/kubejs/server_scripts/zz_dump_registries.js` writes `minecraft/local/dumps/*.json` and logs `[dump] wrote 7 dump files`).
   - Headless fallback: `node tools/headless-test.js run --tier full --collect-dir <dir>` with a commands file waiting for `\[dump\] wrote`, then copy `<dir>/dumps/*.json` into `minecraft/local/dumps/`.
   - **Client-only ID caveat:** Dedicated servers omit client-only mods (e.g., JEI recipe types). Back up `minecraft/local/dumps/` before importing a headless dump and inspect removed lines in `git diff reference/dumps/` — restore or dump from a client world if client IDs vanished.
   - **World-dependent optional packs:** Built-in optional datapacks (e.g., `packs/enchantments` inside a jar) vary per world; note which world produced the dump if tags shift.
2. **Import into `reference/dumps/`:**
   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\import-dumps.ps1
   ```
   Writes sorted `reference/dumps/<registry>.txt`, `reference/dumps/tag-names.txt`, and `reference/dumps/full/tags.txt` (~3.5 MB; lives under `full/` so fast top-level ID scans stay lean). To query which tags hold an ID without dumping huge member lists, use `awk '/<id>/ {print $1, $2}' reference/dumps/full/tags.txt`.
3. **Audit removed IDs:** Search `minecraft/kubejs/` and `minecraft/config/` for any removed IDs before committing. After a mod is removed or switched off, run the full `node tools/verify.js` too: `--changed` reads only the files you changed, so a tag that still names the mod fails only on GitHub (2026-12-29).
   - Dumps contain **no worldgen registries** (no biome IDs or biome tags — read those from `minecraft/local/visualizer/biomes/` or mod jars).
   - Confirmed late-registered or non-dumped IDs (such as vanilla game events) go in `reference/dumps/extra-ids.txt` with a confirmation comment.

## 3. Mod Metadata & Test Pack Tiers

Once both `modlist.csv` and `reference/dumps/` are fresh:

```powershell
powershell -ExecutionPolicy Bypass -File tools\mod-meta.ps1
```

Refreshes `reference/mod-meta.json` (descriptions, dependencies, configs, Modrinth metadata, registry counts). Its config paths are the files on this computer, some of which git doesn't hold: ask `git ls-files` before linking to one. Never pass `-Offline` against the committed file (it nulls Modrinth records).

Then update `reference/testpack-tiers.json` for any added/removed mods and regenerate drop lists ([Test Pack Tiers](testing/test-packs.md)):

```powershell
powershell -ExecutionPolicy Bypass -File tools\testpack-list.ps1 -Write
```

## 4. Faetouched Fixes & Suite Jars

Each fix names the exact versions of the mod it was tested with. After an update of that mod the fix switches itself off, with a line in the log, until the new jar has been [looked through](../../fixes/docs/development.md). Search `fixes/src/main/java/net/faetouched/fixes/core/Fixes.java` for the mod's ID. `node tools/fixes.js check` compares the versions Fixes compiles against with `minecraft/mods/.index/`.

### The suite's jars

`node tools/suite.js install` runs `modlist.ps1` and `mod-meta.ps1` itself. It installs every suite mod whose entry in `SUITE_MODS` (`tools/suite.js`) has no `notInstalled`, and refuses while the game runs, or when a jar isn't built from the source as it is: build with `node tools/suite.js check` after the last commit.

**A mod that goes in for the first time** (made with `tools/suite-new.js`, [Adding a Mod](../../suite/README.md#adding-a-mod-or-command)):

1. Remove `notInstalled` from its entry, commit, build, install.
2. Give it a tier in `reference/testpack-tiers.json`: `node tools/check-mods.js` fails without one. Then `testpack-list.ps1 -Write` as in step 3.
3. Commit the changed lists with it, and restart the game.

## 5. Source Clones (`reference/source/`)

```bash
node tools/sources.js update
node tools/sources.js check
```

Maintains shallow version-matched clones in git-ignored `reference/source/<dir>/` tracked by committed `reference/sources.json` (`resolve`, `sync`, `sizes`, `node tools/test-sources.js`).

| `match` | Meaning |
|---|---|
| `exact` | Release tag matches installed version — cite directly as source |
| `uncertain` | Branch commit before release date (`+declared` means `gradle.properties` matches version; without `+declared`, confirm critical claims against the jar via `tools/jar.js class`) |
| `none` | No public repo found (check `gh search repos` before giving up, and take a repository only if its owner is the jar's author or its package names match the jar's; record hand fixes under `manual: { repo, ref, note }` and run `sources.js resolve --only <id>`) |
| `own` | First-party pack mod (`suite/` and `fixes/`) |

Read any `manual.note` before trusting a clone (e.g., C2ME and ScalableLux NeoForge repos contain patch overlays over submodules). Never build or run anything from a third-party clone.

## 6. Generated Indexes, Linter Table & Verification

Finish every mod refresh by regenerating machine-maintained outputs and running the strict verification suite:

```bash
node tools/kubejs-lint.js --build-table   # Only needed after a KubeJS update
node tools/gen-docs-index.js --write      # Updates llms.txt, mod-catalog.md, timeline.json
node tools/verify.js --changed
node tools/check-knowledge-v2.js
```

## Vanilla Data & Classes

Vanilla data and Mojang-named classes live directly inside Prism Launcher's libraries rather than an extracted repo folder:

- Vanilla data/tags/assets: `%APPDATA%\PrismLauncher\libraries\com\mojang\minecraft\1.21.1\minecraft-1.21.1-client.jar`
- Mojang-named vanilla classes: `%APPDATA%\PrismLauncher\libraries\net\minecraft\client\1.21.1-*\client-*-srg.jar`

Inspect both with `node tools/jar.js` ([Reading Mod Jars & Sources](reading-mod-jars.md)).

## Sources

- Archived v1 snapshot: [refresh-reference.md](../archive/v1-snapshots/playbooks/refresh-reference.md).
