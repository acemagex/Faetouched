---
title: Sodium
summary: Rendering engine replacement that improves frame rates and reduces lag spikes.
kind: reference
status: active
updated: 2026-12-22
covers:
  - minecraft/config/sodium-fingerprint.json
  - minecraft/config/sodium-mixins.properties
  - minecraft/config/sodium-options.json
---

# Sodium

**Mod ID:** `sodium` `0.8.15+mc1.21.1` (`sodium-neoforge-0.8.15+mc1.21.1.jar`)

## What it adds

- A rendering engine for Minecraft that improves frame rates and reduces lag spikes.
- Modrinth calls it a high-performance rendering engine replacement that greatly improves frame rates and reduces micro-stutter; client-side only.
- Bundles parts of the Fabric API (base, block view, renderer and rendering-data-attachment APIs) alongside its own mod jar.

## Role in the pack

Client rendering engine required by [CreateBetterFps](../../../archive/mods-legacy/createbetterfps.md) and integrated with [Iris](iris.md).

**`sodium$` mixin prefix (0.8.14+ / stable `0.8.15+mc1.21.1`):** Sodium `0.8.14+` prefixed its mixin API members with `sodium$` (e.g., `VertexBufferWriter.sodium$push`). `CreateBetterFps` `1.1.6` calls `sodium$push` natively, so the earlier temporary `createbetterfps_sodium_push` patch was pruned in [Faetouched Fixes](../../../../fixes/docs/index.md) `1.17.0`.

## Dependencies

- **Required by:** [CreateBetterFps](../../../archive/mods-legacy/createbetterfps.md).
- **Bundled in the jar** (plain text): fabric_api_base, fabric_block_view_api_v2, fabric_renderer_api_v1, fabric_rendering_data_attachment_v1, and Sodium's own nested sodium jar.

## Config

- [sodium-fingerprint.json](../../../../minecraft/config/sodium-fingerprint.json) - Sodium's own config files.
- [sodium-mixins.properties](../../../../minecraft/config/sodium-mixins.properties) - Sodium's own config files.
- [sodium-options.json](../../../../minecraft/config/sodium-options.json) - Sodium's own config files.

## Integration points

- [Immersive Portals](immersive_portals.md) `6.0.7` (not in the pack) stops the game beside Sodium 0.8 without [Faetouched Fixes](../../../../fixes/docs/immersive-portals.md).
- No others found, including in its nested mod jar under META-INF/jarjar. The four Fabric API modules it bundles jar-in-jar (listed under Dependencies) are bundled libraries, not integrations.

## Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: optimization).

## Open questions

- None open. (Note: Embeddium is incompatible with Sodium and is not installed.)

## Sources

- Installed jar `sodium-neoforge-0.8.15+mc1.21.1.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
- Tracked pack files: `minecraft/config/sodium-fingerprint.json`, `minecraft/config/sodium-mixins.properties`, `minecraft/config/sodium-options.json`.
