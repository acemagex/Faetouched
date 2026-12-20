---
type: Mod
title: EMI
description: The pack's recipe viewer; JEI runs alongside it for compatibility.
resource: https://modrinth.com/mod/fRiHVvU7
tags: [recipe-viewer, core]
mods: { emi: "1.1.24+1.21.1+neoforge", jei: "19.76.1.484" }
integrates: [sodium]
testpack: light
status: stable
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:06Z }
sources:
  - id: emi-page
    resource: https://modrinth.com/mod/emi
    title: EMI project page
  - id: emi-jar
    resource: ../../minecraft/mods/emi-1.1.24+1.21.1+neoforge.jar
    title: Installed EMI jar, classes
  - id: meta
    resource: ../../reference/mod-meta.json
    title: Generated mod metadata (required_by)
verified: { by: human:acemagex, at: 2026-10-09T18:38:22Z }
---

# Role in the pack

The recipe viewer, and a hard requirement (see the [vision](/vision/pack-vision.md)). A mod that breaks EMI doesn't go in.

# Setup

- JEI 19.70 is installed alongside EMI. EMI supports JEI plugins,[^emi-page] so mods that only integrate with JEI still show their recipes in EMI. JEI's own interface needs no config change to stay out of the way: EMI's `JemiPlugin.registerRuntime` gives JEI its own ingredient list, bookmark overlay, recipe screen and filter in place of JEI's, so JEI's interface doesn't appear. Read from the emi 1.1.24 jar's bytecode (2026-11-25; JEMI loads in latest.log of 2026-11-23); no session recorded a look in game.
- Too Many Recipe Viewers would have replaced JEI, and using it would have forced several mod downgrades; it was disabled, then removed on 2026-10-28.

# Dependencies

- **Required by:** [EmiAccelerator](/archive/mods-legacy/emi_accelerator.md), [EMI Enchanting](/archive/mods-legacy/emi_enchanting.md), [EMI Loot](/archive/mods-legacy/emi_loot.md), [EMI Ores](/archive/mods-legacy/emi_ores.md), [EMIffect](/archive/mods-legacy/emiffect.md), [EMI++](/mods/emixx.md), [EMI Addon: Extra Mod Integrations](/archive/mods-legacy/extra_mod_integrations.md).[^meta]

# Integration points

- [Sodium](/mods/sodium.md): its stack batcher looks up Sodium's sprite utility by name when Sodium is present, so animated item textures keep working.[^emi-jar]
- EMI loads JEI plugins,[^emi-page] but JEI is on this concept's `mods:` line, so it is not listed in `integrates`.
- The other direction, added 2026-10-29: [The Twilight Forest](/mods/twilightforest.md), [BCLib](/mods/bclib.md), [BetterEnd](/mods/betterend.md) and [BetterNether](/mods/betternether.md) ship EMI plugins of their own (see their concepts).

# Test pack

`light`: recipe viewer for checking recipes and Multiblocked2 previews in the light pack. Pinned, pending the author's confirmation.

# Open questions

- Which mods' JEI pages render badly in EMI? Note them here when found.

[^emi-page]: Project description: "with JEI compatibility".
[^emi-jar]: Installed EMI jar: `dev/emi/emi/screen/StackBatcher` looks up Sodium's `SpriteUtil` by name.
[^meta]: `reference/mod-meta.json`: required_by.
