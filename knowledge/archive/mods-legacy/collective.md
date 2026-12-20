---
type: Mod
title: Collective
description: Shared code library for Serilum's mods.
resource: https://modrinth.com/mod/e0M1UDsY
tags: [library]
mods: { collective: "9.2" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/collective-1.21.1-8.88.jar
    title: Installed jar, mod metadata
  - id: config
    resource: ../../../minecraft/config/serilum/collective.json
    title: The config file in git
  - id: modrinth
    resource: https://modrinth.com/mod/collective
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/e0M1UDsY/changelog
    title: Collective 8.70 to 8.88 changelogs, read 2026-11-26
files: [../../../minecraft/config/serilum/collective.json]
---

# What it adds

- Shared library with common code for all of Serilum's mods.[^modrinth][^jar]
- Has its own config file, `serilum/collective.json`.[^config]

# Role in the pack

No pack-specific role decided yet beyond supporting the mods that need it: required by [Double Doors](/mods/doubledoors.md).[^meta]

# Dependencies

- **Required by:** [Double Doors](/mods/doubledoors.md).[^meta]

# Config

- [serilum/collective.json](../../../minecraft/config/serilum/collective.json). Since 8.77 `commandsAskForConfirmation` (true) makes Serilum's commands that change a lot at once ask for a click first.[^cl]

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: library).

# Open questions

- What Collective provides beyond being shared code isn't described in its sources.

[^jar]: Installed jar collective-1.21.1-8.69.jar, `META-INF/neoforge.mods.toml` (reread 2026-11-17).
[^config]: `minecraft/config/serilum/collective.json`, in git (mod-meta.json doesn't match it to the mod).
[^modrinth]: Modrinth project summary for collective, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
[^cl]: Collective 8.70 to 8.88 changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
