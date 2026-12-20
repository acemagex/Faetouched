---
title: GeckoLib 4
summary: "Animation engine for 3D keyframe animations of entities, blocks, items and armor."
kind: reference
status: active
updated: 2026-12-20
---

# GeckoLib 4

**Mod ID:** `geckolib` `4.9.6` (`geckolib-neoforge-1.21.1-4.9.6.jar`)

## What it adds

- Animation engine with complex 3D keyframe-based animations, over 30 easings, concurrent animations, and sound, particle and event keyframes.
- Used for entities, blocks, items and armor.

## Role in the pack

The animated renderer for showpiece [Multiblocked2](mbd2.md) machines ([MBD2 Machine Design](../../mbd2/mbd2-machine-design.md)) and custom [EntityJS](entityjs.md) creatures (paired with [Tendon](../../suite-bridges/suite-tendon.md) IK); export rules (`4.9.6`, no bezier easing, `_glowmask` textures) live in the [Blockbench playbook](../../../guides/blockbench/index.md). Also required by [Oh The Biomes We've Gone](../worldgen/biomeswevegone.md), [Creeper Overhaul](../../../archive/mods-legacy/creeperoverhaul.md), [YUNG's Cave Biomes](../../../archive/mods-legacy/yungscavebiomes.md), and currently-disabled [Critters and Companions](../../../archive/mods-legacy/crittersandcompanions.md).

## Dependencies

- **Required by:** [Oh The Biomes We've Gone](../worldgen/biomeswevegone.md), [Creeper Overhaul](../../../archive/mods-legacy/creeperoverhaul.md), [EntityJS](entityjs.md), [YUNG's Cave Biomes](../../../archive/mods-legacy/yungscavebiomes.md), [Tendon](../../suite-bridges/suite-tendon.md) (plus disabled [Critters and Companions](../../../archive/mods-legacy/crittersandcompanions.md)).

## Config

No config files found under `minecraft/config/` for this mod.

## Integration points

- None found.

## Test pack

`light`: required by [EntityJS](entityjs.md), which is in the light pack.

## Open questions

- Whether it needs any tuning in this pack is untested.
- latest.log: 3 "Unable to parse animation" lines (sit, supernova, attack_single), each failing on the expression 'easeinoutsine'; the log does not name the mod that owns the animations. Still possible.

## Sources

- Installed jar `geckolib-neoforge-1.21.1-4.9.6.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
