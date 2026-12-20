---
type: Mod
title: Mouse Tweaks
description: Client-side mod that improves inventory handling with extra drag and scroll-wheel actions.
resource: https://modrinth.com/mod/aC3cM3Vq
tags: [storage-inventory, storage, utility]
mods: { mousetweaks: "2.26.1" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-10-21T01:59:16Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/MouseTweaks-neoforge-mc1.21-2.26.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/mouse-tweaks
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: page
    resource: https://api.modrinth.com/v2/project/aC3cM3Vq
    title: Modrinth project page text (API body field), fetched 2026-10-10
files: [../../../minecraft/config/MouseTweaks.cfg]
---

# What it adds

- An RMB drag tweak, two LMB drag tweaks (pick up or shift-click items of the same type) and a wheel tweak to move items between inventories.[^page]
- Purely client-side; each tweak has an on/off setting in the config file.[^page]

# Role in the pack

No pack-specific role decided yet.

# Config

- [MouseTweaks.cfg](../../../minecraft/config/MouseTweaks.cfg)

# Integration points

- None found.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: storage, utility).

# Open questions

- None yet.

[^page]: Modrinth project page text, fetched through the API on 2026-10-10.
