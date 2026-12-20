---
type: Mod
title: "Create: Better Belt"
description: Lets Create belts take a shaft in line with their direction and be reversed with a wrench without changing shaft rotation.
resource: https://modrinth.com/mod/bWsUYlqP
tags: [create-addon, game-mechanics, utility]
mods: { create_better_belt: "0.1.4" }
integrates: [create]
testpack: test
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:40:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_better_belt-neoforge-1.21.1-0.1.4.jar
    title: Installed jar, META-INF/neoforge.mods.toml, both mixin configs, the file list, the language file and class string constants, read 2026-11-27
  - id: modrinth
    resource: https://modrinth.com/mod/better-belt
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: modrinth-page
    resource: https://api.modrinth.com/v2/project/bWsUYlqP
    title: Modrinth project page body, read 2026-11-27
  - id: log
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the first launch with the mod, 2026-11-27 23:24 (not in git)
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
---

# What it adds

A small quality-of-life addon for Create's belts, by Rok (Apache-2.0).[^jar] The jar's own description is empty; what it does comes from its mod page:[^modrinth-page]

- **Shafts in line with the belt:** a shaft can be placed along the belt's direction to drive it, not only across it.
- **Reversing with a wrench:** right-clicking a belt with a wrench changes its direction without changing the shaft's rotation direction.
- One block, `create_better_belt:inline_belt` ("Inline Belt"), with its own block entity, a loot table, start and end models with plain and brass casings, and entries in the axe and pickaxe mineable tags. It registers no item.[^jar][^meta]
- All of it is done by mixins into Create's belt classes (the mixin names: `BeltBlock`, `BeltBlockEntity` and an accessor, `KineticBlockEntity`, `BeltConnectorItem`, `ArmBeltType`; client: `BeltRenderer`, `BeltVisual`, `BeltConnectorHandler`), all required (`defaultRequire: 1`).[^jar]

# Role in the pack

One of the author's picks from the November mod-scout dry run ([Now](/now.md), "Daily mod scout"), installed by the author on 2026-11-27. No pack-specific role decided beyond that.

# Dependencies

- **Requires:** [Create](/mods/create.md) 6.0.0 or newer, NeoForge 21.1.240 or newer.[^jar]

# Config

No config files: the jar has no config class and the first launch wrote none.[^jar]

# Integration points

- [Create](/mods/create.md): an addon to it; nine mixins into Create's belt, kinetic and mechanical-arm classes, and its inline belt's models reuse Create's belt textures.[^jar]

# Test pack

`test`: adds 1 block.

# Open questions

- Seen in game: it loads with the pack's Create (2026-11-27, no mixin failure in the log).[^log] Neither feature has been tried.
- Its mixins are all required, so a Create update that renames a belt method stops the game at launch: check this mod when Create updates.
- Not read: the mixins' injection points, how an inline belt behaves in a moving contraption, and whether Create addons that also touch belts (the pack has several Create addons) share those targets. The name of `ArmBeltTypeMixin` suggests mechanical arms are taught the new belt; not confirmed.
- Version 0.1.4 is an early release; its mod page asks for bug reports.

[^jar]: Installed jar `create_better_belt-neoforge-1.21.1-0.1.4.jar`: neoforge.mods.toml (author, licence, empty description, dependencies), `create_better_belt.mixins.json` and `create_better_belt.neoforge.mixins.json`, the file list (blockstate, six models, a loot table, two mineable tag files, no config class), the language file's one entry, and the registry classes' string constants.
[^modrinth]: Modrinth project summary for better-belt, as stored in reference/mod-meta.json.
[^modrinth-page]: Modrinth project page body for better-belt, read 2026-11-27.
[^log]: `minecraft/logs/latest.log` of 2026-11-27 23:24: the mod in the loaded list, no mixin apply failure.
[^meta]: reference/mod-meta.json: dependencies and registry counts (1 block).
