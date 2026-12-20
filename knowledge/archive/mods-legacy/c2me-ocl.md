---
type: Mod
title: C2ME OpenCL Acceleration Module
description: A C2ME addon that generates terrain on the graphics card through OpenCL (disabled again on 2026-12-18 after a day's trial: it hangs a world beside Structure Generation Improver, and its caves differ from the processor's).
resource: https://modrinth.com/mod/qtPMklut
tags: [performance, optimization]
integrates: [c2me]
testpack: full
status: deprecated
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T19:47:49Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/c2me-neoforge-opts-accel-opencl-mc1.21.1-0.4.0-alpha.0.124.jar.disabled
    title: Installed jar (0.4.0-alpha.0.124; the page's first facts were read from 0.4.0-alpha.0.122), mod metadata and description
  - id: fixes
    resource: /mods/faetouched_fixes.md
    title: Faetouched Fixes, the section on c2me_opencl_lithostitched (B-231's headless runs of 2026-12-17 and 2026-12-18, Java 25)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-12-18_12.25.58-server.txt
    title: The author's crash on making a world with the add-on on and no fallback setting, 2026-12-18
  - id: modrinth
    resource: https://modrinth.com/mod/c2me-ocl
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- A C2ME addon that provides hardware-accelerated world generation through OpenCL.[^modrinth]
- Server-side.[^meta]
- Bundles the c2me_opts_accel_opencl module and the LWJGL OpenCL and Zstd libraries as nested jars.[^meta]

# Role in the pack

**Tried and switched off again on 2026-12-18.** The author enabled it in the main instance that day, met the two failures below, and disabled it: "Disabled the mod for now. Unfortunate." Faetouched Fixes keeps its translators, which do nothing while the add-on is off, and C2ME's fallback setting stays set.

What is known of it in this pack, all from headless runs on Java 25 and the mod list of 2026-12-17 ([Faetouched Fixes](/mods/faetouched_fixes.md), `c2me_opencl_lithostitched`, B-231):[^fixes]

- **It needs three things:** Java 25 (its classes will not load on 21); Faetouched Fixes 1.11.0 or later, whose translators let it compile the pack's Lithostitched terrain functions (without them a new world stops with "OpenCL codegen failed [...] RepositionNode"); and `allowIncompatibilityFallback = true` under `[openclAccel]` in `config/c2me.toml`, without which the Twilight Forest stops the server ("Unsupported density function type: [...] TerrainDensityRouter$ChunkCachedDensityRouter", the author's crash of 2026-12-18).[^crash] With the setting, a dimension the card cannot run is generated on the processor. The setting is on in the pack since that crash.
- **The caves are not the processor's.** 1,064 of 2,834 chunks differed, all in underground water, lava, air and the stone between: about 270 from Better Caves' liquid regions, which the card never runs, and 795 from the add-on's own cave-pool code; two processor runs differ in 43. Biomes were identical. A world made partly with it and partly without may show seams underground where the two meet (not looked for).
- **It cannot generate land near a structure beside Structure Generation Improver** (seen in the author's game on 2026-12-18, Structure Generation Improver 2.1.3; `minecraft/logs/latest.log` of 12:40 that day). That mod puts its own terrain shaper (`com.vivideru.sgi.worldgen.TerrainShaper$Function`) where the game keeps its `Beardifier`, and the add-on casts that to the vanilla class (`OpenCLStructs.sws_index$createForArea`): `ClassCastException`, "Error upgrading chunk [...] to c2me:batched_biome_noise", the chunk never arrives, the server thread waits for it and the world hangs (three chunks in that sitting, then the watchdog). The fallback setting does not cover it: it only acts when a dimension fails to compile. B-231's benchmark square did not meet it. No fix of ours exists.
- **The gain** was about 10% more chunks per second of processor time (5.36 against 4.86, six launches each way); by the clock it is unmeasured. Its biome half switches itself off beside TerraBlender and Biomes O' Plenty.

# Dependencies

- **Optional / integrates with:** [c2me](/mods/c2me.md) (the Modrinth summary calls it a C2ME addon)[^modrinth]
- **Bundled in the jar (plain text):** c2me_opts_accel_opencl, commons-compress, and LWJGL OpenCL, Zstd and natives jars[^meta]

# Config

Its settings are the `[openclAccel]` table of C2ME's own [c2me.toml](../../../minecraft/config/c2me.toml); `allowIncompatibilityFallback = true` is the one the pack sets.

# Test pack

`full`: a world-generation accelerator with no blocks, items or entities. A headless full-pack run copies it, so a run that compares terrain or anything grown on it must leave it out or say that it was in.

# Why it's disabled

It hangs a world wherever Structure Generation Improver has shaped the ground round a structure, and no fix of ours exists; see "Role in the pack". Coming back would take a fix for that, and a decision to accept caves that differ.

# History

It was one of the nine mods disabled in commit 5eb630f (the BetterEnd and BetterNether family, their Dynamic Trees addons, C2ME OpenCL and Lean Object; [log](/log.md), 2026-10-09); the commit message gives no reason. On 2026-12-17 the author enabled it in his trimmed instance, where it stopped a new world, and disabled it again; B-231 built the translators that night. On 2026-12-18 he enabled it in the main instance.

# Open questions

- Whether it stays: the author's to decide, with a timing by the clock on a quiet machine still missing.
- Why the add-on's own cave pools differ from the processor's (B-231 read it as caches it skips; not proven by a run), and whether seams show in a world where both have generated.
- What it does to frame rate while generating, since it shares the card with the game; nothing measured in a client.
- Why it was disabled in October: no reason is recorded.

[^jar]: Installed jar `c2me-neoforge-opts-accel-opencl-mc1.21.1-0.4.0-alpha.0.124.jar`, its mod metadata and description (first read at 0.4.0-alpha.0.122).
[^fixes]: [Faetouched Fixes](/mods/faetouched_fixes.md), `c2me_opencl_lithostitched`, and `B-231.md` in the plan session's notes folder.
[^crash]: `minecraft/crash-reports/crash-2026-12-18_12.25.58-server.txt`.
[^modrinth]: Modrinth project summary, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json, generated from the jar, the dumps and the config folder.
