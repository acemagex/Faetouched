---
type: Mod
title: Just Enough Items (JEI)
description: Item and recipe viewer, kept alongside EMI so JEI-only mods still show recipes.
resource: https://modrinth.com/mod/u6dRKJwZ
tags: [recipe-info, library, utility]
mods: { jei: "19.76.1.484" }
integrates: []
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/jei-1.21.1-neoforge-19.76.1.482.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/jei
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
  - id: cl
    resource: https://modrinth.com/mod/jei/changelog
    title: JEI 19.70.0.468 to 19.76.1.482 changelogs, read 2026-11-26
files: [../../../minecraft/config/jei/, ../../../minecraft/config/jei/server/world/default/jei-server.ini]
---

# What it adds

- An item and recipe viewing mod, built for stability and performance.[^jar]
- Since 19.71 it no longer bundles MezzConfig: it requires the standalone [MezzConfig](/mods/mezzconfig.md) jar. 19.71 to 19.76 also added a quick menu built on MezzConfig's GUI and many API additions; these builds are on Modrinth's beta channel.[^meta][^cl]

# Role in the pack

Runs alongside [EMI](/mods/emi.md), the pack's recipe viewer. It is installed so mods that only integrate with JEI still show their recipes in EMI; see the EMI concept for the setup and open questions.

# Dependencies

- **Requires:** [MezzConfig](/mods/mezzconfig.md), `mezz_config` [0.6.10,1.0.0), no longer nested in the jar (19.76.1.482's `neoforge.mods.toml`, read 2026-11-26).[^meta]

# Config

- [minecraft/config/jei/](../../../minecraft/config/jei/)
- [minecraft/config/jei/server/world/default/jei-server.ini](../../../minecraft/config/jei/server/world/default/jei-server.ini) - default server settings (cheat-mode permissions). JEI 19.70 reads it, then each world's own `saves/<world>/serverconfig/jei/jei-server.ini` (written on that world's first load), which wins; editing the default doesn't change existing worlds.[^mezz]
- [minecraft/config/jei-server.toml](../../../minecraft/config/jei-server.toml) - the pre-migration copy of the same settings (unchanged since 2026-10-09); JEI 19.70 no longer reads it.[^jar]

# Integration points

- None found: the plugins inside the jar cover only JEI itself, vanilla and NeoForge.[^jar] Other mods integrate the other way, by shipping JEI plugins; EMI reads those (see Role in the pack). Among the mods added on 2026-10-29, [The Twilight Forest](/mods/twilightforest.md), [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md) ship JEI plugins (see their concepts).

# Test pack

`light`: Create and other mods ship JEI plugins only, so EMI shows their recipes only with JEI. Pinned, pending the author's confirmation.

# Open questions

- Is JEI's own interface hidden while EMI is present? The EMI concept tracks this.
- latest.log: JEI's `PluginCallerTimerRunnable` logged at ERROR, twice, that its own plugin was still registering ingredients after several seconds (and 6 times for [Mending Rework](/mods/mendingrework.md)'s plugin registering recipes): slow loading, not a failure. Still possible.[^latestlog]

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for `jei`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
[^mezz]: [MezzConfig](/mods/mezzconfig.md) 0.6.9 (`mezz_config-1.21.1-neoforge-0.6.9-standalone.jar`), which runs JEI's server config: `ServerConfigPathResolver` names the default and per-world paths, and `ConfigSchema.loadFiles` loads the default first, then the world file.
[^cl]: JEI changelogs from 19.70.0.468 to 19.76.1.482 on Modrinth (commit lists), read 2026-11-26.
