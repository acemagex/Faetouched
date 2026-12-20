---
type: Mod
title: "Create: Trimmed"
description: Lets Create's materials be used as armour trim materials.
resource: https://modrinth.com/mod/zvaHXgQz
tags: [create-addon, social]
mods: { create_trimmed: "1.0.1" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:58:05Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_trimmed.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-trimmed
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/zvaHXgQz
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- Armour trim materials drawn from Create: brass, zinc, rose quartz and ender pearls.[^page]
- It is data only: nothing appears under its namespace in the registry dumps.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- The jar metadata lists no hard dependencies. The mod's page says it needs [Create](/mods/create.md).[^meta][^page]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): makes Create's brass ingot, zinc ingot and polished rose quartz armour trim materials (trim material data plus the vanilla `trim_materials` item tag).[^jar][^page]

# Test pack

`test`: adds 4 armour trim materials (data-driven content).

# Open questions

None recorded.

[^jar]: `neoforge.mods.toml` and data files in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
