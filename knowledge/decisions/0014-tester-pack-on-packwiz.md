---
title: "0014 Self-Updating Tester Pack on Packwiz"
summary: Distribute tester builds via a Prism instance syncing a packwiz release built from a commit by tools/testpack.js and hosted in acemagex/faetouched-testpack.
kind: decision
status: active
updated: 2026-12-30
covers:
  - tools/testpack.js
  - tools/testpack.json
  - tools/test-testpack.js
depends_on:
  - knowledge/decisions/0004-mod-manifest-from-prism-index.md
relates_to:
  - knowledge/guides/tester-pack.md
---

# 0014 Self-Updating Tester Pack on Packwiz

## Context

Playtest friends need a Prism Launcher copy of Faetouched that syncs incremental updates without re-downloading 500 MB of jars on every change, updating only when the maintainer explicitly publishes a release.

## Decision

- **Prism pre-launch sync via `packwiz-installer-bootstrap`:** Friends import a small instance zip once; its pre-launch command compares published `index.toml` against installed files and downloads only deltas directly from Modrinth, CurseForge, and GitHub (no third-party mod jars hosted in git). Runs with its GUI window (no `-g`) so friends can see progress, quit cleanly, or play offline on errors.
- **Commit-pinned builds (`tools/testpack.js`):** Always builds from a git commit (never dirty working tree), reading enabled mods from `minecraft/mods/.index/*.pw.toml` + `reference/modlist.csv` and pack files from `tools/testpack.json`. Dev mods ship in test builds.
- **Metafile sanitization:** Rewrites Prism's empty `side = ''` to `side = "both"` (for single-player + broken CurseForge side tags) and removes CurseForge `url = ''` (packwiz-installer #77); redirects CurseForge mods to Modrinth whenever SHA-1 matches.
- **Public release repo (`acemagex/faetouched-testpack`):** Hosts only release configs, scripts, and download metafiles (read unauthenticated from `raw.githubusercontent.com`; credentials stay local/git-ignored). Publishing happens only on explicit author go-ahead ([tester pack](../guides/tester-pack.md)).
- **Preserve player settings:** `saves/`, `options.txt`, JourneyMap data, and client-preference configs (`preserve = true`) are never overwritten.

## Consequences

- Initial sync pulls ~500 MB (~266 mods, ~1,250 pack files); no-op launch checks finish in ~1.5 s.
- Preserved client configs never receive later pack edits — keep gameplay-critical settings off the preserve list.
- After Minecraft/NeoForge loader updates in Prism 11, friends accept the update prompt, close, and relaunch once so the new loader activates (read in Prism 11.1.1's launch steps, untested).

## Revisit If

- Testers move to a shared dedicated server (requiring true client/server side splitting), a CurseForge author disables third-party downloads, or Prism 12's Pre-Load hook ships. That hook makes a loader change take effect on the same launch, but it also runs before Prism installs Java, so `$INST_JAVA` may be empty on a first launch.

## Sources

- Archived v1 ADR: [0014-tester-pack-on-packwiz.md](../archive/decisions-v1/0014-tester-pack-on-packwiz.md) (source audits of `packwiz-installer 0.5.14` and Prism Launcher 11.1.1).
