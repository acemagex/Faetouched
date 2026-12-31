---
title: AgriCraft ReReloaded
summary: Data-driven crop breeding (4.0.31) used for ore-rooted crops, manufactured soils, fertilizer-locked crops, plant modifiers, and fluid-logged crops.
kind: reference
status: active
updated: 2026-12-20
covers:
  - minecraft/config/agricraft.jsonc
relates_to:
  - knowledge/gameplay/gases/index.md
  - knowledge/gameplay/suite-roadmap/effluvia.md
  - knowledge/technical/mods/core-and-tooling/create.md
---

# AgriCraft ReReloaded

**Mod ID:** `agricraft` `4.0.31` (CurseForge fork; requires [Resourceful Config](../../../archive/mods-legacy/resourcefulconfig.md)). Everything is datapack-driven under `data/<ns>/agricraft/{plants,soils,fertilizers,mutations,weeds}/`, shipping 18 built-in resource crops, 32 vanilla crops, 10 soils, bone meal, 1 weed, and bundled packs for Biomes O' Plenty and Farmer's Delight.

## Role in Faetouched

Adopted for **cultivation that feeds processing chains**, not for 10/10/10 stat grinding (2026-11-17). Five verified pack patterns (checked from jar/source, not yet built or tested in game):

### 1. Ore-Rooted Crops (Phytomining)
- `requirement.block_conditions` inspects the block **two blocks below the crop** (under the soil) by block/tag + optional blockstates (`"states": ["level=0"]`).
- Each condition has a `strength` threshold (max stat is `10`, so `11` is unbypassable). Only the **first condition the plant cannot ignore** is evaluated — a list acts as a progression ladder (`[{ore, strength: 6}, {stone, strength: 11}]`), while a block tag handles "any of". Infertile crops stall rather than die; season requirements are ignored without a seasons mod.

### 2. Manufactured Soils
- Soil JSON defines `variants` (blocks/tags) plus immutable `humidity`, `acidity` (7 steps), `nutrients`, and `growth_modifier`. Custom soils are KubeJS blocks registered as AgriCraft soils. Crop sticks can stand on solid blocks while `crop_sticks_prevent_trampling` is on, but read no soil values and remain infertile. Sprinklers only hydrate vanilla farmland; irrigation tanks hold water only.

### 3. Fertilizer-Locked Crops
- Fertilizer JSON supports `variants`, `trigger_mutation`, `trigger_weeds`, `potency`, `neutral_on`, `negative_on` (`reduce_growth`, `kill_plant`), and particles.
- **Create deployers apply fertilizers and consume them** (`DeployerHandler` fires `CommonHooks.onRightClickBlock`; dispensers only handle bone meal).
- With `disable_fertilizer_weeds: true` (default), each dose advances one stage regardless of growth chance; `trigger_mutation` forces one cross-stick breeding tick.
- **Recommended lock pattern:** `growth_chance: 0`, `growth_bonus: 0`, `harvest_stage: 0` (every harvest costs doses per stage), `cloneable: false`, `spread_chance: 0`, add species to `minecraft:bone_meal`'s `neutral_on`/`negative_on`, and gate initial acquisition behind a rare mutation.
- **It locks growth, not seeds** (read at 4.0.29): a broken plant always drops its seed, a mutation can't be tied to one fertilizer, and random ticks breed too.

### 4. Plant Modifiers (`"modifiers": [{"id": "agricraft:<name>", "value": "<id>"}]`)
Only `fungus`, `summon`, and `tree` read `value`:
- `brightness` (light 0–16 with growth), `experience` (4 XP + `(Gain - 1)` 50% rolls on harvest), `summon` (spawns `value` on player/deployer harvest; Create moving harvester excluded), `tree` (hardcoded vanilla bone meal grows `value` sapling), `fungus` (requires matching nylium soil), `burn` (`avgStat` seconds), `bushy` (slows entities), `poison` (`1 s/stat`, sneaking exempt), `wither` (`0.5 s/stat`), `thorns` (cactus damage + destroys >5 s dropped items).
- **`redstone` is broken in bytecode:** Overrides light emission instead of `getRedstonePower` and never emits redstone.

### 5. Fluid-Logged Crops & Gas Boundary
- **Liquid crops (`4.0.30+`):** `core.fluidloggable_fluids` in `agricraft.jsonc` accepts custom fluid IDs (e.g., `faetouched:quicksilver` — currently empty). Buckets submerge crop sticks, `fluid_condition` requires them, and Create open-ended pipes can drain them. **Keep the list tiny:** each added fluid adds `816` crop blockstates, requires a restart, and server/client lists must match identically or clients disconnect. **A plant without a matching `fluid_condition` shrinks back in any listed fluid,** and lava kills it, so gas or water in an ordinary crop withers it.
- **What the player sees:** a `block_conditions` need shows as AgriCraft's riddle in the tooltip; an effect from a script shows nowhere.
- **No general fluidlogging mod reaches the crop** (both for 1.21.1 were read on 2026-11-17), and they are a risk beside C2ME, ScalableLux and Sodium.
- **Gases stay out of `fluidloggable_fluids` (author call, 2026-11-27):** Pack [gases](../../../gameplay/gases/index.md) act on crops from beneath the soil via `block_conditions` or a script (chosen, not built, and which of the two is open) rather than fluidlogging crop sticks. (External mods can also register custom conditions via `AgriGrowthConditionRegistry.getInstance().add`.)

## Config & Integrations

- **`minecraft/config/agricraft.jsonc` (open config decisions):**
  - `override_vanilla_farming: true` (default) converts vanilla seeds into AgriCraft seeds on planting — **open decision** whether to set `false` so plain vanilla farming stays frictionless without forcing AgriCraft mechanics on every player.
  - `load_default_plants: true` (default) enables 18 metal/gem resource crops outside Faetouched's progression — **open decision.** Suggested: `false` first, then the pack's own plants.
  - `disable_fertilizer_weeds: true`, `allow_fertilizer_mutation: true`, `create_harvester_reverts_growth: true`, `fluidloggable_fluids: []`.
- **Grass gives AgriCraft's seeds and no wheat seeds:** its loot modifiers (`agricraft:short_grass_drops`, `tall_grass_drops`) carry `"reset": true`, which throws away what the grass gave before them (`allow_grass_drop_resets: true` in the config lets them). A drop of ours comes through because the pack's `global_loot_modifiers.json` is read after the jars' (4,000 tufts on a pack server, 2026-12-31).
- **Integrations:** [Create](../core-and-tooling/create.md) (built-in harvester mixin + contraption pass-through; the add-on [AgriCraft Create Compat](../../../archive/mods-legacy/agcraftcompat.md) changed the harvester a second time and left the pack on 2026-12-30), [EMI](../core-and-tooling/emi.md)/JEI (mutation & growth pages), Jade plugin, Farmer's Delight & [Biomes O' Plenty](../worldgen/biomesoplenty.md) bundled crop packs.

## Test Pack

`test` — adds blocks and items (`reference/testpack-tiers.json`). Prism metadata mistakenly flags `side = 'server'`, but AgriCraft requires both sides (`both` in the tester pack per [ADR 0014](../../../decisions/0014-tester-pack-on-packwiz.md)).

## Open Questions

- Confirm `minecraft/kubejs/data/faetouched/agricraft/...` loads AgriCraft datapack registries.
- Test `tree` modifier behavior on farmland and alongside [Dynamic Trees](../worldgen/dynamictrees.md).
- Verify whether an infertile mutation child simply stalls or dies.
- Pin and test updates carefully (fast-moving fork).

## Sources

- Installed jar `AgriCraft-neoforge-1.21.1-4.0.31.jar` (source/bytecode verified at `4.0.29`/`4.0.30`), Create `6.0.10` `DeployerHandler`, `minecraft/config/agricraft.jsonc`.
- Archived full v1 note: [archive/v1-snapshots/mods/agricraft.md](../../../archive/v1-snapshots/mods/agricraft.md).
