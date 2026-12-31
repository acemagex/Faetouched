---
title: Dynamic Trees for Regions Unexplored
summary: Dynamic Trees compat for Regions Unexplored.
kind: reference
status: active
updated: 2026-12-31
covers:
  - minecraft/kubejs/assets/dtru/models/block/mushroom/**
  - minecraft/trees/dtru/families/**
---

# Dynamic Trees for Regions Unexplored

**Mod ID:** `dtru` `1.1.2` (`dtru-1.1.2.jar`)

## What it adds

- A NeoForge port of the compatibility mod between Dynamic Trees and Regions Unexplored.
- Registers 64 items and 188 blocks.

## Role in the pack

No pack-specific role decided yet.

## Dependencies

- **Requires:** [Dynamic Trees](dynamictrees.md), [Regions Unexplored](regions_unexplored.md)
- **Optional / integrates with:** [Dynamic Trees Plus](../../../archive/mods-legacy/dynamictreesplus.md)

## Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

## Integration points

- [Dynamic Trees](dynamictrees.md): an addon, with tree families, species and worldgen data for Dynamic Trees and tags under its namespace.
- [Dynamic Trees Plus](../../../archive/mods-legacy/dynamictreesplus.md): optional; its bioshroom species and mushroom and cactus worldgen use Dynamic Trees Plus mushroom and cactus types.
- [Regions Unexplored](regions_unexplored.md): a compat mod between it and Dynamic Trees; its tree data references Regions Unexplored content throughout.

## Pack overrides

**Glowing bioshroom textures (2026-11-19).** dtru 1.1.2's cap models for the blue, pink and green bioshrooms, large and small, name `regions_unexplored:block/<colour>_bioshroom_block_glowing`, but Regions Unexplored 0.6.3 calls those textures `glowing_<colour>_bioshroom_block` (yellow kept the old name), so the caps' undersides and centres showed the missing texture; a test launch logged the warnings on 2026-11-19. The pack overrides the ten affected models (`*_cap_inside` and `*_cap_center_age0`; there is no small green bioshroom) in `minecraft/kubejs/assets/dtru/models/block/mushroom/`: each is dtru's own file with only the texture name changed, and no texture is copied. The same old names also sit in dtru's `trees/dtru/cap_properties/*.json` (`texture_overrides.inside_face`); the cap blockstates use only the static models, so those are left alone, and what they feed wasn't traced.

**When dtru or Regions Unexplored is updated:** read the new dtru's `assets/dtru/models/block/mushroom/*_bioshroom_cap_inside.json`, or check that RU still ships `glowing_blue_bioshroom_block.png` and lacks `blue_bioshroom_block_glowing.png`. If dtru names the textures RU ships, delete the pack's ten models with `tools\recycle.ps1` and remove this section; if RU renamed them back, the same. Then launch once and look for "Missing textures in model dtru:" in `minecraft/logs/latest.log`.

**The bioshrooms' trunks sound like stems.** dtru 1.1.2 gives its four bioshroom families the sound `CHERRY_WOOD`, a name Dynamic Trees doesn't know, so it logged four errors and the trunks sounded like oak. `minecraft/trees/dtru/families/<colour>_bioshroom.json` is the mod's own file with `STEM`, the sound Dynamic Trees gives its crimson and warped trunks. (The stems of Regions Unexplored have the game's `NETHER_WOOD`, which Dynamic Trees doesn't know either.) Such a file replaces the mod's whole file.

**When dtru or Dynamic Trees is updated:** hold the four files against dtru's own (`node tools/jar.js read dtru trees/dtru/families/blue_bioshroom.json`) and take over what changed. If its `sound` is then one that Dynamic Trees knows (no `Could not get sound type` in the log without ours), recycle ours.

## Test pack

`test`: adds 64 items, 188 blocks, no recipe types.

## Open questions

- latest.log: 2 "Error constructing Species" lines (`TypedRegistry`), each falling back to the default type: its willow found no type for Dynamic Trees' swamp oak, and its oak poplar found no type for its own poplar. Still seen in latest.log of 2026-11-23.

## Sources

- Installed jar `dtru-1.1.2.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/kubejs/assets/dtru/models/block/mushroom/**`.
