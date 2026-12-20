---
type: Mod
title: CreativeCore
description: Library mod from CreativeMD that other mods build on.
resource: https://modrinth.com/mod/OsZiaDHq
tags: [library]
mods: { creativecore: "2.13.59" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CreativeCore_NEOFORGE_v2.13.56_mc1.21.1.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/creativecore
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/creativecore.json, ../../../minecraft/config/creativecore-client.json]
---

# What it adds

- Described only as a "simple but powerful coremod" and "a core mod"; the sources don't say what it provides.[^jar][^modrinth]
- Has a common and a client config.[^meta]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Spice of Life Onion](/mods/solonion.md).[^meta]

# Dependencies

- **Required by:** [Spice of Life Onion](/mods/solonion.md).[^meta]

# Config

- [creativecore.json](../../../minecraft/config/creativecore.json)
- [creativecore-client.json](../../../minecraft/config/creativecore-client.json)

# Integration points

- None found.

# Test pack

`test`: required by [Spice of Life Onion](/mods/solonion.md), which is in the test pack.

# Open questions

- What features CreativeCore provides isn't documented in the sources read.

[^jar]: Installed jar CreativeCore_NEOFORGE_v2.13.51_mc1.21.1.jar, mod metadata, as summarised in reference/mod-meta.json.
[^modrinth]: Modrinth project summary for creativecore, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
