---
type: Mod
title: Amendments
description: Configurable tweaks to many vanilla blocks, such as potion-mixing cauldrons and wall lanterns.
resource: https://modrinth.com/mod/6iTJugQR
tags: [building]
mods: { amendments: "1.21-2.3.6" }
integrates: [alexscaves, create, farmersdelight, supplementaries, suppsquared]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:04Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/amendments-1.21-2.3.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/amendments
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/6iTJugQR
    title: Modrinth project page text (body field)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/6iTJugQR/changelog
    title: Amendments 2.2.6 to 2.3.1 changelogs, read 2026-11-26
  - id: signs
    resource: ../../../minecraft/mods/amendments-1.21-2.3.1-neoforge.jar
    title: Installed jar, sign models, sign blockstate templates and WallSignBlockMixin, read 2026-12-09 for B-128
files: [../../../minecraft/config/amendments-client.toml, ../../../minecraft/config/amendments-common.toml]
---

# What it adds

- A configurable mod of tweaks to existing vanilla blocks, giving them more function and better visuals without adding new features.[^page]
- Its page lists cauldrons that store any liquid and mix potions and dyes, wall lanterns, skull piles and a better lectern screen.[^page]
- Merges the author's earlier mods Carpeted Stairs, Better Lilypads, Better Jukeboxes and some Supplementaries features, so those are not needed.[^page]
- 2.3.0 added a treading-water swim for players standing on a water surface (`misc.treading_water_swim`), held-container pickup (`held_container_pickup`, off hand by default) and a wall form of Supplementaries' new redstone lantern (`amendments:supplementaries/wall_redstone_lantern`).[^cl]
- Registers 47 blocks, 2 items, 3 entity types and a recipe type (registry dumps, 2026-11-26).[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Requires:** [moonlight](/mods/moonlight.md).

# Config

- [minecraft/config/amendments-client.toml](../../../minecraft/config/amendments-client.toml): client settings
- [minecraft/config/amendments-common.toml](../../../minecraft/config/amendments-common.toml): common settings
- 2.3.x moved the torch and lily pad options under `misc` with their values kept, and renamed the client's hotbar `opaque_behavior` to `layer` (`AUTO`); the first launch on 2.3.1 rewrote both files (2026-11-26).[^cl]
- `[sign] pixel_consistent = true` with an empty `sign_blacklist` is what the pack's sign outlines for [Highlight](/mods/highlight.md) are drawn for (`tools/sign-outlines.js` writes them into `minecraft/kubejs/assets/minecraft/resourcefullib/highlights/` from this mod's sign models, B-128): turning it off, or listing a vanilla wood's sign, brings vanilla's board back for those signs, and their outline then sits 1 1/3 px below the board's top; rerun the tool and check it after an Amendments update.[^signs]

# Integration points

- [Create](/mods/create.md): tags some of its blocks and items into Create's `create:safe_nbt` and `create:upright_on_belt` tags.[^meta][^jar]
- [Farmer's Delight](/mods/farmersdelight.md): compat code lets Farmer's Delight knives cut slices from cakes and handles its canvas signs.[^jar]
- [Supplementaries](/mods/supplementaries.md): compat code for Supplementaries' faucets (cauldron conversion), ropes, sticks, sconces and candle holders, plus tags under the `supplementaries` namespace (column shapes, falling lantern blacklist).[^meta][^jar]
- [Alex's Caves](/mods/alexscaves.md): `LiquidCauldronBlock` calls `AlexCavesCompat` (acid in cauldrons); read from the 2.2.5 jar (2026-11-25).[^jar]
- [Supplementaries Squared](/mods/suppsquared.md): `WallLanternTextureGen` maps `suppsquared:crimson_lantern` to a wall-lantern mount, the only tie found in the 2.2.5 jar (2026-11-25).[^jar]
- Also has compat for Apotheosis, Lychee, Quark, Etched, Flan, Shimmer, Soul-Fired, Thin Air, Cave Enhancements, Blueprint and Polytone (coloured light for candle skulls, liquid cauldrons and wall lanterns, with coloured-light packs only), and checks for Rats, Caverns & Chasms, Torch Slabs and Buzzier Bees, none of which are in the pack.[^jar]
- It also checks for Flywheel, which Create bundles, but in 2.2.5 nothing reads that check, so it does nothing.[^jar][^meta]

# Test pack

`light`: registers the `amendments:cauldron_crafting` recipe type (cauldron crafting).

# Open questions

- Not yet tested in game: which tweaks are worth keeping on.
- Its compat handler also sets flags for Supplementaries Squared and Configured by `isModLoaded`; read from the 2.2.5 jar (2026-11-25), nothing reads the Configured flag, so Configured stays out of `integrates`.

[^jar]: Installed jar `amendments-1.21-2.2.5-neoforge.jar`: mod metadata, compat code and data (reread 2026-11-17 and 2026-11-25).
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^page]: Modrinth project page text, summarised.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^cl]: Amendments 2.2.6 to 2.3.1 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
[^signs]: Installed jar `amendments-1.21-2.3.1-neoforge.jar`: `assets/amendments/models/block/signs/` (a post 7-9 x 0-7 x 7-9 and a board 0-16 x 7-16 x 7-9 px; wall board 0-16 x 4-13 x 14-16), the `sign_oak` and `sign_oak_wall` blockstate templates every wood's signs are generated from, and `WallSignBlockMixin`; read 2026-12-09 for B-128.
