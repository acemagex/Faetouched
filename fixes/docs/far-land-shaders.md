---
title: "Faetouched Fixes: Shaders beside Distant Horizons"
summary: "Chunks Fade In, while switched off, no longer makes Iris turn all shaders off beside Distant Horizons."
kind: reference
status: active
updated: 2026-12-25
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/chunksfadein/**
depends_on:
  - fixes/docs/architecture.md
---

# Shaders beside Distant Horizons

## `chunksfadein_far_land_shaders` (client)

- **Targets:** `chunksfadein 3.0.30-1.21`, `iris 1.8.14-beta.1+mc1.21.1`, `distanthorizons 3.5.0`. Without Distant Horizons the fix is skipped: Chunks Fade In doesn't touch that shader then.
- **Problem:** all shaders switch themselves off (`Failed to create shader rendering pipeline, disabling shaders!`, then `dh_terrain: ... Unexpected end of file!`). Chunks Fade In adds pieces to Iris' shader for far land (`DHTerrainTransformer`) without asking whether it is switched on, while `FadeShader`, which writes the pieces, does ask. The pack has `mod-enabled = false`, so the pieces are empty, and Iris' reader fails on an empty piece.
- **Fix:** while Chunks Fade In is off, its patch for that shader (`iris.DHTerrainTransformerMixin`) is taken out of its config before Mixin reads it (`MixinRemoval`, [how](architecture.md#replacing-another-mods-mixins-mixinremoval)). Nothing is lost, since the patch only ever added the fade.
- **The switch is read once, at the start,** from `config/chunksfadein.properties`. After switching the mod on, restart the game, or far land does not fade in under shaders.
- **What did not work:** an injection of ours into the other mod's method. Mixin does not find a method that another mixin has merged ("could not find any targets", tried with a name pattern on 2026-12-25), and then the shaders stay off as well.
- **Remove when:** Chunks Fade In asks for its switch itself, or leaves the pack.
