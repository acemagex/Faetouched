# Textiles: implementation plan (for verification)

The author's design is [the textiles proposal](../../knowledge/proposals/textiles.md) (2026-11-29). The evidence behind every claim here is [the feasibility note](../../reference/research/2026-11-29-textile-feasibility.md), whose row codes (C1, M4, K5 and so on) this plan cites. This plan is for two independent analysts, one Claude and one Gemini, to check **before anything is built**: will each mechanism work as specified on the installed versions, and where will it break?

Versions: Minecraft 1.21.1, NeoForge 21.1.265, Create 6.0.10, KubeJS 2101.7.2 (KubeJS Create 2101.3.1), Multiblocked2 21.1.3 with LDLib2 2.2.47, EntityJS (see `knowledge/mods/entityjs.md`), EMI, and the pack's KubeJS gas engine (`minecraft/kubejs/startup_scripts/faetouched_gases.js`, `server_scripts/faetouched_gases.js`).

Names below are bare (`flax_fibre`); all are new `faetouched:` IDs to be registered, apart from the confirmed `supplementaries:flax` and `supplementaries:flax_seeds`.

---

## 1. Shared foundations

### 1.1 Product data
Every textile product item carries `minecraft:custom_data` with fixed keys and fixed tag types, because stacking compares the whole component patch and `3` differs from `3b` (K4):

| Key | Type | Values | On |
|---|---|---|---|
| `grade` | int | 1-3 | every product |
| `quality` | int | 1-3 (proposed; the author's call, Q1) | every product |
| `grain` | int | 1 fine, 2 plain, 3 coarse | thread and rope |
| `pattern` | int | 0 none, 1-15 runes | fabric |
| `thread` | int | 0-7, the thread material of a pattern | fabric |
| `dye` | int | 0 none, 1-15 magic dyes | fabric, thread |

- All writes go through one helper in a shared server script, `textileData(stack, {...})`, which always writes ints in key order. It is never written ad hoc.
- A tooltip from `ItemEvents.dynamicTooltips` shows the data (K4).
- No new component types, since KubeJS can't register them (K4).

### 1.2 Registry
- **Items per material and stage:** about 24 items for flax, wool, thistledown, moon silk, sea silk and gold × fibre, tow, thread, fabric, as each applies.
- **Extras:**
  - retted flax, washed wool, lanolin (an item; see Q4)
  - cocoon, sterile cocoon
  - byssus, pearl
  - rope
  - rune cards (one item; the rune lives in its `custom_data`)
- **Blocks:**
  - one **layer block** per material that has a layer stage (§1.3)
  - one **placed cloth block** per fabric material (§1.5)
  - retting vat, thistle crop, bamboo frame and leaf-lined frame, clam, sea silk strand
  - the MBD2 machines (§2)

### 1.3 Layer blocks
- **Block:** a KubeJS block with `BlockProperties.LAYERS` (1-8) and a block entity (K1, K5). It is `noCollision`, with one fixed outline, because KubeJS has no shape per layer (K5; the author should know the hitbox won't grow with the layers).
- **Data:** the block entity's `data` holds `grade` and `quality`. A layer is added only when the incoming grade and quality match; otherwise the deliverer treats the block as full.
- **Loot:** a hand-written loot table per block. One entry is `match_tool` on shears (or `#c:tools/shear` if it exists, an open check), with the count set from `layers` and `copy_custom_data` from the block entity. No other tool drops anything. Never `noDrops()`, which disables loot tables (K1, K5).
- **Models:** generated, `layers=1..8` variants, `.transparent(false)` after a cutout render type (pack lesson).

### 1.4 Delivery: machine to machine, or to layers
One server helper, `textileDeliver(level, machinePos, outFace, stack)`:
1. Look up the block at `outFace`. If it is in the tag `faetouched:textile_machine` and its item capability accepts the stack (simulate, then insert), hand it over (M4).
2. Otherwise, if the cell is air or a matching layer block below 8 layers, add one layer per item (§1.3).
3. Otherwise return the stack. The machine then **stalls**: the item stays in its output buffer and it starts no new recipe.

**MBD2 machines use it like this (M1, M4):**
- Each recipe declares **no item output**.
- `consumeAfterWorking` is on, so `onAfterRecipeWorking` sees the real input stacks.
- The script computes the output's data (§1.6) and writes the stack into an internal buffer slot. A recipe in progress can't be cancelled after inputs are consumed, so a buffer and a stall check are needed.
- On the next `onTick`, gated with `getOffsetTimer() % 10`, the script calls `textileDeliver`.
- `onBeforeRecipeWorking` cancels while the buffer is full.
- For EMI, each recipe carries a template output for display only: the `onRecipeUI` label, or a hidden-slot trick. **Check A1.**

### 1.5 Placed cloth blocks
- **Block:** one block per fabric material, with integer properties `pattern` (0-15), `thread` (0-7) and `dye` (0-15), made with `IntegerProperty.create` (K7, untested). That's 2,048 states per block. Grade and quality sit in the block entity and return on the drop through `copy_components` (K1).
- **Looks:** a generated **multipart** blockstate (K7) with three parts:
  - the base model;
  - a pattern overlay per `pattern`, tinted by `thread` through the block tint function;
  - a dye overlay per dye effect, with an animated `.mcmeta` texture where the dye animates (K6, untested).
  Tint comes from the properties, so no sync is needed. This is 16 + 16 + 1 model files per block, not 2,048.
- **Sparkle dyes:** server `spawnParticles` from a slow random tick (K6; no client `animateTick`).
- **Items:** the matching fabric item uses `ItemEvents.modelProperties` reading `custom_data` to pick an overlay model, plus an item tint function per layer (K2, K3).

### 1.6 How grade and quality move
- **The pack's own machines (MBD2 and KubeJS blocks)** compute data in script: grade and quality come from the inputs (the minimum across inputs), plus machine modifiers. The formula is open (Q2).
- **Create steps** (fan washing, heated mixing, sequenced assembly, spout filling) can't carry data (C3) and have no result hook (C4). Each is generated **once per (grade, quality)**: the input matches `custom_data` strictly (C1) and the output is written with the same data (C2). With 3 × 3 levels that's 9 recipes per step and material.
  - A generator loop in one server script with `faetouched:` IDs, for example `faetouched:textiles/wash_wool_g2_q3`.
  - **Check A2:** how EMI shows 9 near-identical recipes (C5), and whether they can be hidden or grouped.

### 1.7 EMI (pillar 5)
- Static recipes show natively.
- Computed outputs (the Jacquard loom, quality) show a template stack plus an `onRecipeUI` label (M6).
- World processes (retting, thistle, moths, clams, bleaching) get EMI info pages. **Check A3:** the route for info pages from KubeJS in this pack.

---

## 2. Mechanisms

Each mechanism lists its build route, then the claims a checker should test.

### 2.1 Flax water retting
- **Route:** retting vat, a KubeJS block-entity block that `serverTicking` every 20 ticks.
  - Flax goes in as a layer stack or a block (1-8 units).
  - The vat must contain water: a water fluid tank, or the vat waterlogged (Q3).
  - Once started, the block entity sets `locked`. Taking items out is refused. Breaking it ends the batch: the drop is the fouled mass, or nothing (Q3).
  - Every N ticks it emits bog miasma by queuing to V through the `global` inbox pattern (G2).
  - V's drain calls `gasAddRoom` at the release cell. If what fits is less than the release, the batch **fouls** (becomes a fouled mass, flax lost); otherwise `gasAdd`.
- **Release cell:** the first **air** cell above the vat. Gas can't exist in water (G2), so a vat in a pond releases above the surface.
- **Done:** when the timer ends, the contents become retted flax at the same grade, with quality from the batch.
- **Claims:**
  - The inbox queue from a startup block to V works for a new block (it works for clouds).
  - `gasAddRoom` is a reliable "room" test when other gases are present (`gasRoom` returns -1 for a foreign gas).

### 2.2 Scutcher and hackler
- **Route:** MBD2 kinetic multiblocks, small, with a GeckoLib animation on the `working` state at fixed speed (M5: no RPM-linked speed).
  - Input: retted stalks of any fibre material (one input slot, so the script reads exactly what the recipe consumes; M1 partial-match caveat).
  - Output: fibre and tow of that material, delivered through §1.4.
  - One recipe per material, so the script copies grade and quality.
- **Claims:**
  - `tools/mbd2-gen.js` can write GeckoLib renderer data. It can't yet (M5); **build step: get one editor-saved example and extend the generator.**

### 2.3 Thistle and thistledown
- **Thistle:** a KubeJS crop (`CropBlockBuilder`, ages 0-N) with `growTick` returning 0, so vanilla growth never runs. The pack's own `randomTick` does the growth, which removes the ordering question in X1.
  - On a random tick it queues to V.
  - V tests `inFanCurrent(level, pos)`: scan the 6 axes for `create:encased_fan` up to its range, read `airCurrent.direction`, `maxDistance` and `getSpeed()` as `gasFanRead` does (C6), and check the fan faces this cell within range.
  - In a current at max age: `gasAdd(thistledown, n)` at the plant, then set age 0.
  - In a current below max age, when its own growth roll succeeds: the plant dies (replaced by a dead thistle or air).
  - Out of a current: grow normally.
- **Gas:** thistledown is a new rising `GAS_TABLE` row (density about -600) with a blockstate and layer models (G1). The existing collector takes it into a tank (G4).
- **Thistledown silk:** in the weaving sequence (§2.8), the weft step is **spout filling with thistledown fluid** onto the warp, a natural use of Create's `create:filling` inside sequenced assembly.
- **Claims:**
  - `growTick` returning 0 fully suppresses vanilla growth and bone meal (check `BasicCropBlockJS`). Bone meal needs its own rule.
  - The fan scan is cheap enough per random tick, or a cached index from `gasFanScan` serves.

### 2.4 Moon moths and moon silk
- **Moth:** an EntityJS flying mob, with the same move control and navigator as the smoke flyer (Alex's Mobs' `FlightMoveController`; E1). It spawns naturally in chosen biomes through `biomeSpawn` and `spawnPlacement('no_restrictions', ...)` (untested in the pack).
  - Goal A, feed: every M minutes seek the feed plant within 16 blocks, fly to it, and set `fed = true` in `persistentData`.
  - Goal B, lay: when fed, seek a leaf-lined frame with a free slot, fly there, and call the frame's script to add one egg. Then `fed = false`.
  - Both goals are `customGoal` with flags, wrapped in try/catch (pack lessons).
- **Frame:**
  - A horizontal bamboo frame; using the specified leaf on it turns it into a leaf-lined frame.
  - Its block entity holds 16 slots `{stage, timer}`, with stages empty, egg, worm and cocoon.
  - `serverTicking` every 20 ticks advances the timers. The leaves' share is used up as worms eat.
- **Visuals:** a property `fill` (0-4) for aggregated eggs, worms and cocoons on a multipart model. **16 individual silkworms can't be drawn without a block-entity renderer (K1)**, so this is aggregated (the author's call, Q5).
- **Harvest:**
  - A right-click takes one cocoon.
  - Steam under the frame drops all cocoons as items below: a `GAS_SENSORS` entry on the frame's down face, steam at 1 layer or more, polled every 20 ticks (G3). The frame is **not** gas-permeable, so steam pools beneath it long enough to be read.
- **Boiling:** heated `create:mixing` of cocoon + water gives the sterile cocoon, generated per grade and quality (§1.6).
- **Reeling machine:** an MBD2 kinetic machine (§2.2 pattern): sterile cocoons become moon silk thread.
- **Claims:**
  - EntityJS natural spawning works for a script mob.
  - A sensor reliably sees steam that pools under a solid frame.

### 2.5 Fae clams, sea silk and pearls
- **Clam:** a KubeJS block, waterlogged, `unbreakable()` (which also stops pistons; W1), with a block entity.
  - Worldgen: a `neoforge:add_features` biome modifier, then a placed feature (`in_square`, `heightmap OCEAN_FLOOR_WG`), then `minecraft:random_patch` with a waterlogged `simple_block`. **The JSON is unverified (W1).**
- **Feeding:** the clam's tick (from V) reads `gasCell` two cells down, under its supporting block (G5). Since gas can't exist in water, that cell must be a **player-built air pocket** under the seabed (G2; Q6). Silk gas and pearl gas are two existing gases, proposed as firedamp or zephyr for silk and glimmermist for pearls (Q6).
- **Sea silk:**
  - With silk gas, every T ticks the clam consumes layers (`gasWrite`) and extends a strand block column upward, like kelp.
  - When the cell above the top strand is air (the surface), it places a byssus layer block there instead (G6: plain block logic).
  - Only the byssus layer is shearable (§1.3); the strand gives nothing.
- **Pearls:** with pearl gas, a block-entity timer sets `open = true` (a model change), holding a pearl. A right-click takes it.
- **Claims:**
  - A KubeJS block can be both waterlogged and unbreakable, and placed by a feature.
  - "Fragile" needs the author's definition (Q6).

### 2.6 Wool
- **Route:** `create:splashing` of raw wool gives washed wool plus a chance of lanolin, per grade and quality. Fan outputs are items, so lanolin is an item, melted later if a fluid is needed (Q4).
- **Then:** the normal chain (spinning, weaving, the fulling mill).

### 2.7 Spinning, plying and gold
- **Spinning wheel (hand):** a KubeJS block-entity block. A right-click with fibre spins one thread. The grain follows the click rhythm, or is plain (Q7).
- **Spinning frame:** an MBD2 kinetic machine. Three recipes per fibre material, each gated by a `create_rotation` RPM band (M3) giving fine, plain or coarse grain. Grade and quality are copied in script.
- **Rope plyer:** an MBD2 kinetic machine. Two threads become rope (the pack's own rope with data, not Farmer's Delight's rope, which can't carry grade).
- **Spinning gold:** a spinning-frame recipe of straw + gold leaf + a contract item kept as a catalyst (not consumed), giving gold thread. The contract item is open (the proposal's open questions).
- **Claims:**
  - A catalyst (non-consumed) item input exists in MBD2 recipes (check the `chance 0` input).

### 2.8 Warp and weft
- **Route:** `create:sequenced_assembly`. The start is thread (matched on grade and quality, C1), giving a warp in progress.
  - Steps: deploy thread (weft) or **spout thistledown fluid** for thistledown silk, × N passes, then press.
  - The output is fabric with the same data, written in the recipe (C2).
  - The transitional item carries the data too, so grades can't mix (C3; `SEQUENCED_ASSEMBLY` holds the recipe ID).
  - Per material × 9 data combinations (§1.6).
- **Claims:**
  - A transitional item with `custom_data` plus `SEQUENCED_ASSEMBLY` behaves normally.

### 2.9 Jacquard loom
- **Route:** an MBD2 multiblock (not a Java mod; M1). Inputs: fabric, pattern thread, and a rune card as a catalyst.
  - In `onAfterRecipeModify`: `copy()` the recipe, read the input slots, build the output fabric with `pattern`, `thread`, grade and quality, and `setRecipe(copy)`.
  - Or, preferred for consistency, use the §1.4 buffer pattern in `onAfterRecipeWorking`.
  - One template recipe per fabric material for EMI, plus an `onRecipeUI` label: "pattern from the card, thread colour from the thread".
- **Claims:**
  - The Rhino call shapes for `Content` and `setRecipe` (M1, unconfirmed). This is the main risk, and the reason the buffer pattern is preferred.

### 2.10 Fulling mill
- **Route:** an MBD2 multiblock with a water fluid input (plus fuller's earth, Q8), and hammers animated on `working`. Wool fabric becomes fulled wool cloth, through the §1.4 buffer.

### 2.11 Grass bleaching
- **Route:** an existing-style reaction rule: glimmermist touching the placed cloth block of one material (unbleached linen, Q9) gives a `{block, at:'partner'}` result, bleached linen (G1, G6).
- **Problem:** reaction results `setBlock` the partner, so its block entity and its grade and quality are lost. Either the reaction is extended to copy the block entity's data (a change to V), or the bleaching target is a block with no data. **Check A4.**

### 2.12 Magical woad vat
- **Route:** an MBD2 machine, heated (a heat condition, as other pack machines plan). Fluid mixtures go in; the dye is chosen by which recipe matches the fluids.
  - The fabric or thread input gets `dye` written in script (§1.4 buffer).
  - Dyes apply only to the pack's textile items (input tag `faetouched:textile_dyeable`).
- **Equipment effects:** read at equip or tick from `custom_data.dye`. Stat effects through a `minecraft:attribute_modifiers` component written at dyeing time (Apothic Attributes' attributes allowed); active effects through a player tick script. **Which equipment is made from textiles is open (Q10).**
- **Block effects:** the cloth block's dye overlay or particles (§1.5).

---

## 3. Build order

Each slice ends with an in-game check by the author.

0. **Spikes**, one throwaway script set, to test every unconfirmed hook first:
   - `custom_data` outputs in a Create basin, a fan and sequenced assembly;
   - strict and partial inputs;
   - an MBD2 static `DataComponentIngredient` output, and a scripted buffer output;
   - `IntegerProperty.create`;
   - `enableSync` and a block tint reading the block entity;
   - `copy_components` from a KubeJS block entity;
   - `modelProperties`;
   - a `.mcmeta` animation;
   - a crop with `growTick` 0;
   - EMI with 9 graded recipes;
   - `#c:tools/shear`.
1. Foundations: data helper, tooltip, layer blocks, `textileDeliver`.
2. Flax: retting, scutcher, hackler, spinning wheel and frame, rope plyer.
3. Weaving: sequenced assembly, the cloth block, placed visuals.
4. Wool, the fulling mill.
5. Thistle and thistledown (new gas).
6. Jacquard loom, rune cards.
7. Woad vat and dyes.
8. Moon moths, frames, reeling.
9. Clams and worldgen.
10. Grass bleaching, spinning gold.

---

## 4. What the analysts should check

- **A1:** MBD2 recipes with no item output, run by script, and still a sensible EMI display: the template-output route.
- **A2:** EMI with 9 data-variant recipes per Create step. Can they be hidden or grouped? Is the 3 × 3 level count tolerable for the number of recipes (count them per §1.6 across all materials and steps)?
- **A3:** EMI info pages for world processes from KubeJS in this pack.
- **A4:** bleaching losing block-entity data.
- **A5:** the delivery helper's stall logic: race conditions between the buffer, auto IO and recipe search (M1: modify runs for every candidate; a re-run reuses the old modified recipe).
- **A6:** performance. Count the block-entity tickers (vats, frames, clams, spinning wheels) and per-random-tick fan scans, against the pack's MBD2 performance rules (`knowledge/apis/mbd2-machines.md`, "Rules for the pack's machines").
- **A7:** anything in §2 claimed as "works" that the feasibility note marks unconfirmed or contradicts.
- **A8:** the state count of the placed cloth block (2,048 per block) and the multipart bake cost.

## 5. Questions for the author

- **Q1:** how many grade and quality levels (3 × 3 proposed)?
- **Q2:** the quality formula.
- **Q3:** retting vat or flax in a pond; what breaking a running batch does.
- **Q4:** lanolin as an item?
- **Q5:** aggregated frame visuals?
- **Q6:** the clams' air pocket; gas choices; what "fragile" means.
- **Q7:** the hand wheel's grain.
- **Q8:** the fulling mill's inputs.
- **Q9:** which material bleaches.
- **Q10:** textile equipment.
