---
title: "Lode (Faetouched Pack Integration)"
summary: "Faetouched pack integration notes for Lode (0.2.3): tin/deepslate tin veins, dowsing rod recipe, rarity benchmarks, and placeholder art."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/lode/gradle.properties
  - minecraft/kubejs/data/faetouched/lode/**
  - minecraft/kubejs/server_scripts/faetouched_dowsing.js
depends_on:
  - suite/lode/docs/index.md
---

# Lode (Pack Integration)

Lode (`lode`, package `dev.acemagex.lode`, version `0.2.3`, requiring Heddle `>= 0.10.0`) replaces vanilla ore features for Faetouched's stint-worked veins and provides attuned dowsing rods.

> **Canonical standalone technical docs:** [suite/lode/docs/index.md](../../../suite/lode/docs/index.md) ([README](../../../suite/lode/README.md)).
> **Archived v1 build diary & playtest log:** [archive/suite-v1-mods/lode.md](../../archive/suite-v1-mods/lode.md) and [archive/suite-v1-testing/lode/testing.md](../../archive/suite-v1-testing/lode/testing.md).

## Canonical Documentation Map (`suite/lode/docs/`)

| Area | Canonical Docs |
|---|---|
| Architecture & rod mechanics | [architecture.md](../../../suite/lode/docs/architecture.md) |
| Data formats & testing | [data-formats.md](../../../suite/lode/docs/data-formats.md), [testing.md](../../../suite/lode/docs/testing.md) |

## Faetouched Pack Ore & Rod Files

- **Ore veins (`minecraft/kubejs/data/faetouched/lode/vein/`):**
  - `tin.json` — `faetouched:tin_vein` in `#minecraft:stone_ore_replaceables`, `1` chunk in `6`, Y `8`–`80`, `8`–`48` blocks (typical `28`), `#minecraft:is_overworld`.
  - `deepslate_tin.json` — `faetouched:deepslate_tin_vein` in `#minecraft:deepslate_ore_replaceables`, `1` chunk in `8`, Y `-48`–`0`, `8`–`48` blocks (typical `28`), `#minecraft:is_overworld`.
- **Dowsing rod (`minecraft/kubejs/data/faetouched/lode/rod/tin.json`):** Attunes `lode:dowsing_rod` to both tin vein files at horizontal `range: 64`, `close: 8`, `blend: 6` (ignoring depth; dropping worked veins).
- **Placeholder recipe (`minecraft/kubejs/server_scripts/faetouched_dowsing.js`):** `faetouched:lode/dowsing_rod_tin` — shapeless, `2` sticks + `1` tin ingot. Both the attuned tin rod and bare `lode:dowsing_rod` appear in EMI (EMI applies removals after additions).

### Another Ore as a Live Vein

Tin is the pattern for every step. `<ore>` stands for the new name, and all paths are under `minecraft/kubejs/`. Put together from tin's files; no second ore has been made yet.

1. **The block,** in `startup_scripts/faetouched_veins.js`. Only a stint may break it, so it is unbreakable. `noItem()` also takes its loot table away, and the empty `drops` gives it back. Never `requiresTool` (it would then drop nothing) nor `copyPropertiesFrom`:

```js
e.create('faetouched:<ore>_vein').displayName('<Ore> Vein')
  .unbreakable().stoneSoundType().noItem().drops(() => VeinDrops.EMPTY)
```

2. **Its tags,** in `server_scripts/faetouched_veins.js`: add it to the list `veins`, and give it a tag of its own, `faetouched:veins/<ore>`.
3. **What one block gives:** `data/faetouched/loot_table/blocks/<ore>_vein.json`, as `tin_vein.json`.
4. **Its look:** `assets/faetouched/models/block/<ore>_vein.json`, as tin's (the stone with an overlay), and the overlay's picture in `textures/block/`, which is the author's to make.
5. **Where it lies:** `data/faetouched/lode/vein/<ore>.json` ([format](../../../suite/lode/docs/data-formats.md)). Without this file Lode places none.
6. **How it is worked:** `data/faetouched/stint/target/vein/<ore>.json`. Copy `tin.json` there and change `blocks` to the new tag. Its `sequence` is `faetouched:vein/tier1_plain` (one click) or `faetouched:vein/tier2_plain` (spikes, chisel and hammer; [what each does](suite-stint.md)).
7. **Its names** (block, model, picture) go in a `reference/dumps/extra-ids-<system>.txt`, or `id-check.js` fails.

**To try it:** restart for the block, and go to land that is new. `/lode stats` and `/lode here` say what was placed, `/stint inspect` what a vein holds. `/vein` and the tests L1 to L3 know the two tin blocks only: the tests need the new block in `l0_lode_common.js`.

### A Rod for Another Ore

A rod finds only veins that Lode placed, never ordinary ore blocks. In the pack only the two tin veins are Lode's, so another ore first needs [its vein](#another-ore-as-a-live-vein). Then:

1. **What it finds:** `lode/rod/<ore>.json`, of which only `veins` is required: `{ "veins": ["faetouched:<ore>"] }` ([format](../../../suite/lode/docs/data-formats.md)).
2. **Its recipe,** in `faetouched_dowsing.js`, where the component names the rod file:

```js
e.shapeless('lode:dowsing_rod[lode:attunement="faetouched:<ore>"]', ['minecraft:stick', 'minecraft:stick', '<the ingot>'])
  .id('faetouched:lode/dowsing_rod_<ore>')
```

3. **The recipe viewer** lists only the bare rod by itself: add the new one to `RecipeViewerEvents.addEntries` in the same file.

Vein and rod files are read when the world opens, not on `/reload`.

## Measured Rarity & Generation Cost (2,304 New Chunks)

| Seed & Tier | Veins / Chunk (`0.292` target) | Mean / Chunk | Worst Chunk |
|---|---|---|---|
| `1166` (test, ocean + Abyssal Chasm) | `0.153` (`52%`) | `84–87 µs` | `7.4–11.8 ms` |
| `2024` (test, land) | `0.291` (`100%`) | `90 µs` | `15.3 ms` |
| `31337` (test) | `0.279` (`96%`) | `88 µs` | `31.5 ms` |
| `2024` (full + C2ME) | `0.291` (`100%`) | `122 µs` | `23.9 ms` |

- **Ocean & Alex's Caves shortfall (`seed 1166`):** Measured on author call — `65%` ocean (`47%` water in the tin band) and `40%` Alex's Caves Abyssal Chasm rock (excluded from `#minecraft:is_overworld` and stone hosts). Author decision (2026-12-13): keep current rates and add cave-biome host-rock ores later rather than forcing starts inside sparse columns.
- **Author calls:** Veins spawn sealed in solid rock (`cover: 1`) so players dig for ores; an enderman opening a vein after placement is accepted; `tries: 20` search budget kept: [it is what sets the worst chunk](../../../suite/lode/docs/data-formats.md).

## Placeholder Art to Replace (Author-Owned)

Under `suite/lode/src/main/resources/assets/lode/`:
- `textures/item/dowsing_rod.png`, `textures/item/dowsing_rod_held.png`
- `models/item/dowsing_rod.json`, `models/item/dowsing_rod_held.json`
