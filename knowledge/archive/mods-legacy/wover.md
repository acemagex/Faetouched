---
type: Mod
title: "WorldWeaver: New Dawn"
description: An unofficial continuation of BetterX's utility library for data-driven world generation; BetterEnd and BetterNether need it.
resource: https://modrinth.com/mod/R8uGDQpB
tags: [library, utility, worldgen]
mods: { wover: "21.0.37" }
integrates: [betternether, lithostitched, regions_unexplored, terrablender]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:08Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/worldweaver-21.0.32.jar
    title: Installed jar, META-INF/neoforge.mods.toml and class names and strings (biome sources, compat classes)
  - id: modrinth
    resource: https://modrinth.com/mod/worldweaver-neoforge
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/R8uGDQpB/changelog
    title: WorldWeaver 21.0.31 and 21.0.32 (Modrinth) changelog, read 2026-11-26
files: [../../../minecraft/config/wover/client.json, ../../../minecraft/config/wover/main.json]
---

# What it adds

- An unofficially maintained continuation of the BetterX Team's utility library for Fabric and NeoForge, meant to streamline common modding tasks, especially world generation.[^modrinth] The jar describes it as simplifying data-driven world generation.[^jar]
- Its own Nether and End biome sources and chunk generator, which place biomes from WorldWeaver biome data (the format [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md) ship under `data/<namespace>/wover/worldgen/`), plus biome modifications, surface rules and world presets.[^jar]
- No registry entries.[^meta]
- 21.0.31 and 21.0.32 (2026-11): biome layouts no longer change after a server restart (which had left mismatched chunk borders), worlds outside the BetterX preset get the full BetterX Nether and End, Small End Islands no longer land on large islands, and it gained Biolith compatibility.[^cl]

# Role in the pack

A library: [BCLib](/mods/bclib.md), [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md) need it.[^meta] Their own role is open (B-013).

# Dependencies

- **Requires:** [WunderLib: New Dawn](/mods/wunderlib.md).[^meta]
- **Required by:** [BCLib: New Dawn](/mods/bclib.md), [BetterEnd: New Dawn](/mods/betterend.md), [BetterNether: New Dawn](/mods/betternether.md).[^meta]
- **Optional / integrates with:** [Lithostitched](/mods/lithostitched.md), [Regions Unexplored](/mods/regions_unexplored.md), [TerraBlender](/mods/terrablender.md), [BetterNether: New Dawn](/mods/betternether.md) (see below).

# Config

- [client.json](../../../minecraft/config/wover/client.json): `force_betterx_world_type` (true), `check_for_new_versions` (false), `prefere_modrinth`, `disable_experimental_warning` and a welcome-screen flag.
- [main.json](../../../minecraft/config/wover/main.json): `verbose` logging (true) and `force_default_world_preset` (true).
- `wover/cached.json` is its version-check cache; git ignores it (commit 5eb630f).

# Integration points

- [BetterNether: New Dawn](/mods/betternether.md): when BetterNether is loaded, its world-generator config code migrates older BetterNether generator settings.[^jar]
- [Lithostitched](/mods/lithostitched.md): a biome-source compat class.[^jar]
- [Regions Unexplored](/mods/regions_unexplored.md): a compat class that reads Regions Unexplored's biome config so its disabled biomes stay out.[^jar]
- [TerraBlender](/mods/terrablender.md): when TerraBlender is loaded, it imports TerraBlender's region and End biomes and sets TerraBlender's surface-rule category.[^jar]
- Outside the pack: compat code for Blueprint, Incision, Nether Descent, Elysium, Enderscape and Nullscape.[^jar]

# Test pack

`test`: required by [BCLib](/mods/bclib.md), [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md), which are in the test pack.

# History

Disabled in commit 5eb630f (2026-10-09) together with BCLib, BetterEnd, BetterNether, WunderLib and the Dynamic Trees addons for them, with no reason recorded. Removed from the instance on 2026-10-28 by the author during a cleanup (it was already disabled). Installed again by the author on 2026-10-29, at 21.0.30, when BetterEnd and BetterNether were re-enabled.

# Open questions

- WorldWeaver has open NeoForge 1.21.1 issues: other mods' biomes appearing in the Nether, Biomes O' Plenty toggles ignored, a crash with Biolith and TerraBlender, and Tectonic unsupported ([worldgen](/systems/worldgen.md)). Tectonic and Biolith aren't installed (Tectonic ruled out by the author, 2026-11-19), and BOP's toggles worked in the overworld (Round 2: no disabled biome in 63,001 samples; no BOP Nether toggle is off). Open: a look at the Nether in a world. The biome export of 2026-11-23 lists 37 Nether biomes, all Nether ones (BetterNether 23, BOP 5, vanilla 5, RU 4), but that is a list, not a world sample.
- **Default and BetterX give the same worlds** (since 21.0.31; read from the saves, 2026-12-03). `force_betterx_world_type` only preselects BetterX on the Create World screen, and `force_default_world_preset` only sets a dedicated server's default `level-type`;[^jar] neither changes a world made as Default. What does is 21.0.31's change, giving worlds outside the BetterX preset the BetterX Nether and End.[^cl] Each world's `data/wover-generator.nbt` records the chosen preset per dimension: New World (5) to (38), made under 21.0.30, say `wover:normal` (BetterX) for the Nether and End; (40) to (43), (57) and (58), made under 21.0.32, say `minecraft:normal` (Default) for all three, the type the author has been leaving selected. Both groups store the same generators in `level.dat` (compared in (38) and (58)): the Nether `wover:betterx` with `wover:nether_biome_source` inside a `lithostitched:injector`, the End `wover:betterx` with `wover:end_biome_source`, the overworld `minecraft:noise` with `minecraft:multi_noise` (preset overworld) inside `lithostitched:injector`. Only the stored setup was compared, not biomes sampled in a world. Other types do change the world: Amplified, Large Biomes, Superflat and Single Biome change the overworld, and Structure Dev and Faetouched Test are void test worlds. Why the preselection showed BetterX until (38) and Default from (40) on is unknown (the WorldWeaver update and the Structure Dev preset joining the `minecraft:normal` tag both came between them).

[^jar]: Installed jar `worldweaver-21.0.32.jar`: mod metadata, and class names and strings in `generator/`, `surface/` and `core/api/IntegrationCore`; for the two force settings, `entrypoint/client/LibWoverWorldGeneratorClient` (`suggestDefault` of `WOVER_WORLD`), `preset/mixin/DedicatedServerPropertiesMixin` (`level-type`) and the settings' texts in `assets/wover/lang/en_us.json` and `assets/wover-ui/lang/en_us.json` (read 2026-12-03).
[^modrinth]: Modrinth project summary for `worldweaver-neoforge`, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `requires`, `required_by`, `registry` and `configs`.
[^cl]: WorldWeaver 21.0.31 and 21.0.32 (Modrinth) changelog, read 2026-11-26.
