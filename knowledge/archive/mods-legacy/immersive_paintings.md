---
type: Mod
title: Immersive Paintings
description: Lets players hang their own images as paintings, including on servers.
resource: https://modrinth.com/mod/6txNkua3
tags: [building, decoration, social]
mods: { immersive_paintings: "0.8.2" }
integrates: [xercapaint]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/immersive_paintings-neoforge-1.21.1-0.8.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/immersive-paintings
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: cl
    resource: https://modrinth.com/mod/6txNkua3/changelog
    title: Immersive Paintings 0.8.1 (with 0.8.0) changelogs, read 2026-11-26
files: [../../../minecraft/config/immersive_paintings/client_config.toml, ../../../minecraft/config/immersive_paintings/common_config.toml]
---

# What it adds

- Lets players drag and drop, pixelate and hang their own art; works on servers too.[^modrinth]
- Registers 4 items and 4 entity types.[^meta]
- Since 0.8.0 paintings and graffiti wobble on the first hit and break on the second; 0.8.1 added `requireSolidSupport` (on, in `common_config.toml`), so paintings need solid backing.[^cl]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

**Bundled in the jar:** image libraries bundled in the jar (common-image, common-lang, imageio-core, imageio-webp).

**Requires:** [Fzzy Config](/mods/fzzy_config.md).

# Config

- [minecraft/config/immersive_paintings/client_config.toml](../../../minecraft/config/immersive_paintings/client_config.toml): client settings
- [minecraft/config/immersive_paintings/common_config.toml](../../../minecraft/config/immersive_paintings/common_config.toml): common settings

# Integration points

- [Joy of Painting](/mods/xercapaint.md): `compat/XercaPaintCompat` checks for Joy of Painting and lets its canvases be placed as paintings.[^jar]
- Also has compat for Sable (a `sable` entity-type tag for its painting and graffiti entities), which is not in the pack.[^meta][^jar]

# Test pack

`test`: adds 4 items, 4 entity types, no recipe types.

# Open questions

- Not yet tested in game.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth summary stored in `reference/mod-meta.json`.
[^meta]: `reference/mod-meta.json`: dependencies, configs and registry counts.
[^cl]: Immersive Paintings 0.8.1 (with 0.8.0) changelogs on Modrinth, read 2026-11-26; config entries as written by the first launch on the new version.
