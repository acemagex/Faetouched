---
type: Mod
title: Kiwi Library
description: General-purpose Minecraft modding library.
resource: https://modrinth.com/mod/ufdDoWPd
tags: [library]
mods: { kiwi: "15.8.9+neoforge" }
integrates: [cloth_config, emi, jade, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Kiwi-1.21.1-NeoForge-15.8.7.jar
    title: Installed jar, mod metadata
  - id: modrinth
    resource: https://modrinth.com/mod/kiwi
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/kiwi-client.yaml, ../../../minecraft/config/kiwi-common.yaml]
---

# What it adds

- Minecraft modding library, and [Lighting Wand](/mods/lightingwand.md)'s framework: Lighting Wand 9.0.3 requires kiwi [15,) and is built on it. Its `CoreModule` extends Kiwi's `AbstractModule`, its blocks and items are `KiwiGO` holders, and it uses Kiwi's init events, `KiwiConfig` and `Platform` helpers (module registration, config and platform helpers). Read from the LightingWand-1.21.1-NeoForge-9.0.3 jar's `neoforge.mods.toml` and `CoreModule` (2026-11-25).[^modrinth]
- Has integration folders for EMI, Jade and JEI.[^meta]
- Bundles one nested jar, a Fabric API base module.[^meta]

# Role in the pack

A library needed by [Lighting Wand](/mods/lightingwand.md).[^meta] No pack-specific role decided yet.

# Dependencies

- **Required by:** [Lighting Wand](/mods/lightingwand.md).[^meta]
- **Optional / integrates with:** [EMI](/mods/emi.md), [Jade](/mods/jade.md), [JEI](/mods/jei.md).[^meta]
- **Bundled in the jar:** fabric_api_base, a Fabric API module.[^meta]

# Config

- [kiwi-client.yaml](../../../minecraft/config/kiwi-client.yaml)
- [kiwi-common.yaml](../../../minecraft/config/kiwi-common.yaml)

# Integration points

- [Cloth Config API](/mods/cloth_config.md): `config/ClothConfigIntegration` builds Kiwi's config screens with Cloth Config.[^jar]

The EMI, JEI and Jade integrations belong to Kiwi's block-customization code (`snownee/kiwi/customization/compat/`):

- [EMI](/mods/emi.md): an EMI plugin with Kiwi's switch-group and stonecutter recipe pages.[^meta][^jar]
- [JEI](/mods/jei.md): a JEI plugin with a switch-group recipe category.[^meta][^jar]
- [Jade](/mods/jade.md): a Jade plugin for customized blocks.[^meta][^jar]
- Also has compat for REI, which is not in the pack.[^jar]

# Test pack

`test`: required by [Lighting Wand](/mods/lightingwand.md), which is in the test pack.

# Open questions

- None open.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary for kiwi, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, nested jars, configs, compat folders and registry counts.
