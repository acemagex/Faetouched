# Missing textures, models, sounds and names (2026-12-24)

Two lists. **The first** is what a player of this pack really sees or hears wrong because a file or a name is missing, worst first, with whose fault it is and the mend. **The second** is what the author still owes our own mods: every stand-in by exact path. It is a work list, so it has boxes to tick.

The finder is [`tools/missing-assets.js`](../../tools/missing-assets.js). It reads all 396 packs as the game stacks them (the game, every enabled mod, our suite, KubeJS, the resource packs) and compares with the game's own log.

- [What matters](#what-matters)
- [List 1: what a player sees or hears](#list-1-what-a-player-sees-or-hears)
- [Proposals](#proposals) and [Questions for the author](#questions-for-the-author)
- [What could not be checked](#what-could-not-be-checked)
- [List 2: what is owed to our own mods](#list-2-what-is-owed-to-our-own-mods)

## What matters

1. **The pack is in good shape.** Every block has a blockstate, every item a model, and no model names a missing texture, apart from Heddle's test block. No purple and black cube is left.
2. **What is left is small, and nearly all of it is raw names.** 399 findings can be seen, and 383 of them sit in one place: the left slot of EMI's Block Drops page.
3. **Only one gap is our own:** the head that flies off a Haft and Helm tool has no name. Everything else is a slip in someone else's mod that a small file of ours can mend. The newest version of each was looked up on Modrinth; none is known to mend it.
4. **Our own debt is art and sound, not faults:** 137 entries that the game can show today, 18 that can wait, and 20 for designs that aren't built. None of the pictures made by script has been replaced yet.
5. **One item is promised and doesn't exist:** Cantrip's broken staff ([Cantrip](#cantrip-staves-and-spells)).

## List 1: what a player sees or hears

**Mended on 2026-12-25** by the pack's own small files ([Client Resource Overrides](../../knowledge/technical/mods/client-resources.md)): numbers 1 to 8 and 10, and of the seldom seen the framed tank, the hard fall's subtitle, the names of things thrown, our own tool head, and Easy Model Entities. Number 9 and the two like it wait for Jade's hide list.

"Sure" says how it was found out. Nothing here was looked at in a running game. **Code** = read in the installed jar: the file is missing or wrong, and the code that shows it was read too. **File** = the file is wrong, and what the game does then is the game's known way.

### Seen by any player

| # | What the player meets | Where | Whose fault | Mend | Sure |
|---|---|---|---|---|---|
| 1 | **A raw key as the whole text of an info page**, such as `farmersdelight.jei.info.straw` | EMI, the Info page of straw, ham, smoked ham, the five knives, the seven wild crops and what they give | Extra Mod Integrations 1.0.3 asks for Farmer's Delight's old key names. Farmer's Delight 1.3.4 calls them `jei.farmersdelight.info.*` | Ten lines in our language file, drafted in our own words in [the names file](2026-12-24-missing-names.json) | Code |
| 2 | **Purple and black crumbs** when the block is broken or run over | Better End's eight furnaces while lit: azure jadestone, end stone, flavolite, sandy jadestone, sulphuric rock, umbralith, violecite, virid jadestone | Better End 21.0.44: `assets/betterend/models/block/*_furnace_lit.json` build on BCLib 21.0.35's `block/furnace_glow`, which names no `particle` | Eight files of a few lines in `minecraft/kubejs/assets/betterend/models/block/`: the same parent and textures, and `"particle"` with the side's texture | Code |
| 3 | The same crumbs | The youngest baobab fruit on a Dynamic Trees baobab | Dynamic Trees for BWG 1.1.0-BETA02: `assets/dtbwg/models/block/fruit/baobab_fruit_age0.json` names no `particle`; the three older ones do | The mod's own model with one more line, in `minecraft/kubejs/assets/dtbwg/` | File |
| 4 | The same crumbs | The throttle lever | Create Bits 'n' Bobs 2.3.5: `assets/bits_n_bobs/models/block/throttle_lever/block.json` names no `particle` | The mod's own model with one more line, in `minecraft/kubejs/assets/bits_n_bobs/` | Code |
| 5 | **A raw key as a block's name**, such as `block.dtbop.fir_leaves`, for 383 blocks ([by mod](#the-383-block-names)) | EMI: press R on a stick, an apple, a flower pot or a tree's seed, open Block Drops, and point at the block on the left | The mods give these blocks no item and no name. EMI Loot 0.7.10 (`BlockStateEmiStack.getName`) then prints the key | One language file; all 383 lines are ready in [the names file](2026-12-24-missing-names.json) | Code |
| 6 | **Two raw keys in the controls screen** | Options, Controls, Key Binds: the jetpack's key (V) and the heading above it | Create: Gas canisters (`oilcanister`) 2.0.0 has no text for any key | Two lines in our language file: "Switch Jetpack Mode", "Oil Canisters" | Code |
| 7 | A raw key as a subtitle, with subtitles on | Each time a Supplementaries wrench turns something | Supplementaries 4.1.7 | One line: "Wrench turns" | Code |
| 8 | Raw keys as three tooltips | EMI, Farmer's Delight's Decomposition page: the sun, water and activator icons | As number 1 | Three lines | Code |
| 9 | `entity.zombieawareness.scent` in front of the block just broken, or over noise and blood, for up to 30 seconds | Jade's overlay. **It starts switched off in this pack** (`displayTooltip: false`), so only for players who switch it on | Zombie Awareness 1.13.2: its scent is an entity that is never drawn but isn't marked invisible | Add `zombieawareness:scent` to `minecraft/config/jade/hide-entities.json`. A name would be wrong: nothing is there to see | Code |
| 10 | A raw key as the name of a filled drip-lure (apple, berry, melon), and of the bare bowl a feeder leaves behind | Jade (switched off at first), and the Block Drops page. Counted in number 5 | Longwings 0.9.5 | In the names file | Code |

### Seldom seen

All read in the jars and their code, except the two that only the log shows. What Jade shows needs its overlay, which starts switched off.

| What the player meets | Where | Whose fault | Mend |
|---|---|---|---|
| Purple and black crumbs | A framed tank with no camouflage | FramedBlocks 10.6.3: the tank's model names no `particle` | One model file |
| Three empty recipe boxes | Dynamic Trees' guide book, dirt bucket and apple tree pages | Dynamic Trees 1.7.2 names recipes that are now folded into `seed_conversion` | Two pages of the book, `mechanics/dirt_bucket.json` and `trees/apple_tree.json`, in `minecraft/kubejs/assets/dynamictrees/patchouli_books/guide/en_us/entries/`: the book reads its pages from there. Only the log shows this one |
| A purple and black tab icon | The guide book of Cosmetic Armours | Cosmetic Armours 1.6.0.3 names `textures/gui/entries/guidebook.png`; the picture is `textures/item/guidebook.png` | A 16x16 picture of our own at the path the book names, `minecraft/kubejs/assets/cosmeticarmoursmod/textures/gui/entries/guidebook.png`. The book's own file can't be replaced: Patchouli reads it straight from the jar |
| A parrot near a Plunderer stays silent | Anywhere | Supplementaries 4.1.7 names the sound event without `supplementaries:` in front | One entry in a `sounds.json` of ours. 4.1.8 is out (2026-12-20) and wasn't checked |
| A raw key as a subtitle, with subtitles on | A hard fall that ends on the edge of a block beside leaf litter or barley | Regions Unexplored 0.6.3 asks for a text the game doesn't have | One line: "Something falls on a block" |
| A raw key as an entity's name | Jade, or a death message when nobody threw it: a bomb, a depth charge, an ice cream scoop, two fireballs | Supplementaries, Alex's Caves, Amendments | Five lines, in the names file |
| The same, over something not drawn | Jade: a tree's foot after a lingering dendro potion; a Nether portal while it loads | Dynamic Trees, Immersive Portals | Two more entries in Jade's hide list |
| **The same, and ours** | Jade: a tool's head lying on the ground | Haft and Helm: `entity.haftandhelm.flying_head` has no name | One line in the mod's own language file |
| The wrong step sound | The trunks of four bioshrooms (Regions Unexplored) | Dynamic Trees for Regions Unexplored 1.1.2 names a sound type `CHERRY_WOOD` that Dynamic Trees doesn't know, so the default is heard. Only the log shows this one | Four files, `trees/dtru/families/{blue,green,pink,yellow}_bioshroom.json`, with another `"sound"`. Dynamic Trees reads ours only from the folder `minecraft/trees/` |
| No picture beside a mod | The mod list, 31 mods | Each names a logo that isn't in its jar | None worth the work |
| Raw keys on creative-only things | Four entities and four blocks of Easy Model Entities, which nothing in the pack places | Easy Model Entities 2.7.0 | In the names file |
| `mbd2:new_machine` in EMI | **The author's own instance only** | A file the Multiblocked2 editor left on 2026-11-21, not in git: `minecraft/ldlib2/assets/mbd2/machine/new.sm` | The author deletes or moves it |

**Mended on 2026-12-31:** the guide book, the parrot, the bioshrooms and the two names over things not drawn. Of the guide book only `mechanics/dirt_bucket.json` needed it: `trees/apple_tree.json` names no recipe.

One more name is wrong without being missing: Longwings' placed brew bowls read "Bowl of Sugar-Water" in Jade, whatever is in them.

### The 383 block names

| Mod | Blocks | What they are |
|---|---|---|
| Regions Unexplored | 87 | Potted plants |
| Dynamic Trees for BWG | 79 | Leaves, mushroom caps, fruit |
| Dynamic Trees for Terralith | 66 | Leaves |
| Dynamic Trees for Regions Unexplored | 47 | Leaves, caps |
| Dynamic Trees for Biomes O' Plenty | 42 | Leaves, caps |
| Dynamic Trees | 16 | Leaves, fruit |
| Dynamic Trees for the Twilight Forest | 12 | Leaves |
| Dynamic Trees for Better End, for Better Nether | 11 and 11 | Leaves, caps |
| Longwings | 4 | Three filled lures, one bare bowl |
| Dynamic Trees Plus | 3 | Caps |
| Alex's Caves, YUNG's Cave Biomes, Better Nether | 2, 2 and 1 | Potted plants, two plant stems |

**What the lines say.** Jade reads a block's own name before it asks the item, so a new name also shows there. The leaves therefore get the name Jade shows for them today ("Oak Leaves", not "Oak Scruffy Tall Conifer Leaves"), and nothing changes. The potted plants do change in Jade, from "Aster" to "Potted Aster", as the game's own do.

### Where each was read

A path with `!` is inside the installed jar.

| Number | Source |
|---|---|
| 1, 8 | `extra-mod-integrations-all-neoforge-1.0.3+1.21.1.jar!com/kneelawk/exmi/farmersdelight/` (`recipe/DecompositionEmiRecipe` for 8); `FarmersDelight-1.21.1-1.3.4.jar!assets/farmersdelight/lang/en_us.json` |
| 2 | `BetterEnd-21.0.44.jar!assets/betterend/models/block/azure_jadestone_furnace_lit.json` and seven like it; `bclib-21.0.35.jar!assets/bclib/models/block/furnace_glow.json` |
| 3 | `dtbwg-1.1.0-BETA02.jar!assets/dtbwg/models/block/fruit/baobab_fruit_age0.json`, beside `…age1` to `…age3` |
| 4 | `bits_n_bobs-2.3.5.jar!assets/bits_n_bobs/models/block/throttle_lever/block.json` |
| 5, 10 | `emi_loot-0.7.10+1.21+neoforge.jar!fzzyhmstrs/emi_loot/util/stack/BlockStateEmiStack.class` (`getName`, `getTooltip`), used by `emi/BlockLootRecipe$BlockLootRecipeData` when a block's item is air; each block's own table in `data/<mod>/loot_table/blocks/`; `latest.log`: 10,200 block pages built |
| 6 | `oilcanister-2.0.0.jar!com/cdgcanisters/init/ModKeyBindings.class`; `assets/oilcanister/lang/en_us.json` |
| 7 | Supplementaries 4.1.7, `net/mehvahdjukaar/supplementaries/common/items/WrenchItem.class` (`playTurningEffects`); `assets/supplementaries/sounds.json` |
| 9 | `zombieawareness-neoforge-1.21.0-1.13.2.jar!com/corosus/zombieawareness/EntityScent.class`; [jade.json](../../minecraft/config/jade/jade.json), line 19 |

### Missing, and never noticed

The finder explains 1,799 more in [`tools/missing-assets.json`](../../tools/missing-assets.json), each with the reason: names that the code builds itself, things nothing in this pack uses, leftovers. Two looked like the worst finds of all and were false alarms: the "ancient" armour trim of YUNG's Cave Biomes, whose pictures are added by code, and Icarus' "Second Wind", an effect that never shows an icon. **So before a mend, read the code that draws the thing.**

## Proposals

| # | Proposal | Gain | Risk | Effort |
|---|---|---|---|---|
| 1 | **Put the ready names in, and three entries in Jade's hide list.** The 404 lines and the ten drafts of [the names file](2026-12-24-missing-names.json), in a language file | Every raw key of list 1 is gone, bar our own and `new.sm` | Low. Jade says "Potted Aster" from then on. If a mod adds its own name later, take ours out | Small: a session, one look in EMI |
| 2 | **Mend the crumbs of ten blocks** (numbers 2 to 4), and the framed tank with them | No purple and black left in the world | Low: the files only point at pictures the mods ship | Small: about 11 short files |
| 3 | **Start the pack's own `sounds.json` before the first sound is drawn,** with the 18 sounds of the vein, Haft and Helm and Knack still pointing at the game's | The author then drops an `.ogg` in and hears it, with no session needed | Low to middle: a wrong entry is silent, but the finder sees it | Middle: one file, 18 data lines, a registration for the vein's four, one listening test |
| 4 | **Run the finder after every mod update,** as [Client Resource Warnings](../../knowledge/technical/mods/client-resources.md#when-one-of-these-mods-is-updated) now says | A new gap stands out by itself, and an explanation that no longer fits, or suddenly covers more, is named | It leans on the game's last log, so **start the game once first**. It says so when that log is too old or stops too early | None: under a minute |
| 5 | **Tell the mod makers:** Better End (`particle`), Extra Mod Integrations (key names), Gas canisters (key texts), EMI Loot (use the drop's name when a block has none) | Mended at the source for everyone | None for the pack | The author's: nobody else may contact them |

Recommended order: 1 and 2 together, then 3 before any sound is made.

## Questions for the author

1. **Shall the names and the crumbs be mended?** A. Yes, both (recommended). B. Only the names. C. Leave it. **Answered 2026-12-25: A.**
2. **Cantrip's broken staff.** Three pages say it is what remains of a ruined carving; the code has no such item. A. Build it when the staff workshop is built (recommended). B. Build it now. C. Drop it from the pages.
3. **`new.sm`, the machine left in your own instance.** A. You delete it (recommended if you don't know it). B. It is wanted; leave it.

## What could not be checked

- **Nothing was looked at in the game.** The verdicts come from files, code and logs.
- **Names made while the game runs.** The finder reads a constant out of a mod's code, but not a key or path put together from pieces. It leaves those out rather than guess.
- **Pictures added by a mod's own code at the start** look missing to the finder. A finding that the game would log at the start and doesn't is set aside as made at run time (141 of them). The rest was looked at by hand.
- **Models a mod names only in code as moving parts** aren't found. A control run without our own mends showed one: Bits 'n' Bobs' `chain_rope_half_magnet`, already repaired.
- **One block name is open:** `regions_unexplored:hanging_earlight_plant` drops nothing, so EMI may or may not make a page for it. Leafing through Block Drops would tell. Its line is in the names file.
- **Newer versions not opened:** Supplementaries 4.1.8, Easy NPC 7.24.0, Dynamic Trees for Better End and for Better Nether 2.5.0.
- **Dynamic Trees for the Twilight Forest 1.0.0** was put in by hand, not from Modrinth, and no newer build was looked for.

**The control.** Run without our own KubeJS files, against a log from before they mended anything (`2026-12-22-1.log.gz`), the finder has to see for itself what the game complained about. Of that log's 21 gaps, 5 are of a kind only the log can know, and 3 are sounds that a mod registers in code. Of the other 13 it found 12; the one it missed is the chain model above. In all 241 kept logs, the only things ever reported missing when shown were the sounds of four fish, one piece of music and one logo.

## List 2: what is owed to our own mods

137 entries to do (351 files), 18 that can wait (94 files), and 20 for later, without boxes. Tick a box when its file is in.

### Where to start

What a player meets first and most, first. Only a suggestion.

1. **Tin:** the vein's specks, raw tin, the tin ingot, the spike, both pictures of the dowsing rod.
2. **Haft and Helm:** pickaxe, axe and sword, then the dull edges and the gold seam that must fit them.
3. **The other metals:** ores, ingots, nuggets, sheets, blocks.
4. **Gases:** `gas.png` (one picture for every cloud), then vent, collector, mask and lamps.
5. **Anneal:** hearth, anvil, hammer, blank and blade, then its eight sounds.
6. **First sounds of the pack:** the vein's four, then the rattle and the fly-off of a loose head.
7. **The Leshy:** skin, glow, how it stands, its voice.
8. **Trellis:** soil, rocks, grass, tool, seed, the seven small icons, the 15 sounds. The plants once their names are settled.
9. **The nine characters' skins** before they are exported. **Cantrip** once its spells have their final names. **Knack's** sounds.
10. The rest, and everything marked "can wait".

**Not settled yet, so don't draw first:** Trellis' species, weeds and pests, and Cantrip's spells, gems and curios have stand-in names.

### How to use it

- **Replacing the file is enough** where an entry gives a path and says nothing more. The scripts that made the stand-ins never overwrite a file they didn't make.
- **Pictures** are PNG, 16x16 where nothing else is said. Bigger works too: square, with sides of 32, 64 and so on. The background may be see-through unless the entry says no.
- **Models** need their pictures under `textures/block/` or `textures/item/`. A block model with see-through parts needs the line `"render_type": "minecraft:cutout"`.
- **Marks laid over a tool** (dull edge, gold seam) are drawn solid or fully see-through, not half clear. Their models have a line `"loader": "haftandhelm:layers"` once [the seam's mend](https://github.com/acemagex/Faetouched/issues/122) is in: leave it there.
- **Sounds** are Ogg Vorbis (`.ogg`), mono, or they are heard from everywhere at once. File names in small letters.
- **"new"** = the file doesn't exist yet. **"name proposed"** = no page gives a name, so it is a suggestion.
- **"As an item"** = in the inventory, in the hand, on the ground and in the recipe viewer (search `@faetouched`).
- ***Wiring*** is what a Claude session does with that line once the file is there.

**Sounds need wiring first.** Anneal's 8 and Trellis' 15 have an entry waiting in the mod's `sounds.json`. The pack's own 18 need the first `minecraft/kubejs/assets/faetouched/sounds.json` (proposal 3). Cantrip's 8, Haft and Helm's 2 and Heddle's 1 need a little Java.

**No file name anywhere yet,** so not in the list: patron seals, factory casings, the fae glade's sounds, stave patterns, dialog screens, the 17 treehouse village pieces. Nor does any of our mods have a logo. A few flat boxes drawn in code are nowhere called stand-ins: Cantrip's cast bar, Knack's bar, Helve's words and bar, Stint's pattern editor.

### The tin vein: spikes, cutting and splitting

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/item/`

- [ ] **The steel spike as an item.** `spike.png` (16x16). Shows: in the inventory and in the hand, while spikes are set in a deep tin vein. See it: `/give @s faetouched:spike`.

**Models**, in `minecraft/kubejs/assets/faetouched/models/heddle_prop/`

- [ ] **The spike as it stands in the rock: a thin post with a square head.** `spike.json`. Shows: on a deep tin vein, from the moment a spike is set until the rock splits; also as the pale ghost before it is set. Today: 2 elements, 12 sides; parent `minecraft:block/block`; pictures `faetouched:block/steel_block`. A block-style model file, standing upright from y 0; the hammer sinks it 0.28 of a block. A picture of its own goes under textures/block/. See it: `/vein deepslate 40`, then spikes in the hand: `/give @s faetouched:spike 8`. *Wiring:* Replace the model file; put new picture names in its "textures" (lines 4 and 5). The later design says the present model serves and that a wedge with two feathers is optional.

**Sounds**, in `minecraft/kubejs/assets/faetouched/sounds/vein/`

See them all: `/vein deepslate 40`, then set the spikes, cut and hammer (survival, with a pickaxe). *Wiring:* each is named in a file of `minecraft/kubejs/data/faetouched/stint/sequence/vein/`.

- [ ] **The chisel cutting the groove.** `cut.ogg` (new, name proposed). Heard: each cut along the line between the spikes. Today `minecraft:block.deepslate.hit`. *Wiring:* Named in `tier2_plain.json:62`.
- [ ] **The groove running on by itself.** `spread.ogg` (new, name proposed). Heard: as the dark groove spreads along the line, a tick at a time. Today `minecraft:block.lantern.hit`. *Wiring:* Named in `tier2_plain.json:66`.
- [ ] **The hammer blow on a spike.** `hammer.ogg` (new, name proposed). Heard: each of the three blows on each spike. Today `minecraft:block.heavy_core.place`. *Wiring:* Named in `tier2_plain.json:85`.
- [ ] **The rock splitting.** `split.ogg` (new, name proposed). Heard: at the end of the work, as the vein breaks up block by block. Today `minecraft:item.mace.smash_ground`. *Wiring:* Named in `tier2_plain.json:117`.

**Particles**

- [ ] **The burst as a tin vein splits.** `minecraft/kubejs/assets/faetouched/heddle_effects/vein_split.json`. Shows: at each spike and block as the vein breaks up. Today: the game's own particles: 24 crumbs of the vein's block and 10 specks of pale dust. A Heddle effect file: a list of particles with count, spread and speed. A particle picture of our own would need a registered particle, so code. See it: `/vein deepslate 40`, and finish the work. *Wiring:* Edit this file for other particles, counts and colours; nothing else changes.

**Drawn by code, no file**

- [ ] (can wait) **The faint mark that shows a good place for a spike.** `suite/stint/src/main/java/dev/acemagex/stint/client/SetPropsClient.java`. Shows: on a deep tin vein while spikes are being set. Today: a flat blue square, the game's white concrete coloured in code. A square picture, whitish, since it is coloured blue and half clear in code. See it: `/vein deepslate 40`, with spikes in the hand. *Wiring:* Code: name another picture in `suite/stint/src/main/java/dev/acemagex/stint/client/SetPropsClient.java:143`. No page calls it a placeholder; it is listed because it borrows a game picture.

### Metals and ores

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/`

- [ ] **The ingots of the pack's 15 own metals.** `item/tin_ingot.png`, `item/lead_ingot.png`, `item/silver_ingot.png`, `item/nickel_ingot.png`, `item/cobalt_ingot.png`, `item/antimony_ingot.png`, `item/steel_ingot.png`, `item/bronze_ingot.png`, `item/bell_bronze_ingot.png`, `item/electrum_ingot.png`, `item/pewter_ingot.png`, `item/type_metal_ingot.png`, `item/sidhe_silver_ingot.png`, `item/argetlam_ingot.png`, `item/starfall_iron_ingot.png` (16x16 each). Shows: as an item. See it: `/give @s faetouched:tin_ingot` (the other names likewise).
- [ ] **The nuggets of the same 15 metals.** `item/tin_nugget.png`, `item/lead_nugget.png`, `item/silver_nugget.png`, `item/nickel_nugget.png`, `item/cobalt_nugget.png`, `item/antimony_nugget.png`, `item/steel_nugget.png`, `item/bronze_nugget.png`, `item/bell_bronze_nugget.png`, `item/electrum_nugget.png`, `item/pewter_nugget.png`, `item/type_metal_nugget.png`, `item/sidhe_silver_nugget.png`, `item/argetlam_nugget.png`, `item/starfall_iron_nugget.png` (16x16 each). Shows: as an item. See it: `/give @s faetouched:tin_nugget`.
- [ ] **Five pressed metal sheets.** `item/tin_sheet.png`, `item/lead_sheet.png`, `item/silver_sheet.png`, `item/bronze_sheet.png`, `item/steel_sheet.png` (16x16 each). Shows: as an item. See it: `/give @s faetouched:tin_sheet`.
- [ ] **What the ores drop: raw tin, galena, nickel, cobalt and stibnite, and cinnabar.** `item/raw_tin.png`, `item/raw_galena.png`, `item/raw_nickel.png`, `item/raw_cobalt.png`, `item/raw_stibnite.png`, `item/cinnabar.png` (16x16 each). Shows: as an item; raw tin is what every tin vein gives. See it: `/give @s faetouched:raw_tin`.
- [ ] **The steel rod.** `item/steel_rod.png` (16x16). Shows: as an item. See it: `/give @s faetouched:steel_rod`.
- [ ] **Crushed Kobold Ore, cobalt from Create's crushing wheels.** `item/crushed_raw_cobalt.png` (16x16). Shows: as an item. See it: `/give @s faetouched:crushed_raw_cobalt`.
- [ ] **Eleven metal storage blocks (steel has its own entry).** `block/tin_block.png`, `block/lead_block.png`, `block/silver_block.png`, `block/nickel_block.png`, `block/cobalt_block.png`, `block/antimony_block.png`, `block/bronze_block.png`, `block/bell_bronze_block.png`, `block/electrum_block.png`, `block/pewter_block.png`, `block/type_metal_block.png` (16x16 each). Shows: placed in the world, all six sides alike, and in the inventory. No see-through parts; it is on all six sides, so its edges must meet. See it: `/give @s faetouched:tin_block`.
- [ ] **The block of steel. The spike standing in a tin vein takes its colours from this picture too.** `block/steel_block.png` (16x16). Shows: placed in the world, in the inventory, and on every spike driven into a deep tin vein. No see-through parts; its edges must meet. See it: `/give @s faetouched:steel_block`.
- [ ] **The tin specks of the tin veins, laid over stone and over deepslate.** `block/tin_vein_overlay.png` (16x16). Shows: on every block of a tin vein underground, the pack's own mining work. See-through background needed (a pixel is either there or not); only the ore specks are drawn, the rock under them is the game's. See it: `/vein` (stone) or `/vein deepslate 40`, right above you.
- [ ] **The specks of five ores, each laid over stone and over deepslate.** `block/galena_ore_overlay.png`, `block/nickel_ore_overlay.png`, `block/cobalt_ore_overlay.png`, `block/stibnite_ore_overlay.png`, `block/cinnabar_ore_overlay.png` (16x16 each). Shows: on ore blocks underground, and in the inventory. See-through background needed (a pixel is either there or not); only the ore specks are drawn, the rock under them is the game's. See it: `/give @s faetouched:galena_ore` and faetouched:deepslate_galena_ore.
- [ ] **The rust-brown specks of bog ore, laid over the game's mud.** `block/bog_ore_overlay.png` (16x16). Shows: on bog ore in swamps and river beds. See-through background needed (a pixel is either there or not); only the ore specks are drawn, the rock under them is the game's. See it: `/give @s faetouched:bog_ore`.
- [ ] (can wait) **The specks of loose tin ore. The author gave this ore up (2026-12-20): do it last or not at all.** `block/tin_ore_overlay.png` (16x16). Shows: on loose tin ore, which still generates until it is taken out. See-through background needed (a pixel is either there or not); only the ore specks are drawn, the rock under them is the game's. See it: `/give @s faetouched:tin_ore`.

### Haft and Helm: tools of parts and the mending bench

`/haftandhelm kit` gives four tools and what mends them. `/haftandhelm wear` works on the tool in your hand: `head` on the pickaxe and the axe, `hilt` on the sword. **Mine in survival:** in creative nothing wears and nothing rattles.

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/item/`

- [ ] **The dull look of each tool's edge, laid over the tool.** `haft_pickaxe_dull.png`, `haft_axe_dull.png`, `haft_sword_dull.png` (16x16 each). Shows: on the tool, once its edge is dull. See-through everywhere but on the edge; it must fit the picture of the tool below it, pixel for pixel. See it: `/haftandhelm kit`, then `/haftandhelm wear edge 200`.
- [ ] **The gold seam in a mended haft, laid over the tool.** `haft_seam.png` (16x16). Shows: on a pickaxe or an axe whose cracked haft was filled with gold. See-through everywhere but on the haft; it must fit the haft of the pickaxe and the axe. See it: `/haftandhelm kit`, crack the haft with `/haftandhelm wear haft 210`, then mend it at the bench with gold nuggets.
- [ ] **The head alone of the pickaxe and of the axe.** `haft_pickaxe_head.png`, `haft_axe_head.png` (16x16 each). Shows: only as it flies off the haft and lies on the ground; nobody can hold it. See it: `/haftandhelm kit`, then `/haftandhelm wear head 199` and mine a few blocks in survival.
- [ ] **The whetstone and the rag that mend a tool.** `haft_whetstone.png`, `haft_rag.png` (16x16 each). Shows: in the inventory and in the hand while mending. See it: `/haftandhelm kit`.

**Models**, in `minecraft/kubejs/assets/faetouched/models/`

- [ ] **The pickaxe of parts: sound, dull, seamed, and dull and seamed.** `item/haft_pickaxe.json`, `item/haft_pickaxe_dull.json`, `item/haft_pickaxe_seam.json`, `item/haft_pickaxe_dull_seam.json`. Shows: in the hand and in the inventory. Today: flat item pictures; the tool itself is `minecraft:item/iron_pickaxe`. A new picture goes to minecraft/kubejs/assets/faetouched/textures/item/haft_pickaxe.png, 16x16, see-through background; the overlays (dull, seam) must be drawn to fit it. See it: `/haftandhelm kit`. *Wiring:* Name the new picture as "layer0" in each of these files, in place of minecraft:item/iron_pickaxe.
- [ ] **The axe of parts: the same four looks.** `item/haft_axe.json`, `item/haft_axe_dull.json`, `item/haft_axe_seam.json`, `item/haft_axe_dull_seam.json`. Shows: in the hand and in the inventory. Today: flat item pictures; the tool itself is `minecraft:item/iron_axe`. A new picture goes to minecraft/kubejs/assets/faetouched/textures/item/haft_axe.png, 16x16, see-through background; the overlays (dull, seam) must be drawn to fit it. See it: `/haftandhelm kit`. *Wiring:* Name the new picture as "layer0" in each of these files, in place of minecraft:item/iron_axe.
- [ ] **The sword of parts: sound and dull.** `item/haft_sword.json`, `item/haft_sword_dull.json`. Shows: in the hand and in the inventory. Today: flat item pictures; the tool itself is `minecraft:item/iron_sword`. A new picture goes to minecraft/kubejs/assets/faetouched/textures/item/haft_sword.png, 16x16, see-through background; the overlays (dull) must be drawn to fit it. See it: `/haftandhelm kit`. *Wiring:* Name the new picture as "layer0" in each of these files, in place of minecraft:item/iron_sword.
- [ ] **The bare haft, once the head is off.** `item/haft_no_head.json`. Shows: in the hand, after the head flew off. Today: no shape of its own; parent `minecraft:item/handheld`; pictures `minecraft:item/stick`. A new picture goes to minecraft/kubejs/assets/faetouched/textures/item/haft_no_head.png, 16x16, see-through background; it should fit the haft of both tools. See it: `/haftandhelm kit`, then `/haftandhelm wear head 199` and mine a few blocks in survival. *Wiring:* Name the new picture in `minecraft/kubejs/assets/faetouched/models/item/haft_no_head.json:4`.
- [ ] **The mending bench.** `block/haft_mending_bench.json`. Shows: placed in the world, with the tool lying on it, and in the inventory. Today: no shape of its own; parent `minecraft:block/smithing_table` (the game's smithing table). A full block model with its pictures under textures/block/. A tool is drawn lying on its top, so the top should be flat at 16 pixels. See it: `/haftandhelm kit`, or `/give @s faetouched:haft_mending_bench`. *Wiring:* Replace the file; the item uses the same model.

**Sounds**, in `minecraft/kubejs/assets/faetouched/sounds/haft/`

*Wiring:* each is named in a file of `minecraft/kubejs/data/faetouched/haftandhelm/`.

- [ ] **Knocking a lost head back on.** `refit.ogg` (new, name proposed). Heard: while holding right-click with the bare haft and its head. Today `minecraft:block.wood.hit`. See it: `/haftandhelm kit`, lose the head, pick it up and hold right-click. *Wiring:* Named in `mend/refit.json:12`.
- [ ] **Tapping a wedge into a loose head or hilt.** `wedge.ogg` (new, name proposed). Heard: at the mending bench, with sticks. Today `minecraft:block.wood.hit`. See it: `/haftandhelm kit`, then `/haftandhelm wear head 130` and use a stick at the bench. *Wiring:* Named in `mend/wedge.json:14`.
- [ ] **Regrinding an edge until it is keen.** `regrind.ogg` (new, name proposed). Heard: at the mending bench, with the whetstone. Today `minecraft:block.grindstone.use`. See it: `/haftandhelm kit`, then `/haftandhelm wear edge 200` and use the whetstone at the bench. *Wiring:* Named in `mend/regrind.json:11`.
- [ ] **Whetting an edge in the hand.** `whet.ogg` (new, name proposed). Heard: Anywhere, with the whetstone in the other hand. Today `minecraft:block.grindstone.use`. See it: `/haftandhelm kit`, then `/haftandhelm wear edge 200` and hold right-click with the whetstone. *Wiring:* Named in `mend/whet.json:10`.
- [ ] **Filling a cracked haft with gold.** `seam.ogg` (new, name proposed). Heard: at the mending bench, with gold nuggets. Today `minecraft:block.copper.hit`. See it: `/haftandhelm kit`, then `/haftandhelm wear haft 210` and use gold nuggets at the bench. *Wiring:* Named in `mend/seam.json:15`.
- [ ] **Wiping a tool down.** `wipe.ogg` (new, name proposed). Heard: Anywhere, with the rag in the other hand. Today `minecraft:item.brush.brushing.generic`. See it: `/haftandhelm kit`, then `/haftandhelm wear finish 60` and hold right-click with the rag. *Wiring:* Named in `mend/wipe.json:10`.
- [ ] **A loose head or hilt rattling.** `rattle.ogg` (new, name proposed). Heard: with every use of a loose tool, the warning before the head flies off. Today `minecraft:block.chain.step`. See it: `/haftandhelm kit`, then `/haftandhelm wear head 130` and mine in survival. *Wiring:* Named in `part/axe_head.json:16`, `part/pickaxe_head.json:16`, `part/hilt.json:17`.
- [ ] **A head or hilt coming loose.** `loosen.ogg` (new, name proposed). Heard: Once, at the moment it does. Today `minecraft:block.chain.place`. See it: `/haftandhelm kit`, then `/haftandhelm wear head 119` and mine a few blocks in survival. *Wiring:* Named in `part/axe_head.json:21`, `part/pickaxe_head.json:21`, `part/hilt.json:18`.
- [ ] **The head flying off.** `fly_off.ogg` (new, name proposed). Heard: Once, as it leaves the haft. Today `minecraft:block.chain.break`. See it: `/haftandhelm kit`, then `/haftandhelm wear head 199` and mine a few blocks in survival. *Wiring:* Named in `part/axe_head.json:35`, `part/pickaxe_head.json:35`.
- [ ] **The haft cracking.** `crack.ogg` (new, name proposed). Heard: Once, at the moment it does. Today `minecraft:block.wood.break`. See it: `/haftandhelm kit`, then `/haftandhelm wear haft 199` and mine a few blocks in survival. *Wiring:* Named in `part/haft.json:18`.

**Sounds**, in `suite/haftandhelm/src/main/resources/assets/haftandhelm/sounds/`

- [ ] (can wait) **Laying a tool on the bench.** `bench_lay.ogg` (new, name proposed). Heard: at the mending bench. Today `minecraft:block.wood.place`. See it: `/haftandhelm kit`, and right-click the placed bench. *Wiring:* Code: `suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/mend/BenchWork.java:116` names the game's sound; the mod has no sounds.json and no sound of its own yet.
- [ ] (can wait) **Taking it off again.** `bench_take.ogg` (new, name proposed). Heard: at the mending bench. Today `minecraft:entity.item.pickup`. See it: `/haftandhelm kit`, and right-click the placed bench. *Wiring:* Code: `suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/mend/BenchWork.java:131` names the game's sound; the mod has no sounds.json and no sound of its own yet.

**Particles**

- [ ] (can wait) **The sparks as a lost head is picked up and fits again.** `suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/wear/FlyingHead.java`. Shows: at the head on the ground; at the bench while mending. Today: the game's crit sparks as a head is caught; crumbs of the mending thing at the bench. A particle the game has, or a registered one of our own (code). See it: `/haftandhelm kit`, lose a head and walk over it. *Wiring:* Code: `suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/wear/FlyingHead.java:91` and `suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/mend/BenchWork.java:174`.

### Gases and their gear

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/`

- [ ] **The puff every gas cloud is made of, one picture for all of them.** `block/gas.png` (16x16). Shows: on every cloud in the world: steam, firedamp, chlorine, bog miasma and the rest. Whitish, since every gas colours it; half clear all over, with no fully clear pixels, because it covers every side of a cloud; its edges must meet. See it: `/gas 8 steam`, `/gas 4 firedamp`.
- [ ] **The four plain sides of the gas vent.** `block/gas_vent.png` (16x16). Shows: on the placed gas vent and in the inventory; its two shaft sides use Create's pictures. See-through holes allowed (cutout). See it: `/give @s faetouched:gas_vent`.
- [ ] **The gas collector.** `block/gas_collector.png` (16x16). Shows: on the placed block, all six sides alike, and in the inventory. No see-through parts; on all six sides. See it: `/give @s faetouched:gas_collector`.
- [ ] **The Beaked Mask that keeps miasma and chlorine out.** `item/beaked_mask.png` (16x16). Shows: in the inventory and in the head slot of the Curios screen; nothing is drawn on the wearer's face. See it: `/give @s faetouched:beaked_mask`.
- [ ] **The Sapper's Safety Lamp, and the same lamp burning blue in firedamp.** `item/safety_lamp.png`, `item/safety_lamp_blue.png` (16x16 each). Shows: in the hand; the blue one takes its place while the holder stands in firedamp. See it: `/give @s faetouched:safety_lamp`, then `/gas 4 firedamp`.
- [ ] **The gas filter, blank and imprinted with a gas.** `item/gas_filter.png`, `item/gas_filter_imprinted.png` (16x16 each). Shows: as an item. See it: `/give @s faetouched:gas_filter`, then right-click a cloud with it.

**Models**, in `minecraft/kubejs/assets/faetouched/models/block/`

- [ ] (can wait) **The shape of the gas vent. It borrows Create's andesite funnel frame and gearbox for its two shaft sides.** `gas_vent_kinetic.json`. Shows: on the placed gas vent. Today: 3 elements, 16 sides; parent block/block; pictures `faetouched:block/gas_vent`, `create:block/funnel/andesite_funnel_frame`, `create:block/gearbox`. A block model; the front and back need room for a turning shaft in the middle. See it: `/give @s faetouched:gas_vent`. *Wiring:* Replace the file, or only the picture names in it (`minecraft/kubejs/assets/faetouched/models/block/gas_vent_kinetic.json:6` and 7). No page calls the borrowed frame a placeholder.
- [ ] (can wait) **The five liquids gases settle into, lying on the ground in thin layers.** `<name>_<1 to 8>.json`, 40 files; the names: `condensate_layer_down`, `moonwater_condensate_layer_down`, `vitriol_condensate_layer_down`, `quicksilver_condensate_layer_down`, `vermilion_condensate_layer_down`. Shows: on the ground under a cloud that has condensed. Today: 1 element each; pictures `minecraft:block/water_still`, `kubejs:block/thin_fluid_still` and `kubejs:block/thick_fluid_still`, coloured by script. Eight heights, 2 pixels apart, one flat box each. A picture of its own may be animated. See it: `/gas 8 condensate`, `/gas 4 moonwater_condensate`. *Wiring:* Change the picture named in each file's "textures". The script says on purpose that these need no art.

**Particles**

- [ ] (can wait) **The specks when two gases or a gas and a block react, and the smoke of a guttering lamp.** `minecraft/kubejs/startup_scripts/faetouched_gases.js`. Shows: where the reaction happens; round the lamp's holder in carbon dioxide. Today: the game's smoke, white ash and flame. A particle the game or an installed mod already has; a picture of our own needs a registered particle, so code. See it: `/gas 4 carbon_dioxide` with the safety lamp in the hand. *Wiring:* Name another particle in `minecraft/kubejs/startup_scripts/faetouched_gases.js:256`, 312, 329, 339, 350 (white ash), 324 (flame), and `minecraft/kubejs/server_scripts/faetouched_gases.js:2922` (the lamp).

### Lode: the dowsing rod

**Pictures**, in `suite/lode/src/main/resources/assets/lode/textures/item/`

- [ ] **The dowsing rod as an item.** `dowsing_rod.png` (16x16). Shows: in the inventory, on the ground and in other players' hands. See it: `/lode rod faetouched:tin` (gives a rod that points to tin), or craft it: 2 sticks and 1 tin ingot.
- [ ] **The skin of the two rods held in the fists.** `dowsing_rod_held.png` (16x16). Shows: in first person, one rod in each hand, turning toward the ore. The held model reads it by place: the upright handle from the left column, the long arm from the strip beside it. See it: `/lode rod faetouched:tin` (gives a rod that points to tin), or craft it: 2 sticks and 1 tin ingot. *Wiring:* Replace the file; if the shape changes, change the places in dowsing_rod_held.json too.

**Models**, in `suite/lode/src/main/resources/assets/lode/models/item/`

- [ ] **The shape of the rod in the fist: an L of two thin bars.** `dowsing_rod_held.json`. Shows: in first person, one in each hand. Today: 2 elements, 12 sides; pictures `lode:item/dowsing_rod_held`. The handle must stand at the middle (x 8, z 8), and the long arm point along -z: the code turns the rod about its handle. About 16.5 pixels long today. See it: `/lode rod faetouched:tin` (gives a rod that points to tin), or craft it: 2 sticks and 1 tin ingot.
- [ ] (can wait) **The rod's item model, a flat picture today.** `dowsing_rod.json`. Shows: in the inventory, on the ground and in other players' hands. Today: no shape of its own; parent `minecraft:item/generated`; pictures `lode:item/dowsing_rod`. Any item model. See it: `/lode rod faetouched:tin` (gives a rod that points to tin), or craft it: 2 sticks and 1 tin ingot. *Wiring:* Needed only if the rod should be more than a flat picture there; else the picture above is enough.

### Anneal: hearth and anvil

**Models**, in `suite/anneal/src/main/resources/assets/anneal/models/`

- [ ] **The forge hearth, today the game's lit blast furnace.** `block/forge_hearth.json`. Shows: placed in the world with a piece heating on it; also its item. Today: no shape of its own; parent `minecraft:block/blast_furnace_on`. A block model; the piece in the fire is drawn floating just over the top (16 pixels), and flames rise there. It has a front, turned toward whoever placed it. See it: `/anneal setup`. *Wiring:* A new picture goes to `suite/anneal/src/main/resources/assets/anneal/textures/block/forge_hearth.png`. The item points at the same model.
- [ ] **The smith's anvil, today the game's anvil.** `block/smiths_anvil.json`. Shows: placed in the world with the hot piece on it; also its item. Today: no shape of its own; parent `minecraft:block/anvil`. A block model with a flat face at 16 pixels high, where the hot piece lies. The outline is written in code and has today's anvil shape. See it: `/anneal setup`. *Wiring:* A new picture goes to `suite/anneal/src/main/resources/assets/anneal/textures/block/smiths_anvil.png`. A new shape also needs the outline changed in code: `suite/anneal/src/main/java/dev/acemagex/anneal/station/SmithsAnvilBlock.java:25` and 26.
- [ ] **The smith's hammer, today the picture of an iron axe.** `item/smiths_hammer.json`. Shows: in the hand at the anvil. Today: no shape of its own; parent `minecraft:item/handheld`; pictures `minecraft:item/iron_axe`. See it: `/anneal setup`, or `/give @s anneal:smiths_hammer`. *Wiring:* A new picture goes to `suite/anneal/src/main/resources/assets/anneal/textures/item/smiths_hammer.png`. Name it as "layer0".
- [ ] **The blade blank, and the same piece glowing hot. Today the picture of an iron ingot.** `item/blade_blank.json`. Shows: in the inventory, in the hand, on the hearth and on the anvil, in every heat colour. Today: no shape of its own; parent `minecraft:item/generated`; pictures `minecraft:item/iron_ingot`. Keep it pale: the glow of the heat is laid over it. See it: `/anneal setup`, or `/anneal piece anneal:plain_blade 1080`. *Wiring:* A new picture goes to `suite/anneal/src/main/resources/assets/anneal/textures/item/blade_blank.png`. Name it as "layer0".
- [ ] **The finished plain blade, today the picture of an iron sword.** `item/plain_blade.json`. Shows: in the inventory, once the smithing is done. Today: no shape of its own; parent `minecraft:item/handheld`; pictures `minecraft:item/iron_sword`. See it: `/give @s anneal:plain_blade`. *Wiring:* A new picture goes to `suite/anneal/src/main/resources/assets/anneal/textures/item/plain_blade.png`. Name it as "layer0".

**Sounds**, in `suite/anneal/src/main/resources/assets/anneal/sounds/`

- [ ] **A good blow on hot metal.** `strike_hot.ogg` (new). Heard: every blow at the anvil, higher the hotter the piece. Today `minecraft:block.anvil.land`, played at pitch 1.2. See it: `/anneal setup`. *Wiring:* Entry `strike_hot`, line 2: `anneal:strike_hot`.
- [ ] **A blow on metal that is too cold, which cracks it.** `strike_cold.ogg` (new). Heard: at the anvil. Today `minecraft:block.netherite_block.hit`, played at pitch 0.7. See it: `/anneal setup`; strike after the glow has gone. *Wiring:* Entry `strike_cold`, line 12: `anneal:strike_cold`.
- [ ] **The piece is burning.** `sparks.ogg` (new). Heard: at the hearth or in the hand, when it is far too hot. Today `minecraft:block.fire.ambient`, played at pitch 1.6. See it: `/anneal piece anneal:plain_blade 1400`. *Wiring:* Entry `sparks`, line 22: `anneal:sparks`.
- [ ] **A pull of the bellows.** `bellows.ogg` (new). Heard: at the hearth, with an empty hand. Today `minecraft:block.grindstone.use`, played at pitch 0.6. See it: `/anneal setup`. *Wiring:* Entry `bellows`, line 32: `anneal:bellows`.
- [ ] **The glow turns to its next colour.** `colour.ogg` (new). Heard: at the hearth, on the anvil and in the hand; it tells the smith the heat without looking. Today `minecraft:block.note_block.chime`. One clean note: the code plays it from half to double speed, higher as the piece gets hotter. See it: `/anneal setup`. *Wiring:* Entry `colour`, line 42: `anneal:colour`.
- [ ] **The piece is lost: burnt or broken.** `ruined.ogg` (new). Heard: at the hearth and the anvil. Today `minecraft:block.anvil.destroy`. See it: `/anneal setup`; leave a piece in the fire. *Wiring:* Entry `ruined`, line 51: `anneal:ruined`.
- [ ] **A piece is laid down.** `laid.ogg` (new). Heard: on the hearth and on the anvil. Today `minecraft:block.chain.place`. See it: `/anneal setup`. *Wiring:* Entry `laid`, line 60: `anneal:laid`.
- [ ] **The last blow, and the blade is done.** `finished.ogg` (new). Heard: at the anvil. Today `minecraft:block.anvil.use`, played at pitch 1.2. See it: `/anneal setup`. *Wiring:* Entry `finished`, line 69: `anneal:finished`.

**Particles**

- [ ] (can wait) **Sparks from a hot blow, chips from a cold one, smoke from a lost piece, and the hearth's fire.** `suite/anneal/src/main/java/dev/acemagex/anneal/strike/StrikeStep.java`. Shows: at the anvil, the hearth and a burning piece in the hand. Today: the game's lava drops, crit sparks, smoke and flame. Particles the game has, or registered ones of our own (code). See it: `/anneal setup`. *Wiring:* Code: `suite/anneal/src/main/java/dev/acemagex/anneal/strike/StrikeStep.java:162`, 175, 185; `suite/anneal/src/main/java/dev/acemagex/anneal/station/Cues.java:36`, 41; `suite/anneal/src/main/java/dev/acemagex/anneal/station/HearthBlock.java:54` to 73.

### The Leshy

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/entity/`

- [ ] **The Leshy's skin: bark, moss, antlers, claws.** `leshy.png` (256x256). Shows: on the Leshy, five blocks tall, the pack's first creature of its own. Today: 256x256, a placeholder. 256x256, laid out for the model's boxes (art/blockbench/mobs/leshy_v2.bbmodel): paint over it in place. See-through parts allowed. See it: `/leshy spawn`, then `/leshy stay`. *Wiring:* Replace the file, then run `node tools/mob-export.js leshy`, which mixes the glow into leshy_glow.png.
- [ ] **What glows on the Leshy, such as its eyes.** `leshy_glowmask.png` (256x256). Shows: on the Leshy, best seen at night. Today: 256x256, a placeholder. 256x256, same layout as leshy.png; paint only what glows, half-clear pixels for a soft glow. Never paint leshy_glow.png beside it: the export mixes that one. See it: `/leshy spawn`, then `/leshy stay`; `/time set midnight`. *Wiring:* Replace the file, then run `node tools/mob-export.js leshy`, which mixes the glow into leshy_glow.png.

**Movements**

- [ ] **How the Leshy stands and breathes.** `art/blockbench/mobs/leshy_idle.placeholder.animation.json`. Shows: whenever it stands still. Today: one 5-second loop written by hand as a placeholder. Loops. Must key all 28 bones that walk, jog and sprint move, even at rest; the top bone "leshy" gets no keys. tools/test-mob-export.js checks both. See it: `/leshy spawn`, then `/leshy stay`. *Wiring:* Replace the file (or name another in `art/blockbench/mobs/leshy.mob.json:106`), then run `node tools/mob-export.js leshy`.
- [ ] (can wait) **Climbing a ledge two and three blocks high.** `art/blockbench/mobs/leshy_v2_climb_2.glb`, `art/blockbench/mobs/leshy_v2_climb_3.glb`. Shows: nowhere yet: nothing plays them. Today: clips made by a Claude session; no command shows them and the author has not seen them. Hands on the ledge at fixed ticks (prototypes/leshy-moves/states.md). See it: Not possible in the game yet; open the .casc scenes beside them. *Wiring:* The author's eye first; redraw only if they do not pass.

**Sounds**

- [ ] **The Leshy's voice and steps: steps, breath, warning, gore, grab, throw, hurt, death.** `minecraft/kubejs/startup_scripts/faetouched_leshy.js`. Heard: round the Leshy. Today none of its own: no sound is set, so only the game's general hurt and death sounds can be heard. Not designed yet: the page leaves the Leshy's sounds to the author. See it: `/leshy spawn`, then `/leshy stay`. *Wiring:* Needs a design first; then .ogg files, sounds.json entries and lines in this script.

### Trellis: the garden

#### A test garden

There is no begin screen yet, so a garden is begun by hand:

1. In Prism, choose the instance, then Edit, Settings, Java. Add `-Dtrellis.test=true` to the JVM arguments, and start the game.
2. Take the four seeds: `/trellis test seeds "faetouched:dewcap" 1`, and the same with `glimmerbean`, `hushmoss` and `thimbleroot`. A seed from `/give` has no species and doesn't count.
3. Stand on flat, open grass and type `/trellis test garden ~1 ~-1 ~1 ~10 ~-1 ~10 faetouched:dewcap faetouched:glimmerbean faetouched:hushmoss faetouched:thimbleroot`. It begins right beside you, 10 blocks by 10, and takes the seeds.

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/entity/trellis/pest/`

- [ ] **The grubling, a burrowing pest (hard).** `grubling.png` (new). Shows: in a garden, on its way to the plants. Today the game's silverfish, coloured by code. 64x32, laid out like the game's textures/entity/silverfish.png; see-through parts allowed. No shape of its own is possible yet. See it: standing in [a test garden](#a-test-garden), `/trellis test pest ~ ~ ~ "faetouched:grubling"`.
- [ ] **The mothling, a flying pest (medium).** `mothling.png` (new). Shows: in a garden, on its way to the plants. Today the game's endermite, coloured by code. 64x32, laid out like the game's textures/entity/endermite.png; see-through parts allowed. No shape of its own is possible yet. See it: standing in [a test garden](#a-test-garden), `/trellis test pest ~ ~ ~ "faetouched:mothling"`.
- [ ] **The nibbler, a walking pest (easy).** `nibbler.png` (new). Shows: in a garden, on its way to the plants. Today the game's silverfish, coloured by code. 64x32, laid out like the game's textures/entity/silverfish.png; see-through parts allowed. No shape of its own is possible yet. See it: standing in [a test garden](#a-test-garden), `/trellis test pest ~ ~ ~ "faetouched:nibbler"`.
- [ ] **The swarmlet, a walking pest (medium).** `swarmlet.png` (new). Shows: in a garden, on its way to the plants. Today the game's silverfish, coloured by code. 64x32, laid out like the game's textures/entity/silverfish.png; see-through parts allowed. No shape of its own is possible yet. See it: standing in [a test garden](#a-test-garden), `/trellis test pest ~ ~ ~ "faetouched:swarmlet"`.

**Pictures**, in `suite/trellis/src/main/resources/assets/trellis/textures/gui/sprites/garden/`

9x9 pixels, see-through background; must be told apart at that size. See them all: [a test garden](#a-test-garden).

- [ ] **The garden's tier, in the row by the crosshair.** `tier.png` (new). Shows: beside the crosshair while a garden runs. Today the game's flower pot drawn small.
- [ ] **Mana, in the row by the crosshair.** `mana.png` (new). Shows: beside the crosshair while a garden runs. Today the game's lapis lazuli drawn small.
- [ ] **Defence, in the row by the crosshair.** `defence.png` (new). Shows: beside the crosshair while a garden runs. Today the game's shield drawn small.
- [ ] **The tool as a mattock, in the row by the crosshair.** `mode/mattock.png` (new). Shows: beside the crosshair while a garden runs. Today the game's iron pickaxe drawn small.
- [ ] **The tool as a watering can, in the row by the crosshair.** `mode/watering_can.png` (new). Shows: beside the crosshair while a garden runs. Today the game's water bucket drawn small.
- [ ] **The tool as a scythe, in the row by the crosshair.** `mode/scythe.png` (new). Shows: beside the crosshair while a garden runs. Today the game's iron hoe drawn small.
- [ ] **The tool as a trowel, in the row by the crosshair.** `mode/trowel.png` (new). Shows: beside the crosshair while a garden runs. Today the game's iron shovel drawn small.

**Models**, in `suite/trellis/src/main/resources/assets/trellis/models/`

- [ ] **Garden soil: untilled, tilled, and the edge of the plot.** `block/soil.json`, `block/soil_tilled.json`, `block/soil_edge.json`. Shows: the ground of every garden. Today: soil: no shape of its own; parent `minecraft:block/cube_bottom_top`; pictures `minecraft:block/coarse_dirt`, `minecraft:block/dirt`; soil_tilled: no shape of its own; parent `minecraft:block/cube_bottom_top`; pictures `minecraft:block/farmland_moist`, `minecraft:block/dirt`; soil_edge: no shape of its own; parent `minecraft:block/cube_bottom_top`; pictures `minecraft:block/dirt_path_top`, `minecraft:block/dirt`. A full block. See it: `/setblock ~ ~-1 ~2 trellis:soil[tilled=true]` (or [edge=true]).
- [ ] **The fairy ring: small mushrooms round a soil tile.** `block/soil_ring.json`. Shows: on a tile where a fairy ring has grown. Today: 16 elements, 96 sides; pictures `minecraft:block/mushroom_stem`, `minecraft:block/red_mushroom_block`. Laid over the soil block. 96 sides today, the most of any tile: fewer is better. See it: `/setblock ~ ~-1 ~2 trellis:soil[ring=true]`.
- [ ] **Rocks in the garden: small, medium and large.** `block/rock_1.json`, `block/rock_2.json`, `block/rock_3.json`. Shows: on a tile, until the mattock has cracked them away. Today: rock_1: 2 elements, 12 sides; pictures `minecraft:block/cobblestone`; rock_2: 2 elements, 12 sides; pictures `minecraft:block/andesite`, `minecraft:block/cobblestone`; rock_3: 2 elements, 12 sides; pictures `minecraft:block/stone`, `minecraft:block/cobblestone`. See it: `/setblock ~ ~ ~2 trellis:rock[size=3]`.
- [ ] **Wild grass: short and tall.** `block/grass_short.json`, `block/grass_tall.json`. Shows: on a tile, until the scythe has cut it. Today: grass_short: 2 elements, 4 sides; pictures `minecraft:block/short_grass`; grass_tall: 4 elements, 8 sides; pictures `minecraft:block/tall_grass_bottom`. See it: `/setblock ~ ~ ~2 trellis:grass[tall=true]`.
- [ ] **Three things that stand in the way and stay: a log, a mossy stone and a root.** `block/obstacle_0.json`, `block/obstacle_1.json`, `block/obstacle_2.json`. Shows: on tiles the player has to plant around. Today: obstacle_0: 3 elements, 18 sides; pictures `minecraft:block/oak_log`, `minecraft:block/oak_log_top`; obstacle_1: 2 elements, 12 sides; pictures `minecraft:block/deepslate`, `minecraft:block/moss_block`; obstacle_2: 5 elements, 30 sides; pictures `minecraft:block/jungle_log`. See it: `/setblock ~ ~ ~2 trellis:obstacle[variant=1]`.
- [ ] **Four marks on a plant: enchanted, defended, pollinating, magical.** `trellis/mark/enchanted.json`, `trellis/mark/defended.json`, `trellis/mark/pollinating.json`, `trellis/mark/magical.json`. Shows: on top of a plant's own model, one or more at once. Today: enchanted: 4 elements, 24 sides; pictures `minecraft:block/amethyst_block`; defended: 4 elements, 24 sides; pictures `minecraft:block/gold_block`; pollinating: 5 elements, 30 sides; pictures `minecraft:block/honeycomb_block`; magical: 4 elements, 24 sides; pictures `minecraft:block/purpur_block`. Must read clearly over any plant, and two at once must not hide each other. 24 to 30 sides today. See it: [a test garden](#a-test-garden).
- [ ] **The gardening tool, one look for all six of its modes (mattock, can, scythe, brush, fist, trowel).** `item/gardening_tool.json`. Shows: in the hand while gardening. Today: no shape of its own; parent `minecraft:item/handheld`; pictures `minecraft:item/wooden_hoe`. Any item model. A look for each mode is not possible yet. See it: `/give @s trellis:gardening_tool`.
- [ ] **The seed, one look for all species.** `item/seed.json`. Shows: in the inventory and in the hand. Today: no shape of its own; parent `minecraft:item/generated`; pictures `minecraft:item/wheat_seeds`. Any item model. A look for each species is not possible yet. See it: `/give @s trellis:seed`.
- [ ] **The rock and the obstacle as items.** `item/rock.json`, `item/obstacle.json`. Shows: in the inventory (creative). Today: rock: no shape of its own; parent `trellis:block/rock_2`; obstacle: no shape of its own; parent `trellis:block/obstacle_0`. They point at rock_2 and obstacle_0, so they follow those; no work of their own unless wanted. See it: `/give @s trellis:rock`.
- [ ] (can wait) **The ten stand-in plants every species uses until it has models of its own.** `trellis/plant/placeholder/stage_0.json`, `trellis/plant/placeholder/stage_1.json`, `trellis/plant/placeholder/bell_2.json`, `trellis/plant/placeholder/bell_3.json`, `trellis/plant/placeholder/buds_2.json`, `trellis/plant/placeholder/buds_3.json`, `trellis/plant/placeholder/cap_2.json`, `trellis/plant/placeholder/cap_3.json`, `trellis/plant/placeholder/spike_2.json`, `trellis/plant/placeholder/spike_3.json`. Shows: on the tiles of a garden. Today: stage_0: 2 elements, 4 sides; pictures `minecraft:block/melon_stem`; stage_1: 2 elements, 4 sides; pictures `minecraft:block/fern`; bell_2: 3 elements, 10 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; bell_3: 4 elements, 16 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; buds_2: 4 elements, 16 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; buds_3: 6 elements, 28 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; cap_2: 3 elements, 10 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; cap_3: 4 elements, 16 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; spike_2: 3 elements, 10 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`; spike_3: 4 elements, 16 sides; pictures `minecraft:block/fern`, `minecraft:block/white_concrete`. White parts are coloured by code for each species. See it: [a test garden](#a-test-garden). *Wiring:* They are needed no more once every species has its own models, so draw those instead.
- [ ] (can wait) **The stand-in weeds, by the hits they still want.** `trellis/weed/placeholder/health_1.json`, `trellis/weed/placeholder/health_2.json`, `trellis/weed/placeholder/health_3.json`, `trellis/weed/placeholder/health_4.json`. Shows: on tiles a weed has taken. Today: health_1: 3 elements, 14 sides; pictures `minecraft:block/vine`, `minecraft:block/white_concrete`; health_2: 5 elements, 26 sides; pictures `minecraft:block/vine`, `minecraft:block/white_concrete`; health_3: 7 elements, 38 sides; pictures `minecraft:block/vine`, `minecraft:block/white_concrete`; health_4: 9 elements, 50 sides; pictures `minecraft:block/vine`, `minecraft:block/white_concrete`. White parts are coloured by code for each weed. See it: [a test garden](#a-test-garden). *Wiring:* They are needed no more once every weed has its own models.

**Models**, in `minecraft/kubejs/assets/faetouched/models/trellis/`

See them all: [a test garden](#a-test-garden).

- [ ] **The 25 garden plants, four growth stages each.** `plant/<name>_<0 to 3>.json`, 100 files; the names: `ashblossom`, `aurorabell`, `bramblethorn`, `brindlewort`, `brinebell`, `dewcap`, `duskclover`, `emberpod`, `faerune`, `fernwhistle`, `ghostcap`, `glimmerbean`, `gloamcrown`, `hushmoss`, `moonbell`, `nightbriar`, `owlclover`, `palewick`, `saltreed`, `starglass`, `suncurl`, `sunthistle`, `thimbleroot`, `thornlace`, `wyrdrose` (new). Shows: on the tiles of a garden, the thing the player looks at most there. Today none of the 100 exists: all 25 species share ten stand-in plants (four head shapes in many colours). Four stages for each species, 0 sprout to 3 fully grown. At most about 28 sides each. Pictures of the pack go to minecraft/kubejs/assets/faetouched/textures/block/. *Wiring:* Put the files there; the garden takes them by name. The species are a placeholder roster: settle the names before drawing.
- [ ] **The 3 weeds: creepvine (1 hit), strangleroot (3 hits), thornrush (2 hits).** `weed/creepvine_1.json`, `weed/strangleroot_1.json`, `weed/strangleroot_2.json`, `weed/strangleroot_3.json`, `weed/thornrush_1.json`, `weed/thornrush_2.json` (new). Shows: on tiles a weed has taken. Today none exists: every weed is one coloured vine mat with thorns, more of them the more hits it wants. One for each hit the weed still wants, or a single <name>.json for all. At most about 50 sides. *Wiring:* Put the files there; the garden takes them by name.
- [ ] (can wait) **A dry look for each species.** `plant/<name>_dry.json`, 25 files; the names: `ashblossom`, `aurorabell`, `bramblethorn`, `brindlewort`, `brinebell`, `dewcap`, `duskclover`, `emberpod`, `faerune`, `fernwhistle`, `ghostcap`, `glimmerbean`, `gloamcrown`, `hushmoss`, `moonbell`, `nightbriar`, `owlclover`, `palewick`, `saltreed`, `starglass`, `suncurl`, `sunthistle`, `thimbleroot`, `thornlace`, `wyrdrose` (new). Shows: on a plant that wants water. Today none exists: a dry plant is its own stage browned and drooping, by code. One for each species, for all its stages. *Wiring:* Put the files there; each works by itself, but only for a species whose stage models exist.

**Sounds**, in `suite/trellis/src/main/resources/assets/trellis/sounds/`

Up to four are heard in one tick, so keep it short and soft. See them all: [a test garden](#a-test-garden).

- [ ] **Soil is tilled.** `tile/tilled.ogg` (new). Heard: with the mattock on bare soil, in a garden. Today `minecraft:item.hoe.till`. *Wiring:* Entry `tile.tilled`, line 92: `trellis:tile/tilled`.
- [ ] **A rock is cracked smaller.** `tile/cracked.ogg` (new). Heard: with the mattock on a rock, in a garden. Today `minecraft:block.stone.break`. *Wiring:* Entry `tile.cracked`, line 29: `trellis:tile/cracked`.
- [ ] **Grass or a last rock is gone.** `tile/cleared.ogg` (new). Heard: with the scythe or the mattock, in a garden. Today `minecraft:block.grass.break`. *Wiring:* Entry `tile.cleared`, line 20: `trellis:tile/cleared`.
- [ ] **A weed comes up.** `tile/weed_rose.ogg` (new). Heard: by itself, on any tile: a warning, in a garden. Today `minecraft:block.sweet_berry_bush.place`. *Wiring:* Entry `tile.weed_rose`, line 119: `trellis:tile/weed_rose`.
- [ ] **A weed is hit.** `tile/weed_hit.ogg` (new). Heard: with the scythe on a weed, in a garden. Today `minecraft:block.vine.break`. *Wiring:* Entry `tile.weed_hit`, line 110: `trellis:tile/weed_hit`.
- [ ] **A fairy ring grows.** `tile/ring.ogg` (new). Heard: by itself, on a tile, in a garden. Today `minecraft:block.fungus.place`. *Wiring:* Entry `tile.ring`, line 83: `trellis:tile/ring`.
- [ ] **A seed is planted.** `tile/planted.ogg` (new). Heard: with a seed on tilled soil, in a garden. Today `minecraft:item.crop.plant`. *Wiring:* Entry `tile.planted`, line 65: `trellis:tile/planted`.
- [ ] **A plant is harvested.** `tile/harvested.ogg` (new). Heard: with a right-click of the fist on a grown plant, in a garden. Today `minecraft:block.sweet_berry_bush.pick_berries`. *Wiring:* Entry `tile.harvested`, line 56: `trellis:tile/harvested`.
- [ ] **A dry plant is watered.** `tile/watered.ogg` (new). Heard: with the watering can, in a garden. Today `minecraft:item.bottle.empty`. *Wiring:* Entry `tile.watered`, line 101: `trellis:tile/watered`.
- [ ] **A plant dries out.** `tile/withered.ogg` (new). Heard: by itself: a warning, in a garden. Today `minecraft:block.azalea_leaves.fall`. *Wiring:* Entry `tile.withered`, line 128: `trellis:tile/withered`.
- [ ] **A plant begins to pollinate.** `tile/pollinating.ogg` (new). Heard: with the pollination brush on two grown plants, in a garden. Today `minecraft:block.beehive.work`. *Wiring:* Entry `tile.pollinating`, line 74: `trellis:tile/pollinating`.
- [ ] **A plant is enchanted.** `tile/enchanted.ogg` (new). Heard: when a seed is planted on a fairy ring, in a garden. Today `minecraft:block.enchantment_table.use`. *Wiring:* Entry `tile.enchanted`, line 38: `trellis:tile/enchanted`.
- [ ] **A plant is lost.** `tile/gone.ogg` (new). Heard: when a pest or a weed has killed it, in a garden. Today `minecraft:block.crop.break`. *Wiring:* Entry `tile.gone`, line 47: `trellis:tile/gone`.
- [ ] **A pest is hit.** `pest/hit.ogg` (new). Heard: with the bare fist, in a garden. Today `minecraft:entity.silverfish.hurt`. *Wiring:* Entry `pest.hit`, line 11: `trellis:pest/hit`.
- [ ] **A pest dies.** `pest/gone.ogg` (new). Heard: with the bare fist, in a garden. Today `minecraft:entity.silverfish.death`. *Wiring:* Entry `pest.gone`, line 2: `trellis:pest/gone`.

**Particles**

- [ ] (can wait) **The small burst with each change of a tile.** `suite/trellis/src/main/java/dev/acemagex/trellis/core/world/TileEffect.java`. Shows: on the tile, in a garden. Today: the game's own: block crumbs, puffs, mycelium specks, composter sparkles, splashes, ash, cherry leaves, enchanting letters. Particles the game has, or registered ones of our own (code). Nothing in the mod reads a file for these. See it: [a test garden](#a-test-garden). *Wiring:* Code: `suite/trellis/src/main/java/dev/acemagex/trellis/core/world/TileEffect.java:118` to 127, and `suite/trellis/src/main/java/dev/acemagex/trellis/core/world/BoardWorld.java:159` (a pest's end).

### The nine characters

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/entity/`

Today: 128x64, flat colours painted by a Gemini run. See them all: Not in the game yet (the models are not exported): open the .bbmodel of the same name in art/blockbench/npcs/ in Blockbench. *Wiring:* Replace the file; the Blockbench model shows it.

- [ ] **The skin of the Smith.** `smith.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.
- [ ] **The skin of the Mason.** `mason.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.
- [ ] **The skin of the Prospector.** `prospector.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.
- [ ] **The skin of the Cultivator.** `cultivator.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.
- [ ] **The skin of the Alchemist (a goblin).** `alchemist.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place. The glass has its own places on it and could become half clear.
- [ ] **The skin of the Metallurgist.** `metallurgist.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.
- [ ] **The skin of the Enchanter.** `enchanter.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.
- [ ] **The skin of the Artificer (winged).** `artificer.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place. The wings and lenses have their own places on it and could become half clear.
- [ ] **The skin of the Tailor.** `tailor.png` (128x64). Shows: on the character, once it stands in the world. 128x64 as the model's boxes are laid out, one texture pixel to a model pixel; at most 128x128. Paint over it in place.

**Movements**

- [ ] **Movements for the nine characters: standing, and what each does at work.** `art/blockbench/npcs/smith.bbmodel`, `art/blockbench/npcs/mason.bbmodel`, `art/blockbench/npcs/prospector.bbmodel`, `art/blockbench/npcs/cultivator.bbmodel`, `art/blockbench/npcs/alchemist.bbmodel`, `art/blockbench/npcs/metallurgist.bbmodel`, `art/blockbench/npcs/enchanter.bbmodel`, `art/blockbench/npcs/artificer.bbmodel`, `art/blockbench/npcs/tailor.bbmodel`. Shows: on the characters. Today none: the models stand still. Keep the bone names head, body, left_arm, right_arm, left_leg, right_leg (left is at -X); the Artificer also left_wing and right_wing. See it: Not in the game yet (the models are not exported): open the .bbmodel of the same name in art/blockbench/npcs/ in Blockbench. *Wiring:* Made inside each .bbmodel, then exported; the export has not been tried yet.

### Cantrip: staves and spells

"The test world" is a world made with the world type "Faetouched Test". Elsewhere those commands only say so.

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/`

- [ ] **The staff in the hand. The plan wants staff models by wood and carved faces later.** `item/cantrip_staff.png` (16x16). Shows: in the hand, the thing a caster always sees. See it: `/give @s faetouched:cantrip_staff`, or `/cantrip test staff 1` in the test world.
- [ ] **Five cut gems. A flying bolt is also drawn as the gem of its spell, spinning.** `item/cantrip_gem_j1.png`, `item/cantrip_gem_j2.png`, `item/cantrip_gem_j3.png`, `item/cantrip_gem_j4.png`, `item/cantrip_gem_j5.png` (16x16 each). Shows: in the inventory, in the workstation, and in flight for a bolt spell. See it: `/cantrip gem faetouched:s1`, or `/give @s faetouched:cantrip_gem_j1`. *Wiring:* The spells, gems and curios are stand-ins with plain names (S1, J1, O1): the final roster comes first, so these names will change.
- [ ] **Five raw gems, before cutting.** `item/cantrip_raw_j1.png`, `item/cantrip_raw_j2.png`, `item/cantrip_raw_j3.png`, `item/cantrip_raw_j4.png`, `item/cantrip_raw_j5.png` (16x16 each). Shows: in the inventory and the workstation. See it: `/give @s faetouched:cantrip_raw_j1`. *Wiring:* The spells, gems and curios are stand-ins with plain names (S1, J1, O1): the final roster comes first, so these names will change.
- [ ] **Seven worn curios: three that cause an effect (O1 to O3) and four that shape it (R1 to R4).** `item/cantrip_o1.png`, `item/cantrip_o2.png`, `item/cantrip_o3.png`, `item/cantrip_r1.png`, `item/cantrip_r2.png`, `item/cantrip_r3.png`, `item/cantrip_r4.png` (16x16 each). Shows: in the inventory and the Curios slots; nothing is drawn on the wearer. See it: `/give @s faetouched:cantrip_o1`. *Wiring:* The spells, gems and curios are stand-ins with plain names (S1, J1, O1): the final roster comes first, so these names will change.
- [ ] **The spellbook that opens the codex.** `item/cantrip_spellbook.png` (16x16). Shows: in the hand and the inventory. See it: `/give @s faetouched:cantrip_spellbook`.
- [ ] **The workstation where staves are fitted out, a plain cube today.** `block/cantrip_workstation.png` (16x16). Shows: placed in the world and in the inventory. No see-through parts; it is on all six sides. See it: `/give @s faetouched:cantrip_workstation`, or `/cantrip test station` in the test world.
- [ ] **Eight spell icons.** `cantrip/spell/s1.png`, `cantrip/spell/s2.png`, `cantrip/spell/s3.png`, `cantrip/spell/s4.png`, `cantrip/spell/s5.png`, `cantrip/spell/s6.png`, `cantrip/spell/s7.png`, `cantrip/spell/s8.png` (16x16 each). Shows: in the staff's four boxes on the screen, the workstation and the codex. 16x16, see-through background; the whole picture is drawn 16 pixels wide, so more pixels bring nothing at the usual screen size. See it: `/cantrip test staff 1` in the test world; `/cantrip learn all`. *Wiring:* A new spell's icon is found by its name, <namespace>:textures/cantrip/spell/<name>.png. The spells, gems and curios are stand-ins with plain names (S1, J1, O1): the final roster comes first, so these names will change.
- [ ] **Six glyph icons.** `cantrip/glyph/l1.png`, `cantrip/glyph/l2.png`, `cantrip/glyph/l3.png`, `cantrip/glyph/l4.png`, `cantrip/glyph/l5.png`, `cantrip/glyph/l6.png` (16x16 each). Shows: in the corner of a spell's box on the screen, and larger in the workstation and the codex. 16x16, see-through background; drawn only 7 pixels wide in the corner of a spell's box, so it must be very simple. See it: `/cantrip test staff 1` in the test world. *Wiring:* The spells, gems and curios are stand-ins with plain names (S1, J1, O1): the final roster comes first, so these names will change.

**Models**, in `suite/cantrip/src/main/resources/assets/cantrip/models/item/`

- [ ] **The broken staff: what is left when a carver ruins a staff.** `broken_staff.json` (new, name proposed). Shows: in the inventory, after a ruined carving. Today: nothing: two pack pages and Cantrip's own page say Cantrip has a broken staff item, but its code registers no such item, so there is no model and no picture. An item model (`minecraft:item/handheld`) and a 16x16 picture beside it, textures/item/broken_staff.png; see-through background allowed. See it: Not possible yet: the item is not in the game. *Wiring:* The item has to be registered in Cantrip first (CantripItems.java has only cantrip:test_staff); then the model and the picture can be added.

**Models**

- [ ] **The four test enemies and the summoned helper.** `minecraft/kubejs/startup_scripts/faetouched_cantrip.js`. Shows: in the test pens; the helper wherever it is called. Today: the game's wolf, iron golem (large and small), pig and polar bear, in odd sizes. The plan wants EntityJS and GeckoLib models (a .geo.json, clips and a picture each); no names yet. See it: `/cantrip test pens` in the test world; `/summon faetouched:cantrip_minion`. *Wiring:* Script: each creature's look is chosen in `minecraft/kubejs/startup_scripts/faetouched_cantrip.js:78` to 96. Final summons and enemies come with the final roster.

**Sounds**, in `suite/cantrip/src/main/resources/assets/cantrip/sounds/`

- [ ] **Casting a bolt.** `cast/bolt.ogg` (new, name proposed). Heard: at the caster, for everyone near. Today `minecraft:entity.blaze.shoot`. See it: `/cantrip test staff 1` in the test world. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/cast/CastSounds.java:13` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] **Casting a line, such as lightning.** `cast/line.ogg` (new, name proposed). Heard: at the caster. Today `minecraft:item.trident.riptide_1`. See it: `/cantrip test staff 1` in the test world. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/cast/CastSounds.java:14` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] **Casting a burst.** `cast/burst.ogg` (new, name proposed). Heard: at the caster. Today `minecraft:block.amethyst_cluster.break`. See it: `/cantrip test staff 1` in the test world. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/cast/CastSounds.java:15` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] **Laying a zone on the ground.** `cast/zone.ogg` (new, name proposed). Heard: at the caster. Today `minecraft:block.brewing_stand.brew`. See it: `/cantrip test staff 1` in the test world. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/cast/CastSounds.java:16` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] **Calling a helper.** `cast/summon.ogg` (new, name proposed). Heard: at the caster. Today `minecraft:entity.evoker.cast_spell`. See it: `/cantrip test staff 2` in the test world. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/cast/CastSounds.java:17` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] **Blinking a short way.** `cast/blink.ogg` (new, name proposed). Heard: at the caster. Today `minecraft:entity.enderman.teleport`. See it: `/cantrip test staff 1` in the test world, then `/cantrip set gem 1 faetouched:s6`. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/cast/CastSounds.java:18` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] **The spell is not ready or has no charge.** `refused.ogg` (new, name proposed). Heard: heard by the caster only. Today `minecraft:block.dispenser.fail`. See it: `/cantrip charges empty`, then cast. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/client/CastClient.java:257` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.
- [ ] (can wait) **A click in the workstation and the codex.** `click.ogg` (new, name proposed). Heard: on those two screens. Today `minecraft:ui.button.click`. See it: `/give @s faetouched:cantrip_workstation`. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/client/station/Board.java:33` names the game's sound. Cantrip has no sounds.json and registers no sound yet; both are needed.

**Particles**

- [ ] **What a spell looks like in the air and where it lands.** `suite/cantrip/src/main/java/dev/acemagex/cantrip/world/SpellBolt.java`. Shows: every cast: the biggest part of how magic looks. Today: the game's dust in the spell's colour for the trail, the flash and the zone; portal specks for a blink; a puff as a helper vanishes. The plan wants effects for each element or spell, made with Photon or the game's particles; none has a file name yet. See it: `/cantrip test staff 1` in the test world. *Wiring:* Code: `suite/cantrip/src/main/java/dev/acemagex/cantrip/world/SpellBolt.java:114`, `suite/cantrip/src/main/java/dev/acemagex/cantrip/world/SpellZone.java:58`, `suite/cantrip/src/main/java/dev/acemagex/cantrip/client/CastClient.java:240`, `suite/cantrip/src/main/java/dev/acemagex/cantrip/client/CastClient.java:231`, `suite/cantrip/src/main/java/dev/acemagex/cantrip/world/WorldArena.java:169`.
- [ ] **The look of a burst and of a line spell.** `suite/cantrip/src/main/resources/assets/cantrip/heddle_effects/burst.json`, `suite/cantrip/src/main/resources/assets/cantrip/heddle_effects/line.json`. Shows: where the spell strikes. Today: the game's dust particles. Heddle effect files: particles with count, spread and speed. See it: `/cantrip test staff 1` in the test world. *Wiring:* Edit the files; nothing else changes.

**Drawn by code, no file**

- [ ] **The workstation's screen and the codex.** `suite/cantrip/src/main/java/dev/acemagex/cantrip/client/station/StationScreen.java`. Shows: on right-clicking the workstation, or with the spellbook. Today: flat dark boxes and lines, drawn in code. None written yet: no picture file is read for the screen. See it: `/give @s faetouched:cantrip_workstation`, or `/cantrip test station` in the test world. *Wiring:* Code. The newer plan replaces this screen with four blocks (see "Later: the staff workshop"), so ask before drawing it.

### Knack

**Pictures**, in `minecraft/kubejs/assets/faetouched/textures/item/`

- [ ] (can wait) **The Knack Swapper, a test item that changes a pickaxe's knack until the real way is built.** `knack_swapper.png` (16x16). Shows: in the inventory; no recipe makes it. See it: `/give @s faetouched:knack_swapper`.

**Sounds**, in `minecraft/kubejs/assets/faetouched/sounds/knack/`

*Wiring:* each is named in a file of `minecraft/kubejs/data/faetouched/knack/knack/`.

- [ ] **Momentum has reached full speed.** `momentum_full.ogg` (new, name proposed). Heard: after about half a minute of steady mining. Today `minecraft:block.note_block.chime`. See it: Hold a pickaxe and type `/knack grant @s faetouched:momentum`, then mine without stopping. *Wiring:* Named in `momentum.json:9`.
- [ ] **Surge begins.** `surge_start.ogg` (new, name proposed). Heard: as the player sets it off. Today `minecraft:block.beacon.power_select`. See it: Hold a pickaxe and type `/knack grant @s faetouched:surge`, then right-click. *Wiring:* Named in `surge.json:6`.
- [ ] **Surge ends.** `surge_end.ogg` (new, name proposed). Heard: five seconds later. Today `minecraft:block.beacon.deactivate`. See it: Hold a pickaxe and type `/knack grant @s faetouched:surge`, then right-click. *Wiring:* Named in `surge.json:6`.
- [ ] **Surge can be used again.** `surge_ready.ogg` (new, name proposed). Heard: after half a minute's rest. Today `minecraft:block.note_block.bell`. See it: Hold a pickaxe and type `/knack grant @s faetouched:surge`, then right-click. *Wiring:* Named in `surge.json:6`.

### Heddle

**Pictures**, in `suite/heddle/src/main/resources/assets/heddle/textures/drawing/`

- [ ] **The pattern that makes cut rock look unevenly dark instead of evenly tinted.** `grain.png` (64x64). Shows: in every groove cut into a deep tin vein. Today: 64x64, greys, drawn by tools/grain-texture.js. Square, greys only, no see-through parts, and it must tile: left meets right, top meets bottom. 64 pixels cover 4 blocks, 16 to a block, so one pixel is one block pixel. Use dark and light greys about equally often. See it: `/vein deepslate 40`, then set spikes and chisel; or `/heddle test draw dark` with the Heddle test switch on. *Wiring:* The script that made it then refuses to write over it unless told --force.

**Sounds**, in `suite/heddle/src/main/resources/assets/heddle/sounds/`

- [ ] (can wait) **The tick of the calibration round.** `calibrate.ogg` (new, name proposed). Heard: while a player sets their sound delay. Today `minecraft:block.note_block.hat`. It must start at once and be very short: the player taps in time with it. See it: `/heddle calibrate sound`. *Wiring:* Code: `suite/heddle/src/main/java/dev/acemagex/heddle/client/CalibrationRound.java:70` names the game's sound; Heddle would need a sound of its own registered and a sounds.json. No page calls it a placeholder.

### Helve

**Models**, in `suite/helve/src/main/resources/assets/helve/models/heddle_prop/`

- [ ] **The arrow that sends a finished thing from one station to another.** `arrow.json` (new, name proposed). Shows: beside a finished thing on a station; pale when it points nowhere. Today: the game's arrow item, laid flat. A model file with its picture under textures/item/ or textures/block/. Today's picture points at its upper right corner and the code turns it by 45 degrees for that. See it: Not in the game yet: no mod of the pack uses Helve's arrow or fan. *Wiring:* Code: `suite/helve/src/main/java/dev/acemagex/helve/client/ClientSurfaces.java:186` names the arrow item, and `suite/helve/src/main/java/dev/acemagex/helve/client/ClientSurfaces.java:185` the turn. The file name is a proposal; Heddle reads models from models/heddle_prop/.

**Drawn by code, no file**

- [ ] **The ring of choices (the fan), in its flat form on the screen.** `suite/helve/src/main/java/dev/acemagex/helve/client/ClientFan.java`. Shows: around the crosshair, when a mod opens a fan. Today: flat grey boxes with item pictures in a ring, a white dot for the pointer and a cross on what can't be had. None written yet: no picture file is read for it. See it: Not in the game yet: no mod of the pack opens a fan. *Wiring:* Code: the ring is drawn in `suite/helve/src/main/java/dev/acemagex/helve/client/ClientFan.java`, from 265 on. In the world the fan shows only the icons a mod gives it.

### Later: designed, nothing built yet

Nothing here can be seen or heard until its mod is built. The names come from the designs.

- **The vein by ear**, in `minecraft/kubejs/assets/faetouched/sounds/vein/`: `ring.ogg` (rock ringing: good rock); `dull.ogg` (rock sounding dull); `hollow.ogg` (rock sounding hollow); `wedge.ogg` (a wedge ringing, one note that the code will pitch); `strain.ogg` (the rock straining before it splits).
- **Felling by the lean**, in `suite/pollard/src/main/resources/assets/pollard/`: `models/item/plumb_line.json` (the plumb line that shows which way a tree leans); `models/item/felling_wedge.json` (the wedge driven into the back cut); `sounds/chop.ogg` (an axe blow); `sounds/saw.ogg` (a stroke of the saw); `sounds/creak.ogg` (the tree creaking before it falls); `sounds/wedge.ogg` (a blow on the wedge).
- **Bows by the bend**, in `minecraft/kubejs/assets/faetouched/`: `models/block/tillering_stick.json`, `models/item/bow_stave.json`, `models/item/rough_bow.json`, `models/item/bowstring.json`, `models/item/longbow.json`, `models/item/longbow_pulling_0.json`, `models/item/longbow_pulling_1.json`, `models/item/longbow_pulling_2.json` (the tillering stick, the stave, the rough bow, the bowstring, and the longbow at rest and in three stages of the draw); `sounds/bow/creak.ogg`, `sounds/bow/crack.ogg`, `sounds/bow/scrape.ogg`, `sounds/bow/string_on.ogg` (the stave creaking, cracking and being scraped, and the string going on).
- **Smithing**, in `suite/anneal/src/main/resources/assets/anneal/`: `models/block/bloomery.json` (the bloomery that makes the first iron); `models/block/quench_trough.json` (the quench trough); `models/item/tongs.json` (the tongs); `sounds/quench_water.ogg` (hot metal plunged into water); `sounds/quench_oil.ogg` (hot metal plunged into oil).
- **The staff workshop**, in `minecraft/kubejs/assets/faetouched/`: `models/block/cantrip_staff_stand.json`, `models/block/cantrip_cutting_block.json`, `models/block/cantrip_attuning_stone.json`, `models/block/cantrip_reading_stand.json` (four blocks in place of the magic workstation: staff stand, cutting block, attuning stone, reading stand); `textures/block/cantrip_staff_stand.png`, `textures/block/cantrip_cutting_block.png`, `textures/block/cantrip_attuning_stone.png`, `textures/block/cantrip_reading_stand.png` (the pictures of the same four blocks).
