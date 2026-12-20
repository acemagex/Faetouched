---
type: Mod
title: Placebo
description: Shadows_of_Fire's library, needed by Apothic Attributes; carries data-driven brewing recipes, gear sets and trader trades.
resource: https://modrinth.com/mod/tCkE8p2N
tags: [library]
mods: { placebo: "9.9.4" }
integrates: []
testpack: full
status: stable
generated: { by: claude-code/claude-fable-5-2, at: 2026-11-28T06:40:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/Placebo-1.21.1-9.9.4.jar
    title: Installed jar (SHA-512 equal to Prism's index entry), META-INF/neoforge.mods.toml and placebo.mixins.json, read 2026-11-27
  - id: research
    resource: ../../../reference/research/2026-11-27-apothic-mods.md
    title: "Research note of 2026-11-27: Placebo 9.9.4 read in its published source jar"
  - id: cfg
    resource: ../../../minecraft/config/placebo.cfg
    title: The config file as the first launch wrote it (2026-11-27)
  - id: log
    resource: ../../../minecraft/logs/latest.log
    title: Game log of the first launch with the mod, 2026-11-27 23:24 (not in git)
  - id: modrinth
    resource: https://modrinth.com/mod/placebo
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/placebo.cfg]
---

# What it adds

- A library used by most of its author's mods; by its summary it provides no game features of its own, "save for maybe a couple debug commands".[^modrinth] MIT in the jar; it registers no items, blocks, fluids or entities.[^jar][^meta]
- Data-driven registries the Apothic family uses: brewing mixes, gear sets and wandering trader trades.[^research] At world load the log shows 37 brewing mixes (all Apothic Attributes'), 0 gear sets and 0 trader trades.[^log]
- Mixins: `AnvilBlock` (to post an anvil-landing event), `ItemStack` (to cache objects) and two datagen classes; client: `AbstractContainerScreen` and `ChatComponent`.[^jar][^research]
- **It fetches two files from the author's GitHub at every client launch:** a "patreon wings" and a "patreon trails" list, loaded on their own threads (the log: 45 wings and 52 trails). There is no config key for it.[^research][^log]
- It starts NeoForge's event bus early in its constructor, which a source comment calls an experiment.[^research]

# Role in the pack

Library needed by [Apothic Attributes](/mods/apothic_attributes.md), which the author adopted on 2026-11-27. Nothing else in the pack needs it.[^meta]

# Dependencies

- **Requires:** NeoForge 21.1.187 or newer only.[^jar]
- **Required by:** [Apothic Attributes](/mods/apothic_attributes.md).[^meta]

# Config

- [placebo.cfg](../../../minecraft/config/placebo.cfg): group `wandering_trader`, two server-side keys, `Clear Generic Trades` and `Clear Rare Trades` (both false): whether the wandering trader's vanilla trade lists are emptied before datapack trades are added.[^cfg]

# Integration points

- None found.

# Test pack

`full`: required by [Apothic Attributes](/mods/apothic_attributes.md), which is `full`; adds no blocks, items, fluids, entities or worldgen itself.

# Open questions

- Seen in game: it loads, and its two downloads and three registries appear in the log (2026-11-27).[^log] Nothing else has been checked.
- The download at launch is the one thing a tester's machine does that the pack didn't do before; whether it fails quietly offline has not been tried.
- The debug commands the summary mentions were not read.
- The research note read the published source jar, not the class files.

[^jar]: Installed jar `Placebo-1.21.1-9.9.4.jar` (its SHA-512 equals the hash in `minecraft/mods/.index/placebo.pw.toml`): neoforge.mods.toml (author, licence, dependencies) and placebo.mixins.json.
[^research]: `reference/research/2026-11-27-apothic-mods.md`, paragraph "Placebo 9.9.4": read in the published source jar of this version.
[^cfg]: `minecraft/config/placebo.cfg`, as written by the first launch.
[^log]: `minecraft/logs/latest.log` of 2026-11-27 23:24: "Loaded 52 patreon trails", "Loaded 45 patreon wings", "Registered 0 gear_sets", "Registered 0 wanderer_trades", "Registered 37 brewing_mixes".
[^modrinth]: Modrinth project summary for placebo, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: dependencies, `required_by`, configs and registry counts (none).
