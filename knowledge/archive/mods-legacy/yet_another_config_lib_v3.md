---
type: Mod
title: YetAnotherConfigLib
description: A builder-based configuration library for Minecraft, with in-game config screens.
resource: https://modrinth.com/mod/1eAoo2KR
tags: [library, management, utility]
mods: { yet_another_config_lib_v3: "3.8.2+1.21.1-neoforge" }
integrates: []
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T05:23:38Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/yacl
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/yacl.json5]
---

# What it adds

- A builder-based configuration library for Minecraft.[^jar][^modrinth]
- Several bundled jars (image, I/O, WebP and JSON libraries), nested inside this jar.[^meta]
- No registry entries of its own.[^meta]
- Documentation is at [docs.isxander.dev](https://docs.isxander.dev/yet-another-config-lib).[^modrinth]

# Role in the pack

A library needed by [crittersandcompanions](/mods/crittersandcompanions.md) and [structurify](/mods/structurify.md).[^meta] No pack-specific role decided yet.

# Dependencies

**Required by:** [crittersandcompanions](/mods/crittersandcompanions.md), [structurify](/mods/structurify.md).[^meta]

# Config

- [yacl.json5](../../../minecraft/config/yacl.json5): YACL's own settings. Not read here; `configs` in the metadata does not list it because the name differs from the mod ID.

# Integration points

- None found. The jars nested under `META-INF/jarjar` are plain image, I/O and JSON libraries, not pack mods.[^meta]

# Test pack

`test`: required by [Critters and Companions](/mods/crittersandcompanions.md), which is in the test pack.

# Open questions

- What yacl.json5 holds is not checked.

[^jar]: Installed jar yet_another_config_lib_v3-3.8.2+1.21.1-neoforge.jar: its mod metadata (description, authors, license, dependencies).
[^modrinth]: Modrinth project summary, as stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: `required_by`, `compat`, `data_namespaces`, `registry` and `configs` fields.
