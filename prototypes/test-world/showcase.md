# The Veilwright's Court — Qualia & Heddle Showcase

> **Retired (the author, 2026-12-30).** Nothing is built on it any more, and its eight tests (S1 to S8, with S0) are off in a plain run. `/testworld showcase` still builds it, and `/testworld start S` still runs the tests.

## The place and its fiction

**The Veilwright's Court** is a stone-and-timber working yard floating inside the Faetouched test realm, reached by `/testworld showcase`. An engineer stranded beyond the Veil has laid out seven interlocking artisan benches leading up to a Veil-Gate Shrine at the court's far end: an ore assay yard, a moonwell alchemy bench, a fae-touched paddock, a split quench forge, a warding sigil lectern, a tailor's loom, and a trial hunting ring. You walk the yard in order, working each craft with your own hands — choosing rich ore or dross, pure moonwater or turbid splashes, silvered stock or iron-blighted beasts, open fae air or the cold iron shadow, bright day or deep night — and carrying what you make from one bench to the next until every piece meets in the Veil-Gate Finale. Nothing runs until you touch it, every choice produces a visibly different outcome, and every bench keeps a small catch-up chest beside it so you can either walk the full chain or compare good and poor results directly at any stop.

## Shared qualia used across the court

Five showcase-only qualia (`faetouched:showcase_*`) weave through the court, covering all four Qualia shapes and all three live carriers (items, fluids, and entities):

- **Purity** (`percentage`, 0 to 100%, items and fluids, weighted combine, gold name, red/yellow/green bands with triangles): how clean a metal, ore, or reagent is.
- **Temper** (`levels`: unworked, brittle, annealed, spring, keen; custom thresholds, items only, lowest combine with 25% minimum share, amber name, red/yellow/green bands): the internal grain of worked metal; plain vanilla items stay unworked (default) and untouched.
- **Cut** (`levels`: rough, fair, clean; even thresholds, items only, slate name, **no bands**): how cleanly ore or fleece was separated from waste — unbanded on purpose, since each grade has its own craft role.
- **Marks** (`labels`: silvered, dusk, moonlit, wightbane, cold_iron, plus a strength group faint_ward < strong_ward < royal_ward; items, fluids, and entities; union combine with 20% minimum share; cleared on player death; violet name): fae imprints where a stronger ward automatically overwrites a weaker one.
- **Vigour** (`number`, 0.0 to 10.0 with one decimal, items and entities, weighted combine, emerald name, red/yellow/green bands, **halved on player death** via a keep-and-then death rule): living vitality in beasts, woven fleece, armour lining, and the player.

---

## The walk: seven stations and a finale

### Station 1 — The Ore Yard & Assay Bench *(Prospector & Metallurgist)*

- **What you are given:** A stone assay bench with a crafting table, a stonecutter, a plain vanilla furnace, a Create depot beside an item vault, and an input chest holding rich raw galena (92% purity, clean cut, silvered mark), fair raw galena (62% purity, fair cut), poor raw galena (22% purity, rough cut), plain ungraded raw galena, and coal.
- **What you do:**
  1. Hover the ores (and toggle F3+H for the advanced "kept only by the pack's own recipes" line, or look up Silver Ingot in EMI for its info page and recipe marks).
  2. Refine two raw galena with coal at the crafting table into a Silver Ingot — try two rich ores, one rich mixed with one poor, and two poor ores.
  3. Trim a high-purity, clean-cut Silver Ingot on the stonecutter into a Silver Sheet (a poor ingot is refused).
  4. For contrast, smelt a rich ore in the plain vanilla furnace, and drop two differently graded ores on the Create depot or into the vault.
- **What you see and feel:** Rich ore shows green up-triangles, fair shows yellow, poor shows red down-triangles, and Cut stays unbanded grey. Mixing one rich ore with one poor ore drags the whole melt down to the lower purity minus slag loss, while two rich ores produce an ingot above 80% purity whose **item model visibly shifts** into gleaming Sidhe-style silver. The stonecutter accepts only clean, high-purity silver. The vanilla furnace strips every quale away into an ordinary ingot, while the Create depot keeps grades intact and refuses to stack different grades together.
- **Heddle & Qualia features combined:** `percentage` shape (banded), `levels` shape (unbanded), `labels` shape, carry rule on crafting (`lowest` aggregate, `union` aggregate, `through` offset), `qualia:quale` recipe ingredient on stonecutting (`at_least` and `exactly` together), numeric item model override, EMI recipe marks and info pages, plain-recipe loss contrast, Create logistics preservation.
- **Chain links:** Starts the chain. Hands graded **Silver Ingots** and **Silver Sheets** forward to Stations 2, 4, and 5.
- **Files that make it:** `qualia/carry/showcase_refine_silver.json`, `tags/item/showcase_silver_ores.json`, `assets/faetouched/models/item/silver_ingot.json`, `assets/faetouched/models/item/showcase_gleaming_silver.json`, recipes `showcase_refine_silver` and `showcase_trim_silver` in `showcase_recipes.js`, Station 1 block in `showcase.js`, test `tests/s1_showcase_ore_yard.js`.

### Station 2 — The Moonwell & Alchemical Basin *(Alchemist)*

- **What you are given:** Two Create fluid tanks readable in Jade — one holding pure Moonwater (90% purity, moonlit and strong ward), one holding turbid Moonwater (25% purity, dusk and faint ward); a third blending tank of pure Moonwater with two levers (a small 200 mB splash vs a large 1,000 mB pour from the turbid tank); a powered Create mechanical mixer over a basin; a Create spout over a depot fed by pure Moonwater; an Alembic Cauldron bench beside the pure and turbid tanks; and a chest of glass bottles, amethyst shards, and spare graded silver ingots.
- **What you do:**
  1. Look at the fluid tanks with Jade to read their coloured fluid qualia lines.
  2. Flip the **small splash lever** (9% share, under the 20% minimum share) and then the **large pour lever** (33% share, over the threshold) and watch the blending tank's Jade lines update live.
  3. Put a glass bottle on the Create depot under the spout (runs on pure Moonwater, stalls on turbid) and drop a silver ingot plus amethyst shard into the Create mixer basin with pure Moonwater (demands both graded item and graded fluid).
  4. Right-click the Alembic Cauldron holding your Station 1 Silver Ingot beside either the pure tank or the turbid tank to distil a **Moonlit Draught** (honey bottle) and a piece of dross.
  5. Drink a brewed Moonlit Draught when ready (or save one for the Finale).
- **What you see and feel:** On the small splash, purity dips smoothly by weighted average, strong ward beats faint ward, and the dusk mark is rejected because the splash stayed below the 20% minimum share; on the large pour, dusk enters the tank while strong ward still dominates faint ward. Create's spout and mixer refuse low-purity fluid outright. The Alembic splits one distillation into two differently graded outputs — a potent elixir whose purity and vigour come from a weighted formula over both metal and bath, and a low-grade dross byproduct — and drinking a pure draught visibly grants you extra hearts, quicker stride, night vision, and golden dust from the player effect file.
- **Heddle & Qualia features combined:** `fluid` carrier, Jade tank display, Heddle fluid merger (`weighted`, `union` with `min_share`, label `groups` strength dominance), `qualia:fluid_quale` and `qualia:quale` in Create mixing and Create spout filling, `fluid_is` condition, carry rule triggered through Heddle's **made notice** with named inputs (`metal`, `bath`), a Heddle `number` formula with `if` fallback, and **named output slots** (`elixir`, `dross`), player as an entity carrier with an effect file (attributes, mob effects, particles).
- **Chain links:** Takes graded **Silver Ingots** from Station 1. Hands brewed **Moonlit Draughts** (and your own player attunement) forward to Stations 7 and 8.
- **Files that make it:** `qualia/carry/showcase_alembic.json`, `qualia/effect/showcase_player.json`, `qualia/effect/showcase_player_marks.json`, recipes `showcase_wash_silver` and `showcase_moon_phial` in `showcase_recipes.js`, Station 2 block in `showcase.js`, test `tests/s2_showcase_moonwell.js`.

### Station 3 — The Fae-Touched Paddock *(Herder & Breeder)*

- **What you are given:** Timber-fenced pens holding Peaceful-safe fae livestock — a Silver-Crowned Cow (silvered mark, 8.5 vigour), a Dusk-Hide Cow (dusk mark, 8.5 vigour), an Iron-Blighted Cow (cold iron mark, 1.5 vigour), a glowing Moonlit Ram and a dull Low-Vigour Sheep (plus a Twilight Forest Deer wearing silvered and moonlit marks) — alongside a small stone viewing wall to see client glow through solid stone, and a chest holding wheat, shears, and a milk bucket.
- **What you do:**
  1. Walk the pens and compare the three cows side by side: colourise tint, hue-shift tint, multiply tint, giant vs stunted stature, glowing outline seen through the stone wall, dynamic crosshair names, particles, and Jade entity lines (and inspect the bison's emissive stripes over a tinted body).
  2. Feed wheat to the Silver-Crowned Cow and the Dusk-Hide Cow to breed a calf; compare by breeding with the Iron-Blighted Cow.
  3. Shear the Moonlit Ram and the Low-Vigour Sheep with shears to harvest graded wool.
  4. Optionally watch the Moonlit Ram's infinite regeneration (milk does not clear it).
- **What you see and feel:** The three cows display all three Qualia tint modes at once, with high-vigour beasts noticeably larger and sparkling while the iron-blighted cow is visibly stunted and drab. Breeding silver with dusk triggers the native breeding rule: the newborn calf inherits vigour as the parents' average and rolls a vigour-curved mutation chance (either parent order) that stamps **moonlit** onto its coat — lighting up emissive stripes across its hide, a pale blue glow outline, a birth particle burst, a new dynamic name ("Moonlit Calf"), and a chat notice from the entity-change script event. Shearing transfers the sheep's vigour, cut, and marks directly onto the wool you collect.
- **Heddle & Qualia features combined:** `entity` carrier on animals, Jade entity lines, breeding files (`inherit`, `carry` with `mean`, `outcome` with `if`, `all`, `any`, `chance`, `curve`, `max`), all three look tint modes (`multiply`, `colourise`, `hue_shift`), `emissive` overlays (cow and optional bison), client `glow` through walls, client particles, server `on_gain` particles, dynamic `name`, entity effect file (`generic.scale`, `generic.max_health`, infinite `regeneration` with no milk cure), `QualiaEvents.entityChanged` script event.
- **Chain links:** Independent flock branch. Hands graded **Wool** (vigour, cut, marks) forward to Station 6.
- **Files that make it:** `qualia/breeding/showcase_cow.json`, `qualia/breeding/showcase_sheep.json`, `qualia/effect/showcase_livestock.json`, `assets/faetouched/qualia/look/showcase_cow.json`, `assets/faetouched/qualia/look/showcase_sheep.json`, `assets/faetouched/qualia/look/showcase_bison.json`, Station 3 block in `showcase.js`, test `tests/s3_showcase_paddock.js`.

### Station 4 — The Quench Forge & Iron Shadow *(Blacksmith & Spatial Rules)*

- **What you are given:** A split smithy with a crafting table, a **Sundial Lever** that flips day and night on demand, and two quenching stations ten blocks apart: a **Fae-Lit Anvil** set over amethyst in open air beside a tank of pure Moonwater, and an **Iron-Shadowed Anvil** framed by solid iron blocks beside a tank of plain water. A catch-up chest holds sticks and spare rich and poor silver ingots.
- **What you do:**
  1. Forge an unquenched **Iron Sword** at the crafting table from two of your Station 1 Silver Ingots and a stick (carries average purity and union of marks, starting at annealed temper).
  2. Right-click either the **Fae-Lit Anvil** (try once by day and once by night using the Sundial Lever) or the **Iron-Shadowed Anvil** while holding the sword to quench it.
  3. Hold and hover the quenched blades, then flip the Sundial Lever between day and night and watch the blade's tooltip and real damage respond.
- **What you see and feel:** Quenching inside the Iron Shadow trips the pack's script-registered `showcase_iron_shadow` Heddle condition: chat prints Heddle's reason ("The iron shadow stills the quench"), cold iron marks the blade, and low-purity metal turns **brittle** — visibly shifting the sword's model to a dull stone blade and imposing a real **-2 attack damage penalty**. Quenching pure silvered metal in open Moonwater (especially at night) drives temper through a Heddle curve up to **keen**, adds **moonlit** and **wightbane**, shifts the sword's model to gleam like gold or diamond, adds attack speed, and drives a client-safe day/night damage formula whose **gold Attack Damage line jumps upward live** when night falls.
- **Heddle & Qualia features combined:** `levels` with custom thresholds (`temper`), script-registered Heddle condition (`showcase_iron_shadow`) with custom `reason`, Heddle `blockSubject` (reading the hearth block under the anvil), `fluid_is`, `time_of_day`, `curve`, `if`, `sequence`, `qualia:set_quale_from_number`, `qualia:set_quale` (`add`), Heddle `MadeEvent` carry rule, item effect file with multi-quale + `time_of_day` client-safe formula (`attack_damage`, `attack_speed`, negative penalty on `brittle`), item model overrides by level AND by label (`showcase_marks/wightbane`), zero effect on plain vanilla iron swords.
- **Chain links:** Takes graded **Silver Ingots** from Station 1. Hands your forged, quenched **Blade** forward to Stations 5, 7, and 8.
- **Files that make it:** `qualia/carry/showcase_forge_blade.json`, `qualia/carry/showcase_quench.json`, `qualia/effect/showcase_blade.json`, `assets/minecraft/models/item/iron_sword.json`, `assets/faetouched/models/item/showcase_brittle_blade.json`, `assets/faetouched/models/item/showcase_annealed_blade.json`, `assets/faetouched/models/item/showcase_keen_blade.json`, `assets/faetouched/models/item/showcase_wightbane_blade.json`, recipe `showcase_forge_blade` in `showcase_recipes.js`, Station 4 block in `showcase.js`, test `tests/s4_showcase_quench_forge.js`.

### Station 5 — The Sigil Bench & Warding Lectern *(Warding & Graded Recipes)*

- **What you are given:** A lectern-framed crafting table, a smithing table, and a chest holding amethyst shards, lapis, smithing templates, and sample ingots/charms carrying faint wards, moonlit marks, plain silver, and dusk marks.
- **What you do:**
  1. Test **opposite-test twin recipes** at the crafting table: high-purity silver (`>= 75%`) seals into a warded Sidhe-silver Sigil carrying `strong_ward`, while low-purity silver (`<= 74%`) produces mundane lead with no overlap.
  2. Test **`has` vs `lacks`** recipes: a `moonlit` sigil upgrades to `royal_ward` (overwriting `faint_ward` or `strong_ward` via the ward strength group), while a non-moonlit one takes only `faint_ward`.
  3. Test **`stored: true` vs `stored: false`** assay recipes (any graded silver vs completely plain silver), and the **Fae Lottery** recipe combining two differently marked charms so one mark wins whole at random (`pick_each`) instead of blending.
  4. **Bind your warded Sigil onto your Station 4 Blade** at the crafting table — your blade keeps its purity and temper while gaining the stronger ward through label union.
  5. **Smith an Offhand Talisman** (`prismarine_shard`) at the smithing table using a graded Station 1 Silver Sheet (`>= 75%`), a template, and an amethyst shard, then hold it in your offhand.
- **What you see and feel:** Every graded recipe wears EMI's diamond mark (`◆`) listing what it needs and keeps, and hovering ingredient slots shows "75% or more ▲", "with moonlit", or "plain". Binding a stronger ward cleanly replaces any weaker ward on your sword without losing silvered, moonlit, or wightbane. Holding the smithed talisman in your offhand immediately boosts your movement speed and armour.
- **Heddle & Qualia features combined:** Every `qualia:quale` recipe test (`at_least`, `at_most`, `has`, `lacks`, `stored: true/false`), non-overlapping twin recipes, smithing recipe demand, `pick_each` random carry aggregate, label `groups` replacement on `union`, `offhand` item effect file (`generic.movement_speed`, `generic.armor`), EMI recipe marks and demand tooltips.
- **Chain links:** Takes graded **Silver Ingots & Sheets** from Station 1 and your **Blade** from Station 4. Hands your **Warded Blade** and **Offhand Talisman** forward to Stations 7 and 8.
- **Files that make it:** `qualia/carry/showcase_seal_pure.json`, `qualia/carry/showcase_attune_moon.json`, `qualia/carry/showcase_attune_plain.json`, `qualia/carry/showcase_bind_ward.json`, `qualia/carry/showcase_fae_lot.json`, `qualia/carry/showcase_charge_talisman.json`, `qualia/effect/showcase_talisman.json`, recipes `showcase_seal_pure`, `showcase_seal_dross`, `showcase_attune_moon`, `showcase_attune_plain`, `showcase_assay_graded`, `showcase_assay_plain`, `showcase_fae_lot`, `showcase_bind_ward`, `showcase_smith_talisman`, `showcase_charge_talisman` in `showcase_recipes.js`, Station 5 block in `showcase.js`, test `tests/s5_showcase_sigil_bench.js`.

### Station 6 — The Tailor's Loom & Armour Lining *(Tailor & Equipment Lining)*

- **What you are given:** A timber tailor's loom beside a crafting table, and a chest containing plain Iron Helmets, plain Iron Chestplates, and spare high-vigour moonlit wool and low-vigour rough wool (in case you want to compare directly or skipped Station 3).
- **What you do:**
  1. Weave three wool blocks into **Woven Lining** (white carpet): try 2 moonlit wool + 1 plain wool (67% share, above the 35% minimum share) versus 1 moonlit wool + 2 plain wool (33% share, below 35%).
  2. Stitch the Woven Lining into an Iron Helmet and an Iron Chestplate at the crafting table (compare a high-vigour clean lining against a low-vigour rough lining).
  3. Put both lined pieces on and check your health bar and armour bar.
- **What you see and feel:** Weaving with 2 of 3 moonlit fleeces keeps the `moonlit` mark in the lining; weaving with only 1 of 3 drops it cleanly via `min_share`. Stitching uses a two-quale Heddle formula so `clean` cut adds a bonus on top of wool vigour. Equipping the helmet and chestplate applies two separate effect files (`vigour` and `marks`) across the `armor` slot group — each piece adds its own modifier so both pieces stack cleanly, expanding your maximum health by up to 8 full hearts, adding armour toughness, and granting knockback resistance when moonlit.
- **Heddle & Qualia features combined:** `number` shape + unbanded `levels` + `labels`, carry rule with `union` + `min_share: 35`, carry rule with a two-quale Heddle `number` formula (`vigour` + `cut` curve, clamped), **two effect files composing on the same items** across `slots: "armor"` (`generic.max_health`, `generic.armor_toughness`, `generic.knockback_resistance`, `generic.armor`), tag selector (`#faetouched:showcase_linings`).
- **Chain links:** Takes graded **Wool** from Station 3. Hands your worn **Lined Iron Helmet & Chestplate** forward to Stations 7 and 8.
- **Files that make it:** `qualia/carry/showcase_weave_lining.json`, `qualia/carry/showcase_line_helmet.json`, `qualia/carry/showcase_line_chestplate.json`, `qualia/effect/showcase_armour.json`, `qualia/effect/showcase_armour_marks.json`, `tags/item/showcase_linings.json`, recipes `showcase_weave_lining`, `showcase_line_helmet`, `showcase_line_chestplate` in `showcase_recipes.js`, Station 6 block in `showcase.js`, test `tests/s6_showcase_tailor_loom.js`.

### Station 7 — The Hunt & Trial Grounds *(Spawn Rules, Environment & Graded Loot)*

- **What you are given:** Two summoning pads inside a walled hunting ring — a **Bright Pad** lit with glowstone and a **Darkened Pad** roofed in obsidian — each with a dispenser loaded with Goat Spawn Eggs and a button, plus three levers to toggle **Day/Night**, **Clear/Rain**, and your **Hunter Rank** (a scoreboard & script quantity from 0 to 100), and a chest with extra spawn eggs and a plain sword for contrast.
- **What you do:**
  1. Press the button on the **Bright Pad by Day at Rank 0** to dispense a Quarry Goat; note its size, look, and Jade lines.
  2. Flip **Night**, **Rain**, and **Rank 100**, then press the button on the **Darkened Pad** to dispense a second Quarry Goat.
  3. Slay the Night-Sworn Quarry using your **Station 4/5 Warded Keen Blade** (and compare by slaying one with the chest's plain sword).
- **What you see and feel:** The spawn rule (strictly gated by a `location_check` predicate to the `faetouched:testlab` dimension so normal worlds are untouched) reads combined light, time of day, weather, the Hunter Rank script quantity, a scoreboard `loot_number`, and a random roll. The dark/night/high-rank quarry spawns noticeably **larger**, **violet-tinted**, **glowing**, and sturdier than the small sunlit quarry. Slaying it rolls a real vanilla loot table wired through `heddle:rule` and `heddle:outcome`: the dropped **Starfall Iron Ingot** takes its purity straight from the dead quarry's vigour, and only when slain with a `silvered` or `wightbane` blade does it also inherit the `moonlit` mark and drop a bonus amethyst shard!
- **Heddle & Qualia features combined:** `spawn` file (`spawn_egg`, `dispenser`, `command`), vanilla `predicate` (inline `location_check` dimension gate, `weather_check`, and file ID `faetouched:showcase_night`), Heddle quantities (`light`, `time_of_day`, `random`, `curve`, `clamp`, `loot_number` scoreboard, script-registered `showcase_rank`), entity effect file (`generic.max_health`, `generic.scale`, server particles), look file (`colourise`, `hue_shift`, client `glow`, dynamic `name`), vanilla loot table with `heddle:rule` condition and `heddle:outcome` function reading both `this_entity` and `tool`.
- **Chain links:** Uses your **Blade** from Stations 4–5 and **Armour** from Station 6. Hands the slain quarry's graded **Starfall Iron Ingot** forward to the Finale.
- **Files that make it:** `qualia/spawn/showcase_quarry.json`, `qualia/effect/showcase_quarry.json`, `assets/faetouched/qualia/look/showcase_quarry.json`, `loot_table/showcase_quarry_loot.json`, `predicate/showcase_night.json`, Station 7 block in `showcase.js`, test `tests/s7_showcase_trial_grounds.js`.

### Station 8 — The Veil-Gate Finale *(Where Every Choice Meets)*

- **What you are given:** An arched stone Veil-Gate Shrine opening onto a walled arena, an **Offering Pedestal** at the threshold, a **Mortality Bell** beside the exit, and a small contrast chest with a plain Starfall Iron Ingot so you can run the rite twice and compare.
- **What you do:**
  1. **Prepare:** Drink your Station 2 **Moonlit Draught**, wear your Station 6 **Lined Armour**, hold your Station 5 **Offhand Talisman**, and wield your Station 4/5 **Warded Keen Blade**.
  2. **Offer:** Right-click the Offering Pedestal holding your Station 7 **Graded Starfall Iron Ingot** (or try the plain ingot for contrast).
  3. **Fight:** Duel the summoned **Veil Sentinel** (a Peaceful-safe Iron Golem) and claim its graded trophy drop (`argetlam_ingot`).
  4. **The Mortality Rite (optional final step):** Ring the Mortality Bell (or run `/kill`) while carrying your draught's player Vigour and Moonlit mark, then respawn and read the chat summary.
- **What you see and feel:** Offering a high-purity, moonlit Starfall Iron while attuned summons an **Awakened Veil Sentinel** — towering at `1.35x` scale, colourised in radiant amethyst-gold, wreathed in flame bursts, wearing a **golden client glow** that overrides its white server glow, and carrying high health and armour computed from a multi-quale formula. Offering a plain ingot summons a dull, stunted Iron Husk instead. Your forged keen blade (especially at night) cuts swiftly through the Sentinel where a brittle blade barely scratches it, your lined armour and draught keep you sturdy and unshaken, and slaying the Sentinel rolls a Heddle loot table that grades the final **Argetlam Trophy** from both the Sentinel's vigour and your blade's purity. Finally, dying proves both death rules at once: your player **Vigour halves** (`on_death` keep-and-then formula) and your bonus hearts adjust to match at full health, while your **Moonlit mark clears** (`on_death: clear`).
- **Heddle & Qualia features combined:** Multi-quale entity effect formula (`generic.max_health`, `generic.scale`, `generic.armor`, `generic.attack_damage`, server `glowing`, `on_gain` flame burst), client glow overriding server glow colour, multi-mode look file (`colourise` vs `multiply`, dynamic `name`), `qualia:set_quale_from_score` and Heddle's `score` quantity (turning the rite's 0 to 1 offering score into the Sentinel's vigour), loot table reading both dying entity and weapon, player `on_death` (`keep` + `then` formula halving vigour vs `clear` stripping marks) with health-share respawn, plus a headless-verified conversion spawn rule (`spawn/showcase_conversion.json`, villager-to-witch keeping values and adding toughness).
- **Chain links:** Culminates the entire walk — reads your Station 2 draught/attunement, Station 4/5 blade & talisman, Station 6 armour, and Station 7 Starfall Iron offering.
- **Files that make it:** `qualia/effect/showcase_sentinel.json`, `assets/faetouched/qualia/look/showcase_sentinel.json`, `loot_table/showcase_sentinel_loot.json`, `qualia/spawn/showcase_conversion.json`, Station 8 block in `showcase.js`, test `tests/s8_showcase_finale.js`.

---

## Features against stations

Every Heddle 0.6.0 and Qualia 0.9.0 feature mapped to the stations that demonstrate it. Gaps are called out directly so nothing is hidden.

| Feature | S1 Ore | S2 Moonwell | S3 Paddock | S4 Forge | S5 Sigil | S6 Loom | S7 Hunt | S8 Finale | Notes / gaps |
|---|---|---|---|---|---|---|---|---|---|
| Shape: `percentage` (banded) | **Yes** | **Yes** | — | **Yes** | **Yes** | — | **Yes** | **Yes** | `showcase_purity` |
| Shape: `levels` (custom thresholds + bands) | — | — | — | **Yes** | — | — | — | **Yes** | `showcase_temper` |
| Shape: `levels` (unbanded) | **Yes** | — | **Yes** | — | — | **Yes** | — | — | `showcase_cut` |
| Shape: `number` (decimals + bands) | — | **Yes** | **Yes** | — | — | **Yes** | **Yes** | **Yes** | `showcase_vigour` |
| Shape: `labels` (with `groups`) | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | `showcase_marks` (`faint < strong < royal_ward`) |
| Carrier: `item` | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | **Yes** | |
| Carrier: `fluid` (Jade tanks + Create) | — | **Yes** | — | **Yes** | — | — | — | — | |
| Carrier: `entity` (mobs & animals) | — | — | **Yes** | — | — | — | **Yes** | **Yes** | |
| Carrier: `entity` (player) | — | **Yes** | — | — | — | — | — | **Yes** | Attunement + `on_death` |
| Carrier: `gas` | — | — | — | — | — | — | — | — | **Gap:** waits for Effluvia (phase 3a); gas cells do not store qualia yet |
| Combine / aggregate: `weighted` | — | **Yes** | — | — | — | **Yes** | — | — | Fluid merge & wool weaving |
| Combine / aggregate: `lowest` | **Yes** | — | — | — | **Yes** | **Yes** | — | — | Ore refining, sealing, cut |
| Combine / aggregate: `highest` | — | — | — | — | — | — | — | — | **Not directly shown** in a carry rule (`max` used in formulas/breeding instead) |
| Combine / aggregate: `mean` | — | — | **Yes** | **Yes** | — | — | — | — | Cow/sheep breeding vigour & blade forging |
| Combine / aggregate: `union` (+ `min_share`) | **Yes** | **Yes** | — | **Yes** | **Yes** | **Yes** | — | — | S2 20% tank share; S6 35% (2-of-3 wool) share |
| Combine / aggregate: `shared` | — | — | — | — | — | — | — | — | **Gap:** not needed by any station's fiction (covered by H3/unit tests) |
| Combine / aggregate: `pick` / `pick_each` | — | — | **Yes** | — | **Yes** | — | — | — | S3 `inherit` (`pick_each`); S5 Fae Lottery |
| Holder remainders (0.9.0) | — | — | — | — | — | — | — | — | **Gap:** no suite holder block exists yet (phase 3a/3b) |
| Carry: crafting grid (`modifyResult`) | **Yes** | — | — | **Yes** | **Yes** | **Yes** | — | — | |
| Carry: `through` (`offset` / `points`) | **Yes** | — | — | **Yes** | — | — | — | — | S1 offset `-4`; S4 curve |
| Carry: fixed `value` | — | — | — | **Yes** | **Yes** | — | — | — | S4 initial temper; S5 ward seals |
| Carry: named inputs + `number` formula + `if` | — | **Yes** | — | — | — | **Yes** | — | — | S2 Alembic; S6 armour lining |
| Carry: named output `{ "slot": ... }` | — | **Yes** | — | — | — | — | — | — | S2 Alembic `elixir` and `dross` |
| Carry: Heddle `MadeEvent` notice | — | **Yes** | — | **Yes** | — | — | — | — | S2 Alembic; S4 Quench |
| Carry: Multiblocked2 machine | — | — | — | — | — | — | — | — | **Gap:** omitted to avoid startup machine registration & `.sm` overlay; covered by H4/H12 |
| Recipe demand: `qualia:quale` (`at_least`, `at_most`, `exactly`) | **Yes** | **Yes** | — | — | **Yes** | — | — | — | Crafting, stonecutting, smithing, Create mixing |
| Recipe demand: `has`, `lacks`, `stored` | — | — | — | — | **Yes** | — | — | — | S5 twins & assay recipes |
| Recipe demand: `qualia:fluid_quale` | — | **Yes** | — | — | — | — | — | — | Create mixing & spout filling |
| EMI marks (`◆`) & info pages (`description`) | **Yes** | **Yes** | — | **Yes** | **Yes** | **Yes** | — | — | Visible whenever `local/suite-test.json` is open |
| Effect: entity attributes & `generic.scale` | — | **Yes** | **Yes** | — | — | — | **Yes** | **Yes** | Max health (share kept), scale, armour, damage, speed |
| Effect: entity mob effects (no milk cure) | — | **Yes** | **Yes** | — | — | — | — | **Yes** | Regen, night vision, server glowing |
| Effect: server particles (`every` + `on_gain`) | — | **Yes** | **Yes** | — | — | — | **Yes** | **Yes** | Birth bursts, summoning flame burst |
| Effect: item attributes (`mainhand`, `offhand`, `armor`) | — | — | — | **Yes** | **Yes** | **Yes** | — | **Yes** | Multi-slot stacking, multi-file composition |
| Effect: item formula (client-safe + `time_of_day`) | — | — | — | **Yes** | — | — | — | — | Live gold tooltip changing day/night |
| Look: all 3 tint modes (`multiply`, `colourise`, `hue_shift`) | — | — | **Yes** | — | — | — | **Yes** | **Yes** | All three side by side at S3 |
| Look: `emissive` overlay (vanilla + modded mob) | — | — | **Yes** | — | — | — | — | — | Cow + Twilight Forest Deer |
| Look: client `glow` (incl. over server glow) | — | — | **Yes** | — | — | — | **Yes** | **Yes** | S3 through stone wall; S8 gold over white |
| Look: client particles & dynamic `name` | — | — | **Yes** | — | — | — | **Yes** | **Yes** | |
| Item model override (value & label) | **Yes** | — | — | **Yes** | — | — | — | — | S1 ingot by purity; S4 sword by temper & `wightbane` |
| EntityJS read-only `Qualia` / `Qualia.recoloured` | — | — | — | — | — | — | — | — | **Gap:** no EntityJS creature here or in H11 (the smoke flyer is out of the pack while Alex's Mobs is disabled) |
| Breeding file (`inherit`, `carry`, mutation `outcome`) | — | — | **Yes** | — | — | — | — | — | Cows (either-order mutation) & sheep |
| Spawn file (`spawn_egg`/`dispenser`, `conversion`) | — | — | — | — | — | — | **Yes** | **Yes** | Dimension-gated to `faetouched:testlab`; conversion verified in S8 |
| Player `on_death` (`keep`+`then` & `clear`) | — | — | — | — | — | — | — | **Yes** | Vigour halves; marks clear |
| `QualiaEvents.entityChanged` | — | — | **Yes** | — | — | — | — | **Yes** | Announces mutations and attunement shifts |
| Heddle conditions: `all`, `any`, `not`, `compare`, `chance`, `fluid_is` | — | **Yes** | **Yes** | **Yes** | — | — | **Yes** | **Yes** | |
| Heddle `predicate` (inline & file ID: time, weather, location, block) | — | — | — | **Yes** | — | — | **Yes** | — | `showcase_night`, `weather_check`, `location_check`, `block_state_property` |
| Heddle quantities: arithmetic, `curve`, `clamp`, `max`, `random` | — | **Yes** | **Yes** | **Yes** | — | **Yes** | **Yes** | **Yes** | |
| Heddle world quantities: `time_of_day`, `light`, `loot_number` | — | — | — | **Yes** | — | — | **Yes** | — | Scoreboard via `loot_number` at S7 (`moon_phase` & `health` omitted in favour of repeatable manual levers) |
| Heddle `blockSubject` | — | — | — | **Yes** | — | — | — | — | Reads hearth block under the quench anvil |
| Heddle script-registered types (`HeddleEvents.registerTypes`) | — | — | — | **Yes** | — | — | **Yes** | — | `showcase_iron_shadow` (condition), `showcase_rank` (quantity) |
| Heddle loot bridge (`heddle:rule`, `heddle:outcome`) | — | — | — | — | — | — | **Yes** | **Yes** | Reads both dying mob (`this_entity`) and weapon (`tool`) |
| Heddle outcomes: `sequence`, `if`, `set_quale`, `set_quale_from_number` | — | **Yes** | **Yes** | **Yes** | — | — | **Yes** | **Yes** | (`pick` and `set_quale_from_score` omitted where `if`/curves fit better; `set_quale_from_score` used in S8 offering score!) |

---

## Opening the gate and starting

All eighteen showcase crafting, stonecutting, smithing, and Create recipes sit behind the suite test gate so a normal world never sees them.

1. **Open the gate:** Before launching the game (or before `/reload` inside a test world), create the git-ignored file `minecraft/local/suite-test.json` with `{}` (or `{"on": true}` — any existing file opens the gate, matching `h4_suite_test.js`, `h12_recipes.js`, and `h13_recipes.js`).
2. **Enter a Faetouched Test world:** Create a new world with **World Type: Faetouched Test** (or open an existing one).
3. **Refresh EMI (first launch after opening the gate):** Run `/emiacc reload --force` once so EMI rebuilds its cache and shows the gated showcase recipes, diamond marks (`◆`), and Qualia info pages.
4. **Build and enter the Court:** Run `/testworld showcase`. The command clears and builds The Veilwright's Court on its own platform in `faetouched:testlab` (`x = 0, y = -60, z = 512`, well away from the automated test plots), prints a welcome guide in chat, and teleports you to the courtyard entry. Running `/testworld showcase` again at any time rebuilds every station, tank, chest, and pen clean.
5. **Close the gate afterwards:** Delete (or recycle) `minecraft/local/suite-test.json` before playing a normal survival world so the showcase recipes do not appear in EMI or crafting tables.

---

## Step-by-step walk and what to expect

Walk south-to-north along the central path (from Station 1 to Station 8), carrying what you make from one bench to the next:

1. **Station 1 — Ore Yard & Assay Bench:**
   - Open the input chest and hover the rich, fair, poor, and plain raw galena (toggle `F3+H` to see the advanced Qualia line; press `U` in EMI on Silver Ingot to inspect its info page and recipe marks).
   - Craft two rich ores + coal -> **88% Purity, Clean Cut, Silvered** Silver Ingot whose item model gleams as Sidhe-style silver. Craft one rich + one poor + coal -> **18% Purity, Rough Cut** ingot (ordinary model).
   - Cut a pure, clean Silver Ingot on the stonecutter -> **Silver Sheet** (a poor or fair-cut ingot is refused).
   - Smelt a rich ore in the plain furnace (every quale is stripped) and drop rich + poor ore on the Create depot (grades preserved; they refuse to stack).
2. **Station 2 — Moonwell & Alchemical Basin:**
   - Look at the pure and turbid Moonwater tanks with Jade to read their coloured fluid lines.
   - Flip the **Small Splash** lever (200 mB, 9% share -> purity dips to 84%, `strong_ward` defeats `faint_ward`, `dusk` is rejected below the 20% `min_share`), then the **Large Pour** lever (1,000 mB, 33% share -> purity drops to 68% and `dusk` enters while `strong_ward` still dominates).
   - Place a glass bottle on the depot under the Create spout (fills from pure Moonwater) and drop a pure Silver Ingot + amethyst shard into the Create mixer basin with pure Moonwater (runs only when both item and fluid meet grade).
   - Right-click the **Pure Alembic Cauldron** holding your Station 1 Silver Ingot -> receives a **Moonlit Draught** (high Purity & Vigour, `silvered + moonlit + strong_ward`) and a **Lead Nugget dross** (carrying `cut` only). Compare at the **Turbid Alembic**.
   - Drink a pure Moonlit Draught when ready -> extra max hearts, faster stride, night vision, golden dust particles, and a chat notice from `QualiaEvents.entityChanged`.
3. **Station 3 — Fae-Touched Paddock:**
   - Walk past the three cows (Silver-Crowned = `colourise`, giant; Dusk-Hide = `hue_shift`, giant; Iron-Blighted = `multiply`, stunted), look through the stone viewing wall at the silver cow's glowing outline, and check the Moonlit Ram (infinite regeneration, survives milk) and the Twilight Forest Deer (emissive stripes over tinted body).
   - Breed the Silver-Crowned Cow and Dusk-Hide Cow with wheat -> calf inherits ~8.5 Vigour and rolls the high-vigour mutation for `moonlit` (emissive stripes, pale blue glow, birth burst, dynamic name "Moonlit Calf", chat announcement).
   - Shear the Moonlit Ram and Low-Vigour Sheep with shears -> graded wool carrying each sheep's Vigour, Cut, and Marks.
4. **Station 4 — Quench Forge & Iron Shadow:**
   - Craft two Station 1 Silver Ingots + a stick -> an **annealed** Iron Sword carrying mean Purity and union of Marks.
   - Right-click the **Fae-Lit Anvil** (over amethyst, beside pure Moonwater) holding the sword -> tempers to **keen**, adds `moonlit` (and `wightbane` when quenched at night via the Sundial Lever), shifts the sword's model to gleaming gold/diamond, and adds attack speed + a live day/night damage formula.
   - Flip the **Sundial Lever** between day and night while hovering the sword -> the gold Attack Damage line climbs at night and drops by day.
   - Compare by quenching a poor sword at the **Iron-Shadowed Anvil** -> script condition `faetouched:showcase_iron_shadow` fires with its reason, marking `cold_iron` and turning the blade **brittle** (stone sword model, `-2` attack damage).
5. **Station 5 — Sigil Bench & Warding Lectern:**
   - Test the opposite-test twins at the crafting table: Silver (`>= 75%`) + lapis -> `strong_ward` Sidhe Sigil; Silver (`<= 74%`) + lapis -> Lead Ingot.
   - Test `has`/`lacks` `moonlit` with amethyst (`royal_ward` vs `faint_ward`), `stored: true/false` with flint, and the **Fae Lottery** (`pick_each`, always picking one whole mark).
   - Bind your warded Sigil onto your Station 4 Blade -> stronger ward cleanly replaces any weaker ward while keeping Purity, Temper, and other marks.
   - Smith an **Offhand Talisman** (prismarine shard) at the smithing table from your Station 1 Silver Sheet (`>= 75%`), template, and amethyst shard, then charge it with a pure Silver Ingot and hold it in your offhand -> immediate movement speed and armour boost.
6. **Station 6 — Tailor's Loom & Armour Lining:**
   - Weave 2 moonlit wool + 1 plain wool + string -> Woven Lining keeps `moonlit` (67% >= 35% `min_share`). Weave 1 moonlit + 2 plain -> `moonlit` drops cleanly (33% < 35%).
   - Stitch the lining into an Iron Helmet and Iron Chestplate (two-quale formula: wool Vigour + `clean` cut bonus) and equip both -> two separate armour effect files compose across the `armor` slot group, expanding your max health, armour toughness, and knockback resistance.
7. **Station 7 — Hunt & Trial Grounds:**
   - At Day, Clear, Rank 0, press the **Bright Pad** button -> small, pale, low-vigour Quarry Goat.
   - Flip **Night**, **Rain**, and **Rank 100**, then press the **Darkened Pad** button -> larger, violet-tinted, glowing Night-Sworn Quarry Goat.
   - Slay it with your Station 4/5 Warded Keen Blade -> vanilla loot table with `heddle:rule` + `heddle:outcome` drops a **Starfall Iron Ingot** graded from the quarry's vigour, stamped `moonlit`, plus a bonus amethyst shard (slaying with a plain sword drops no `moonlit` and no bonus shard).
8. **Station 8 — Veil-Gate Finale:**
   - With your Moonlit Draught active, Lined Armour worn, Talisman in offhand, and Warded Keen Blade ready, right-click the **Offering Pedestal** holding your graded Starfall Iron Ingot -> summons an **Awakened Veil Sentinel** (1.35x scale, amethyst-gold colourise, golden client glow over white server glow, flame burst, multi-quale health & armour). Compare with the chest's plain Starfall Iron Ingot (stunted Iron Husk).
   - Defeat the Sentinel -> graded **Argetlam Ingot** trophy combining both the Sentinel's vigour and your blade's purity.
   - Optional final rite: ring the **Mortality Bell** while carrying your draught's Vigour and `moonlit` mark -> on respawn, **Vigour halves** (`on_death` keep+then) with bonus hearts scaled to match at full health, while **Marks clear** (`on_death: clear`).

---

## Running the automated verification (module S)

Module `S` (`tests/s1_showcase_ore_yard.js` through `tests/s8_showcase_finale.js`, switched on in `modules.js`) verifies every station's data and server mechanics automatically:

- **The builder itself:** `tests/s0_showcase_builds.js` (S0) calls the `/testworld showcase` command's entry point with nobody there and reads the court back (the promenade, station 1's chest of graded ore, station 2's filled tank). It runs on a headless server only: with somebody in the world it says `skipped`, since the command rebuilds the court clean.
- **First run (2026-12-05, headless, the gate open, Heddle 0.6.0 and Qualia 0.9.0):** S0 to S8 all pass; S3's and S8's rows for the eye say `skipped` there and wait for the author's walk.
- **In a test world:** `/testworld start S` runs S1–S8 in parallel on their own lab plots (S3 and S8 end with single-player visual/respawn judgments; all other stations pass or fail automatically).
- **On a headless server:** `node tools/headless-test.js run --test-world S --overlay <folder with local/suite-test.json>` runs the complete showcase suite including all 18 gated recipes. Running `--test-world S` without the overlay skips only the gated recipe rows (and S5/S6 wholesale) while still passing every non-gated quale, fluid-merge, breeding, quench, spawn, loot, and conversion check.

---

## What cannot be shown and why

- **Gas carrier:** Waits on Effluvia (phase 3a); gas cells do not store qualia in Qualia 0.9.0.
- **Holder remainders:** Qualia 0.9.0 defines holder-remainder behaviour for future suite holder blocks (phase 3a/3b), and no suite holder block exists yet.
- **Multiblocked2 machine carry:** Omitted here so the showcase requires no startup machine registration or generated `.sm` overlay; MBD2 carry and recipe demands are already proven in tests H4 and H12.
- **EntityJS custom creature (`Qualia.recoloured`):** Omitted so the showcase adds no startup entity registrations or textures; seen in game on the smoke flyer (`prototypes/custom-mobs/smoke-test/`), which has left the pack.
- **Client tooltip formulas using `health` or `light`:** Item tooltip formulas evaluate on the client with the item stack alone (no player entity or world position), so `health` and `light` read `0` in item tooltips. Station 4 uses client-safe `time_of_day` on the blade tooltip instead, and Station 7 uses server-side `light` during spawning.
- **Writing the same quale to two different output slots in one carry rule:** `CarryReader` enforces at most one entry per quale per carry file, so Station 2's Alembic writes `purity`/`vigour`/`marks` to the `elixir` slot and `cut` to the `dross` slot rather than grading purity differently on both outputs in one file.
