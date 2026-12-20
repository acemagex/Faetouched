---
type: Decision
title: 0004 Mod manifest from Prism's metadata
description: Track mods/.index and a generated mod list instead of jars; packwiz deferred.
tags: [setup, git, mods]
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-23T20:02:55Z }
files: [../../tools/modlist.ps1, ../../reference/modlist.csv]
verified: { by: human:acemagex, at: 2026-10-09T19:31:43Z }
---

# Context

The mod jars total about 500 MB and don't belong in git. Something still has to record which mods and versions the pack uses.

# Decision

- Track `minecraft/mods/.index/`. Prism writes a packwiz-format `.pw.toml` file there for each mod it installs, with its source, version and hash.
- Track `reference/modlist.csv`, generated from the jars by `tools/modlist.ps1`. It adds mod IDs and enabled state, and covers jars Prism didn't install.
- Hold off on packwiz itself until the pack needs distribution builds.

# Consequences

- Rerun the script after every mod change. The CSV diff then shows exactly what changed.
- Jars added by hand have no download source on record. Note where they came from in the relevant concept.

# Revisit if

- The pack gets public releases or server builds. Packwiz or Prism's export then becomes the build step.

# Later

- 2026-11-23: the friends' test pack is the first distribution build. [0014](/decisions/0014-tester-pack-on-packwiz.md) builds packwiz releases from these `.pw.toml` files with `tools/testpack.js` (no packwiz binary), rewriting the two Prism habits the installer rejects. A jar added by hand, with no `.pw.toml`, now stops the build: give it metadata before it can ship.
