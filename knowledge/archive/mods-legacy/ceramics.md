---
type: Mod
title: Ceramics
description: Clay tools, clay buckets, a kiln and ceramic decoration blocks (disabled; passed over by the author).
resource: https://modrinth.com/mod/MtA86qNV
tags: [building, decoration, equipment, technology]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:56Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Ceramics-1.21.1-1.9.0.jar.disabled
    title: Disabled jar, META-INF/neoforge.mods.toml, read 2026-11-27
  - id: modrinth
    resource: https://modrinth.com/mod/ceramics
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, recipe types used, configs)
  - id: crash
    resource: ../../../minecraft/crash-reports/crash-2026-11-27_16.27.28-client.txt
    title: Crash report of the launch with Ceramics and Mantle, 2026-11-27 16:27 (not in git)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 1.9.0, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists. It was already disabled (see "Why it's disabled").

# What it adds

- By KnightMiner, MIT. Its description: early game and vanilla-like tools made of clay, with fluid transport, decoration and ceramic tools; its summary: make early game tools out of clay, then keep using them in the late game.[^jar][^modrinth]
- Its jar holds 282 recipes: 139 shaped and 8 shapeless crafting, 29 smelting, 32 stonecutting, 55 of its own kiln type and 19 of its own cracked-clay repair type.[^meta]
- No mixins; it extends enums through NeoForge's enum-extension file.[^jar][^meta]
- It was never loaded in a world here, so nothing of it is in the registry dumps.[^meta]

# Role in the pack

None: passed over by the author.

# Dependencies

- **Requires:** [Mantle](/mods/mantle.md) 1.12.34 or newer (also disabled), NeoForge 21.1.265 or newer.[^jar]

# Config

No config files: the mod has none, which is why the author passed on it.

# Integration points

- None recorded (not read while disabled).

# Why it's disabled

The author tried it on 2026-11-27 as a mod-scout candidate. The first launch crashed at start through its library Mantle, whose access transformer clashes with Lithium's fluid-flow mixin ([Lithium](/mods/lithium.md), "Known issues");[^crash] the author then passed on the mod itself because it has no config at all ([mod scout](/playbooks/mod-scout.md), rule 7). Both jars were disabled and are still in `minecraft/mods/`; [Now](/now.md) records that the author removes them in Prism.

# Open questions

- None while it stays out. If it were ever wanted: Lithium's clash with Mantle needs the fix in the Lithium concept first.

[^jar]: Disabled jar `Ceramics-1.21.1-1.9.0.jar.disabled`: neoforge.mods.toml (author, licence, description, dependencies, the enum-extensions entry).
[^modrinth]: Modrinth project summary for ceramics, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: `recipe_types_used` counts from the jar's recipe files, no mixins, no configs, empty registry counts.
[^crash]: `minecraft/crash-reports/crash-2026-11-27_16.27.28-client.txt`, as read for the Lithium concept on 2026-11-27.
