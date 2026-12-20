# Thirteen gases for the profession quests (B-034 design)

The analyst's design, 2026-11-19. Nothing in the project was changed. Sources: the gas dossier (regenerated at 20:48Z; my rerun matches it), `knowledge/systems/professions.md` and `gases.md`, both `faetouched_gases.js` scripts, and `reference/dumps/`.

**(revised)** Revised the same day with the author's answers, which add scalding steam as a thirteenth gas.

Rig sizes come from a model that reproduces today's rig (54 chambers, 103 x 14 x 43).

## 1. Gas table (revised)

Engine gases keep their table positions. Listed lightest first. Tints are placeholders on the shared `gas` texture. New risers get ceiling Y 192 (Nether 120).

| Key | Name | Density | Interval (ticks) | Tint | Light | Inside | Role, and where it collides |
|---|---|---|---|---|---|---|---|
| hydrogen | Hydrogen | -3000 | 1 (3) | F4F8FF | 0 | none | Unchanged. Tops every shared roof, so it finds any fire above |
| zephyr | Zephyr | -2000 | 1 (3), by hand | B8F0E0 | 0 | slow falling 4 s | New. Lift for nets, lofts, the loom, launch towers. Takes the roof from firedamp and steam |
| firedamp | Firedamp | -1400 | 2 (6) | E3D9A6 | 0 | none | New. Seep, oven and gasworks gas; stove fuel. Gathers under drift and shop roofs |
| scalding_steam (revised) | Scalding Steam | -1200 | 1 (3), by hand (formula 3; bursts climb fast) | FFE4D6 | 0 | scald: 1 damage per hit, `minecraft:hot_floor` (in `#minecraft:is_fire`, so Fire Resistance blocks it), one hit per 10 ticks | New. Quench bursts at hot metal. Hangs above steam under a hood for about 10 s, then cools to steam |
| steam | Steam | -1000 | 2 (6) | E8EEF2 | 0 | none | Unchanged: harmless |
| glimmermist | Glimmermist | -300 | 4 (12) | C9A7FF | 0.5 | glowing 10 s | Unchanged. Lowest riser: any riser leaking in pushes it out |
| bog_miasma | Bog Miasma | +400 | 4 (12) | 6B8F3A | 0 | nausea 8 s, poison I 4 s | Unchanged. Lightest sinker: floats on every pooled gas |
| reek | Reek | +900 | 3 (9) | A8843A | 0 | blindness 6 s, hunger I 10 s | New. Roasting fumes. Floats on CO2, rime, chlorine |
| carbon_dioxide | Carbon Dioxide | +1500 | 2 (6) | B8BCC0 | 0 | slowness I, weakness I 6 s | Numbers unchanged. Now smothers flames, feeds crops |
| rime | Rime | +2200 | 2 (6), by hand | CFEFFF | 0 | slowness I 6 s | New. Cold-heat supply, drawn from ice (K3). Lies under CO2 and reek |
| chlorine | Chlorine | +3000 | 1 (3) | D8E85A | 0 | poison II 4 s | Unchanged |
| condensate | Condensate | +5000 | 1 (3) | 3F76E4 | 0 | none | Numbers unchanged. No longer the heaviest: on argent its full cells settle into water (accepted) |
| argent | Argent | +8000 | 1 (3) | 9AA4B4 | 0 | mining fatigue I 8 s, nausea 8 s | New. Retort losses. "The heaviest gas" in four steps and the palette |

**The order interferes on its own:**
- **Heavier waste lifts a working gas out of its pit:** chlorine, condensate or argent under rime starves a cold heat, and those three or rime lift a CO2 blanket off an annealing bed.
- **CO2 shields water:** CO2 on a reek trap keeps the reek off the water.
- **Lighter gas takes the roof:** hydrogen takes a zephyr loft's roof, and (revised) scalding steam takes a hood's top.

**Existing gases that change:**
- **Condensate** stops being the heaviest (gases.md and one stub check change).
- **R2** gains lit candles.
- **(revised)** Steam stays harmless, but gains a hot twin that only open flame or a machine makes.

## 2. Reactions

**Open flame:** `#minecraft:fire`, lit `#minecraft:campfires`, lit `#minecraft:candles` and `#minecraft:lava`. Never torches, lanterns, furnaces or blaze burners, since heated mixers make hydrogen (Lime and Acid 2). The Pitch Flare (Pots of Fire) must land as one of these to light firedamp.

**Cold iron** (rule 25): `minecraft:iron_block`, `minecraft:iron_bars`, `minecraft:chain`, `minecraft:iron_door`, `minecraft:iron_trapdoor`, `faetouched:steel_block`.

**Reading the table:**
- **Counting:** a gas-gas rule counts for both gases.
- **Priority:** table order per gas.
- **Ratios:** "a:b" means a layers give b of product.
- **Partner use:** "x -n" means the partner loses n layers.
- **Marks:** ★ marks a rule on the quests' list.
- **Kind:** T works today; K1 and K6 are new kinds.

| # | id | Gas | Partner | Result | Chance | Min | Kind | Play reason (quest steps) |
|---|---|---|---|---|---|---|---|---|
| 1 | condensation | steam | `#minecraft:ice` | condensate 2:1, not ultrawarm | 1 | 2 | T | R1, unchanged |
| 2 | ignition ★ | hydrogen | open flame | explodes, 1 per layer up to 8, fire, `tnt` | 1 | 1 | T | R2 plus candles. Crown Glass 3, Leach Heap 3 |
| 3 | dissolving | chlorine | `#minecraft:water` | -1 | 0.2 | 1 | T | R3. Retort and Fire 2's trench |
| 4 | annihilation | chlorine | hydrogen | -1, x -1, smoke | 0.5 | 1 | T | R4 |
| 5 | souring ★ | glimmermist | bog_miasma | 1 miasma at the partner; flips when it is full | 0.1 | 1 | T | R5. Hawthorn Ward 3, Dew at Dawn 3 |
| 6 | evaporation | condensate | ultrawarm | steam 1:2 | 1 | 1 | T | R6 |
| 7 | souring_reek ★ | glimmermist | reek | as R5, product reek | 0.1 | 1 | T | Sealing the Hall 3, Six Impossible Things 3, Breathing Vault |
| 8 | vitriol_scrub ★ (revised) | reek | `#minecraft:water` source | `faetouched:vitriol` source in the water's cell; the water is used up | 1 | 8 | K1 | Alum Shale 3, Poison Flue 3, Smalt Livery 2, Fire and Fume 2 |
| 9 | moonwater_ice ★ | glimmermist | `#minecraft:ice` | `faetouched:moonwater` source | 1 | 8 | T | Dew at Dawn 3 |
| 10 | moonwater_rime ★ | glimmermist | rime | moonwater, x -1 | 1 | 8 | T | Dew at Dawn 3 |
| 11 | quicksilver_ice ★ | argent | `#minecraft:ice` | `faetouched:quicksilver` source | 1 | 8 | T | Salvage 3, Retort and Fire 1, Amalgam Press 3, Trodden Silver |
| 12 | quicksilver_rime ★ | argent | rime | quicksilver, x -2 | 1 | 8 | T | Escaped argent in a rime-cooled sump |
| 13 | thaw ★ | rime | open flame | steam 1:1 | 1 | 1 | T | Slag and Shield 2, Fae Escapement 2, Fire in a Pot 2, Lost Wax 3 |
| 14 | frost_condensation ★ | steam | rime | condensate 2:1, x -2, not ultrawarm | 1 | 2 | T | Smithy steam spends a cold pit's rime and drops condensate on the basin |
| 15 | fouling | rime | reek | -1, x -1, `minecraft:white_ash` | 0.25 | 1 | T | Fire and Ice 2: "reek speckles into the rime and starves the heat" |
| 16 | afterdamp ★ | firedamp | open flame | flash (0.15 per layer up to 1.2, no fire, mode `none`), CO2 2:1 | 1 | 1 | T | Rock Oil 1, Mine to Bloom 1, Japanning 5, Fire Siphon 2 |
| 17 | burn_off | bog_miasma | open flame | the cell becomes CO2 1:1, `minecraft:flame` | 0.5 | 1 | T | Rot Gas 1, Nitre Cellar 3: a flare makes CO2, but smothers itself in a sump (29) |
| 18 | sweetening | bog_miasma | chlorine | -1, x -1, white ash | 0.3 | 1 | T | Beaked Mask pairs them; miasma eats the Purity Threshold pit |
| 19 | acid_mist (revised) | reek | steam or scalding steam | vitriol source in the reek cell, x -4 | 0.25 | 8 | T | Bell Founding 1: a smithy by a roaster rains vitriol |
| 20 | recombination (revised) | argent | reek | `faetouched:vermilion` source, x -2 | 0.25 | 8 | T | Circling Vessel 1. Listed before 11 and 12: a quarter of full cells touching reek turn to vermilion |
| 21 | sublimate | argent | chlorine | -1, x -1, white ash | 0.25 | 1 | T | Retort and Fire's tradeoff: both leaks share the floor |
| 22 | hepar | hydrogen | reek | the cell becomes bog miasma 1:1, x -1 | 0.25 | 1 | T | Leach Heap 3: hydrogen vented through reek is defused but stinks |
| 23 | thaw_ultrawarm | rime | ultrawarm | steam 1:1 | 1 | 1 | T | As R6 |
| 24 | bleaching | glimmermist | chlorine | -1, x -1, white ash | 0.25 | 1 | T | Purity Threshold 2; bleach rooms (Fulling Stocks 4) stay apart from vapour chambers |
| 25 | grounding | zephyr | cold iron | -1 | 0.25 | 1 | T | Wind Loft 4, Swan Shirts 4, Gold-shot Wing: no iron |
| 26 | quenching_wind ★ | zephyr | `#minecraft:lava` | steam 1:1 | 1 | 1 | T | Gossamer Net, Swan Shirts 4 |
| 27 | ventilation | firedamp | zephyr | -1, x -1 | 0.25 | 1 | T | Timbering the Drift 4: zephyr thins firedamp, but first pushes it down to floor flames |
| 28 | flash_boil | condensate | `#minecraft:lava` | steam 1:2 | 1 | 1 | T | A hood's drip on a lava heat |
| 29 | smothering | carbon_dioxide | `#minecraft:fire` | the fire becomes air | 0.5 | 1 | K1 | Mine to Bloom 1, Fire and Douse 1: afterdamp puts out what lit it |
| 30 | snuffing | carbon_dioxide | lit campfires and candles | `lit: false` | 0.5 | 1 | K1 | Mine to Bloom 1's campfires; a candle tests for chokedamp, and lights firedamp |
| 31 | fertilizing (revised) | carbon_dioxide | `#minecraft:crops` and `agricraft:crop`, still growing | one random tick | 0.2 | 1 | K1 | Walls and Loam 1, Air for the Drill 3: CO2 beds grow faster but slow the farmer |
| 32 | freezing | rime | `#minecraft:water` source | becomes `minecraft:ice`; rime -2 | 0.25 | 1 | K1 | Staddle Stones 1, Fae Escapement 2: downhill rime freezes channels and traps |
| 33 | ice_formation | condensate | rime | the cell becomes `minecraft:ice`, x -1 | 1 | 8 | K1 | Walls for the War 2: the heat check finds ice |
| 34 | sublimation | rime | `warm` | 1 layer to steam | 0.02 | 1 | K6 | Rime's sink in the open: desert chill heats need supply |
| 35 | fading (revised) | glimmermist | `sky` and `day` | -1 | 0.2 | 1 | K6 | Dew at Dawn 2: unhooded mist fades at dawn, under clear glass too |
| 36 | thunder_flash (revised) | firedamp | `storm` | as 16 | 0.02 | 1 | K6 | Rock Oil 1, Living Derrick 3; Hot Blast 1's gas once it leaks out through the bars |
| 37 | cooling (revised) | scalding_steam | `#minecraft:water`, `#minecraft:ice`, rime, condensate | the cell becomes steam 1:1 | 1 | 1 | T | The author's rule: it cools at once beside cold or water; partners aren't used |
| 38 | slow_cooling (revised) | scalding_steam | `always`, not ultrawarm | the cell becomes steam 1:1 | 0.05 | 1 | K6 | Checked every 10 ticks, so a cell lasts about 10 s; it never cools in the Nether |
| 39 | ice_melt (revised) | scalding_steam | `minecraft:ice` | the ice becomes `minecraft:water`; -1 | 1 | 1 | K1 | Listed before 37. Quench bursts melt plain-ice condensers (Retort and Fire 1, Fire-gilt Silk 3); packed ice holds (Salvage 3) |
| 40 | scorching (revised) | steam | open flame | the cell becomes scalding steam 1:1 | 0.25 | 1 | T | Steam drifting past a forge fire turns scalding |

**(revised)** Rules per gas: hydrogen 3, zephyr 3, firedamp 3, scalding steam 4, steam 4, glimmermist 6, bog miasma 3, reek 6, CO2 3, rime 10, chlorine 5, condensate 4, argent 4. Of the 40 rules, 29 are T, 7 are K1 and 4 are K6.

**Rule 16 works today, checked in the code:**
- **The CO2 survives.** `gasApply` writes the product before `level.explode`, and mode `none` keeps it.
- **Flashes chain.** Vanilla fills the blast's block list with no block-interaction check, so flashes still prime nearby hydrogen and firedamp (2 ignitions per tick).
- **The flash is weak.** Strength 1.2 does at most about 18 damage at the centre, and none past 2.4 blocks.

**Loops (revised):**
- **Only rules 6 and 28 add layers (1:2),** and steam turns to condensate at 2:1.
- **Cooling can't loop.** Rules 37 to 39 only cool scalding steam; only rule 40 (open flame) or a machine makes it.
- **Steam held at a flame** swings between the two at a fixed mass: about one update per 10 ticks per cell.

### New rule kinds (revised)

**K1, block results** (rules 8, 29 to 33 and 39):
- **Forms:** `{ block, at: 'partner' | 'self' }`, `{ state: {...}, at: 'partner' }`, `{ tick: 1, at: 'partner' }` and `{ fluid, at: 'partner' }`.
- **Filters:** `source: true`, and `growing: true` (revised). The growing filter uses the block's own `isValidBonemealTarget`, called each check (not cached): AgriCraft keeps growth in a block entity.
- **Engine:** `gasReact` keeps block and fluid partners' positions.
- **Cost:** one `setBlock` or random tick per firing.

**K6, conditions (revised),** ANDed:
- **`sky`** is the author's rule.
  - **Test:** sky light 15 at the cell, then a scan up to the motion-blocking height for a `faetouched:sky_shade` block.
  - **Open:** plain glass (`#c:glass_blocks/colorless`: `minecraft:glass`, Create's framed and tiled glass), clear panes (`#c:glass_panes/colorless`), other unstained glass, iron bars.
  - **Shade:** stained glass, leaves and solid blocks.
  - **Tinted glass (`minecraft:tinted_glass`):** proposed to shade. It passes no light (vanilla's `TintedGlassBlock`, read in the mapped jar), so the light test catches it for free.
  - **Cost:** one light read plus a few block reads.
- **`storm`:** thundering, and rain falls on the cell (`isRainingAt`).
- **Others:** `day`; `warm` (biome base temperature 1.0 or more); `always` (true: rule 38's decay timer); `snowy` (for K3).
- **Check first:** test each vanilla method against KubeJS's `LevelMixin`.

**K3, intake by collector (revised), a new kind:**
- **Format:** `GAS_INTAKES = [{ id: 'rime_blue_ice', gas: 'rime', block: 'minecraft:blue_ice', every: 200, conditions: ['snowy'] }, { id: 'rime_packed_ice', gas: 'rime', block: 'minecraft:packed_ice', every: 800, conditions: ['snowy'] }]`.
- **Behaviour:** on each 10-tick action, a `faetouched:gas_collector` rolls 10/`every` per face against a listed block, and adds one layer (125 mB) to its tank if it fits.
  - The ice isn't used up, and nothing appears in the world; rime never forms natural clouds.
  - One blue-ice face gives about one layer per 10 s; packed ice is four times slower.
- **`snowy`:** vanilla's `Biome.coldEnoughToSnow` at the ice: height-adjusted temperature below 0.15, read in the mapped jar. That covers cold biomes, plus frozen hollows (high cold ground where snow lies).
- **Why the biome test:** players can see snow; rime stays regional, "piped from a frozen hollow"; and a Y or sky test would let an ice cellar under any base supply it.
- **Cost:** one cached lookup per face the collector already reads, and a biome lookup per successful roll.

**Other kinds:**
- **K2, blocks that read gas:** `gasSense(level, pos, { gas, faces, minLayers, minFaces, spend })`, at most 6 reads, polled every 20 ticks or slower. (revised) The steam hood and curing yard read normal steam only.
- **K5, player checks:** `masks: { 'faetouched:beaked_mask': ['bog_miasma', 'chlorine'] }` and `detectors: { 'faetouched:safety_lamp': { firedamp: 'blue', carbon_dioxide: 'gutter' } }`.
- **Damage effect (revised):** `effects: [{ damage: 'minecraft:hot_floor', amount: 1 }]`. `entityInside` hurts every tick, and vanilla's 10-tick invulnerability spaces the hits.
- **Burners:** nothing new.
- **K7 is dropped (revised):** no reaction drops items; an item product is a fluid first, and a machine makes the item (rule 20).

## 3. New fluids and blocks (revised)

| ID | Status | Rules |
|---|---|---|
| `faetouched:quicksilver` (block, bucket) | Exists (`faetouched_metals.js`; dumps) | 11, 12 |
| `faetouched:vitriol` (flowing, block, bucket) | New (palette "new"); `thin`, about C8D86A | 8, 19 |
| `faetouched:moonwater` (flowing, block, bucket) | New (pairs-1.json "new"); `thin`, about D8D0FF | 9, 10 |
| `faetouched:vermilion` (flowing, block, bucket) (revised) | New. `thick`, about C8302C. Create compacting (`create:compacting`, in the dumps) presses it into `faetouched:cinnabar` (exists), returning less quicksilver than was lost; recipe ID `faetouched:gases/vermilion_compacting` | 20 |
| `faetouched:<gas>`, `faetouched:flowing_<gas>`, `faetouched:<gas>_cloud` for six gases (revised) | New, built from the table | all |
| `faetouched:sky_shade` block tag (revised) | New. Built in the server script from the `#c:glass_blocks`, `#c:glass_panes`, `#c:glass`, `#c:dyed` and `#minecraft:impermeable` blocks whose ID contains `stained_glass` (`minecraft:red_stained_glass`, `minecraft:black_stained_glass_pane`, Chipped's) | 35 |
| `agricraft:crop` (revised) | In `minecraft/mods/AgriCraft-neoforge-1.21.1-4.0.29.jar`: blockstate `assets/agricraft/blockstates/crop.json`, class `com.agricraft.agricraft.common.block.CropBlock` (with `randomTick` and `isValidBonemealTarget`). Not in the dumps: add it to `extra-ids.txt` with this source | 31 |
| `minecraft:ice`, `minecraft:water` | Vanilla | 32, 33, 39 |
| `faetouched:beaked_mask`, `faetouched:safety_lamp` | New (professions work) | K5 |

Vitriol, moonwater and vermilion keep their fluid blocks. (revised) Forming vitriol in the water's cell also avoids water's acceptance of non-water fluids from above (`WaterFluid.canBeReplacedWith`). Regenerate the dumps after slice 2.

## 4. Debug rig (revised)

**Thirteen gases give 160 chambers:** solo 13, density 78, side 12, permeable 14, reactions 38 (6 condition chambers), explosive 5. Today's code would build 151 of them in 596 x 14 x 43 = 358,792 cells, five and a half times the cap.

**Proposal:**
- **Wrap rows at 64 blocks.** Density becomes 63 x 11 x 28, reactions 63 x 7 x 18 and side 64 x 6 x 12.
- **Add a `blasts` section** for the explosive five (82 x 6 x 5). The other chambers lose the 14-block gap.
- **Add `/gas debug gas <key>`:** solo, 12 density pairs, side neighbours and its rules. That is 18 to 25 chambers (rime is the largest), in 58 x 11 x 15, or 58 x 11 x 34 for hydrogen and firedamp.
- **Add `/gas debug rule <id>`.**
- **Keep the cap at 65,536.** `all` stays refused (125,132 cells wrapped).
- **Layouts:**
  - **A fluid beside a rising gas** (rule 26).
  - **Condition chambers:** a `minecraft:red_concrete` divider; the legend names the time, weather or place to use.
  - **Block-result partners:** fire on netherrack, a lit campfire, `minecraft:wheat` on `minecraft:farmland`, water, plain ice.
  - **Chains:** one per explosive gas, plus firedamp beside hydrogen.
  - **A `gear` section:** the mask, the lamp and (revised) a scald room.
- **Fix:** a settling reacting gas (rules 28 and 33) gets 7-layer cells.

## 5. Slices (revised)

1. **Rig scaling,** tested with today's seven gases. Author: approve the subcommands.
2. **The six new gases.** Table entries with the damage effect, six blockstates, rules 7, 9 to 28, 37 and 40, candles in R2, the vitriol, moonwater and vermilion fluids and the compacting recipe; then regenerate the dumps. Author: tints.
3. **K1** (rules 8, 29 to 33, 39), plus `agricraft:crop` in `extra-ids.txt`.
4. **K6** (rules 34 to 36, 38) and `faetouched:sky_shade`. Author: tinted glass.
5. **K3, K2 and K5,** which need the mask and lamp. Author: confirm the intake.

**Art:** none required. Optional files:
- `minecraft/kubejs/assets/faetouched/textures/block/argent.png`
- `minecraft/kubejs/assets/faetouched/textures/item/beaked_mask.png`
- `minecraft/kubejs/assets/faetouched/textures/item/safety_lamp.png`
- `minecraft/kubejs/assets/faetouched/textures/item/safety_lamp_blue.png`

## 6. Questions for the author (revised)

**All ten were answered on 2026-11-19** and are folded in.

**Still open:**
1. Should tinted glass shade the sky?
2. Confirm the intake rates: blue ice one layer per 10 s per face, packed ice 40 s.
3. Rule 36 uses `storm`, so glass and iron bars shelter firedamp from lightning. Agreed?
4. Is 1 damage per hit right for the scald, and should no K2 block accept scalding steam?
5. Vermilion as a new fluid, or rule 20 as a pure loss?

**Quest text to change (revised):**
- **Quenches make scalding steam:** Fire-setting 2, One Melt Two Bells 2, Velent's Fowl 3, Lapped Races 2, Horologium 1, Punched Screens 3, Tapping the Rowan 2, Teeth for the Saw 2, Rust Bluing 3, Membrane and Press 2, Twisted Rods 3, Fire and Douse 1.
- **Normal steam stays** for slaking (Wet Sack Cure 2, Saw and Frost 3) and the hotbed (Horse's Belly 1). The steam hood (Saw and Frost 4) and curing yard (Wet Sack Cure 3) take it.
- **Retort and Fire 1, Fire-gilt Silk 3:** quench bursts melt plain-ice condensers, so use packed ice (rule 39).
- **Circling Vessel 1:** reek turns some argent to vermilion (rule 20).
- **Alum Shale 3, Poison Flue 3, Smalt Livery 2:** top up the trap's water (rule 8).
- **Fire Siphon 2:** soften "the end of the works" (rule 16).
- **Dew at Dawn 2:** the mist fades at dawn (rule 35).
- **Wind Loft 4, Swan Shirts 4, Gold-shot Wing:** no iron (rule 25).
- **Mine to Bloom 1:** the afterdamp snuffs campfires (rule 30).
- **Hot Blast 1, Rock Oil 1:** storms flash firedamp in the open (rule 36).
- **Walls and Loam 1, Air for the Drill 3:** vented CO2 quickens beds, AgriCraft's too, and snuffs fires (rules 29 to 31).
- **Leach Heap 3:** hydrogen through reek turns to miasma (rule 22).
