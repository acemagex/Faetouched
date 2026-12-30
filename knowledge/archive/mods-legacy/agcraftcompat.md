---
type: Mod
title: AgriCraft Create Compat
description: Lets Create's harvester harvest AgriCraft crops; AgriCraft ReReloaded already contains the same code, so this addon is redundant.
resource: https://modrinth.com/mod/agricraft-create-compat-by-kuki
tags: [farming-food, create-addon]
mods: { agcraftcompat: "1.0.0" }
integrates: [agricraft, create]
testpack: test
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-11-17T23:42:12Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/agcraftcompat-1.0.0.jar
    title: Installed jar, mixin config and CreateHarvesterMixin read with javap, 2026-11-17
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, license)
  - id: src
    resource: https://github.com/Vivoxti/AgriCraft-ReReloaded/tree/4.0.29
    title: AgriCraft ReReloaded source at 4.0.29, HarvesterMovementBehaviourMixin
  - id: mr
    resource: https://modrinth.com/mod/agricraft-create-compat-by-kuki
    title: Modrinth project page and API data (licence, source link), read 2026-11-17
---

> **Left the pack on 2026-12-30** (the author): AgriCraft holds the same harvester code itself. This page describes it as it was.

# What it adds

One mixin, `CreateHarvesterMixin`, on Create's `HarvesterMovementBehaviour.visitNewPosition`: a harvester passing a mature AgriCraft crop harvests it with AgriCraft's rules and resets its weeds; an unripe crop and its weeds lose a stage.[^jar] No items, blocks or config.

# Role in the pack

Added by the author with [AgriCraft ReReloaded](/mods/agricraft.md) on 2026-11-17. **Redundant, and worse:** ReReloaded 4.0.29 contains this addon's code (its source credits Kuki2008) and patches the same method at the same point. ReReloaded's handler cancels the rest of the method; this addon's never cancels. If ReReloaded's runs first, this one never runs. If this one runs first, ReReloaded's runs after it on the crop just harvested, finds it unripe and, with `create_harvester_reverts_growth`, sets it back a stage: every crop is handled twice.[^jar][^src] ReReloaded's pass-through for crop sticks is a separate patch and works either way. Recommended: remove it (the author's call).

# Dependencies

- **Requires:** [AgriCraft ReReloaded](/mods/agricraft.md), [Create](/mods/create.md).[^meta]
- License: All Rights Reserved in its jar's metadata;[^meta] its Modrinth project says MIT.[^mr]

# Config

No config files.

# Integration points

- [Create](/mods/create.md) and [AgriCraft ReReloaded](/mods/agricraft.md): the mixin above.[^jar]

# Test pack

`test`: it needs AgriCraft, which is in `test`.

# Open questions

- Which of the two mixins runs first in this pack (so whether crops are handled twice)? Settled by removing this addon.

[^jar]: The installed jar, read 2026-11-17.
[^meta]: `reference/mod-meta.json`.
[^src]: `HarvesterMovementBehaviourMixin` in ReReloaded's NeoForge source.
[^mr]: Modrinth's project data for `pJAm1G0w`, read 2026-11-17.
