---
type: Mod
title: CreateBetterFps
description: Mod whose mixins patch Create's render buffers to raise frame rates (its CurseForge page claims up to 50% with shader packs); ships Sodium and Iris support classes.
resource: https://www.curseforge.com/projects/1217518
tags: [performance]
mods: { createbetterfps: "1.1.6" }
integrates: [create, iris]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T03:22:51Z }
sources:
  - id: jar
    resource: ../../minecraft/mods/createbetterfps-1.21.1-1.1.5.jar
    title: Installed jar, mod metadata and description
  - id: classes
    resource: ../../minecraft/mods/createbetterfps-1.21.1-1.1.5.jar
    title: Jar contents, createbetterfps.mixins.json and class names (checked 2026-10-10)
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: crash
    resource: ../../minecraft/crash-reports/crash-2026-11-28_23.20.14-client.txt
    title: Client crash reports of 2026-11-28 (23:20 and 23:28), NoSuchMethodError in SodiumByteBuffer.flush from Ponder
  - id: cf
    resource: https://www.curseforge.com/projects/1217518
    title: The mod's CurseForge page, fetched 2026-11-25 (its own claims about frame rates)
---

# What it adds

- The jar description is empty and no Modrinth page is recorded.[^jar] Its CurseForge page (Create Better FPS, by MoePus, fetched 2026-11-25) says it edits Create's code to raise frame rates with shader packs in Create 6, by up to 50%; its one example, 512 waterwheels, goes from 7 to 35 FPS; and its author plans to merge it into Create.[^cf] (Read through a fetch summary: reread the page before quoting it.)
- Its mixins patch Create's render buffers (`SuperByteBufferBuilder`, `SuperBufferFactory`, `ShadedBlockSbbBuilder`), and it ships vertex classes for Sodium and Iris (`SodiumByteBuffer`, `IrisCompat`).[^classes]
- Hard-requires Sodium and optionally integrates with Iris; both dependencies are marked client-side.[^jar][^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [sodium](/mods/sodium.md)[^meta]
- **Optional / integrates with:** [iris](/mods/iris.md)[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): its three mixins patch the render buffer builders Create draws its moving parts with (the catnip render code, such as `SuperByteBuffer`).[^classes]
- [Iris](/mods/iris.md): an optional dependency with its own compat classes (`IrisCompat`, Iris vertex formats) for shader and shadow rendering.[^classes][^jar]
- It writes those buffers through Sodium's vertex API; Sodium is a hard requirement used as an API, so it isn't listed here.[^classes]
- **Crashes with Sodium 0.8.14 (beta.2 and beta.3):** `SodiumByteBuffer.flush` calls `VertexBufferWriter.push(MemoryStack, long, int, VertexFormat)`, which Sodium 0.8.14 renamed to `sodium$push` (read in beta.3's nested jar, 2026-11-29), so any Create part drawn through it throws `NoSuchMethodError`. Seen twice in a Ponder scene (`crash-2026-11-28_23.20.14` and `_23.28.59`, rendering a bracketed shaft, on beta.2); upstream [issue 20](https://github.com/MoePus/CreateBetterFPS/issues/20) reports it in the world, on a fluid tank boiler (open, no reply on 2026-11-29). 1.1.5 was the newest release on both CurseForge and Modrinth then. 1.1.6, in the pack since the mod revamp of 2026-12-17, calls `sodium$push` itself (read with `node tools/jar.js class`, 2026-12-17), so the fix below is skipped for it and no longer needed.[^crash] The pack's own [Faetouched Fixes](/mods/faetouched_fixes.md) 1.1.0 patches it (`createbetterfps_sodium_push`, B-080, the author's call 2026-11-29): the call goes to `sodium$push`; works in game (the author, 2026-11-29: no crash in Ponder).

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (no Modrinth categories).

# Open questions

- Whether CreateBetterFps should count as a Sodium extension (and so list `sodium` in `integrates`). It is left out because Sodium is a hard dependency and the mod uses it as a rendering API.
- Does it measurably improve frame rates with many moving Create parts? Test in game.

[^jar]: Installed jar `createbetterfps-1.21.1-1.1.5.jar`, its mod metadata and description.
[^classes]: Jar contents: `createbetterfps.mixins.json` and the class names under `com/moepus/createbetterfps/`.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
[^crash]: Client crash reports `minecraft/crash-reports/crash-2026-11-28_23.20.14-client.txt` and `crash-2026-11-28_23.28.59-client.txt` (git-ignored, on this machine), Sodium 0.8.14-beta.3's `VertexBufferWriter` read with javap, and upstream issue MoePus/CreateBetterFPS#20.
[^cf]: The mod's CurseForge page, https://www.curseforge.com/projects/1217518, fetched 2026-11-25 (its claims, not measured here).
