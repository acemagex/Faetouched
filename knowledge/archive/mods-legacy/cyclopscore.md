---
type: Mod
title: Cyclops Core
description: Library mod for CyclopsMC's mods (EvilCraft, Integrated Dynamics); here only Icon Exporter needs it.
resource: https://modrinth.com/mod/Z9DM0LJ4
tags: [library, utility]
mods: { cyclopscore: "1.30.4" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/cyclopscore-1.21.1-neoforge-1.30.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml, mixins.cyclopscore.json and its package and data layout
  - id: modrinth
    resource: https://modrinth.com/mod/cyclops-core
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-10-27_11.57.58-client.txt
    title: Crash report of 2026-10-27 11:57 (local, not in git)
  - id: issue94
    resource: https://github.com/tterrag1098/Registrate/issues/94
    title: Registrate issue 94, OneTimeEventReceiver with multiple mods (open)
  - id: pr95
    resource: https://github.com/tterrag1098/Registrate/pull/95
    title: Registrate pull request 95, the fix for issue 94 (open, not merged)
  - id: azimuth
    resource: ../../../minecraft/mods/azimuth-1.4.10.jar
    title: Installed Azimuth jar, azimuth.mixins.json and the RegistrateOTERFix mixin
files: [../../../minecraft/config/cyclopscore-common.toml]
---

# What it adds

- A library mod for EvilCraft, Integrated Dynamics and other CyclopsMC mods; its jar calls it their coremod.[^jar][^modrinth] Neither EvilCraft nor Integrated Dynamics is in the pack.
- Shared code for those mods: its packages cover configs, mod setup, networking, info books, client helpers, commands and game tests.[^jar]
- Four mixins of its own: three into networking and game-test hooks, one client-side into `BufferBuilder`.[^jar][^meta]
- Registers no items, blocks, fluids or entities.[^meta] Its only data, under the `cyclopscore` namespace, is an empty structure file, an info-book test file and a recipe schema.[^jar]

# Role in the pack

Library needed by [Icon Exporter](/mods/iconexporter.md), the icon tool for the [pack visualizer](/decisions/0010-pack-visualizer.md). Both were installed on 2026-10-27; no other pack mod uses it.[^meta]

Known issue:

- **Intermittent launch crash (2026-10-27).** The first launch after adding [Icon Exporter](/mods/iconexporter.md) and Cyclops Core crashed during loading with "Duplicate client extensions registration for create:cardboard_helmet", raised by [Create](/mods/create.md) during NeoForge's client-extension registration.[^crash] A relaunch with the same mods loaded normally, so it is intermittent.
- **Cause:** not this mod's code; traced from source and not proven in this pack: [Azimuth API](/mods/azimuth.md) 1.4.10's mixin `fix.RegistrateOTERFix` can flush Create's queued client-extension listeners twice, which gives the duplicate registration.[^azimuth] [Azimuth](/mods/azimuth.md) "Known issues" holds the trace, the patch and the author's plan to wait. It recurred: four more crash reports with the same error (2026-11-20 08:49 and 20:38, 2026-11-21 10:36 and 18:14). An earlier note here blamed a race in Registrate's `OneTimeEventReceiver` (issue #94 open, its fix PR #95 not merged);[^issue94][^pr95] the Azimuth trace replaces it. Cyclops Core's jar never references Registrate.[^jar]
- **Fix:** relaunch the game. [Icon Exporter](/mods/iconexporter.md) has the open questions on it.

# Dependencies

- **Required by:** [Icon Exporter](/mods/iconexporter.md).[^meta]

# Config

- [cyclopscore-common.toml](../../../minecraft/config/cyclopscore-common.toml): `devDisableMusic` and `devWorldButton`, which act only in a development environment (both on).[^config]

# Integration points

- None found.

# Test pack

`test`: its jar has a `data/cyclopscore/structure/` folder, which the rules count, though the one file in it is an empty game-test placeholder rather than worldgen.

# Open questions

- Whether a server needs it follows from Icon Exporter's own open question on server use.

[^jar]: Installed jar `cyclopscore-1.21.1-neoforge-1.30.0-1205.jar`, read 2026-10-27: `META-INF/neoforge.mods.toml` (author rubensworks, MIT, description "Coremod for Integrated Dynamics, EvilCraft and others"), `mixins.cyclopscore.json` (MixinGameTestHooks, MixinNetworkRegistry, MixinPacketDistributor; client MixinBufferBuilder), its `org/cyclops/cyclopscore/` packages, and `data/cyclopscore/` (`structure/empty.nbt`, 123 bytes; `info/test.xml`; `recipes/recipes.xsd`). No class references Registrate.
[^modrinth]: Modrinth project summary for cyclops-core, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: required by iconexporter only, no registry entries, one mixin config, one config file; Create's nested jars include `Registrate-MC1.21-1.3.0+67.jar`.
[^config]: `minecraft/config/cyclopscore-common.toml`, read 2026-10-27.
[^crash]: `minecraft/crash-reports/crash-2026-10-27_11.57.58-client.txt` (local, not in git): an `IllegalStateException` from Create while NeoForge dispatched `RegisterClientExtensionsEvent`.
[^issue94]: Registrate issue #94, read 2026-10-27: open; on 1.21.1 NeoForge the one-time event receiver shares one `seenModBus` flag across mods, so only one mod's waiting listeners are flushed; it notes that Azimuth patches this.
[^pr95]: Registrate pull request #95, read 2026-10-27: open, not merged; changes `OneTimeEventReceiver.java` and says "Fixes #94".
[^azimuth]: Installed jar `azimuth-1.4.10.jar`: `azimuth.mixins.json` lists `fix.RegistrateOTERFix`, a mixin into Registrate's `OneTimeEventReceiver`.
