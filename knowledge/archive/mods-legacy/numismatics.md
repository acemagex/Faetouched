---
type: Mod
title: Create Numismatics
description: Create-styled currency; the candidate currency for Stock Demand.
resource: https://modrinth.com/mod/Jdbbtt0i
tags: [factory-economy, economy, create-addon]
integrates: [create, jei]
testpack: test
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:24:57Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/CreateNumismatics-1.1.0+neoforge-mc1.21.1.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: src
    resource: https://github.com/Layers-of-Railways/CreateNumismatics/tree/1.21.1/dev
    title: Source, 1.21.1/dev branch
  - id: utils-jar
    resource: ../../../minecraft/mods/numismaticsutils-2.3-1.21.1.jar
    title: Numismatics Utils 2.3, installed jar metadata
  - id: market
    resource: /proposals/stock-demand-market.md
    title: The market, defined and buildable (Fable week F2), Numismatics and Numismatics Utils read in the installed jars 2026-11-12
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (required_by)
---

# Removed from the pack

Removed by the author in his mod revamp of 2026-12-17: "I've finalized the mods for this version." This page describes the mods as they were at the versions the pack last had (numismatics 1.1.0+neoforge-mc1.21.1, numismaticsutils 2.3-1.21.1). Their jars and `.index` entries are gone, so the `jar` source no longer exists.

# Role in the pack

The candidate currency for the [Stock Demand](/systems/stock-demand.md) economy; not decided. [The market proposal](/proposals/stock-demand-market.md) pays into its bank accounts: accounts are per player and created on first use, and `/numismatics pay <player> <amount> [coin]` (permission level 2, which a script's command has) deposits into one, in spurs when no coin is named.[^market]

# Dependencies

- **Required by:** [Technophobia's Create Numismatified Waystones Compat](/mods/technonw.md).[^meta]

# Integration points

- [Create](/mods/create.md): a Create addon. It puts the Blaze Banker in Create's `fan_transparent` and `passive_boiler_heaters` block tags, and its mixins hook Create's shopping list and stock ticker logistics.[^jar]
- Its EMI mixin (`mixin/client/dev_export/MixinEmiScreenManager`) is a developer-only `@DevMixin` that never runs in a production pack, so EMI is not listed.[^jar]
- [JEI](/mods/jei.md): a JEI plugin with a ghost-ingredient handler.[^jar]
- Coin items share the tag `numismatics:coins`.[^src]
- Addon: [Numismatics Utils](/mods/numismaticsutils.md) 2.3. Its metadata only says "Utilities for Create Numismatics".[^utils-jar]
- Also has compat for ComputerCraft (peripherals for the Vendor, Bank Terminal, Brass Depositor and Salepoint), Carry On and Create Crafts & Additions, which are not in the pack.[^src][^jar]

# Test pack

`test`: adds 62 items, 7 blocks, no recipe types.

# Open questions

- Whether a script can change a Vendor's trades: `setPrice` is public but was not tried.[^market]
- The facts above come from the `1.21.1/dev` branch, which may differ from the installed 1.1.0 release.

Answered by the market proposal (2026-11-13, jars read 2026-11-12):[^market]

- The coins and their values in spurs, read from the jar: `numismatics:spur` 1, `numismatics:bevel` 8, `numismatics:sprocket` 16, `numismatics:cog` 64, `numismatics:crown` 512, `numismatics:sun` 4,096.
- Vendors have a sell mode and a buy mode, and both trade with a player's hand only (pipes can stock them).
- Numismatics Utils adds a bank meter and a portable bank terminal, nothing else.

[^src]: `common/src/generated/resources/data/numismatics/tags/item/coins.json` and `common/src/main/java/dev/ithundxr/createnumismatics/compat/computercraft/implementation/peripherals/`.
[^utils-jar]: Description in `META-INF/neoforge.mods.toml`.
[^jar]: Installed jar contents (compat code, data and metadata).
[^market]: [The market, defined and buildable](/proposals/stock-demand-market.md), "The short version" (items 1 and 2) and "Currency: what Numismatics gives" (`Coin`, `VendorBlockEntity`, `PayCommand`, `BankMeterItem`, `PortableBankTerminalItem`).
[^meta]: `reference/mod-meta.json`: required_by.
