---
type: Mod
title: AttributeSetter
description: Changes the default attributes of entities and items through datapacks.
resource: https://modrinth.com/mod/tbDE3NLR
tags: [pack-tooling, game-mechanics, mobs, utility]
mods: { attributesetter: "2.3-neoforge" }
integrates: [curios]
testpack: full
status: stable
generated: { by: antigravity/gemini-4-neon-xhigh, at: 2026-12-05T08:02:02Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/attributesetter-2.3-neoforge.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/attributesetter
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: research
    resource: ../../../reference/research/2026-11-27-apothic-mods.md
    title: Research note of 2026-11-27, the checks against the installed pack
files: [../../../minecraft/config/attributesetter-server.toml]
---

# What it adds

- A lightweight mod that changes entities' and items' default attributes through datapacks.[^modrinth]

# Role in the pack

No pack-specific role decided yet. Since [Apothic Attributes](/mods/apothic_attributes.md) was adopted (the author's call, 2026-11-27) it is the installed datapack route for giving entities and items those attributes, and one of three untested ways to set that mod's 5% base critical chance to 0 per entity type.[^research]

# Dependencies

- **Optional / integrates with:** [Curios](/mods/curios.md) (the jar has a compat folder for it).[^jar]

# Config

- [attributesetter-server.toml](../../../minecraft/config/attributesetter-server.toml)

# Integration points

- [Curios](/mods/curios.md): a `curios` compat folder lets its datapack entries set attribute modifiers on items worn in Curios slots, per slot (through Curios' attribute-modifier event).[^meta][^jar]

- **Item tooltips, and [Apothic Attributes](/mods/apothic_attributes.md):** it redraws the attribute section of every item tooltip (`AttributeSetterClient.mergeTooltips`, on `ItemTooltipEvent`; "Attribute Merging", added in 2.2 by its changelog). For the main hand it adds every modifier on attack damage and attack speed to the player's base value and writes one green line; other modifiers become one line per attribute and operation. The method returns at once when `Attributesetter.isApothic` is set, and that is set from `ModList.isLoaded("attributeslib")`: Apothic Attributes' ID on 1.20, where on 1.21.1 it is `apothic_attributes`. So in this pack the merge runs beside Apothic Attributes, and NeoForge's merged tooltips (which Apothic Attributes switches on: a gold base line when another modifier is merged into it, the parts listed while Shift is held) never show. It reads the stack's modifiers itself, so `GatherSkippedAttributeTooltipsEvent` has no effect on its lines. Seen in the game on 2026-12-05: a wooden sword with a +5 bonus from [Qualia](/mods/qualia.md) read "9 Attack Damage" in green. No config key turns it off (the one config file holds only `[unique]`), and 2.3 is the newest version for 1.21.1 (Modrinth, 2026-12-05).[^jar] [Faetouched Fixes](/mods/faetouched_fixes.md) 1.4.0 corrects the check (`attributesetter_apothic_id`, B-116, 2026-12-05; not yet tested in game), so beside Apothic Attributes the merge no longer runs.

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: game-mechanics, mobs, utility).

# Open questions

- The jar has no description, so the datapack format is not documented here. Read the Modrinth page before using it; this is now the first thing to settle if the pack sets Apothic attributes by datapack.
- By the research note of 2026-11-27 it mixes into `AttributeInstance` (two injections) and `LivingEntity` (tick, save, load); no clash with Apothic Attributes was found, and the pack has loaded with both.[^research]

[^jar]: Installed jar `attributesetter-2.3-neoforge.jar`, META-INF/neoforge.mods.toml (description, dependencies); for the tooltip merge, the bytecode of `com/httpedro/attributesetter/AttributeSetterClient` and `Attributesetter` (`node tools/jar.js class`, read 2026-12-05).
[^modrinth]: Modrinth project summary for `attributesetter`, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json (dependencies, bundled jars, integration folders, registry counts, config files).
[^research]: `reference/research/2026-11-27-apothic-mods.md`, "What it changes just by being installed" and "Against the installed pack".
