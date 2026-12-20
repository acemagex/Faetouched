---
type: Playbook
title: Refresh reference data
description: Regenerate the mod list, registry dumps and mod source clones after mod changes.
tags: [reference, maintenance]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-01T22:51:34Z }
files: [../../tools/modlist.ps1, ../../tools/mod-meta.ps1, ../../tools/gen-docs-index.js, ../../tools/import-dumps.ps1, ../../minecraft/kubejs/server_scripts/zz_dump_registries.js, ../../tools/check-knowledge.ps1, ../../reference/modlist.csv, ../../tools/sources.js, ../../tools/test-sources.js, ../../reference/sources.json]
---

# Mod list

After adding, removing, updating, enabling or disabling a mod, run this from the instance folder:

    powershell -ExecutionPolicy Bypass -File tools\modlist.ps1

It rewrites `reference/modlist.csv` with one row per jar: name, mod IDs (the namespaces in item IDs), version, enabled, loader, side, source, project ID and file name. Commit the result; the diff shows exactly what changed. If it finds no jars, it stops with an error and leaves the list as it was.

Prism switches a mod off by renaming its jar to `.jar.disabled`, so a toggle in Prism changes no project file, and nothing flags the list as stale, while the ID guard and the concepts trust its `enabled` column (2026-10-27). Before relying on a mod's state, rerun the script or compare its row with the file in `minecraft/mods/`.

**Commit Prism's index files with it.** Prism writes one `minecraft/mods/.index/<mod>.pw.toml` per mod it installs (source, version, hash). `tools/testpack.js` reads them from the committed tree, not the working folder, and refuses a release with an enabled jar that has none, and a clone gets no download source without them. Stage the new, changed and removed ones in the same commit as `modlist.csv`: `git status --short minecraft/mods/.index/`. B-055 left three uncommitted (found by the B-063 audit), so `tools/check-knowledge.ps1` now warns on any untracked `.pw.toml` (B-068).

Values in the `loader` column:

| Value | Meaning |
|---|---|
| `neoforge` | Normal NeoForge mod |
| `fabric` | Fabric mod, loaded through Sinytra Connector |
| `jarjar` | Container jar; its mods are nested inside |
| `datapack` | Datapack packaged as a jar |

**Check a new mod's required dependencies against its jar, not its Modrinth page.** Prism installs the dependencies Modrinth lists, and Modrinth's list can be incomplete: Multiblocked2 21.1.3 names KilaGraph and Photon but not LDLib2, which its `neoforge.mods.toml` requires, so the game refused to load (2026-11-20). Read the `[[dependencies]]` blocks with `node tools/jar.js read <jar> META-INF/neoforge.mods.toml` and confirm each `type = "required"` mod is installed. Also look in `META-INF/jarjar/` before installing a dependency separately: Multiblocked2 and Photon already carry KilaGraph, so the separate jar was a duplicate.

`tools/check-mod-coverage.ps1` ("Mod facts and checks" below) does that check for the whole pack: it prints a `warning:` line for each enabled mod whose jar requires a mod ID that no enabled row of `modlist.csv` provides, either as one of its mod IDs or bundled in its jar, and says whether that dependency is disabled or missing (R-026). It reads the requirements from `reference/mod-meta.json`, so run `tools/mod-meta.ps1` first; an enabled jar that file doesn't list yet is named as unchecked. The warnings don't change its exit code, but a missing required dependency stops the game from loading, so fix each one before launching.

# What changed in an update

To summarize an update for the author, compare each changed index file with the last commit (`git diff --name-only -- minecraft/mods/.index`, then `git show HEAD:<file>`): `[update.modrinth] version` and `[update.curseforge] file-id` name the old and new release (2026-11-26).

- **Modrinth:** `https://api.modrinth.com/v2/project/<mod-id>/version` lists every release with its `changelog`; take those after the old version ID up to the new one. Send a generic User-Agent, never the project's name. Its search facets `versions:1.21.1` and `categories:neoforge` can match different builds (NeoForge for 1.20.1, Fabric for 1.21.1), so confirm a mod is out for both with `/project/<id>/version?loaders=["neoforge"]&game_versions=["1.21.1"]` (the mod-scout dry run, 2026-11-27).
- **CurseForge:** the website's own API needs no key. `https://www.curseforge.com/api/v1/mods/<project-id>/files` lists the files, and `.../files/<file-id>/change-log` returns the text in `changelogBody`, not `data`: reading `data` gave "(no changelog)" for all six CurseForge mods, and `.../description` returns 404. Its search, `/api/v1/mods/search`, refuses scripts (403 with a `_cf-lb_` body, cause unknown) while `/files` still answers, so finding new CurseForge mods needs the official API key; a retry with a browser User-Agent is routing around a refusal, and auto mode stopped it (2026-11-27).
- Some mods paste their whole history into every release (Easy NPC's ran to 170 KB, StreamsReflowing's to 195 KB): read only the entries in range. Others only link out; kubejs.com's changelog page is built by a script and fetches empty.
- **The first launch rewrites configs whose options changed** (`Configuration file ... is not correct. Correcting` in the log). Diff those tracked configs before committing: a renamed option can drop a pack setting. Judge new errors against the last launch on the old jars (find it by a jar name in the rotated `logs/*.log.gz`), not an older one.

# Registry dumps

Every ID of items, blocks, fluids, entity types, recipe types and recipe serializers, plus every item, block and fluid tag with its members. The ID guard checks generated files against these.

**After adding, removing or updating mods:**

1. Launch the game and load any world, or run `/reload` in one. `minecraft/kubejs/server_scripts/zz_dump_registries.js` runs when the world starts and on the first tick after a `/reload`, and writes `minecraft/local/dumps/*.json`. The KubeJS server log then shows `[dump] wrote 7 dump files`. Without a client, `node tools/headless-test.js run --tier full --collect-dir <dir>` with a `--commands` file of `[{"cmd": "reload", "waitFor": "\\[dump\\] wrote", "timeoutMin": 5}]` loads a world too; then copy `<dir>/dumps/*.json` into `minecraft/local/dumps/` before step 2. Both options matter: the default `test` tier leaves out the full-tier jars, whose IDs would vanish from the dumps, and without `--collect-dir` the dumps stay in the scratch server and step 2 imports the old ones. Don't collect straight into `minecraft/local`: the same reload rewrites the visualizer export. The default scratch folder `~/faetouched-headless` takes one server at a time: a run stopped at "EPERM, Permission denied: ...server\logs" while another session's server (a `java.exe`) held it (2026-11-20). Check `tasklist` for `java.exe` first, or give the run its own `--scratch <dir>` (after `setup --scratch <dir>`).
2. Run:

       powershell -ExecutionPolicy Bypass -File tools\import-dumps.ps1

   It writes sorted text files:

   | File | Contents |
   |---|---|
   | `reference/dumps/<registry>.txt` | One ID per line |
   | `reference/dumps/tag-names.txt` | One tag name per line, e.g. `#c:ingots` |
   | `reference/dumps/full/tags.txt` | Every tag with its members: `#namespace:tag [registry] -> member, member` (about 16 MB) |

   The ID guard reads only the top level of `reference/dumps/` and skips any file over 4 MB, so the full tag dump lives in `full/` and `tag-names.txt` stands in for it. To find which tags hold an ID, print only each matching line's tag and registry (`awk '/<id>/ {print $1, $2}'`), never the whole line: each line lists every member, and a plain grep for `faetouched:gas_vent` returned about 872 KB (an analyst, 2026-11-21).

   It prints when each dump was written. It warns when the dumps are older than the last change in `minecraft/mods` (load a world again, then rerun it), when a dump file wasn't written by this import, and when a top-level file is over 4 MB.
3. Commit. The diff shows exactly which IDs appeared or disappeared. The ID guard checks only new writes, so before committing, search the pack's scripts, recipes and data for each removed ID: a mod update can quietly drop the target of an existing reference (one update moved Stone Zone by +372 IDs and Every Compat by -256, 2026-10-27).

**A headless dump misses client-only IDs.** The dedicated server never loads client-only mods, and on 2026-11-24 it also lacked the pack's Multiblocked2 machine: importing its dumps removed `jei:jei_shaped`, `jei:jei_smelting` (JEI) and `faetouched:gas_vent` (block and item), which the ID guard would then block. Before importing a headless dump, back up `minecraft/local/dumps/`; after importing, read the diff's removed lines, and if any is an ID the game client has, restore the backup and `git restore` the dump files (or rerun from a client world). When the mod change adds no IDs (the three structure mods of 2026-11-24 registered none: their namespaces appeared nowhere in the server's dumps), the right result is unchanged dumps.

**A dump reflects the world it came from.** Built-in optional datapacks are switched on per world: Wall-Jump TXF ships its enchantments as `packs/enchantments`, and the 2026-11-26 import, from a world without that pack, dropped its three `#walljump:enchantable/*` tags, which the 2026-11-21 dumps had. Before blaming an update for a removed ID or tag, check whether a built-in pack supplies it (`node tools/jar.js list <jar>`, look under `packs/`), and say in the commit which world the dumps came from.

If the script can't write JSON, it logs `[DUMP]` lines instead, and the import tool reads those. Any script failure appears as a game-watch notice.

The dumps hold no worldgen registries: biome IDs and biome tags (`#c:is_swamp`, `#minecraft:is_overworld`) are never in them, so a search there that finds no biome or biome tag proves nothing (a researcher, 2026-11-20). Read biomes from `minecraft/local/visualizer/biomes/` or the mod's jar.

IDs the dumps miss (rare, e.g. registered late) go in `reference/dumps/extra-ids.txt`, each with a comment naming where it was confirmed.

# Mod facts and checks

After the mod list **and** the dumps are fresh, regenerate the per-mod facts that [Mod concepts](/playbooks/mod-concepts.md) are written from. These are descriptions, dependencies, configs, Modrinth summaries and registry counts; the counts are read from the dumps, which is why this step comes last:

    powershell -ExecutionPolicy Bypass -File tools\mod-meta.ps1

If Modrinth leaves out some projects (removed, hidden, or a wrong ID), the tool warns and names them. Those mods keep the Modrinth data of the last run.

Then run the checkers:

- `check-knowledge.ps1` lists [mod concepts](/technical/mods/index.md) whose `mods` versions no longer match.
- `check-mod-coverage.ps1` lists mods with no concept, and concepts whose `deprecated` status doesn't match the mod's enabled state. An empty mod list is an error, not a pass. It also warns about enabled mods whose required dependencies are disabled or missing (see "Mod list").

      powershell -ExecutionPolicy Bypass -File tools\check-knowledge.ps1
      powershell -ExecutionPolicy Bypass -File tools\check-mod-coverage.ps1

# Source clones

`reference/source/<dir>/` (git-ignored) holds a shallow clone of every enabled mod that publishes its source, each at the commit matching the installed version; `reference/sources.json` (in git) is the manifest: per mod, the repository and how it was found, the licence GitHub reports, the tag or branch and commit, and how the match was decided (B-091). Mods with no public source have `"match": "none"` and say where we looked.

**After every mod change**, once `modlist.ps1` has run:

    node tools/sources.js update

It re-resolves the entries whose installed version (or jar) changed, prints one line per mod, and moves only those clones to their new commit; a mod that is new gets a fresh clone. Commit `reference/sources.json` with `modlist.csv`. `tools/check-knowledge.ps1` warns while the manifest lags the mod list (it compares the two committed files); `node tools/sources.js check` tells, without downloading, which clones are missing, at the wrong commit or half-made (`--dirty` also reports edited files), and exits 1 if any are. Other commands: `resolve [--all | --unsettled | --only <ids>]` (manifest only), `sync [--only <ids>]` (clones only), `sizes`.

How a match is decided, in the `match` field:

| `match` | Meaning |
|---|---|
| `exact` | A tag names the installed version (`how` says which rule: equal, contains the version, contains its core without Minecraft and loader parts) |
| `uncertain` | No single tag: a branch named for 1.21.1, 1.21.x or 1.21 (or the version's first segment, `2101` for KubeJS, or the default branch), at its last commit before the release date from Modrinth or CurseForge. `match_kind` ending `+declared` means that commit's `gradle.properties` declares the installed version, which is close to certain; without it, the source may differ from the jar. Also used when several tags match at different commits |
| `none` | No public repository found, or only an issues-only one |
| `own` | The pack's own mod (Faetouched Fixes, in `fixes/`) |

Hand corrections go in an entry's `manual` object (`repo`, `ref`, `note` naming who decided), which `resolve` keeps; rerun `node tools/sources.js resolve --only <id>` after editing one. Read an entry's `manual.note` before its clone: C2ME's and ScalableLux's NeoForge repositories are patches over git submodules, so their clones hold the patches, not the source (B-091).

Where `resolve` finds no repository, look further by hand before accepting "none": Modrinth's source link can be wrong (LDLib2's names the LDLib 1 repository, Mowzie's Mobs' answers 404 while the author keeps `MowziesMobs-Public`), a jar's issue URL often names an issues-only repository (FTB's mods, Journeymap), and CurseForge's project endpoint (`https://www.curseforge.com/api/v1/mods/<id>`) answers 403 to scripts, so CurseForge source links are never read. `gh search repos "<mod name>"`, then keeping only a repository whose owner is the jar's author (or whose package matches the jar's classes), found 15 of B-091's 43 first "none" results; record each in `manual` with how it was confirmed (2026-12-01).

The tool writes only inside `reference/source/` and the manifest. A new clone is fetched into `.partial-<dir>` and renamed only once its checkout is verified; a folder that isn't a clone, is a clone of another repository, or has local changes is left alone and reported. Clones run with no hooks, no submodules and no LFS downloads, each with a stall and a total timeout (`--timeout-min`, default 15). Never build or run anything from a clone. Hand-made folders there that the manifest doesn't name (`mmr-src`, `mmr-create-src`, `mmr-jar`, `mmrcreate-jar`, from Modular Machinery Reborn, now disabled) are outside the tool.

**Reading source instead of bytecode.** Look up the mod in `reference/sources.json` first: `dir` is the folder, `commit` what it is at (`git -C reference/source/<dir> log -1` shows the same), `match` and `how` how sure that is. Cite a claim from an `exact` clone as source at the installed version. From an `uncertain` clone without `+declared`, say beside the claim that the source is at an uncertain version (the branch and date from `how`) and, where the claim matters, confirm it against the jar with `node tools/jar.js class`. With no clone (`none`), the jar is all there is: bytecode, intent inferred.

# Vanilla data

`reference/vanilla/` (CLAUDE.md's layout) isn't extracted on this machine (a reviewer found it missing, 2026-11-20; cause unknown, likely never done). Until it is, read vanilla data and confirm vanilla IDs in the client jar, `%APPDATA%\PrismLauncher\libraries\com\mojang\minecraft\1.21.1\minecraft-1.21.1-client.jar`, with `node tools/jar.js`.
