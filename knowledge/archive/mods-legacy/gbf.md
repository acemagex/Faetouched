---
type: Mod
title: GeckoBetterFPS
description: Speeds up GeckoLib model rendering by compiling Molang, planning bone rendering and drawing through Sodium.
resource: https://modrinth.com/mod/CZyWdBUo
tags: [performance, client]
mods: { gbf: "1.1.0" }
integrates: [iris, sodium]
testpack: full
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:42:30Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/gbf-1.21.1-1.1.0.jar
    title: Installed jar, META-INF/neoforge.mods.toml, gbf.mixins.json, the class list and IrisCompat (string constants), read 2026-12-17
  - id: index
    resource: ../../../minecraft/mods/.index/geckolibbetterfps.pw.toml
    title: Prism's index file for the mod (Modrinth project ID)
---

# What it adds

- By MoePus, LGPL 3.0; the jar's description is empty, and the mod list names it GeckolibBetterFPS.[^jar]
- Mixins on GeckoLib's animation controller and processor, its bone animation queue and Molang parser, and on the client its renderers, armour renderer, baked model factory and render utilities; no blocks, items or entities.[^jar]
- Its own renderers draw cubes through Sodium's vertex classes (`SodiumCubeRenderer`), with a separate path for Iris (`IrisCubeRenderer`, `IrisCompat`). It bundles `mixinlite-0.2.0`.[^jar]
- What the speed-up is, in its config's words: a Molang compiler and a bone render plan, both on by default.[^cfg]

# Role in the pack

Added by the author in his mod revamp of 2026-12-17; no pack-specific role recorded.

# Dependencies

- **Requires:** [GeckoLib](/mods/geckolib.md) 4.9.6 up to 5, and [Sodium](/mods/sodium.md) 0.8.15 or later (client).[^jar]
- **Optional / integrates with:** [Iris](/mods/iris.md) 1.8.14-beta.1 or later (client).[^jar]

# Config

Written by the first launch on 2026-12-17, in the main folder's `minecraft/config/` (not in git when this page was written): `gbf.json`, with `enableMolangCompiler` (true), `enableBoneRenderPlan` (true) and `dumpMolangCompiledClasses` (false).[^cfg]

# Integration points

- [Iris](/mods/iris.md): `IrisCompat` checks for Iris and uses its entity vertex formats.[^jar]
- [Sodium](/mods/sodium.md): its cube renderers write through Sodium's vertex API.[^jar]
- It patches [GeckoLib](/mods/geckolib.md) throughout, but GeckoLib is a hard-required library, so it is not in `integrates`.[^jar]

# Test pack

`full`: a client optimization with no blocks, items, fluids, entities or worldgen.

# Open questions

- The pack's own animation work leans on GeckoLib (Tendon, the mob models): whether compiled Molang and the bone render plan change how those models or animations look is untested.
- Its effect on frame rate in this pack is unmeasured.

[^jar]: Installed jar `gbf-1.21.1-1.1.0.jar`: neoforge.mods.toml (authors, licence, empty description, dependencies), gbf.mixins.json, the class list (`renderer/SodiumCubeRenderer`, `renderer/IrisCubeRenderer`, `IrisCompat`, references to Sodium's `caffeinemc` classes) and `META-INF/jarjar/mixinlite-0.2.0.jar`.
[^cfg]: `minecraft/config/gbf.json` as the launch of 2026-12-17 wrote it.
