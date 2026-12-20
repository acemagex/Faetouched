---
type: Mod
title: Immersive Melodies
description: Play melodies on instruments, with bundled songs and uploadable MIDI or ABC files.
resource: https://modrinth.com/mod/TaSmHw8V
tags: [gear-magic, equipment, game-mechanics, social]
mods: { immersive_melodies: "0.8.6+1.21.1" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/immersive_melodies-neoforge-0.8.4+1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/immersive-melodies
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/TaSmHw8V
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/immersive_melodies.json]
---

# What it adds

- Lets players upload their own songs by drag and drop in game or through datapacks.[^page] The page (fetched 2026-10-10) says it ships 25 songs for 7 instruments; the installed jar has 55 files under `data/immersive_melodies/melody/` and recipes for 11 instruments (bagpipe, didgeridoo, ender bass, flute, handpan, lute, piano, tiny drum, triangle, trumpet, vielle).[^page][^jar]
- Supports MIDI and ABC files and works on multiplayer.[^page]
- Recipes unlock in the vanilla recipe book after collecting a copper ingot (its `advancement/recipes/instruments.json`). Adds 11 items.[^page][^jar][^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Optional / integrates with:** [FerriteCore](/mods/ferritecore.md).[^meta]

# Config

- [immersive_melodies.json](../../../minecraft/config/immersive_melodies.json)

# Integration points

- None found. The optional FerriteCore dependency has no compat code or data behind it in the jar.[^jar]

# Test pack

`test`: adds 11 items, no recipe types.

# Open questions

- None yet.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
[^jar]: Installed jar `immersive_melodies-neoforge-0.8.2+1.21.1.jar`: compat code, data and metadata (reread 2026-11-17).
[^meta]: `reference/mod-meta.json`: dependencies, bundled jars, configs, registry counts.
