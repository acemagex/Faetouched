---
title: KubeJS Create
summary: The KubeJS integration for Create.
kind: reference
status: active
updated: 2026-12-24
---

# KubeJS Create

**Mod ID:** `kubejs_create` `2101.3.1-build.18` (`kubejs-create-neoforge-2101.3.1-build.18.jar`)

## What it adds

- A KubeJS integration for Create.

## Role in the pack

Covered by the [KubeJS](kubejs.md) concept, which describes the pack's scripting. It needs [Create](create.md) and KubeJS.

## Dependencies

- **Requires:** [Create](create.md), [KubeJS](kubejs.md).
- **Required by:** [Create Heat JS](../../../archive/mods-legacy/create_heat_js.md), [KubeJS Diesel Generators](../../../archive/mods-legacy/dg_js.md).

## Config

No config files.

## Integration points

- [KubeJS](kubejs.md): a KubeJS add-on; it plugs Create support into KubeJS scripts.
- [Create](create.md): KubeJS recipe schemas under Create's namespace (`data/create/kubejs/recipe_schema/`), so scripts can write Create recipes: compacting, conversion, crushing, cutting, deploying, emptying, filling, haunting, item application, mechanical crafting, milling, mixing, pressing, sandpaper polishing, sequenced assembly and splashing, plus a basin schema.

## Test pack

`light`: KubeJS plugin with schemas for Create's recipe types.

## Open questions

- The schema files are named after Create's recipe types; each schema's full field list has not been read. [Create and mod hooks](../../scripting/create-and-mod-hooks.md) records the schema functions (2026-11-18: `heated`, `superheated`, `keepHeldItem`; sequenced assembly loops, default 5), and the pack's scripts use the compacting, mixing, pressing, cutting and crushing schemas.

## Sources

- Installed jar `kubejs-create-neoforge-2101.3.1-build.18.jar` (`reference/modlist.csv`, `reference/mod-meta.json`).
