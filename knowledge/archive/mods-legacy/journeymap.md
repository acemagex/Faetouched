---
type: Mod
title: Journeymap-NeoForge
description: Real-time in-game map that can also be viewed in a web browser.
resource: https://modrinth.com/mod/lfHFW1mp
tags: [exploration, adventure, utility]
mods: { journeymap: "1.21.1-6.0.11" }
integrates: [biomesoplenty, c2me, create, geckolib]
testpack: full
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:07Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/journeymap-neoforge-1.21.1-6.0.10.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/journeymap
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/journeymap-server.toml]
---

# What it adds

- A real-time map used in game or in a web browser as you explore.[^jar][^modrinth]
- Bundles Common Networking (commonnetworking), the JourneyMap API (journeymap_api) and pngj inside its jar.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Config

- [minecraft/config/journeymap-server.toml](../../../minecraft/config/journeymap-server.toml): server settings

`config/journeymap-server.toml` holds only the admin list, at defaults. Client settings are 8 files in `minecraft/journeymap/config/6.0/`, and server ones 6 per-dimension files in `minecraft/journeymap/server/6.0/`; both folders are git-ignored, so they are per machine (checked 2026-11-25).

# Integration points

- [C2ME](/mods/c2me.md): `journeymap/client/ui/dialog/AutoMapPopup` shows a C2ME warning in its auto-map dialog when C2ME is loaded.[^jar]
- [Biomes O' Plenty](/mods/biomesoplenty.md): a block handler (`journeymap/client/mod/impl/BiomesOPlenty`) for its plant and crop blocks on the map.[^jar]
- [Create](/mods/create.md): a block handler (`journeymap/client/mod/impl/CreateMod`) for Create's railway casing, valve handle and fake track blocks.[^jar]
- [GeckoLib 4](/mods/geckolib.md): `journeymap/client/model/entity/GeckoLibHelper` reads GeckoLib entity models through GeckoLib's `RenderUtil` and turns their bones into model parts, so it can draw GeckoLib entities.[^jar]
- Not in the pack: a handler for the old Streams mod (mod ID and block namespace `streams`), loaded only if that mod is present, so inactive here; [Streams Reflowing](/mods/streamsreflowing.md) is `streamsreflowing` (block `streamsreflowing:stream`). Read from the JourneyMap jar's `ModBlockDelegate` (bytecode, 2026-11-25).[^jar]
- Also has compat or block handlers for Controlify, AzureLib, Bibliocraft, Chinjufu, CodeChickenLib, Immersive Railroading, Project Vibrant and TerraFirmaCraft, which are not in the pack.[^jar] Other mods add to the map through the bundled JourneyMap API (the other direction).

# Test pack

`full`: adds no blocks, items, fluids, entities or worldgen (Modrinth categories: adventure, utility).

# Open questions

- The in-browser live map is off (`enabled` is false in `minecraft/journeymap/config/6.0/journeymap.webmap.config`, port 8080; local config, git-ignored, so per machine). Whether the author wants it is undecided.
- Whether any setting in those folders (see "Config") needs a pack value is not checked.

[^jar]: Installed jar contents (compat code, data and metadata).
[^modrinth]: Modrinth project summary and categories, as stored in reference/mod-meta.json.
[^meta]: reference/mod-meta.json: registry counts, config files, dependency lists.
