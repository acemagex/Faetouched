---
type: Mod
title: TooManyRecipeViewers
description: Layer that runs JEI plugins with EMI (removed 2026-10-28).
resource: https://modrinth.com/mod/yFypjcfd
tags: [recipe-info, optimization, utility]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-20T16:47:31Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/toomanyrecipeviewers-0.9.0+mc.21.1.jar.disabled
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/tmrv
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: emi
    resource: ../../mods/emi.md
    title: EMI concept (why this mod is disabled)
  - id: decision-0003
    resource: ../../decisions/0003-factories-use-mmr.md
    title: Decision 0003, Factories use Modular Machinery Reborn
---

# What it adds

- A compatibility layer for running JEI plugins with EMI.[^jar][^modrinth]
- Declares the mod IDs `toomanyrecipeviewers` and `jei`, so it would take JEI's place rather than run beside it.[^meta]

# Role in the pack

Covered by the [EMI](/mods/emi.md) concept, which describes the recipe viewer setup. It was disabled, then removed on 2026-10-28.

# Dependencies

- **Requires:** [EMI](/mods/emi.md)

# Config

No config files in `minecraft/config/` or `defaultconfigs/` match this mod.

# Removed

Removed from the instance on 2026-10-28 by the author, cleaning up the pack; it was already disabled. The jar and its `.index` entry are gone, so the `jar` source in the frontmatter no longer exists.

# Why it's disabled

It would replace JEI, and using it would have forced several mod downgrades.[^emi] [Decision 0003](/decisions/0003-factories-use-mmr.md) (superseded by [decision 0013](/decisions/0013-factories-use-mbd2.md) on 2026-11-20) repeats this: Custom Machinery needed it for EMI support, so the pack chose Modular Machinery Reborn instead.[^decision-0003]

# Open questions

- Does anything in the pack still need it? Answered: no; it was removed on 2026-10-28.

[^jar]: Installed jar `toomanyrecipeviewers-0.9.0+mc.21.1.jar.disabled`, META-INF/neoforge.mods.toml (description, dependencies).
[^modrinth]: Modrinth project summary for `tmrv`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, configs, registry counts, data namespaces).
[^emi]: knowledge/mods/emi.md, Setup section.
[^decision-0003]: knowledge/decisions/0003-factories-use-mmr.md, Context section.
