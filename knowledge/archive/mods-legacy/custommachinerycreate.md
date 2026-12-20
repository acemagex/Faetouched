---
type: Mod
title: Custom Machinery Create
description: Create kinetic speed and stress support for Custom Machinery machines (removed 2026-10-28).
resource: https://modrinth.com/mod/NHh2cWu8
tags: [factory-economy, game-mechanics, technology, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-20T16:47:31Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CustomMachineryCreate-1.21.1-1.2.7.jar.disabled
    title: Installed (disabled) jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/custom-machinery-create
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/NHh2cWu8
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: decision
    resource: ../../decisions/0003-factories-use-mmr.md
    title: "Decision 0003: Factories use Modular Machinery Reborn"
---

# What it adds

- An addon that lets Custom Machinery machines take part in Create contraptions through kinetic speed and stress.[^page]
- A Schematic Cannon feature, also listed as supported.[^page]
- KubeJS and CraftTweaker compatibility for machine recipes.[^page]

# Role in the pack

Not used. [Decision 0003](/decisions/0003-factories-use-mmr.md) chose [Modular Machinery Reborn](/mods/modular-machinery-reborn.md) with [MMR Create](/mods/mmrcreate.md) for factories instead; [decision 0013](/decisions/0013-factories-use-mbd2.md) replaced both with [Multiblocked2](/mods/mbd2.md) on 2026-11-20.

# Dependencies

- **Requires:** [Create](/mods/create.md) and [Custom Machinery](/mods/custommachinery.md) (removed 2026-10-28).[^meta]
- **Optional / integrates with:** the jar has a [KubeJS](/mods/kubejs.md) integration folder.[^meta]

# Config

No config files.

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

It is the Create addon for [Custom Machinery](/mods/custommachinery.md), which was disabled (both removed 2026-10-28) because it doesn't work with [EMI](/mods/emi.md) without Too Many Recipe Viewers and the downgrades that would force.[^decision]

# Open questions

- Revisit only if decision 0013 is revisited.

[^jar]: `neoforge.mods.toml` in the disabled jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^decision]: Decision 0003, Context and Decision sections.
