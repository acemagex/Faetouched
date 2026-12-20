---
type: Mod
title: McQoy
description: Compatibility layer that generates in-game config screens for QConfig mods.
resource: https://modrinth.com/mod/tNmWwdI2
tags: [library, management, utility]
mods: { mcqoy: "0.4.1+neo-1.21" }
integrates: [yet_another_config_lib_v3]
testpack: full
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/mcqoy-0.4.1+neo-1.21.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/mcqoy
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/mcqoy.toml]
---

# What it adds

- Minimal compatibility layer that generates YACL configuration screens for QConfig mods.[^jar]
- Described on Modrinth as an in-game editor for Kaleido-based configs with no setup required.[^modrinth]
- Client-side only; bundles the kaleido-config library.[^meta]

# Role in the pack

No pack-specific role decided yet. No enabled pack mod hard-depends on it.[^meta] It gives [Surveyor](/mods/surveyor.md)'s Kaleido config (`SurveyorConfig`, kaleido-config 0.3.1 nested in Surveyor 1.2.4) a screen: Surveyor is the one enabled mod with a Kaleido config, and Antique Atlas 4, the other Kaleido user, is disabled. Read from the jars (`tools/jar.js grep --all folk/sisby/kaleido` over 284 jars, 2026-11-25); McQoy's screen for Surveyor not seen in game.

# Dependencies

- **Optional / integrates with:** its jar description mentions [YetAnotherConfigLib](/mods/yet_another_config_lib_v3.md) screens, but neither its metadata nor the jar declares a dependency.[^jar]
- **Bundled in the jar:** kaleido-config, a nested jar with no mod ID listed.[^meta]

# Config

- [mcqoy.toml](../../../minecraft/config/mcqoy.toml)

# Integration points

- [YetAnotherConfigLib](/mods/yet_another_config_lib_v3.md): it builds its config screens with YACL; the jar has a `yacl` package of YACL option and controller classes.[^jar]

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library, management, utility).

# Open questions

- Why it was installed is unrecorded.
- Whether it needs YACL installed to work at all (which would make YACL a library for it rather than an integration) is not declared in its metadata; check in game without YACL if it matters.

[^jar]: Installed jar mcqoy-0.4.1+neo-1.21.jar: mod metadata, as summarised in reference/mod-meta.json, and its class layout.
[^modrinth]: Modrinth project summary for mcqoy, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
