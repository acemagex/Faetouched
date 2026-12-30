---
title: KubeJS
summary: "JavaScript pack scripting, with KubeJS Create and PonderJS."
kind: reference
status: active
updated: 2026-12-30
---

# KubeJS

**Mod ID:** `kubejs` `2101.7.2-build.381` (`kubejs-neoforge-2101.7.2-build.381.jar`)

## Role in the pack

The main tool for custom pack behaviour: recipes, gas simulation, custom mobs (via [EntityJS](entityjs.md)), and tutorials for [Factories](../../../gameplay/factories.md) (see [Economy](../../../gameplay/economy.md) for the parked Stock Demand system).

## Installed pieces

- **KubeJS 2101.7.2.** KubeJS version numbers start with the Minecraft version (2101 = 1.21.1); this is KubeJS 7.
- **[KubeJS Create](kubejs_create.md):** Create integration for KubeJS.
- **[PonderJS](../../../archive/mods-legacy/ponderjs.md):** creates Ponder scenes and tags from KubeJS.

## Folders

All under `minecraft/kubejs/`. They hold the pack's own scripts, such as the gas engine ([gases](../../../gameplay/gases/index.md)), metals and ore excavation.

| Folder | Used for | Reload with |
|---|---|---|
| `startup_scripts/` | Registering items, blocks and anything that must exist at load | Game restart (`/kubejs reload_startup_scripts` is unreliable) |
| `server_scripts/` | Recipes, tags, loot tables, server events | `/reload` |
| `client_scripts/` | Tooltips and other client-side things | F3+T in general, but in this pack F3+T with a world open ran out of the 12 GB heap and hung the game (2026-10-30): restart the game instead (not retried since the 2026-11-18 mod cuts) |
| `assets/`, `data/` | Act as a resource pack and a datapack | F3+T (same caveat as client scripts) / `/reload` |
| `config/` | KubeJS config, and the only folder scripts can access besides the world | - |
| `exported/` | Data dumps (git-ignored) | - |

Logs for each script type are in `minecraft/logs/kubejs/`. Error line numbers that no longer match the file mean the old script still runs.

KubeJS 7's class filter allows `net.minecraft` (only `net.minecraft.Util` blocked) and `java.util`, but blocks `java.io` and `java.nio` (read in the 2101.7.2 jar's `kubejs.classfilter.txt`). Mojang names work in scripts on NeoForge 1.21, and screenshots work by passing `mc.gameDirectory` into `Screenshot.grab(File, String, RenderTarget, Consumer)`. Smooth Loading Screen carries a second mod, Faster Screenshots, which takes over how they are captured and saved: look for the file itself before counting a shot as taken.

## Gotchas

- Most KubeJS examples online target older versions. Check syntax against the KubeJS 7 docs.
- `config/web_server.json` holds a local auth token and is git-ignored.
- KubeJS's local web server keeps one whole processor busy for as long as the game runs: its thread (`KubeJS ... build`) asks for new connections in a loop without waiting (`HTTPServer.run` in the nested `tiny-java-server-1.0.0-build.33.jar`; 1.0 of 16 processors in every stretch of three flights, 2026-12-25).

## Dependencies

- **Required by:** [Create Heat JS](../../../archive/mods-legacy/create_heat_js.md), [KubeJS Diesel Generators](../../../archive/mods-legacy/dg_js.md), [EntityJS](entityjs.md) (since B-073, 2026-11-26), and the KubeJS Create and PonderJS addons covered here.

## Integration points

KubeJS itself (`kubejs`); KubeJS Create and PonderJS have their own concepts.

- [JEI](../../../archive/mods-legacy/jei.md): an optional dependency with a JEI plugin, whose script events add, hide and describe entries, register subtypes, and remove categories and recipes.
- [EMI](emi.md): an optional dependency with an EMI plugin, whose script events add, hide and describe entries and remove categories.
- [Architectury](../../../archive/mods-legacy/architectury.md): an integration that lets scripts pass Architectury fluid stacks where KubeJS expects fluids.
- [Jade](../../../archive/mods-legacy/jade.md): its built-in client plugin checks whether Jade is loaded and, if so, adds `jade.modName.<mod id>` language entries from the mod names scripts set.
- Bundles Better Advanced Tooltips (`betteradvancedtooltips`), which is not a separate mod in the pack.
- Also has compat for Game Stages and REI, and recipe schemas for Dank Storage and Extended Crafting, which are not in the pack.

## Test pack

`light`: the scripting mod itself.

## Open questions

- Save the KubeJS 7 doc pages we rely on into `reference/docs/`.

## Sources

- Installed jar `kubejs-neoforge-2101.7.2-build.381.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
