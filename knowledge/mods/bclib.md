---
type: Mod
title: "BCLib: New Dawn"
description: Library for the BetterX mods (BetterEnd, BetterNether), with the alloying and anvil recipe types they use.
resource: https://modrinth.com/mod/7bdKEtKC
tags: [library, utility, worldgen]
mods: { bclib: "21.0.35" }
integrates: [emi]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/bclib-21.0.30.jar
    title: Installed jar, mod metadata, en_us.json, data files and integration classes
  - id: modrinth
    resource: https://modrinth.com/mod/bclib-neoforge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: dumps
    resource: ../../reference/dumps/
    title: Registry dumps (entity_type.txt, recipe_type.txt)
  - id: crash1
    resource: ../../minecraft/crash-reports/crash-2026-10-29_16.23.17-fml.txt
    title: Crash report crash-2026-10-29_16.23.17-fml.txt (not in git)
  - id: crash2
    resource: ../../minecraft/crash-reports/crash-2026-10-29_16.24.23-fml.txt
    title: Crash report crash-2026-10-29_16.24.23-fml.txt (not in git)
files: [../../minecraft/config/bclib/client.json, ../../minecraft/config/bclib/main.json]
---

# What it adds

- A library for BetterX team mods.[^jar] Modrinth describes it as an unofficially maintained continuation of BCLib for Fabric and NeoForge, providing core utilities and shared functionality for BetterX mods.[^modrinth]
- Two recipe types: `bclib:alloying` (two ingredients into one result; [BetterEnd](/mods/betterend.md)'s End Stone Smelter runs them) and `bclib:smithing` (anvil recipes that need an anvil of a given level and a hammer of a given tier; EMI shows them as "Anvil (Level 0)" to "Anvil (Level V)").[^dumps][^jar]
- One entity type, `bclib:chair`.[^dumps]
- Bonemeal block tags for netherrack, end stone and obsidian, and a recipe config file in its data.[^jar]
- Bundles MixinExtras.[^meta]

# Role in the pack

A library: [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md) need it.[^meta] Their own role is open (B-013).

# Dependencies

- **Requires:** [WorldWeaver: New Dawn](/archive/mods-legacy/wover.md), [WunderLib: New Dawn](/archive/mods-legacy/wunderlib.md).[^meta]
- **Required by:** [BetterEnd: New Dawn](/mods/betterend.md), [BetterNether: New Dawn](/mods/betternether.md).[^meta]
- **Optional / integrates with:** [EMI](/mods/emi.md).[^meta]
- **Bundled in the jar** (plain text): MixinExtras.[^meta]

# Config

- [client.json](../../minecraft/config/bclib/client.json): custom fog rendering, thick Nether fog, fog density, and the "survives on" hint in tooltips. `fog_density` is 0.3, down from 1.0 (the author's call, 2026-10-30): the Nether's fog hid most of the view in the biome shots ([decision 0010](/decisions/0010-pack-visualizer.md)). It applies in normal play too. BCLib's custom fog replaces the vanilla setup, so NeoForge's fog event doesn't fire where it applies.[^fog] It applies on land everywhere except where all nearby biomes carry WorldWeaver biome data (only BetterEnd's and BetterNether's do here), so in the overworld and Twilight's dimension too: B-035's spooky-forest fog script and Twilight's own fog never run, and the author keeps it so (2026-11-18; read in the jar by a reviewer, see the "Fog" bullet in [Twilight biomes in the overworld](/archive/proposals/twilight-biomes-overworld.md), "Build, slice 1").
- [main.json](../../minecraft/config/bclib/main.json): `apply_patches`.

# Integration points

- [EMI](/mods/emi.md): an EMI plugin with alloying and anvil recipe categories.[^jar][^meta]
- Outside the pack: Mod Menu, and an `obe` integration folder.[^jar]

# Test pack

`test`: adds 1 entity type; its 2 recipe types (`bclib:alloying`, `bclib:smithing`) are not on the closed light list, and neither is BetterEnd's `betterend:infusion`, and they stay off it since the author's call (2026-11-18) is to disable and hide those machines (not done yet), so these recipe types won't feed pack chains; also required by BetterEnd and BetterNether, which are in the test pack.

# History

Disabled in commit 5eb630f (2026-10-09) together with BetterEnd, BetterNether, WorldWeaver, WunderLib and the two Dynamic Trees addons for them, with no reason recorded. Re-enabled by the author on 2026-10-29, at 21.0.28, together with the mods that need it and its own libraries.

# Open questions

- Which biomes, if any, still get vanilla fog with BCLib's custom fog on (two session claims disagree)? In game: a KubeJS fog event in the overworld against the Nether (the worldgen analyst's test T7). The mechanism is under "Config" and in the fog footnote.
- Not yet tested in game at 21.0.28.
- The mod was re-enabled before its libraries: it required WorldWeaver and WunderLib (the second crash only WorldWeaver), neither installed. Not possible with the current mod list: WorldWeaver 21.0.30 and WunderLib 21.0.11 are installed.[^crash1][^crash2]

[^jar]: Installed jar `bclib-21.0.28.jar`: mod metadata, `en_us.json` (EMI category names), `data/bclib/` and `integration/` classes.
[^fog]: Installed jar `bclib-21.0.28.jar`: `FogRendererMixin` injects at the head of `setupFog`, cancellable; seen in game 2026-10-30.
[^modrinth]: Modrinth project summary for `bclib-neoforge`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, `required_by`, compat folders, bundled jars, registry counts and config files.
[^dumps]: `reference/dumps/`: `bclib:` entity and recipe type IDs.
[^crash1]: `minecraft/crash-reports/crash-2026-10-29_16.23.17-fml.txt`, read 2026-11-03.
[^crash2]: `minecraft/crash-reports/crash-2026-10-29_16.24.23-fml.txt`, read 2026-11-03.
