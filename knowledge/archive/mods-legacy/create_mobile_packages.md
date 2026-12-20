---
type: Mod
title: "Create: Mobile Packages"
description: Robo Bees that deliver Create packages directly to players over a linked logistics network.
resource: https://modrinth.com/mod/1vXRfEHZ
tags: [create-addon, storage, utility]
mods: { create_mobile_packages: "0.7.8" }
integrates: [create, curios, jade, jei]
testpack: test
status: stable
generated: { by: claude-code/claude-sonnet-5-5, at: 2026-11-25T21:09:53Z }
sources:
  - id: jar
    resource: ../../../minecraft/mods/create_mobile_packages-1.21.1-0.7.8.jar
    title: Installed jar, META-INF/neoforge.mods.toml
  - id: modrinth
    resource: https://modrinth.com/mod/create-mobile-packages
    title: Modrinth project summary, as stored in reference/mod-meta.json
  - id: page
    resource: https://api.modrinth.com/v2/project/1vXRfEHZ
    title: Modrinth project page body, fetched through the API
  - id: meta
    resource: ../../../reference/mod-meta.json
    title: Generated mod metadata (dependencies, configs, registry counts)
files: [../../../minecraft/config/create_mobile_packages-client.toml, ../../../minecraft/config/create_mobile_packages-server.toml]
---

# What it adds

- Delivery of Create packages directly to the player.[^page]
- A logistics network: Bee Ports link to a network, and Robo Bees only fly to ports and players on the same network.[^page]
- A Bee Port that sends and receives packages by address and needs a Robo Bee in its inventory to send. It has a return mode.[^page]
- 4 items, 1 block and 1 entity type.[^meta]

# Role in the pack

No pack-specific role decided yet.

# Dependencies

- **Requires:** [Create](/mods/create.md).[^meta]
- **Bundled in the jar:** Create Factory Abstractions (`create_factory_abstractions`).[^meta]

# Config

- [create_mobile_packages-client.toml](../../../minecraft/config/create_mobile_packages-client.toml): client settings.
- [create_mobile_packages-server.toml](../../../minecraft/config/create_mobile_packages-server.toml): server settings.

# Integration points

- [Create](/mods/create.md): an addon of Create's package logistics; Robo Bees and Bee Ports carry Create packages.[^page][^meta]
- [Curios API](/mods/curios.md): the portable stock ticker goes in the Curios `body` slot, and compat code finds it there.[^jar]
- [Jade](/mods/jade.md): a Jade plugin that shows Bee Port information.[^jar]
- [Just Enough Items (JEI)](/mods/jei.md): a JEI plugin with a GUI handler and a recipe transfer handler.[^jar]
- Also has compat for Sable and a fluid logistics addon (compat folder `fluidlogistics`), which are not in the pack.[^jar]

# Test pack

`test`: adds 4 items, 1 block, 1 entity type, no recipe types.

# Open questions

- Whether package delivery should feed the stock-demand hand-in is not decided.
- The jar has an EMI compat class (it implements EMI's plugin interface to register exclusion areas), but the jar scan found no registered EMI plugin, and EMI's plugin list in the log of 2026-11-23 (36 plugins, each initialised twice) has no create_mobile_packages entry, so EMI doesn't load the class and `emi` stays out of `integrates`.[^jar]

[^jar]: `neoforge.mods.toml` and compat code in the installed jar.
[^modrinth]: Modrinth summary stored in `mod-meta.json`.
[^page]: Modrinth project body, summarised.
[^meta]: `reference/mod-meta.json` entry for this jar.
