---
title: Metals, Ores & Live Veins
summary: Live 15-metal/13-ore B-017 slice, 112 recipes, 151-biome coal-less worldgen, Lode/Stint tin veins, dowsing rod, Qualia ore grades, and KubeJS 7 traps.
kind: spec
status: active
updated: 2026-12-30
covers:
  - minecraft/kubejs/startup_scripts/faetouched_metals.js
  - minecraft/kubejs/server_scripts/faetouched_metals.js
  - minecraft/kubejs/server_scripts/faetouched_ore_cut.js
  - minecraft/kubejs/startup_scripts/faetouched_veins.js
  - minecraft/kubejs/server_scripts/faetouched_veins.js
  - minecraft/kubejs/server_scripts/faetouched_ore_excavation.js
  - minecraft/kubejs/server_scripts/faetouched_dowsing.js
  - minecraft/kubejs/data/faetouched/worldgen/placed_feature/ore_*.json
  - minecraft/kubejs/data/faetouched/neoforge/biome_modifier/*ore*.json
  - minecraft/kubejs/data/faetouched/neoforge/biome_modifier/remove_coal_and_iron.json
  - minecraft/kubejs/data/faetouched/qualia/quale/cut.json
  - minecraft/kubejs/data/faetouched/qualia/quale/richness.json
  - minecraft/kubejs/data/faetouched/qualia/quale/vein_memory.json
depends_on:
  - knowledge/technical/suite-bridges/suite-lode.md
  - knowledge/technical/suite-bridges/suite-stint.md
  - knowledge/technical/suite-bridges/suite-qualia.md
---

# Metals, Ores & Live Veins

Live barebones metal and ore slice (`B-017`, `B-146`, `B-166`) running in `minecraft/kubejs/` with **0 script errors**, **112** explicit `faetouched:` recipes, and live tin veins (Lode, Stint and Qualia).

## Registered Metals, Ores & Fluid (`faetouched_metals.js`)

- **15 Metals (`faetouched:<metal>_ingot` & `_nugget`):** `tin`, `lead`, `silver`, `nickel`, `cobalt`, `antimony`, `steel`, `bronze`, `bell_bronze`, `electrum`, `pewter`, `type_metal`, plus three rare endgame metals (`sidhe_silver`, `argetlam`, `starfall_iron` — items only, no primary ore/source yet).
  - Storage blocks for the first 12 metals; Create-named `_sheet` items for `tin`, `lead`, `silver`, `bronze`, and `steel`; plus `faetouched:steel_rod`.
- **13 Ore Blocks** (stone + deepslate variants with Fortune & Silk Touch loot tables, plus Bog Ore):
  - **Tinstone** (`raw_tin`), **Galena** (`raw_galena`: lead + 30% silver via crushing), **Kupfernickel** (`raw_nickel`), **Kobold Ore** (`raw_cobalt` → `crushed_raw_cobalt`), **Stibnite** (antimony), and **Cinnabar** (quicksilver).
  - **Bog Ore:** Shovel-mined in dirt/mud/clay/gravel, dropping vanilla raw iron (worldgen test; long-term fate still open).
- **Quicksilver fluid (`faetouched:quicksilver`):** Tinted fluid + bucket; Create mixing crushed quicksilver yields `250 mB` (also recovered from `vermilion` in [Gases](../gases/reactions.md)).

## Live Recipes (`faetouched:metals/<metal>/...`)

- Smelting & blasting from ore, raw, and crushed forms; ingot ↔ nugget ↔ storage block conversions.
- **Raw tin has one recipe for each Cut** (`faetouched_ore_cut.js`), to smelt, blast and crush: a cleaner cut smelts sooner and gives more crushed tin ([Grades in Use](../professions/grades-in-use.md)).
- Create pressing (sheets), cutting (steel rod), and crushing: Galena gives lead + `30%` silver; tin ore, nickel, and quicksilver automatically activate Create's native crushing recipes via `c:ores/<metal>` and `c:raw_materials/<metal>` tags.
- **Unheated Create mixing alloys:**
  - `bronze` = `3 copper + 1 tin`
  - `bell_bronze` = `3 bronze + 1 tin` *(from bronze rather than copper so mixed-basin ingredient priority never hijacks bronze)*
  - `electrum` = `gold + silver`
  - `pewter` = `3 tin + 1 antimony`
  - `type_metal` = `4 lead + 1 tin + 1 antimony`
  - `argetlam` = `2 silver + 1 sidhe_silver + 1 tin`
- **Steel:** Plain blast-furnace recipe from an iron ingot (barebones starter; real-world chain planned later).

## Worldgen (`151` Active Overworld Biomes)

Configured via NeoForge biome modifiers under `minecraft/kubejs/data/faetouched/` (post-[ADR 0012](../../decisions/0012-disabling-biomes.md) `151` active Overworld biomes):

- **Removed vanilla & mod features:** `remove_coal_and_iron.json` strips all 5 vanilla coal and iron `underground_ores` features from `#minecraft:is_overworld`. `faetouched_ore_excavation.js` removes all default Create Ore Excavation veins/drilling/extracting recipes.
- **Live pack ore placement (per chunk):**
  - `galena`: `6` (`Y -32..64`) · `stibnite`: `3` (`Y -48..32`) · `cobalt`: `4` (`Y -64..0`)
  - `nickel`: `ore_nickel_deep` `2` (`Y -64..0`) + `ore_nickel_mountain` `8` in `#c:is_mountain` (`Y 0..160`)
  - `cinnabar`: `8` in `#c:is_badlands` (`Y 0..80`) — currently reachable only in 5 Terralith badlands biomes (`white_mesa`, `snowy_badlands`, `savanna_badlands`, `red_oasis`, `painted_mountains`, ~`2.75%` surface share; rebalancing tracked separately)
  - `bog_iron`: `24` in `#c:is_swamp` (`Y 50..70`, buried in dirt/mud/clay/gravel, never touching air) + `ore_bog_iron_river` `12` in `#minecraft:is_river` (`Y 40..64`)
- **Ores bound to a surface biome mostly fail underground** (cinnabar, `ore_nickel_mountain`): their biome check meets the cave biome, which holds about 86% of the space of the noise caves. Read from the files, not seen in the game; for the ore rebalance (B-026).
- **Loose tin ore DEPRECATED (author, confirmed 2026-12-30):** Loose underground `faetouched:tin_ore` (`add_ore_tin.json` / `ore_tin.json`, currently `10`/chunk `Y 0..96`) is **deprecated** — tin is mined exclusively through Lode/Stint veins below. *(Pending cleanup in a dedicated pack PR: removing `add_ore_tin.json` requires updating `test_world/tests/n2_tin_vein_worldgen.js`, while `faetouched:tin_ore` and `deepslate_tin_ore` blocks stay registered for `tier2_chiselled.json` and `n1`/`n3` test controls.)*

## Live Ore Veins, Dowsing Rod & Ore Qualia (`Lode` + `Stint` + `Qualia`)

- **Unbreakable veins (`faetouched_veins.js` + [Lode](../../technical/suite-bridges/suite-lode.md) `0.2.3`):** `faetouched:tin_vein` and `faetouched:deepslate_tin_vein` cannot be mined normally and drop `1` raw tin per block only through a [Stint](../../technical/suite-bridges/suite-stint.md) sequence regardless of enchantments. Lode places sealed, face-connected veins (`8`–`48` blocks, triangle peak `28`, never touching another vein) in `#minecraft:is_overworld`:
  - `lode/vein/tin.json`: `#minecraft:stone_ore_replaceables`, `1/6` chunks, `Y 8..80`.
  - `lode/vein/deepslate_tin.json`: `#minecraft:deepslate_ore_replaceables`, `1/8` chunks, `Y -48..0`.
- **Dowsing rod (`faetouched_dowsing.js`, `lode/rod/tin.json`):** Placeholder shapeless recipe `faetouched:lode/dowsing_rod_tin` (`2` sticks + `1` tin ingot) crafts an attuned `lode:dowsing_rod` detecting both tin vein tiers (`range: 64`, `close: 8`, `blend: 6`).
- **Live Ore Qualia ([Qualia](../../technical/suite-bridges/suite-qualia.md), `data/faetouched/qualia/quale/`):**
  - `richness.json` (`percentage`, default `0`, plain ore shows nothing = "ordinary"): vein-rolled `0–100%` richer than ordinary. Pure chance for now (the author).
  - `cut.json` (`levels`: `rough` `0`, `fair` `0.6`, `clean` `0.9`; default `rough`): how cleanly ore was extracted from waste rock. In live `stint/target/vein/deepslate_tin.json` → `tier2_plain.json`, `faetouched:cut` is weighted equally across **both `spikes: 1` AND `chisel: 1`** (Tier 1 stone tin carries no `cut`, which counts as rough).
  - `vein_memory.json` (`percentage`, default `0`): the retired memory game's score, shown as "Recall". No vein writes it (the author, 2026-12-23) and nothing reads it; the file stays so tin already mined keeps its line. Such tin does not stack with newly mined tin.

## Placeholder Art & KubeJS 7 Traps

- **Placeholder art:** `62` metal/ore textures generated by `tools/placeholder-art.mjs` (all pack placeholders are listed in `minecraft/kubejs/placeholders-faetouched.md`). Drop final author art directly over any file — the script never overwrites hand-authored textures.
- **KubeJS 7 gotchas learned in `faetouched_metals.js` / `faetouched_veins.js`:**
  1. `noDrops()` and `noItem()` both disable loot tables (follow `noItem()` with `.drops(() => BlockDrops.EMPTY)` to keep a custom `data/<ns>/loot_table/blocks/` override).
  2. In Create recipes, plain `'#tag'` parses as a fluid tag — always wrap item tags in `Ingredient.of('#tag')`. Use `CreateItem.of(item, chance)` (`.withChance()` throws on 1.21).
  3. Create basins run the matching recipe with the most ingredients (keep subset alloys separated, e.g., bell bronze from bronze).
  4. Fluids require an explicit type (`e.create(id, 'thin'|'thick').tint(...)`).
  5. KubeJS 7 registers explicit `faetouched:` IDs verbatim (adds `kubejs:` only when unprefixed); worldgen lives strictly in datapack JSON and applies only to new chunks; asset filenames under `kubejs/assets/` must be lowercase.

## Sources

- Refactored from archived [materials.md](../../archive/wave3-v1-systems/materials.md) (`B-017`, `B-146`, `B-166`) and verified against live `faetouched_*.js`, `lode/`, `stint/`, and `qualia/` data files (2026-12-20).
