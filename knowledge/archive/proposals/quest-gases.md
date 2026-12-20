---
type: Proposal
title: Thirteen gases for the profession quests
description: Adopted (2026-11-19). Six new gases (zephyr, firedamp, scalding steam, reek, rime, argent) beside the seven of the engine, 40 reaction rules over one open-flame list, three new fluids (vitriol, moonwater, vermilion; since 2026-11-20 the gas-to-fluid rules make each through a condensate gas that settles into it), a scald damage effect, and the new rule kinds the quests need (block results, sky and weather conditions, intake by collector, gas-reading blocks, masks and detectors), built in five slices. All five slices are built and stub-tested: 1 (rig scaling), 2 (the six gases and the 29 rules today's engine expresses), 3 (block results: R8, R29 to R33, R39), 4 (the condition rules R34, R35, R36 and R38, and the tag `faetouched:sky_shade`) and 5 (the rime intake by collector, the registry of gas-reading blocks, the Beaked Mask and the Sapper's Safety Lamp, and the rig's gear section); the plan is done apart from in-game checks.
tags: [gases, professions, quests, kubejs, reactions]
status: draft
verdict: adopted
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
files: [../../../minecraft/kubejs/startup_scripts/faetouched_gases.js, ../../../minecraft/kubejs/server_scripts/faetouched_gases.js, ../../../minecraft/kubejs/assets/faetouched/blockstates, ../../../minecraft/kubejs/assets/faetouched/models/item]
mods: { kubejs: "2101.7.2-build.381", kubejs_create: "2101.3.1-build.18", create: "6.0.10", agricraft: "4.0.31", curios: "9.6.1+1.21.1" }
sources:
  - id: gases
    resource: /systems/gases.md
    title: The gas system as built (the engine, the table, the rules, the rig)
  - id: professions
    resource: /systems/profession-principles.md
    title: Profession principles (the profession quests whose steps the rules serve; the design set aside as a plan on 2026-11-21)
  - id: vanilla
    resource: ../../../../../libraries/com/mojang/minecraft/1.21.1/minecraft-1.21.1-client.jar
    title: Minecraft 1.21.1 client jar (data/minecraft/damage_type/hot_floor.json, data/minecraft/tags/damage_type/is_fire.json, data/minecraft/tags/block/candles.json and ice.json, blockstates/candle.json with its lit property)
  - id: agricraft-jar
    resource: ../../../minecraft/mods/AgriCraft-neoforge-1.21.1-4.0.30.jar
    title: AgriCraft 4.0.29, assets/agricraft/blockstates/crop.json, com/agricraft/agricraft/common/registry/ModBlocks.class and com/agricraft/agricraft/common/block/CropBlock.class (read with tools/jar.js in slice 3)
---

# Summary

The analyst's design of 2026-11-19, revised the same day with the author's answers, and adopted by the author ("start building", 2026-11-19). It gives the profession quests the gases their steps name, and the reactions that make those steps play. This concept summarises it; the gas system itself is [Gases](/systems/gases.md).[^gases] Rig sizes in the design came from a model that reproduces the seven-gas rig.

**The author's answers (2026-11-19):**
- A gas-gas rule counts for both gases.
- **One open-flame list everywhere:** fire, lit campfires, lit candles and lava; never torches, lanterns, furnaces or blaze burners (heated mixers make hydrogen).
- No reaction drops items: an item comes only through a machine, as vermilion does through Create compacting.
- **Two steams:** scalding steam is a new gas that only an open flame or a machine makes.
- Condensate on argent pools is fine; the intervals and tints stand; tinted glass counts as a roof (slice 4).

# The gases

Engine gases keep their table positions; the six new ones are appended. Lightest first:

| Gas | Density | Interval | Tint | Inside | Role |
|---|---|---|---|---|---|
| hydrogen | -3000 | 1 | F4F8FF | none | Unchanged; tops every shared roof |
| **zephyr** | -2000 | 1 | B8F0E0 | slow falling 4 s | Lift for nets, lofts and launch towers |
| **firedamp** | -1400 | 2 | E3D9A6 | none | Seep, oven and gasworks gas; stove fuel |
| **scalding_steam** | -1200 | 1 | FFE4D6 | scald: 1 damage of `minecraft:hot_floor`, at most every 10 ticks | Quench bursts; cools back to steam |
| steam | -1000 | 2 | E8EEF2 | none | Unchanged, harmless |
| glimmermist | -300 | 4 | C9A7FF | glowing 10 s | Unchanged |
| bog_miasma | +400 | 4 | 6B8F3A | nausea, poison I | Unchanged |
| **reek** | +900 | 3 | A8843A | blindness 6 s, hunger I 10 s | Roasting fumes |
| carbon_dioxide | +1500 | 2 | B8BCC0 | slowness I, weakness I | Smothers flames, feeds crops (slice 3) |
| **rime** | +2200 | 2 | CFEFFF | slowness I 6 s | Cold-heat supply, drawn from ice (slice 5) |
| chlorine | +3000 | 1 | D8E85A | poison II | Unchanged |
| condensate | +5000 | 1 | 3F76E4 | none | No longer the heaviest |
| **argent** | +8000 | 1 | 9AA4B4 | mining fatigue I 8 s, nausea 8 s | Retort losses; heavier than every gas but vermilion and quicksilver condensate |

`minecraft:hot_floor` is in `#minecraft:is_fire`, so Fire Resistance blocks the scald.[^vanilla]

**The fluid condensates** (the author's call, 2026-11-20, after the five slices: "moonwater conversion from glimmermist should be a condensation reaction, like steam is ... apply this logic to anything that is a fluid conversion type"). Four more gases, appended after argent, so the table has 17. Each is what one fluid-making rule now makes, 8 layers for the 8 it uses, a heavy sinking gas that looks like its fluid and settles into that fluid's source once a full cell has sat still for 20 ticks, as condensate does into water:

| Gas | Density | Made by | Settles into | Tint |
|---|---|---|---|---|
| moonwater_condensate | +5500 | R9, R10 (glimmermist at ice or rime) | `faetouched:moonwater` | D8D0FF |
| vitriol_condensate | +6500 | R19 (reek with steam or scalding steam) | `faetouched:vitriol` | C8D86A |
| vermilion_condensate | +9000 | R20 (argent and reek) | `faetouched:vermilion` | C8302C |
| quicksilver_condensate | +10000 | R11, R12 (argent at ice or rime) | `faetouched:quicksilver` | C8CED6 |

Lightest to heaviest among the sinking liquids: condensate 5000, moonwater 5500, vitriol 6500, argent 8000, vermilion 9000, quicksilver 10000; all interval 1. Condensate is still below every gas but argent and these four, and argent is no longer the heaviest. Nothing in the design's dependencies moves: the rules' partners, chances, order and layer costs are unchanged, and the quests that read rime, reek, steam or argent see the same gases. A condensate that forms inside an argent pool sinks through the argent to the floor and settles there. **R8 vitriol_scrub** (reek over water changes the water block itself) and **R39 ice_melt** stay block results. As built, the four never settle in the Nether (the settle rule is off there for every settling gas). Proposed and not built: letting them settle there, and moonwater condensate cooling scalding steam (R37) or flash-boiling on lava (R28) as water condensate does.

The order interferes on its own: heavier waste (chlorine, condensate, argent) lifts rime out of its pit and lifts a carbon dioxide blanket; carbon dioxide on a reek trap keeps the reek off the water; a lighter gas takes the roof (hydrogen over a zephyr loft, scalding steam over a hood's steam).

# The rules

Forty rules. **T** works in today's engine; **K1** needs block results, **K6** conditions. Priority is table order per gas.

- **T, built in slice 2:** R1 to R6 (the engine's; R2 gains lit candles through the shared open-flame list), R7 souring by reek, R9 and R10 moonwater condensate (glimmermist at ice or rime), R11 and R12 quicksilver condensate (argent at ice or rime), R13 thaw (rime at a flame), R14 frost condensation (steam at rime), R15 fouling (rime and reek), R16 afterdamp (firedamp flashes at a flame and leaves carbon dioxide), R17 burn-off (miasma to carbon dioxide at a flame), R18 sweetening, R19 acid mist (reek with either steam makes vitriol condensate), R20 recombination (argent and reek make vermilion condensate; tried before R11 and R12), R21 sublimate, R22 hepar (hydrogen through reek turns to miasma), R23 thaw in the Nether, R24 bleaching, R25 grounding (zephyr at cold iron), R26 quenching wind (zephyr at lava), R27 ventilation (zephyr thins firedamp), R28 flash boil (condensate at lava), R37 cooling (scalding steam at water, ice, rime or condensate), R40 scorching (steam at a flame turns scalding).
- **K1, built in slice 3:** R8 vitriol scrub (a full reek cell turns a water source into vitriol, in the water's cell, and is used up), R29 smothering (carbon dioxide puts out fire), R30 snuffing (unlights campfires and candles, keeping their other properties), R31 fertilizing (crops and `agricraft:crop` still growing get a random tick),[^agricraft-jar] R32 freezing (rime freezes a water source, -2), R33 ice formation (a full condensate cell beside rime becomes ice, rime -1), R39 ice melt (scalding steam melts plain ice into water, -1; listed before R37). R29 to R31 use no gas. No reaction drops items itself: each firing is one block change or one random tick, though a changed block can make vanilla pop off what was attached to it (a torch on melted ice), as vanilla's own ice melting does.
- **K6, built in slice 4:** R34 sublimation (rime in a `warm` biome, 2% a check), R35 fading (glimmermist under `sky` by `day`, 20% a check; plain glass and panes are open, stained glass shades, tinted glass is a roof), R36 thunder flash (firedamp in a `storm`, 2% a check, as R16: glass, panes and iron bars shelter it), R38 slow cooling (scalding steam, `always`, 5% a check, never in an ultrawarm dimension: a settled cell lasts about 10 s). The format and the numbers are in [Gases](/systems/gases.md).

**Loops:** only R6 and R28 add layers (1:2), and steam condenses at 2:1. Cooling can't loop: only R40 or a machine makes scalding steam. One cycle by design: steam held at an open flame swings between steam and scalding steam (R40, R38) at a fixed mass for as long as the flame stands.

# Fluids and blocks

- `faetouched:quicksilver` exists (R11, R12). New: `faetouched:vitriol` (thin, about C8D86A; R8, and R19 through vitriol condensate), `faetouched:moonwater` (thin, about D8D0FF; R9, R10 through moonwater condensate), `faetouched:vermilion` (thick, about C8302C; R20 through vermilion condensate), each with a block and a bucket. Since 2026-11-20 no reaction places one straight from gas: the condensate gases settle into them (above).
- Vermilion goes back to `faetouched:cinnabar` in a Create compactor (`faetouched:gases/vermilion_compacting`), returning less quicksilver than the argent that was lost.
- `faetouched:sky_shade` (a block tag of stained glass, built in the server script, slice 4). `faetouched:beaked_mask` and `faetouched:safety_lamp`, two plain items (slice 5; no recipes yet, since the quests' rewards make them).

# New rule kinds

- **K1, block results** (built in slice 3; the format is in [Gases](/systems/gases.md)): `{ block, at: 'partner' | 'self' }`, `{ state, at: 'partner' }`, `{ tick, at: 'partner' }` and `{ fluid, at: 'partner' }`, with the partner filters `source` (the fluid's own source block, so never a waterlogged block) and `growing` (the block's own bonemeal test, called each check, since AgriCraft keeps growth in a block entity).
- **K6, conditions** (built in slice 4, table-driven, ANDed, read only when the rule is checked): `sky` (sky light 15, then a scan up for a `faetouched:sky_shade` block or any ID containing `stained_glass`), `storm` (thundering and `isRainingAt`), `day` (vanilla's `isDay`, which a thunderstorm fails), `warm` (base temperature 1.0 or more), `always` and `ultrawarm`. `snowy` (vanilla's height-adjusted `coldEnoughToSnow`, for K3) came with slice 5.
- **K3, intake by collector** (built in slice 5): a gas collector facing blue ice (or packed ice, four times slower) where it is cold enough to snow, read at the ice, draws rime into its tank, on average one layer per 10 s per blue-ice face and per 40 s per packed-ice face; the ice isn't used up and nothing appears in the world. The format is `GAS_INTAKES = [{ id, gas, block, every, conditions }]` (see [Gases](/systems/gases.md)).
- **K2, blocks that read gas** (built in slice 5): `gasSense(level, pos, spec)` reads the cell against each listed face of a block (at most 6 reads, a block at most every 20 ticks) and can spend layers; a registry, `GAS_SENSORS`, hooks each registered KubeJS block entity block and keeps the reading in its data and, if asked, a block state property. **The registry is empty: the profession machines add the entries** (the steam hood and the curing yard read normal steam only).
- **K5, masks and detectors** (built in slice 5): `GAS_MASKS = { 'faetouched:beaked_mask': ['bog_miasma', 'chlorine'] }` ends the effects of those gases on a wearer (head armor slot or a Curios head slot); `GAS_DETECTORS = { 'faetouched:safety_lamp': { firedamp: 'blue', carbon_dioxide: 'gutter' } }` makes a held lamp turn blue in firedamp and gutter in carbon dioxide, read once a second.
- **Damage effect:** `{ damage, amount }` on a gas's effects (built in slice 2, with `every`).
- K7 (reactions that drop items) is dropped.

# Debug rig

As built now, 17 gases (with the four fluid condensates) give 230 chambers in 64 x 14 x 167 = 149,632 cells, still refused as a whole, and the biggest `gas <key>` build is 36,729 cells, under the cap. Thirteen gases gave 164 chambers after slice 5 (157 after slice 4, 153 after slice 3, 146 after slice 2; the design estimated about 160); slice 1 wrapped rows at 64 blocks, moved the explosive chambers into a `blasts` section and added `/gas debug gas <key>` and `/gas debug rule <id>`, keeping the cap of 65,536 cells. Slice 2 adds the rising-gas fluid layout (R26) and 7-layer cells for a settling reacting gas (R28). Slice 3 adds the block-result partners (fire on netherrack, a lit campfire, wheat on farmland, water, plain ice) and a pair layout for R33, whose condensate is held at 7 layers a cell: 153 chambers, the boxes unchanged. Slice 4 adds the condition chambers (a red concrete divider, a roof of invisible light blocks for R36; the legend names the place or time) and a note per condition rule that it acts on its gas in every chamber: 157 chambers in 64 x 14 x 128 cells. Slice 5 adds the `gear` section (gas rooms for the mask, the lamp and the scald, a collector chamber for each intake and a chamber for each registered sensor, none with a divider): 164 chambers in 64 x 14 x 135 = 120,960 cells, still refused as a whole, and every `gas <key>` build still fits (at most 30,624).

# Slices

1. **Rig scaling.** Built (ef1471e).
2. **The six gases:** table entries with the damage effect, six blockstates, R7, R9 to R28, R37 and R40, candles in R2, the three fluids and the compacting recipe. Built, stub-tested; the author regenerates the dumps.
3. **K1** (R8, R29 to R33, R39), with `agricraft:crop` in `reference/dumps/extra-ids.txt`. Built, stub-tested (not run in game).
4. **K6** (R34 to R36, R38) and `faetouched:sky_shade` (tinted glass a roof, the author's answer). Built, stub-tested (not run in game).
5. **K3, K2 and K5**, with the mask and the lamp (the intake rates confirmed by the author, 2026-11-19). Built, stub-tested; the mask and the lamp tried in game by the author (2026-11-20), the rime intake and K2 not yet. K2 is the mechanism and its registry only: the blocks it serves belong to the profession machines. The plan is done apart from in-game checks.
6. **The fluid condensates and the side faces** (the author's requests, 2026-11-20): four condensate gases (17 in all), six rules changed to make them, and the cloud blocks' `transparent(false)` so a taller cell's side beside a shorter cell of the same gas is drawn (see [Gases](/systems/gases.md)). Built, stub-tested, and tried in game by the author (2026-11-20: the four condensates and the side faces).

**Art:** none required. Slice 5 made scripted placeholders for `textures/item/beaked_mask.png`, `textures/item/safety_lamp.png` and `textures/item/safety_lamp_blue.png` (`tools/placeholder-art.mjs`, listed in `minecraft/kubejs/placeholders-faetouched.md`) for the author's final art; `textures/block/argent.png` is still optional (the gas clouds share one texture). All under `minecraft/kubejs/assets/faetouched/`.

# Questions for the author

Answered by the author (2026-11-19): vanilla neighbour drops are accepted (a reaction causing a drop, like a torch on melted ice, is not producing an item, which is what the author rules out); tinted glass is a roof (it blocks sunlight, neither clear nor stained glass); the intake rates stand (blue ice one layer per 10 s per face, packed ice 40 s); R36 uses `storm`, so glass and iron bars shelter firedamp from lightning; 1 damage per hit is right for the scald; vermilion stays a fluid.

Still open:

1. (Found while building slice 2.) With R20 counting for both gases, the reek cell rolls R20 too, so a full argent cell between reek and ice turned to vermilion 16 to 27 times in 40 in the stub test (6 seeds), not a quarter. Keep, or let R20 roll only on the argent's update?
2. A firedamp chain stops short: the cell under the rig's divider refills with 2 or 3 layers, and that thin cell's flash (0.3 to 0.45) reaches no neighbour. Should a flash prime what a weaker blast reaches, or is a stalled pocket fine?
3. A sealed still with lava under packed or blue ice cycles forever: R1 condenses steam at the ice (2:1), R28 boils it back at the lava (1:2). Accept, or let R28 lose a layer? (Under plain ice it ends since slice 3: the scalding steam melts the ice.)
4. (Slice 3, the builder's readings.) R8 uses up the whole reek cell (the table gives only the minimum of 8); a water result in the Nether leaves air, as vanilla's melting ice does; `source` refuses waterlogged blocks and water plants; a random tick never runs on a lava-logged block (AgriCraft's sticks would drop). Keep these?
5. (Slice 3.) R31 gives a crop beside carbon dioxide a random tick about every 46 ticks, some 30 times the game's rate, and R29 to R31 use no gas. Is that the strength wanted? A light check is added (the author's call, 2026-11-19: crops count as growing only at raw light 9 or more), so unlit crops no longer keep the cell awake; a full-grown BWG oddion in the light still does (a useless tick about every 46 ticks, an update every 6 to 10 ticks). Accept the strength and the oddion case?
6. (Slice 4, the builder's readings.) `day` is vanilla's `isDay()`, so a thunderstorm at noon counts as night (Dew at Dawn's mist doesn't fade in one); the sky scan reads at most 64 blocks of column; a settled scalding cell cools in about 10 s but a rising burst is checked at every update and cools sooner; any wake cools scalding steam wherever it is, the rig's chambers included, and a random tick wakes a dormant one within about a minute; glimmermist in any rig chamber fades by day under open sky, so build the rig at night or break the dividers soon. Keep these?

7. (Slice 5, the builder's readings; the details are in [Gases](/systems/gases.md) under Open questions.) K2 has no registration of its own, only the mechanism; the mask is a plain item worn in a Curios head slot, not armor, and ends new effects only; the lamp reads 45 cells once a second and changes its model through custom model data; the mask and the lamp have no recipes (the quests' rewards make them). Keep these, and should the mask be a helmet? **Partly answered (the author, in game, 2026-11-20):** the mask works in the Curios slot and stays Curios-only ("the beaked mask is fine"), and the lamp burns blue beside firedamp and gutters beside carbon dioxide ([Gases](/systems/gases.md), "Checked in game by the author"). Still open: the recipes, K2 and the effects rule.
8. (The fluid condensates, 2026-11-20.) Keep R8 vitriol_scrub and R39 ice_melt as block results? Let the four condensates settle in the Nether (a flag on `settles`), or keep them as gas there? Should moonwater condensate cool scalding steam (R37) or flash-boil on lava (R28)? Is the order right (moonwater 5500, vitriol 6500, argent 8000, vermilion 9000, quicksilver 10000)?

**Quest text to change:** quenches make scalding steam (twelve steps, such as Fire-setting 2 and Rust Bluing 3); normal steam stays for slaking and the hotbed; plain-ice condensers melt (R39: Retort and Fire 1, Fire-gilt Silk 3); reek turns some argent to vermilion (Circling Vessel 1); top up the trap's water (R8); soften Fire Siphon 2 (R16); the mist fades at dawn (Dew at Dawn 2); no iron in lofts (R25); afterdamp snuffs campfires (Mine to Bloom 1); storms flash firedamp in the open (R36); vented carbon dioxide quickens beds (R31); hydrogen through reek turns to miasma (Leach Heap 3).[^professions] Since 2026-11-20 every step that says one of these gases turns into a fluid passes through a condensate: glimmermist beside ice or rime makes moonwater condensate (R9, R10), argent beside ice or rime quicksilver condensate (R11, R12), argent beside reek vermilion condensate (R20, Circling Vessel 1) and reek beside steam or scalding steam vitriol condensate (R19). Each is 8 layers that settle into a source of the fluid about a second after the cell has sat still, so the text should say the gas condenses and then settles, and a machine that takes the fluid finds it only after that second. R8 (reek over water) is unchanged. The analyst worked from the Professions session's gas dossier (`prototypes/professions/gas-dossier.md`, regenerated 2026-11-19 20:48Z; in git since 8e82ad5, 2026-11-20), which lists every quest step that names a gas.

[^gases]: [Gases](/systems/gases.md): the engine, the reaction fields and the rig this design extends.
[^professions]: [Profession principles](/systems/profession-principles.md): the questlines whose steps are named here (the design set aside as a plan on 2026-11-21; the steps themselves are in Profession questlines and Profession crossings).
[^vanilla]: Minecraft 1.21.1 client jar: `data/minecraft/damage_type/hot_floor.json`, listed in `data/minecraft/tags/damage_type/is_fire.json`; `data/minecraft/tags/block/candles.json`; `assets/minecraft/blockstates/candle.json` (a `lit` property).
[^agricraft-jar]: AgriCraft 4.0.29 jar: `assets/agricraft/blockstates/crop.json`, `com/agricraft/agricraft/common/registry/ModBlocks.class` and `com/agricraft/agricraft/common/block/CropBlock.class` (read with `tools/jar.js` in slice 3: `crop` is registered in the `agricraft` namespace; `randomTick` and `isValidBonemealTarget` confirmed).
