---
title: Longwings
summary: "Ambient butterflies and moths in many species, with nets, jars, feeders and lures for keeping them."
kind: reference
status: deprecated
updated: 2026-12-29
---

# Longwings

> **Switched off by the author on 2026-12-29;** its jar stays, disabled. This page describes it as it was in the pack.

**Mod ID:** `longwings` `0.9.5` (`Longwings-v0.9.5-1.21.1-NeoForge.jar`)

## What it adds

- Butterflies and moths, plus blocks and items for butterfly keeping.
- Two entity types, `longwings:butterfly` and `longwings:moth`; the lang file names 61 butterfly species and 25 moth species (Monarch, Blue Morpho, Brimstone, Luna Moon Moth, Atlas Moth and more).
- Spawns from two NeoForge biome modifiers across overworld biomes: butterflies singly (weight 9), moths in groups of 1 to 3 (weight 8). A biome banlist tag keeps them out of oceans, rivers, beaches and mushroom fields.
- Keeping gear: a catching net, glass jars, netting, butterfly feeders, sugar-water and honey-water bowls, fruit butterfly brews, drip-lures, eggs and a Butterfly & Moth Handbook. Registers 25 items and 21 blocks, and two recipe serializers of its own (`longwings:empty_bottle_custom`, `longwings:handbook_duplicate`).
- Its tags name blocks butterflies feed on, land on and puddle on, light sources moths seek, and crops that resist or are banned from pollination.

## Role in the pack

Chosen by the author for atmosphere ([0011 Fae and fantasy mobs](../../decisions/0011-fae-and-fantasy-mobs.md), 2026-10-29): ambient butterflies and moths for the fae realm, standing in for Whisperwoods' moths, which have no 1.21.1 build. Its defaults are kept for now.

## Dependencies

- It requires no other pack mod, and no pack mod requires it.

## Config

No config files: none in `minecraft/config/` or `defaultconfigs/` under its name or any other, and the jar has no config classes. Its spawns are changed through its biome modifiers and the `longwings_biome_banlist` biome tag, by datapack.

## Integration points

- None found.

## Test pack

`test`: adds 25 items, 21 blocks, 2 entity types, no recipe types.

## Open questions

- What pollination does to crops (its tags name pollination-resistant and pollination-banned crops); not read.
- Not yet tested in game.
- latest.log: 2 "Invalid path in pack" lines (`net.minecraft.Util`) for a moth texture whose file name contains a space (hummingbird clearwing); the texture is ignored. Still seen in latest.log of 2026-11-23 (both lines, for `longwings:textures/entity/moth/hummingbird _clearwing.png`).

## Sources

- Installed jar `Longwings-v0.9.5-1.21.1-NeoForge.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
