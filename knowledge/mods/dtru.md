---
type: Mod
title: Dynamic Trees for Regions Unexplored
description: Dynamic Trees compat for Regions Unexplored.
resource: https://modrinth.com/mod/IOcN8dvy
tags: [worldgen, decoration]
mods: { dtru: "1.1.2" }
integrates: [dynamictrees, dynamictreesplus, regions_unexplored]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
files: [../../minecraft/kubejs/assets/dtru/models/block/mushroom/]
sources:
  - id: jar
    resource: ../../minecraft/mods/dtru-1.1.2.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/dynamic-trees-ru
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: latestlog
    resource: ../../minecraft/logs/latest.log
    title: Game log of the 2026-10-30 15:38 session (rotates at the next launch; not in git)
  - id: rujar
    resource: ../../minecraft/mods/regions-unexplored-0.6.3-neoforge-21.1.jar
    title: Installed Regions Unexplored jar, its assets/regions_unexplored/textures/block/ listing
---

# What it adds

- A NeoForge port of the compatibility mod between Dynamic Trees and Regions Unexplored.[^jar][^modrinth]
- Registers 64 items and 188 blocks.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Dynamic Trees](/mods/dynamictrees.md), [Regions Unexplored](/mods/regions_unexplored.md)
- **Optional / integrates with:** [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Integration points

- [Dynamic Trees](/mods/dynamictrees.md): an addon, with tree families, species and worldgen data for Dynamic Trees and tags under its namespace.[^meta][^jar]
- [Dynamic Trees Plus](/archive/mods-legacy/dynamictreesplus.md): optional; its bioshroom species and mushroom and cactus worldgen use Dynamic Trees Plus mushroom and cactus types.[^jar]
- [Regions Unexplored](/mods/regions_unexplored.md): a compat mod between it and Dynamic Trees; its tree data references Regions Unexplored content throughout.[^modrinth][^jar]
- Its leaves are blocks with no item (188 blocks against 64 items), which causes harmless Chipped tag warnings; see [Every Compat](/archive/mods-legacy/everycomp.md).[^meta]

# Pack overrides

**Glowing bioshroom textures (2026-11-19).** dtru 1.1.2's cap models for the blue, pink and green bioshrooms, large and small, name `regions_unexplored:block/<colour>_bioshroom_block_glowing`, but Regions Unexplored 0.6.3 calls those textures `glowing_<colour>_bioshroom_block` (yellow kept the old name), so the caps' undersides and centres showed the missing texture; a test launch logged the warnings on 2026-11-19.[^jar][^rujar] The pack overrides the ten affected models (`*_cap_inside` and `*_cap_center_age0`; there is no small green bioshroom) in `minecraft/kubejs/assets/dtru/models/block/mushroom/`: each is dtru's own file with only the texture name changed, and no texture is copied. The same old names also sit in dtru's `trees/dtru/cap_properties/*.json` (`texture_overrides.inside_face`); the cap blockstates use only the static models, so those are left alone, and what they feed wasn't traced.

**When dtru or Regions Unexplored is updated:** read the new dtru's `assets/dtru/models/block/mushroom/*_bioshroom_cap_inside.json`, or check that RU still ships `glowing_blue_bioshroom_block.png` and lacks `blue_bioshroom_block_glowing.png`. If dtru names the textures RU ships, delete the pack's ten models with `tools\recycle.ps1` and remove this section; if RU renamed them back, the same. Then launch once and look for "Missing textures in model dtru:" in `minecraft/logs/latest.log`.

# Test pack

`test`: adds 64 items, 188 blocks, no recipe types.

# Open questions

- latest.log: 4 "Error whilst loading type Family" lines: a sound type named after cherry wood could not be found. Still possible.[^latestlog]
- latest.log: 2 "Error constructing Species" lines (`TypedRegistry`), each falling back to the default type: its willow found no type for Dynamic Trees' swamp oak, and its oak poplar found no type for its own poplar. Still seen in latest.log of 2026-11-23.[^latestlog]

[^jar]: Installed jar `dtru-1.1.2.jar`, META-INF/neoforge.mods.toml (description, dependencies) and its tree data.
[^modrinth]: Modrinth project summary for `dynamic-trees-ru`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^latestlog]: `minecraft/logs/latest.log` (session started 2026-10-30 15:38), ERROR and FATAL lines counted 2026-11-03.
[^rujar]: `regions-unexplored-0.6.3-neoforge-21.1.jar`, listed with `node tools/jar.js list` on 2026-11-19: `glowing_blue_bioshroom_block.png`, `glowing_pink_bioshroom_block.png`, `glowing_green_bioshroom_block.png` and `yellow_bioshroom_block_glowing.png`, no `blue_`, `pink_` or `green_bioshroom_block_glowing.png`.
