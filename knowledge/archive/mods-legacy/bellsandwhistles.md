---
type: Mod
title: "Create: Bells & Whistles"
description: Decorative and utility blocks for Create, including train platforms, headlights and train pilots.
resource: https://modrinth.com/mod/gJ5afkVv
tags: [create-addon, decoration, utility]
mods: { bellsandwhistles: "0.4.7-1.21.1" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-20T04:53:23Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/bellsandwhistles-0.4.7-1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/bellsandwhistles
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/gJ5afkVv
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

- 36 blocks and 36 items, focused on player experience.[^meta]
- Train-related decoration: a station platform block, headlights placeable on any face, and train pilots and bogey steps (the page's example train uses a deepslate train pilot and brass bogey steps).[^page]
- The page lists further decorative and utility features beyond these.[^page]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]

# Config

No config files.

# Integration points

- [Create](/mods/create.md): a Create addon (Create is required) whose blocks dress up Create trains and stations: platforms, headlights, train pilots and bogey steps.[^meta][^page]

# Test pack

`test`: adds 36 items, 36 blocks, no recipe types.

# Open questions

None recorded.

[^jar]: `neoforge.mods.toml` in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
