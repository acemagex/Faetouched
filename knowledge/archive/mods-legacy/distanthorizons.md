---
type: Mod
title: Distant Horizons
description: Generates and renders simplified terrain beyond the normal view distance at low performance cost.
resource: https://modrinth.com/mod/uCdwusMi
tags: [performance, optimization, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/DistantHorizons-3.3.3-1.21.1-fabric-neoforge.jar.disabled
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/distanthorizons
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: history
    resource: ../../../reference/modlist.csv
    title: reference/modlist.csv as of the project's first commit 32591bb (2026-10-09), read with git show
files: [../../../minecraft/config/DistantHorizons.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 3.3.3, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# Tried again and switched off: 3.5.0

Added by the author on 2026-12-25 as a trial and switched off by them on 2026-12-26, for smoothness; the jar stays, disabled. Measured with the whole pack in [Distant Horizons 3.5.0 with the whole pack](../../../reference/research/2026-12-25-distant-horizons.md):

- It works with shaders (since Faetouched Fixes 1.28.0) and with Immersive Portals. Far Dynamic Trees look right.
- Flight over new land is not as smooth as without it at any setting tried. The best: its own land making off, distance 128, two threads, and Faetouched Fixes 1.30.0 (`fixes/docs/beside-distant-horizons.md`).
- Its updater is on by default (`enableAutoUpdater`); the pack wants it off.
- The rest of this page describes version 3.3.3.

# What it adds

- Generates and renders simplified terrain beyond the normal view distance, so players can see much farther without a large performance cost.[^jar]
- Modrinth lists it as a render-distance optimisation; client and server sides are both optional.[^modrinth]
- The jar is a combined Fabric and NeoForge build for 1.21.1.[^jar]

# Role in the pack

No pack-specific role decided yet.

# Config

- [DistantHorizons.toml](../../../minecraft/config/DistantHorizons.toml)

# Why it's disabled

Reason not recorded. The mod is disabled in the pack (its jar file ends in .disabled), but the log, Now, the decisions and git history give no reason. It is not among the nine mods that commit 5eb630f disabled: it was already disabled when the project's history begins, since the first commit's mod list has its jar as `.disabled`.[^history] [Now](/now.md) mentions it as disabled among the ground-fog checks after the 2026-10-26 update, but as a state, not a reason.

# Open questions

- Why it is disabled: reason not recorded.
- Whether it stays after the trial is undecided.

[^jar]: Installed jar DistantHorizons-3.3.3-1.21.1-fabric-neoforge.jar.disabled, mod metadata.
[^modrinth]: Modrinth project summary for distanthorizons, as stored in reference/mod-meta.json.
[^history]: `git show 32591bb:reference/modlist.csv`, the project's first commit (2026-10-09), read 2026-11-03.
