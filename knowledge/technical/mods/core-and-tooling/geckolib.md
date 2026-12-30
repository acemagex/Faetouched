---
title: GeckoLib 4
summary: "Animation engine for 3D keyframe animations of entities, blocks, items and armor."
kind: reference
status: active
updated: 2026-12-30
---

# GeckoLib 4

**Mod ID:** `geckolib` `4.9.6` (`geckolib-neoforge-1.21.1-4.9.6.jar`)

## What it adds

- Animation engine with complex 3D keyframe-based animations, over 30 easings, concurrent animations, and sound, particle and event keyframes.
- Used for entities, blocks, items and armor.

## Role in the pack

The animated renderer for showpiece [Multiblocked2](mbd2.md) machines ([MBD2 Machine Design](../../mbd2/mbd2-machine-design.md)) and custom [EntityJS](entityjs.md) creatures (paired with [Tendon](../../suite-bridges/suite-tendon.md) IK); export rules (`4.9.6`, no bezier easing, `_glowmask` textures) live in the [Blockbench playbook](../../../guides/blockbench/index.md). Also required by [Oh The Biomes We've Gone](../worldgen/biomeswevegone.md), [YUNG's Cave Biomes](../../../archive/mods-legacy/yungscavebiomes.md), and currently-disabled [Critters and Companions](../../../archive/mods-legacy/crittersandcompanions.md).

## Dependencies

- **Required by:** [Oh The Biomes We've Gone](../worldgen/biomeswevegone.md), [EntityJS](entityjs.md), [YUNG's Cave Biomes](../../../archive/mods-legacy/yungscavebiomes.md), [Tendon](../../suite-bridges/suite-tendon.md) (plus disabled [Critters and Companions](../../../archive/mods-legacy/crittersandcompanions.md)).

## Config

No config files found under `minecraft/config/` for this mod.

## Integration points

- None found.

## Test pack

`light`: required by [EntityJS](entityjs.md), which is in the light pack.

## Open questions

- **A wrong pose or animation:** switch GeckolibBetterFPS (`gbf`) off first. It replaces parts of GeckoLib's animation: the controller, the bone queue, the Molang parser and the renderers. Two of its switches are in `gbf.json` (`enableMolangCompiler`, `enableBoneRenderPlan`).
- Whether it needs any tuning in this pack is untested.
- latest.log: 3 "Unable to parse animation" lines (sit, supernova, attack_single), each failing on the expression 'easeinoutsine'; the log does not name the mod that owns the animations. Still possible.

## Sources

- Read in `4.9.3`; the glow masks again in `4.9.6` (2026-12-30). Installed version: `reference/modlist.csv`.
