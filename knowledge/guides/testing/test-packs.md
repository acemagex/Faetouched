---
title: Test Pack Tiers
summary: Tier rules for light, test, and full pack subsets, reference/testpack-tiers.json maintenance, testpack-list.ps1 flags, and open tier pins.
kind: guide
status: active
updated: 2026-12-30
covers:
  - reference/testpack-tiers.json
  - tools/testpack-list.ps1
  - tools/test-testpack-list.js
relates_to:
  - knowledge/guides/testing/headless-server.md
  - knowledge/generated/testpack-drop-lists.md
  - knowledge/guides/refresh-reference.md
---

# Test Pack Tiers

Launching the full modpack takes significant time. Most recipe, script, and machine tests only need a subset of enabled mods, so Faetouched classifies every enabled mod into three tiers stored canonically in `reference/testpack-tiers.json` (the [drop lists](../../generated/testpack-drop-lists.md) say how many each holds).

- **`light`:** Scripts, recipes, Multiblocked2 factories, and their dependencies (fastest launch for KubeJS/recipe/factory work).
- **`test`:** Adds all remaining content mods (blocks, items, fluids, entities, worldgen) while dropping client visuals, shaders, HUDs, maps, menus, audio, and cosmetic tweaks.
- **`full`:** Complete pack including client visuals, shaders, UI, audio, and pure gameplay/visual tweaks (mandatory for worldgen and final playtesting).

## Classification Rules

The first matching tier wins (`light` → `test` → `full`): any block, item, fluid, or entity outranks "cosmetic", and a mod that fits neither of the first two rows is `full`. The mods named under `light` and as overrides are closed lists: add one only on purpose, with its reason in the JSON file.

| Tier | Inclusion Rules |
|---|---|
| **`light`** | KubeJS & plugins (`kubejs`, `kubejs_create`, `dg_js`, `create_heat_js`, `ponderjs`, `astages`, `mechanicals`, `mbd2`, `ldlib2`, `entityjs`); the suite mods that recipes and scripts build on; active recipe-type/machine mods (`amendments`, `create`, `create_mechanical_extruder`, `createdieselgenerators`, `createoreexcavation`, `farmersdelight`, `framedblocks`, `multibeds`, `reliable_recipes`, `createcobblestone`, `createliquidfuel`); launch-time optimizations (`modernfix`, `ferritecore`); pinned recipe viewers (`emi`, `jei`). |
| **`test`** | Explicit overrides: `faetouched_fixes` (`citadel_tick_rate` for headless tick-rate tests), `aileron`, `create_trimmed`, `featurerecycler`, the suite's content mods, and data-only add-ons for test-tier mods (`fcbop`, `gravestonecurioscompat`, `mr_farmers_cuttingohthebiomeswevegone`, `mr_farmers_cuttingregionsunexplored`). Plus any other mod whose dumps list items, blocks, fluids, or entities, or whose jar contains `data/*/worldgen/` or `data/*/structure/`. |
| **`full`** | Client visuals, shaders, HUDs, maps, menus, audio, cosmetic/client tweaks, and explicit own-tier overrides (`justenoughbreeding`, `architectury`, `balm`, `platform`, `tendon` — note dependency propagation moves libraries down to `test` whenever a `test`-tier mod requires them). |

### Dependency Propagation & Headless Keeps

- **Hard dependencies propagate downward:** Any library or mod required by a `light` or `test` mod (`required_by` in `reference/mod-meta.json`) is promoted into the smallest tier that requires it, repeated to a fixed point. A need the mod does not declare is set by hand: `cloth_config` is in `test` for Immersive Portals.
- **A jar given with `--extra-mod` counts too:** what it requires is put back into the run, also a mod that calls itself client-only, as Photon does.
- **Headless `keep` list:** Mods kept across all headless tiers regardless of their manifest tier (e.g., `unium`) live in `keep` inside `tools/headless-test.json`. An explicit `--drop-mod <id>` still overrides `keep`.
- **A suite jar of your own:** Give `--drop-mod <id>` with every `--extra-mod` of a suite mod that `reference/modlist.csv` lists: a jar of a name the pack holds is refused, and only after the run has waited for its slot (2026-12-23).

## Updating Drop Lists

After adding, removing, enabling, or disabling mods (following [Refreshing Reference Data](../refresh-reference.md)):

1. Add or update the mod's entry in `reference/testpack-tiers.json` (`tier` and one-line `reason`).
2. Regenerate [Test Pack Drop Lists](../../generated/testpack-drop-lists.md):
   ```powershell
   powershell -ExecutionPolicy Bypass -File tools\testpack-list.ps1 -Write
   ```
   - Fails without writing if a mod has no tier or violates a dependent's tier.
   - `-Fix` lowers under-tiered required dependencies in `reference/testpack-tiers.json` automatically (review diff before committing).
   - `-Strict` turns warnings (unlisted enabled mods or stale entries) into errors.
   - Verify tool behavior with `node tools/test-testpack-list.js`.

## Pitfalls

- **A dedicated server doesn't start with `light`:** that tier leaves Effluvia out, `startup_scripts/faetouched_gases.js` then reports a startup error, and KubeJS stops a server on any of those. Server runs take `test`, recipes and factories too. (2026-12-30)

## Open Questions

- **Pending author tier pins:** Confirm keeping `emi` and `jei` in `light`; decide whether to pin `paxi` (loads pack datapacks such as Structure Dev, currently `full` so `test` drops it) or `lmft` (prevents missing-tag load failures in reduced tiers) into `test` or `light`.
- **Possible `full` → `test` promotions:** `structurify` (applies `minecraft/config/structurify.json` structure removals) and `mr_mending_infinitybyuiinpui` (enchantment compatibility data). `bettercombat` and `attributesetter` stay `full` while the pack ships no custom datapack files for them.
- **Untested client launches:** Standalone Prism `light` and `test` instances are not yet built; launch timing for `light` (with Framed Blocks, Amendments, Multi Beds) and whether `test` needs Feature Recycler or Connectivity remain untested.

## Sources

- Auto-generated drop lists: [Test Pack Drop Lists](../../generated/testpack-drop-lists.md).
- Archived v1 snapshot: [test-pack.md](../../archive/v1-snapshots/playbooks/test-pack.md).
