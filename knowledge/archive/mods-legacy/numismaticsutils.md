---
type: Mod
title: "Create: Numismatics Utils"
description: "Quality-of-life items for Create Numismatics bank accounts: a HUD bank meter and a portable bank terminal."
resource: https://modrinth.com/mod/8kRKVjUw
tags: [factory-economy, economy, utility]
integrates: [curios, numismatics]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/numismaticsutils-2.3-1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-numismatics-utils
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/8kRKVjUw
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
  - id: market
    resource: /proposals/stock-demand-market.md
    title: The market, defined and buildable (Fable week F2), its class list read 2026-11-12
files: [../../../minecraft/config/numismaticsutils-client.toml]
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mod as it was at version 2.3-1.21.1, the last the pack had. Its jar and `.index` entry are gone, so the `jar` source no longer exists.

# What it adds

- A Bank Meter, worn in a curio slot, that shows the account balance in the top right of the screen.[^page]
- A Portable Bank Terminal for depositing and withdrawing currency from anywhere.[^page]
- Better shared-account handling: a linked card in the card curio slot makes the meter and terminals use the shared account.[^page]
- 2 items.[^meta]

# Role in the pack

Part of the economy covered by [Numismatics](/mods/numismatics.md), which describes it alongside the base mod. For [Stock Demand](/systems/stock-demand.md) it adds nothing: its classes are the bank meter, the portable terminal, an overlay and one mixin on the bank terminal, so a market has nothing to use.[^market]

# Dependencies

- The jar metadata lists no hard dependencies. The mod's page names [Create](/mods/create.md), [Numismatics](/mods/numismatics.md) and [Curios](/mods/curios.md) as required.[^meta][^page]

# Config

- [numismaticsutils-client.toml](../../../minecraft/config/numismaticsutils-client.toml): client settings, for example the HUD meter.

# Integration points

- [Curios](/mods/curios.md): adds `bank_meter` and `card` Curios slots and tags its Bank Meter for them.[^jar]
- [Numismatics](/mods/numismatics.md): an addon for Numismatics bank accounts; its recipes use the Numismatics Bank Terminal, alongside Create parts.[^jar][^page]
- Also tags ATM blocks from Whimsy Deco, which is not in the pack.[^jar]

# Test pack

`test`: adds 2 items, no recipe types.

# Open questions

- Whether the Bank Meter's HUD position and the portable terminal suit the pack's economy. Test in game.

[^jar]: Installed jar contents: `neoforge.mods.toml`, Curios slot data, tags and recipes.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
[^market]: [The market, defined and buildable](/proposals/stock-demand-market.md), "The short version" (item 2) and its footnote `utils` (source `utils-jar`).
