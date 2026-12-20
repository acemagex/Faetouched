---
type: Mod
title: Icon Exporter
description: Batch-exports inventory-style PNG icons of items and fluids; the icon source for the pack visualizer.
resource: https://modrinth.com/mod/8KCmS7Bd
tags: [pack-tooling]
mods: { iconexporter: "1.4.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/iconexporter-1.21.1-neoforge-1.4.2-220.jar
    title: Installed jar, META-INF/neoforge.mods.toml, lang file and the strings in its command and export classes
  - id: modrinth
    resource: https://modrinth.com/mod/icon-exporter
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: research
    resource: ../../../reference/research/2026-10-27-visualizer-research.md
    title: "Researcher report (2026-10-27): icon exporters for the pack visualizer"
  - id: decision
    resource: /decisions/0010-pack-visualizer.md
    title: Decision 0010, the pack visualizer, with the author's choice of icon exporter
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
files: [../../../minecraft/config/iconexporter-common.toml]
---

# What it adds

- A client-side developer tool that exports item and block icons to image files.[^jar][^modrinth] `/iconexporter export [size]` renders every item the way it looks in an inventory slot and saves each one as a PNG; the size defaults to the config's `defaultScale`.[^jar][^config]
- Output goes to `minecraft/icon-exports-x<size>/`, one file per item, named `<modid>__<itemid>.png`. Fluids are exported too, as `fluid__<modid>__<fluidid>.png`, and items carrying data components get the components written into the file name.[^jar][^export]
- The export can be limited to one mod, by mod ID or by a regex.[^jar][^research]
- `/iconexporter exportmetadata` writes `icon-exports-metadata.json`, with each entry's display name, mod name and image file name.[^jar][^research]
- **Limit:** it only exports items that appear in a creative tab (it walks the creative tabs' display items), so an item hidden from every tab gets no icon.[^jar][^research]
- Registers no items, blocks, fluids or entities, so the registry dumps are unchanged by it.[^meta]

# Role in the pack

A developer tool for the [pack visualizer](/decisions/0010-pack-visualizer.md), not part of gameplay: the author chose it on 2026-10-27 to supply the visualizer's item icons.[^decision]

- The author ran a 32 px export on 2026-10-27: 39,034 PNGs in `minecraft/icon-exports-x32/`, 68 of them fluids and 981 item variants with data components in their names.[^export]
- The `icon-exports-x<size>/` folders are git-ignored by the default-deny rule for `minecraft/` in `.gitignore`, and must stay so: they are generated, large, and made again whenever the mods change.
- The metadata export was not run and isn't used for now.
- Items outside every creative tab will need the visualizer's flat-texture fallback.[^decision]

Known issue:

- **Intermittent launch crash (2026-10-27).** The first launch after adding Icon Exporter and [Cyclops Core](/mods/cyclopscore.md) crashed during loading with "Duplicate client extensions registration for create:cardboard_helmet", raised by [Create](/mods/create.md) during NeoForge's client-extension registration.[^crash] A relaunch with the same mods loaded normally, so it is intermittent.
- **Cause:** not this mod's code; traced from source and not proven in this pack: [Azimuth API](/mods/azimuth.md) 1.4.10's mixin `fix.RegistrateOTERFix` can flush Create's queued client-extension listeners twice, which gives the duplicate registration.[^azimuth] [Azimuth](/mods/azimuth.md) "Known issues" holds the trace, the patch and the author's plan to wait. It recurred: four more crash reports with the same error (2026-11-20 08:49 and 20:38, 2026-11-21 10:36 and 18:14). An earlier note here blamed a race in Registrate's `OneTimeEventReceiver` (issue #94 open, its fix PR #95 not merged);[^issue94][^pr95] the Azimuth trace replaces it. Icon Exporter's jar never references Registrate,[^jar] and neither does Cyclops Core's (see [its concept](/mods/cyclopscore.md)).
- **Fix:** relaunch the game.

# Dependencies

- **Requires:** [Cyclops Core](/mods/cyclopscore.md).[^meta]

# Config

- [iconexporter-common.toml](../../../minecraft/config/iconexporter-common.toml): `defaultScale`, the icon size in px when the command gives none (32), and `fileNameHashComponents`, which hashes data components into the file name and also writes their full contents to a side `.txt` file (off).[^config]

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen; a client-side export tool.

# Open questions

- Modrinth marks it required on both client and server, but the export is client-side. A dedicated server boots without it: the test-tier runs of 2026-11-13 left out the tier-full list, Icon Exporter among them ([test packs](/playbooks/test-pack.md)), and passed; the full-tier run loaded it on the server too. No client has joined a server, so whether a client with it can join a server without it is untested.[^modrinth]
- The exact path to the duplicate registration is unproven: see [Azimuth](/mods/azimuth.md) "Known issues" for the cause, the patch and the author's call to wait. If the crash keeps coming back, test the patch.
- How its block renders look in the visualizer is not yet checked.[^decision]

[^jar]: Installed jar `iconexporter-1.21.1-neoforge-1.4.2-220.jar`, read 2026-10-27: `META-INF/neoforge.mods.toml` (author rubensworks, MIT, requires cyclopscore 1.25.1 or later), `en_us.json`, and the strings in `CommandExport`, `CommandExportMetadata`, `ScreenIconExporter`, `ImageExportUtil` and `IconExporterHelpersNeoForge` (the `export` and `exportmetadata` commands, the `icon-exports-x` folder, `icon-exports-metadata.json`, the creative-tab walk, the mod ID and regex filters). No class references Registrate.
[^modrinth]: Modrinth project summary for icon-exporter, as stored in reference/mod-meta.json (client and server side both required).
[^meta]: reference/mod-meta.json: requires cyclopscore, no registry entries, one config file; Create's nested jars include `Registrate-MC1.21-1.3.0+67.jar`.
[^config]: `minecraft/config/iconexporter-common.toml`, read 2026-10-27.
[^export]: `minecraft/icon-exports-x32/` (git-ignored), its files counted on 2026-10-27.
[^research]: `reference/research/2026-10-27-visualizer-research.md`: Icon Exporter's commands, file names, filters and the creative-tab limit (upstream issue #29).
[^decision]: [0010 Pack visualizer](/decisions/0010-pack-visualizer.md): the author's choice of Icon Exporter (2026-10-27), the flat-texture fallback and the open question on block renders.
[^crash]: `minecraft/crash-reports/crash-2026-10-27_11.57.58-client.txt` (local, not in git): an `IllegalStateException` from Create while NeoForge dispatched `RegisterClientExtensionsEvent`.
[^issue94]: Registrate issue #94, read 2026-10-27: open; on 1.21.1 NeoForge the one-time event receiver shares one `seenModBus` flag across mods, so only one mod's waiting listeners are flushed; it notes that Azimuth patches this.
[^pr95]: Registrate pull request #95, read 2026-10-27: open, not merged; changes `OneTimeEventReceiver.java` and says "Fixes #94".
[^azimuth]: Installed jar `azimuth-1.4.10.jar`: `azimuth.mixins.json` lists `fix.RegistrateOTERFix`, a mixin into Registrate's `OneTimeEventReceiver`.
