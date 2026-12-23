# The pillar checker (Fable week item 13, 2026-11-13)

One run of `tools/pillar-check.js` on 2026-11-13 over the game's export of 2026-11-10T21:36Z (the main folder's `minecraft/local/visualizer/` and `minecraft/local/dumps/`), from branch `reserve/2026-11-18-fable`. Nothing was run in game and no pack file changed. The first half says what the checker does, what it found and what it cannot see; the second half is the tool's own output.

Run it again from the main folder with `node tools/pillar-check.js --out <file.md>` (from a worktree, which has no export, add `--data <the main folder>`). It exits with 1 while any check fails, which is what a pre-commit hook would read; it is not wired into the hook.

## What it checks

Three rules, the first two from pillar 1 of the [vision](../../knowledge/design/vision.md) and the third from CLAUDE.md:

1. **A survival tool or piece of armour needs no machine.** The items in the tool and armour tags that `tools/pillar-check.json` lists.
2. **A building block has a machine-free route.** The items in the building tags and decoration-mod namespaces the same file lists, kept only where the item is also a block.
3. **A pack recipe carries a `faetouched:` ID.** A recipe counts as the pack's when a script wrote it: its ID is one KubeJS made up, or its serializer is KubeJS's own.

For the first two it asks [item 9's recipe graph](2026-11-12-recipe-graph.md) one question: with every recipe type locked except the **hand types**, what can still be reached from the raw sources? An item that can be made today and cannot be made that way fails. Raw sources and loot stay in, so "finding" counts; trades are not in the export, so "trading" does not (see the limits).

The hand types in the settings: crafting, smelting, blasting, smoking, campfire cooking, stonecutting, smithing, Chipped's workbenches and `create:item_application` (using an item on a block by hand; taken from how Create works, not re-read in the jar for this run). Every other recipe type is a machine. That is deliberate: a type from a newly added mod fails until someone lists it.

How the third rule finds a script's recipe was read in the installed jar: in KubeJS 2101.7.2, `KubeRecipe.getOrCreateId` gives a recipe with no `.id()` the ID `<the recipe type's namespace>:kjs/<unique id>`, so such a recipe hides under `minecraft:kjs/...` or `create:kjs/...`, not under `kubejs:`.

**Exceptions** live in the same file: `{ "match", "check", "reason" }`, where `match` is an item or recipe ID with `*` for any run of characters and the reason is required. An exception that matches nothing is reported, so the list cannot rot quietly.

## What it found

**Recipe IDs: pass.** All 105 script-written recipes carry `faetouched:`; none has a made-up ID.

**Tools and armour: 21 fail, 880 pass.**

- 13 Better End tools and pieces of armour (aeternium and terminite) need a head, blade or plate that only `bclib:smithing` makes. If that type is hammer-on-anvil work, it belongs in the hand types and these pass; the type was not read in the jar.
- 4 crystalite armour pieces are made only by `betterend:infusion` (the infusion pedestal).
- 4 cardboard armour pieces need `create:cardboard`, whose crafting recipe needs pulp that only a press makes.
- Excepted, as a proposal for the author to confirm: `create:wrench` and the two jetpacks, as engineer's tools.

**Building blocks: 197 fail, 40,256 pass.**

| Group | Fails | Why |
|---|---|---|
| Create Deco | 102 | Sheets (iron, brass, copper, zinc, andesite, industrial iron) come only from a press; brass only from a mixer; shipping containers need an item vault |
| Every Compat, chip wood | 49 | Create Diesel Generators' wood chips come only from crushing wheels |
| Farmer's Delight canvas signs | 34 | Canvas needs straw, and the graph's only sources of straw are the cutting board and the millstone |
| Dramatic Doors | 6 | Taller and shorter versions of the brass and train doors below |
| Create | 3 | The brass door needs a brass casing, the train door and trapdoor a railway casing: both need sheets |
| Create Diesel Generators | 3 | Chip wood block, slab and stairs |

The Create Deco and Create rows are the vision's own open question ("do Create's casings and copycats need a recipe without machines?") with numbers on it: almost every failure traces back to **metal sheets**. One hand recipe for sheets, or an exception for `createdeco:*` under the pillar's soft line, settles 111 of the 197.

**What each undecided type would clear**, were it listed as a hand type (one at a time):

| Recipe type | Tools failing | Building blocks failing |
|---|---|---|
| as shipped | 21 | 197 |
| `bclib:smithing` | 8 | 197 |
| `betterend:infusion` | 17 | 197 |
| `farmersdelight:cutting` (cutting board) | 21 | 163 |
| `create:milling` (the lone millstone) | 21 | 163 |
| `create:pressing` | 21 | 130 |
| `bclib:smithing`, `bclib:alloying`, `betterend:infusion` and `farmersdelight:cutting` together | 4 | 163 |

`framedblocks:frame`, `bclib:alloying`, `twilightforest:drying`, `farmersdelight:cooking`, `create:sandpaper_polishing`, `create:cutting` and `create:mixing` change nothing on their own.

## Decisions for the author

Settled since, on 2026-12-23: Create Diesel Generators' hand hammer counts as by hand, and brass blocks may stay behind a machine ([Decorative & Builder Guidelines](../../knowledge/vision/builder-guidelines.md)). The counts on this page are those of 2026-11-13.

1. Which stations count as "by hand": the cutting board, Better End's anvil smithing and infusion pedestal, the framing saw. Each is one line in `hand_types`.
2. The three proposed exceptions (wrench, jetpacks): keep, or remove.
3. Create Deco and the Create doors: a hand recipe for sheets, an exception under the soft line, or leave them failing as work to do.
4. Chip wood and cardboard armour: the same choice, smaller.
5. Whether to run this in the pre-commit hook. As shipped it would block every commit until the failures above are fixed or excepted.

## What it cannot see

- **Trades and structure-only blocks.** The export holds none, so an item the pack means to sell through the merchant shows as needing a machine (or as unreachable). That is what the exceptions are for.
- **What a tool does to the world.** Two such gaps showed up as false failures in the first run and are now rules in `tools/recipe-graph.js`, next to item 9's bucket and weathering rules: concrete powder hardening in water, and an axe stripping a log (`stripped_x` and `x_stripped`, each checked against the registry). They cut the building failures from 820 to 197. Others may remain: straw from cutting grass with a knife is the likely next one, and would clear the canvas signs.
- **Which items are tools or building blocks.** The lists are tags and namespaces chosen by Claude from the export, not a judgement per item. Cosmetic Armours' 759 items are in the armour tags and all pass. A decoration mod missing from `building.namespaces` is simply not checked.
- **Items nothing makes today** (8 tools, 2,828 blocks, 2,715 of them Every Compat variants) are listed apart and not failed: the recipe graph's report covers those.
- **Recipes replaced by a datapack file** under another mod's namespace keep that mod's ID by design, and are not judged.
- The two new world rules shift the numbers in item 9's report slightly (stripped logs are one step shallower); that report was not rerun.

## The tool's output

Export of 2026-11-10T21:36:09.145Z.

| Check | Verdict | Checked | Pass | Fail | Excepted | Unreachable today |
|---|---|---|---|---|---|---|
| Survival tools and armour need no machine | **FAIL** (21) | 912 | 880 | 21 | 3 | 8 |
| Building blocks have a machine-free route | **FAIL** (197) | 43281 | 40256 | 197 | 0 | 2828 |
| Pack recipes carry the pack's ID | pass | 30929 | 105 | 0 | 0 | - |

Hand recipe types: `minecraft:crafting`, `minecraft:smelting`, `minecraft:blasting`, `minecraft:smoking`, `minecraft:campfire_cooking`, `minecraft:stonecutting`, `minecraft:smithing`, `chipped:workbench`, `create:item_application`. Every other type counts as a machine (34 types in this export): `bclib:alloying`, `bclib:smithing`, `betterend:infusion`, `create:compacting`, `create:crushing`, `create:cutting`, `create:deploying`, `create:emptying`, `create:filling`, `create:haunting`, `create:mechanical_crafting`, `create:milling`, `create:mixing`, `create:pressing`, `create:sandpaper_polishing`, `create:sequenced_assembly`, `create:splashing`, `create_mechanical_extruder:extruding`, `createdieselgenerators:basin_fermenting`, `createdieselgenerators:bulk_fermenting`, `createdieselgenerators:casting`, `createdieselgenerators:compression_molding`, `createdieselgenerators:distillation`, `createdieselgenerators:hammering`, `createdieselgenerators:wire_cutting`, `farmersdelight:cooking`, `farmersdelight:cutting`, `feywild:fey_altar`, `framedblocks:frame`, `modestmagic:enchanting`, `modestmagic:infusing`, `modestmagic:summoning`, `twilightforest:drying`, `twilightforest:uncrafting`.

## Survival tools and armour

21 tools and pieces of armour can be made today, and only with a machine. By namespace: betterend 17, create 4.

| Item | Made only by | Its hand recipes lack |
|---|---|---|
| `betterend:aeternium_axe` | - | `betterend:aeternium_axe_head` |
| `betterend:aeternium_boots` | - | `betterend:aeternium_forged_plate` |
| `betterend:aeternium_chestplate` | - | `betterend:aeternium_forged_plate` |
| `betterend:aeternium_helmet` | - | `betterend:aeternium_forged_plate` |
| `betterend:aeternium_hoe` | - | `betterend:aeternium_hoe_head` |
| `betterend:aeternium_leggings` | - | `betterend:aeternium_forged_plate` |
| `betterend:aeternium_pickaxe` | - | `betterend:aeternium_pickaxe_head` |
| `betterend:aeternium_shovel` | - | `betterend:aeternium_shovel_head` |
| `betterend:aeternium_sword` | - | `betterend:aeternium_sword_blade` |
| `betterend:crystalite_boots` | `betterend:infusion` | - |
| `betterend:crystalite_chestplate` | `betterend:infusion` | - |
| `betterend:crystalite_helmet` | `betterend:infusion` | - |
| `betterend:crystalite_leggings` | `betterend:infusion` | - |
| `betterend:terminite_axe` | - | `betterend:terminite_axe_head` |
| `betterend:terminite_hoe` | - | `betterend:terminite_hoe_head` |
| `betterend:terminite_pickaxe` | - | `betterend:terminite_pickaxe_head` |
| `betterend:terminite_shovel` | - | `betterend:terminite_shovel_head` |
| `create:cardboard_boots` | - | `create:cardboard` |
| `create:cardboard_chestplate` | - | `create:cardboard` |
| `create:cardboard_helmet` | - | `create:cardboard` |
| `create:cardboard_leggings` | - | `create:cardboard` |

Excepted (3): 3 for "an engineer's tool, not a survival tool (proposed by Claude 2026-11-13, for the author to confirm)".

Not judged, because nothing in the export makes them today (8): by namespace cosmeticarmoursmod 5, extendedwrenches 1, modular_machinery_reborn 1, twilightforest 1.

## Building blocks

197 building blocks can be made today, and only with a machine. By namespace: createdeco 102, everycomp 49, farmersdelight 34, dramaticdoors 6, create 3, createdieselgenerators 3.

| Item | Made only by | Its hand recipes lack |
|---|---|---|
| `create:brass_door` | - | `create:brass_casing` |
| `create:train_door` | - | `create:railway_casing` |
| `create:train_trapdoor` | - | `create:railway_casing` |
| `createdeco:andesite_sheet_metal` | - | `tag:c:plates/andesite_alloy` |
| `createdeco:black_placard` | - | `create:brass_sheet`, `tag:createdeco:placards` |
| `createdeco:black_shipping_container` | - | `create:iron_sheet`, `create:item_vault` |
| `createdeco:blue_andesite_lamp` | - | `tag:c:plates/andesite_alloy` |
| `createdeco:blue_brass_lamp` | - | `tag:c:nuggets/brass`, `tag:c:plates/brass` |
| `createdeco:blue_copper_lamp` | - | `tag:c:plates/copper` |
| `createdeco:blue_industrial_iron_lamp` | - | `tag:c:plates/industrial_iron` |
| `createdeco:blue_iron_lamp` | - | `tag:c:plates/iron` |
| `createdeco:blue_placard` | - | `create:brass_sheet`, `tag:createdeco:placards` |
| `createdeco:blue_shipping_container` | - | `create:iron_sheet`, `create:item_vault` |
| `createdeco:blue_zinc_lamp` | - | `tag:c:plates/zinc` |
| `createdeco:brass_bars` | - | `create:brass_ingot` |
| `createdeco:brass_bars_overlay` | - | `create:brass_ingot`, `tag:c:plates/brass` |
| `createdeco:brass_catwalk` | - | `create:brass_ingot`, `createdeco:brass_bars`, `tag:c:plates/brass` |
| `createdeco:brass_catwalk_railing` | - | `create:brass_ingot`, `createdeco:brass_bars`, `createdeco:brass_catwalk_stairs`, +1 |
| `createdeco:brass_catwalk_stairs` | - | `create:brass_ingot`, `createdeco:brass_bars`, `createdeco:brass_catwalk` |
| `createdeco:brass_coinstack` | - | `createdeco:brass_coin` |
| `createdeco:brass_door` | - | `create:brass_ingot` |
| `createdeco:brass_hull` | - | `tag:c:plates/brass`, `tag:c:storage_blocks/brass` |
| `createdeco:brass_mesh_fence` | - | `create:brass_ingot`, `tag:c:plates/brass` |
| `createdeco:brass_sheet_metal` | - | `tag:c:plates/brass` |
| `createdeco:brass_support` | - | `create:brass_ingot` |
| `createdeco:brass_support_wedge` | - | `create:brass_ingot`, `tag:c:plates/brass` |
| `createdeco:brass_trapdoor` | - | `create:brass_ingot` |
| `createdeco:brass_window` | - | `tag:c:ingots/brass` |
| `createdeco:brass_window_pane` | - | `createdeco:brass_window` |
| `createdeco:brown_placard` | - | `create:brass_sheet`, `tag:createdeco:placards` |

167 more; `--json` lists every one.

Not judged, because nothing in the export makes them today (2828): by namespace everycomp 2715, stonezone 72, dramaticdoors 24, fairylights 16, twilightforest 1.

## What stands in the way

Over the 218 failing items: what their hand recipes ask for that nothing hand-made gives, or the one machine type that makes them. One fix here can clear many rows above.

| Missing by hand | Failing items | For example |
|---|---|---|
| `tag:everycomp:ch/createdieselgenerators/chip_wood_planks` | 39 | `createdieselgenerators:chip_wood_block` |
| `create:iron_sheet` | 36 | `createdeco:black_shipping_container` |
| `create:item_vault` | 16 | `createdeco:black_shipping_container` |
| `tag:farmersdelight:canvas_signs` | 16 | `farmersdelight:black_canvas_sign` |
| `tag:farmersdelight:hanging_canvas_signs` | 16 | `farmersdelight:black_hanging_canvas_sign` |
| `create:brass_sheet` | 15 | `createdeco:black_placard` |
| `tag:createdeco:placards` | 15 | `createdeco:black_placard` |
| `tag:c:plates/brass` | 11 | `createdeco:blue_brass_lamp` |
| `tag:everycomp:ch/createdieselgenerators/chip_wood_log` | 11 | `everycomp:ch/createdieselgenerators/bundled_chip_wood_log` |
| `create:brass_ingot` | 10 | `createdeco:brass_bars` |
| `tag:c:plates/andesite_alloy` | 5 | `createdeco:andesite_sheet_metal` |
| `tag:c:plates/copper` | 5 | `createdeco:blue_copper_lamp` |
| `tag:c:plates/industrial_iron` | 5 | `createdeco:blue_industrial_iron_lamp` |
| `tag:c:plates/iron` | 5 | `createdeco:blue_iron_lamp` |
| `tag:c:plates/zinc` | 5 | `createdeco:blue_zinc_lamp` |
| `betterend:aeternium_forged_plate` | 4 | `betterend:aeternium_boots` |
| `only by betterend:infusion` | 4 | `betterend:crystalite_boots` |
| `create:cardboard` | 4 | `create:cardboard_boots` |
| `tag:c:nuggets/brass` | 4 | `createdeco:blue_brass_lamp` |
| `createdeco:brass_bars` | 3 | `createdeco:brass_catwalk` |
| `createdeco:brass_door` | 3 | `createdeco:locked_brass_door` |
| `create:railway_casing` | 2 | `create:train_door` |
| `createdieselgenerators:chip_wood_block` | 2 | `createdieselgenerators:chip_wood_slab` |
| `createdeco:locked_brass_door` | 2 | `dramaticdoors:short_locked_brass_door` |
| `farmersdelight:canvas` | 2 | `farmersdelight:canvas_sign` |
| `betterend:aeternium_axe_head` | 1 | `betterend:aeternium_axe` |
| `betterend:aeternium_hoe_head` | 1 | `betterend:aeternium_hoe` |
| `betterend:aeternium_pickaxe_head` | 1 | `betterend:aeternium_pickaxe` |
| `betterend:aeternium_shovel_head` | 1 | `betterend:aeternium_shovel` |
| `betterend:aeternium_sword_blade` | 1 | `betterend:aeternium_sword` |

20 more in `--json`.

## Recipe IDs

No failures: 105 recipes carry the pack's namespace, and no other recipe was written by a pack script.

