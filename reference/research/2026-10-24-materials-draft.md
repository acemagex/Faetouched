# Faetouched materials and components: draft for B-014

Status: research draft for the author. Nothing here is decided, registered or tested. Written 2026-10-23 by a researcher subagent; nothing in the instance was edited.

How to read this document:

- Section 1 is the naming and lore rulebook. Section 2 is the one design idea the catalogue hangs on ("iron is the fae's poison"). Section 3 is the catalogue (entries FE, NF, MN, PL, CR, ES, FU, IM, CP, FI, TR). Section 4 is the Ore Growth and Ore Excavation plan. Section 5 is the eight backbone chains. Section 6 is the mechanical rework list. Section 7 checks the "no GregTech grind" pillar. Section 8 lists open questions. Section 9 lists sources and what could not be confirmed.
- Every `faetouched:...` ID below is a PROPOSED slug, not a confirmed ID. Whether KubeJS 7 can register items under a namespace other than `kubejs:` is unconfirmed (see 9.3). Per the pack's correctness rule, none of these may be written into pack files until registered and added to `reference/dumps/extra-ids.txt` or a dump.
- Existing IDs (`create:...`, `createdeco:...` and so on) were checked against `reference/dumps/item.txt`, `block.txt`, `fluid.txt`, `tag-names.txt` and `full/tags.txt` on 2026-10-23. The list of checked IDs is in 9.2.
- Stage tags: S1 survival, S2 merchant, S3 nobility, S4 war. "S1-2" means it spans.
- Obtain codes: WG worldgen, OG Ore Growth crystal, COE Create Ore Excavation vein or reservoir, MOB mob drop, PLANT plant or fungus, MERCH merchant trade (human-world import), NOBLE noble trade, FACT factory-only intermediate, CRAFT crafted or processed from other entries, EXIST an item the pack already has (reused, sometimes only renamed).
- `[S#]` are lore sources (Section 9.1). `[recall]` means from general knowledge, not fetched this session: treat as unconfirmed until checked.

Recipe-type legend (full IDs from `knowledge/apis/recipe-types.md`): crushing = `create:crushing`; milling = `create:milling`; pressing = `create:pressing`; mixing = `create:mixing` (add `heated` or `superheated` for a blaze burner); compacting = `create:compacting`; deploying = `create:deploying`; splashing = `create:splashing` (fan through water); haunting = `create:haunting` (fan through soul fire); filling = `create:filling` (spout); emptying = `create:emptying` (item drain); cutting = `create:cutting` (saw); sandpaper = `create:sandpaper_polishing`; seq = `create:sequenced_assembly`; mech-craft = `create:mechanical_crafting`; item-app = `create:item_application`; basin = `create:basin`; smelt, blast, smoke, campfire = `minecraft:smelting`, `minecraft:blasting`, `minecraft:smoking`, `minecraft:campfire_cooking` (Create's fans reuse these, so one recipe feeds both furnace and fan); cdg-dist = `createdieselgenerators:distillation`; cdg-ferment = `createdieselgenerators:bulk_fermenting` (and `basin_fermenting`); cdg-cast = `createdieselgenerators:casting`; cdg-mold = `createdieselgenerators:compression_molding`; cdg-hammer = `createdieselgenerators:hammering`; cdg-wire = `createdieselgenerators:wire_cutting`; extrude = `create_mechanical_extruder:extruding_type`; drill = `createoreexcavation:drilling`; extract = `createoreexcavation:extracting`; vein = `createoreexcavation:vein`; fd-pot = `farmersdelight:cooking`; fd-board = `farmersdelight:cutting`; altar = `modestmagic:enchanting`, `:infusing`, `:summoning`; cauldron = `amendments:cauldron_crafting`; chipped = `chipped:workbench`; brew = `minecraft:brewing` (Reliable Recipes); MMR = `modular_machinery_reborn:machine_recipe`; OG = `oregrowth:ore_growth` (Ore Growth, not yet installed; Section 4).

---

# 1. Naming and lore rules

## 1.1 Order of preference

1. **Fae folklore first.** Irish and Scottish Gaelic (Tuatha De Danann, sidhe, Aos Si, the Seelie and Unseelie Courts, brownies, kelpies, selkies, "glamour"); Welsh (Tylwyth Teg, Annwn, the coblyn, the Welsh counterpart of the knocker [S5]); Cornish and English (knockers, piskies, spriggans, Puck, boggarts, hobs, will-o'-the-wisp, Jenny Greenteeth); Scandinavian (alfar, dvergar and svartalfar [S8], huldufolk, nisse and tomte, nokken); Germanic (kobolds [S6], Nickel the mine sprite [S11], wichtel, the Erlking); Slavic (vila, leshy, domovoi); Baltic and Finnic (laumes, haltija, Ilmarinen the smith); then others (Greek nymphs and dryads, Persian peri, Japanese kodama and tengu, Philippine diwata). Prefer traditions that attach folklore to a MATERIAL or CRAFT (knockers and tin, kobolds and cobalt, Nickel and nickel, dvergar and forged treasures, Goibniu and Dian Cecht [S7]): the name then carries its own story.
2. **Adjacent myth and fantasy second**, only when a classical or folkloric root exists: orichalcum [S4], adamant [S9], electrum, amber ("elektron"), ichor, ambrosia, quicksilver. These are welcome.
3. **Never**: sci-fi or modern-fiction coinages, and Tolkien- or comic-derived names (see 1.4).

## 1.2 Patterns that work

- **Folk name plus plain noun**: Bog Iron, Cold Iron, Elf-shot, Kobold Ore. Players can read the noun.
- **Place or origin**: Sidhe-silver, Annwn pitch. Use sparingly; each needs a one-line tooltip.
- **Real element and mineral names for real things** (copper, tin, lead, silver, nickel, cobalt, antimony, quicksilver). Several are already folklore: cobalt from the kobold, nickel from Nickel the mine sprite [S6][S11]. Do not invent "-ium" elements.
- **Dual naming for human-world imports.** The engineer calls the item by its real name (Steel, Spring, Lens). The tooltip gives what the fae call it ("hard-iron that sings", "the coiled wish"). This is the cheapest way to make the merchant feel like a bridge between two vocabularies, and it needs only lang strings.
- **Readability**: two syllables or a plain English compound beat obscure Gaelic. Put the Gaelic or Norse root in the tooltip, not the item name.
- **Technology ceiling for imports: roughly 1900.** Steel, springs, lenses, magnets, rubber, coal, oil, salt, printed paper, clockwork. No plastics, no semiconductors, no radio. (Create's `create:electron_tube` is the one tube-era item the pack already has; Section 6 suggests a rename.) Metals limited to those known before 1800: gold, silver, copper, iron, lead, tin, quicksilver, zinc, cobalt, nickel, manganese, arsenic, antimony, bismuth.

## 1.3 Folklore facts the design leans on (fetched unless marked)

- Cold iron is a protection against fairies; rowan is sacred to them and a charm tree; church bells, St John's wort and four-leaf clovers are protective charms; fairy riders nonetheless wear bells; fairy gold turns to leaves, gorse blossom or cakes; baked goods, cream and butter are offerings; Scottish fairies divide into the Seelie and Unseelie Courts [S1].
- Knockers beckoned miners toward rich tin veins, then warned of collapse; miners left the last bite of their pasty; the Welsh counterpart is the coblyn [S5].
- Cobalt ore is named for the mischief of mine kobolds (Grimm, via Wikipedia) [S6]; nickel is named for Nickel, the sprite that "spoiled the copper" in kupfernickel [S11].
- The Tuatha De Danann include Goibniu the smith, Dian Cecht the physician who made King Nuada a silver arm, and four treasures (cauldron, spear, stone, sword of light); the sidhe mounds are doorways to the Otherworld [S7].
- The dwarves (dvergar) made Draupnir, Gullinbursti, Mjolnir and Gleipnir. Gleipnir was made of the sound of a cat's footfall, a woman's beard, the roots of mountains, a bear's sinews, a fish's breath and bird spittle, after two iron chains failed [S8][S12].
- Elf-shot: pains blamed on elf arrows; Neolithic flint arrowheads were thought to be elf arrows, kept as amulets (sometimes silver-mounted) and used in folk medicine [S13].
- Orichalcum: Greek "mountain copper"; Plato's Critias ranks it just behind gold; numismatists use the name for the Roman brass alloy; Gela shipwreck ingots are about 75-80% copper and 15-20% zinc, which is brass [S4]. That makes Create's brass a ready-made orichalcum.
- Bog iron: formed by iron-bearing groundwater and bacteria, mostly goethite and limonite; smelted in bloomeries to a spongy bloom full of slag that is hammered into wrought iron; 10-20% Fe yield by mass historically; renewable ("the same bog can be harvested about once each generation") [S2]. That reads like a description of Ore Growth.
- Adamas is Greek for "indomitable"; Hesiod gives Cronus a sickle of it [S9].
- Jarnvidr ("Iron Wood") is a Norse forest in the Voluspa [recall]; ironwood is also a real hard timber. Kipling's rhyme "Oak, Ash and Thorn" (Puck of Pook's Hill, 1906) names the three fairy trees [recall]. "Glamour" entered English from Scots, via Walter Scott [recall].

## 1.4 Names and phrases to avoid, and why

I am not a lawyer. The pack is private (author, friends, fiance), so risk is small; the rule is cheap to follow and keeps a later public release possible.

| Avoid | Why | Use instead |
|---|---|---|
| unobtainium, vibranium, dilithium, kryptonite, beskar, tiberium, elerium and kin | Modern fiction and film; the brief bans them | A folklore or classical name (1.5) |
| **adamantium** | A comic-book neologism (adamant plus "-ium") [S9] | **Adamant** (classical: Hesiod and Plato; public domain) |
| **mithril, mithral, mythril** | Coined by Tolkien from Sindarin "mith" and "ril" [S3]. Middle-earth Enterprises holds merchandising and games rights to many Tolkien names [S10]; my search found no registration for the word itself (unconfirmed either way). Derivative games use it everywhere (D&D "mithral", Final Fantasy "mythril"), so a pack using it also reads as derivative | **Sidhe-silver** or **Argetlam** (1.5) for the "light, strong, silvery" niche |
| "Elven steel", "Elvish", "Mallorn", "Ent", "Hobbit", "Balrog", "Silmaril", "Palantir" | Tolkien-coined or Tolkien-flavoured | "Fae", "faerie", "Sidhe", "Gloaming" |
| "Pixie dust" or "fairy dust" as a branded concept | Popularised by Barrie's Peter Pan (UK rights held in perpetuity by Great Ormond Street Hospital; from general knowledge, unverified) and Disney's Tinker Bell | The pack already has `modestmagic:stardust`; use "glamour" or "gloaming" for new essences |
| "Titan", "Valyrian", "Hylian" and similar proper nouns from fiction | Fiction | Folklore equivalents |
| Plastics, silicon, "circuit", "battery" | Breaks the ~1900 ceiling and the clockwork aesthetic | Rubber, gutta, shellac, amber; "valve", "movement", "escapement" |

## 1.5 Candidate name palette

- **Realm metals**: Bog Iron (regional folk name, plain), Sidhe-silver (the sidhe mounds, Nuada's silver arm [S7]), Argetlam (Nuada Airgetlam, "silver arm" [S7]; medical-grade silver), Gloam-gold or Fairy Gold (the unreliable coin [S1]), Orichalcum (Create's brass [S4]), Adamant (Unseelie top tier [S9]), Starfall Iron (meteoric iron-nickel, "iron from the sky" [recall]), Kobold-cobalt, Nickel.
- **Stone and crystal**: Elf-shot (flint), Specularis (Roman translucent gypsum windows, "lapis specularis" [recall]), selenite (Greek "selene", moon), Rock Crystal (scrying), Amber (Greek "elektron"), Brimstone (a BOP block already in the pack).
- **Craft words**: bloom, slag, fettle, cementation, crucible (wootz: Indian crucible steel; Damascus), temper, escapement, mainspring, gossamer, rushlight, retting, scutching, grist.
- **Titles for nobility goods (S3)**: Gloaming (twilight), Hollow Hill, Annwn, Mag Mell, Unseelie, Seelie.

---

# 2. The spine: iron is the fae's poison

This is a suggestion, not a decision. It is the one idea that lets most of the catalogue hang together, and every point is supported by the folklore in 1.3 plus the story the author gave.

- **Folklore says cold iron harms fae [S1]; the story says the realm has no steel and needs a merchant to ferry human goods.** Join them: the realm's own iron is **bog iron**: soft, impure, "tamed" by the realm and tolerated by fae. True iron and steel are human-world **cold iron**: hard, honest and toxic to fae. That is why (a) the realm has no steel, (b) the merchant needs a human partner, (c) fae nobles are fascinated by clockwork and cold-iron goods but cannot make them, (d) the Stage 4 war turns on weapons the fae cannot forge or touch, and (e) "medicine" includes treating iron sickness as well as ordinary wounds.
- **Gameplay hook (cheap, KubeJS only, optional)**: a `#faetouched:cold_iron` item tag; fae-aligned mobs take bonus damage from it; Stage 4 factions diverge on it. Bog iron tools are not in the tag, so Stage 1 tools never trouble anyone.
- **Material lineages**, as a sorting rule for every new item:
  - *Realm-born* (fae-safe): peat, bog iron, bronze, tin, silver, crystals, wood, herbs, honey, glass.
  - *Human-born* (cold): steel, cold iron, springs, rubber, coal, oil, salt, magnets, printed manuals, ground lenses.
  - *Mixed* (made by the player from both): orichalcum, clockwork movements, war goods.
- **Realm supply is deliberately partial.** Missing locally: steel, coal and oil (fossil fuels), rubber, magnets, ground optics, bulk salt, printed paper. Present locally: peat, charcoal, bog iron, copper, zinc, gold, tin, honey, wood, flax, herbs. This is a cheap, honest reading of "much is missing" and matches stage 2 in `knowledge/design/vision.md`.
- **Tool and armour ladder** (Section 6 has the mechanics):

| Tier | Stage | Material | How easy |
|---|---|---|---|
| Wood, flint ("elf-shot"), stone | S1 | Vanilla | trivial |
| Bog iron (the vanilla "iron" tier, renamed) | S1 | Nodules, furnace, hammer | 3 nodules for a pickaxe (Section 7) |
| Gold (vanilla) | S1+ | unchanged | |
| Bronze (new tier; vanilla 1.21.1 has no copper tools) | S2 | Copper plus tin | optional side tier |
| Steel (new tier) | S3 | Crucible steel | factory output; never required for survival |
| Diamond (vanilla) | S3 | unchanged | |
| Adamant (the vanilla "netherite" tier, renamed) | S4 | Unseelie lands | late, as in vanilla |

---

# 3. Catalogue

Conventions: "EXIST" entries use an item the pack already has (ID verified, 9.2); "rename" means lang-only (resource pack `assets/<mod>/lang/en_us.json` override, or KubeJS client lang) plus an optional reskin by the author. NEW means a proposed item, block or fluid. "Chain" names recipe types from the legend at the top; ratios are proposals. Tags in backticks are existing tags unless marked NEW.

## 3.1 Ferrous: the Iron and Steel family (FE)

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| FE01 | Bog Ore (block) NEW `faetouched:bog_ore` | Bog iron lies under peat, precipitated by iron bacteria [S2] | WG patches in bog, swamp and peat biomes, shovel-mineable (S1); the Ore Growth host block (Section 4) | Placing it where the crystals grow is the whole renewable-iron loop; drops 1 Bog Nodule when mined |
| FE02 | Bog Nodule: `minecraft:raw_iron`, rename | "pea-sized nodules from under the peat" [S2] | OG stage 3-4 drops (S1); mining Bog Ore | Keeps tag `c:raw_materials/iron`, so Create's crushing still applies; furnace to Bloom; or crushing wheel |
| FE03 | Washed Nodule NEW | Prospectors followed reddish water; nodules were washed free of peat [S2] | CRAFT: nodule, splashing (fan through water) 1:1 (S1) | Optional step; washed nodules smelt with half the slag (flavour for the "impure" mechanic); also a first reason to build a fan |
| FE04 | Crushed Bog Ore: `create:crushed_raw_iron`, rename | Bloomery ore preparation [S2] | CRAFT: crushing wheel (S1) | `create:crushing`: nodule gives 1 crushed (Create's raw-item rate); ore block gives 1.75 (existing rule); smelt or fan-blast to ingot |
| FE05 | Iron Bloom NEW | A bloom is the spongy iron-and-slag mass from a bloomery [S2] | CRAFT: nodule, smelt or campfire (S1) | Needs the Smith's Hammer (below) to become an ingot; byproduct Slag |
| FE06 | Bog Iron Ingot: `minecraft:iron_ingot`, rename | Wrought bog iron [S2] | CRAFT (S1) | Vanilla tools, armour, buckets, shears, rails, hoppers and the Create S1 machine parts all keep working on it; tag `c:ingots/iron` |
| FE07 | Bog Iron Nugget: `minecraft:iron_nugget`, rename | as FE06 | CRAFT (S1) | `create:andesite_alloy` (crafting and mixing), nails, tag `c:nuggets/iron` |
| FE08 | Bog Iron Sheet: `create:iron_sheet`, rename | as FE06 | CRAFT: pressing an ingot (S1) | Create parts (whisk, propeller, saw): tag `c:plates/iron` |
| FE09 | Bog Slag NEW | Slag is the glassy impurity driven out of the bloom [S2] | Byproduct of hammering a bloom and of crushing (S1) | milling gives Slag Meal (basic-slag fertiliser, real; feeds `create:tree_fertilizer`-style recipes); compacting gives Slag Block (decor); in factories Slag is recovered for flux |
| FE10 | Black Wad (bog manganese) NEW | Manganese oxide occurs with bog iron (general geology, [recall]) | OG secondary drop, 10-15% at stage 4 of bog crystals (S2) | milling to Manganese Powder: steel flux and desulphuriser (spiegeleisen idea, [recall]), glass decolouriser, black pigment |
| FE11 | Sound Iron NEW | "Sound" iron is slag-free iron [recall] | FACT: Refining Hearth, Hearth Charge (S3) | Bog iron is cold-short and hot-short (impure); Sound Iron is the only iron steel can be made from, and springs need it. Ratio in Chain 1 |
| FE12 | Cold Iron Ingot: `createdeco:industrial_iron_ingot`, rename | Cold iron wards off fae [S1] | MERCH consignment 1 (S2) | Tag `c:ingots/industrial_iron`. Cuts, springs and precision parts; not needed for survival tools |
| FE13 | Cold Iron Nugget: `createdeco:industrial_iron_nugget`, rename | as FE12 | MERCH (S2) | andesite alloy alternative, rivets |
| FE14 | Cold Iron Sheet: `createdeco:industrial_iron_sheet`, rename | as FE12 | CRAFT: pressing (S2) | Gate for deployer, mechanical crafter and arm (Section 6) |
| FE15 | Steel Ingot NEW (dual name: "hard-iron") | Crucible steel: Indian wootz, "Damascus" [recall] | MERCH starter stock (S2); FACT: Crucible Works (S3) | tag NEW `c:ingots/steel`. Steel tier tools, gears, springs, rails, war goods |
| FE16 | Blister Steel NEW | Cementation: iron bars packed in charcoal for days (17th-century "blister steel", [recall]) | FACT: Cementation Works, Cementation Pack (S2-3) | One step below crucible steel; usable for edge tools and as Crucible Charge input |
| FE17 | Steel Plate NEW | as FE15 | CRAFT: pressing steel ingot (S3) | NEW tag `c:plates/steel`: casings, boilers, armour |
| FE18 | Steel Rod NEW | as FE15 | CRAFT: cutting (saw), 1 ingot gives 2 rods (S3) | Axles, pistons, needles; NEW tag `c:rods/steel` |
| FE19 | Spring Steel Strip NEW | Tempered steel [recall] | CRAFT: steel plate, seq: press, spout water quench (S3) | Springs (CP06) when the merchant's stock runs out |
| FE20 | Starfall Iron NEW | "Iron of heaven": meteoric iron-nickel used before smelting; Egyptian "iron from the sky" [recall] | NOBLE rare (S3); COE "Skyfall Scar" vein, very rare (S4) | Edge metal for the best blades, astrolabe and tuning-fork class goods; alloys with adamant |
| FE21 | Adamant Shard: `minecraft:netherite_scrap`, rename | Adamas, the unbreakable [S9] | OG on ancient debris (default recipe exists, [S14]); COE netherite vein (S4) | 4 shards plus 4 gold make Adamant Ingot (vanilla recipe) |
| FE22 | Adamant Ingot: `minecraft:netherite_ingot`, rename | as FE21 | CRAFT (S4) | Adamant tools and armour (vanilla netherite stats), drill bits (`createoreexcavation:netherite_drill`), war plates |
| FE23 | Adamant-faced Plate NEW | Hesiod's adamant sickle [S9] | FACT: Great Forge (S4) | Billet: steel plate plus adamant ingot; armour and shield facing for the war |
| FE24 | Smith's Hammer: `createdieselgenerators:hammer` (EXIST, verified) or a new tool | Goibniu, smith of the Tuatha De Danann [S7] | EXIST (S1) | The one non-machine step: `createdieselgenerators:hammering` of a Bloom gives 1 ingot (the shipped hammering recipes, such as `hammering/iron_sheet.json`, take an ingot tag and give a sheet; a second slag output is unchecked). The same hammer already makes iron, copper, brass and gold sheets by hand |

## 3.2 Non-ferrous metals and alloys (NF)

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| NF01 | Copper family: `minecraft:raw_copper`, `copper_ingot`, `create:crushed_raw_copper`, `create:copper_sheet`, `create:copper_nugget` | Bronze Age metal [recall] | EXIST; WG vanilla ore (S1) | Pipes, casings, bronze; COE "Red Lode" at S3 for bulk |
| NF02 | Gold family: `minecraft:gold_ingot`, `create:golden_sheet`, `create:crushed_raw_gold` | Fairy gold is unreliable [S1] | EXIST; WG (S1) | Gold plates (steam engine, whistles), electrum, Adamant crafting, coin metal |
| NF03 | Zinc family: `create:zinc_ingot`, `create:raw_zinc`, `create:zinc_nugget`, `create:crushed_raw_zinc`, `createdeco:zinc_sheet` | Brass was made from calamine (zinc ore) plus copper [recall] | EXIST; WG Create zinc ore (S1-2); COE "Calamine Seam" (S3) | Orichalcum, andesite alloy alternative |
| NF04 | Tinstone (raw tin) NEW | Knockers beckoned miners toward rich tin veins [S5] | WG on hills and stream beds (S2); COE "Streamtin" vein (S3) | `create:crushing` gives `create:crushed_raw_tin` (EXIST, ID verified) then smelting to Tin Ingot |
| NF05 | Tin Ingot, Tin Nugget NEW | as NF04 | CRAFT (S2) | Bronze, pewter, tinplate, type metal; NEW tags `c:ingots/tin`, `c:nuggets/tin` |
| NF06 | Tinplate NEW | Tinned iron sheet, the basis of the "tin can" [recall] | CRAFT: seq on bog iron sheet: spout molten tin, press (S3) | Cans (TR13), lanterns, roofing |
| NF07 | Bronze Ingot NEW | Celtic Bronze Age [recall] | CRAFT: `create:mixing`, 3 copper plus 1 tin gives 4 (S2; the heat requirement is dropped, see 6.3) | Bearings and gears (CP04), bronze tools (optional tier), sheets. NEW tag `c:ingots/bronze` |
| NF08 | Bell Bronze NEW | Church bells protect against fae; fairy riders still wear bells [S1] | CRAFT: mixing, 2 copper plus 1 tin gives 3 (S2; heat dropped, see 6.3) | Bells, chimes, `create:desk_bell`-class trinkets (TR03) |
| NF09 | Galena NEW | Lead-silver ore [recall] | WG hills (S2); COE "Galena Seam" (S3) | crushing: 1 `create:crushed_raw_lead` plus 30% `create:crushed_raw_silver` (both EXIST) |
| NF10 | Lead Ingot, Nugget, Sheet NEW | as NF09 | CRAFT (S2) | Flint glass (FI05), seals, roofing, type metal, weights |
| NF11 | Silver Ingot, Nugget, Sheet NEW | Silver mounted elf-shot amulets [S13]; Nuada's silver arm [S7] | CRAFT from galena by-product or OG silver wire (S2) | Mirrors, jewel settings, electrum, medicine; fae-safe "clean" metal |
| NF12 | Sidhe-silver NEW | Sidhe mounds as Otherworld doors [S7] | NOBLE only (S3) | Silver that has "lain a century in a hollow hill"; finite rare input for Argetlam and noble-grade goods. The light, strong, silvery niche people fill with mithril |
| NF13 | Argetlam NEW | Nuada Airgetlam: silver arm made by Dian Cecht [S7] | FACT: silver, a little Sidhe-silver and tin in the Apothecary Forge (S3-4) | Surgical instruments, prosthetic parts, medicine factory casing |
| NF14 | Electrum NEW | Pale natural gold-silver, Greek "elektron" [recall] | CRAFT: mixing heated, 1 gold plus 1 silver gives 2 (S3) | Tuning forks (CP21), noble coin, Adamant alternative recipe input |
| NF15 | Pewter NEW | English tin craft, hardened with antimony [recall] | CRAFT: mixing heated, 9 tin plus 1 antimony gives 10 (S3) | Tableware tribute (TR12); cdg-cast in a mold |
| NF16 | Stibnite (antimony) NEW | Ancient kohl [recall] | WG minor with galena (S3); COE as a 10% byproduct of Galena Seam | Pewter, type metal |
| NF17 | Type Metal NEW | Lead-tin-antimony alloy of movable type [recall] | CRAFT: mixing heated, 4 lead plus 1 tin plus 1 antimony gives 6 (S3) | cdg-cast into Type Forme (FI09): printing. NEW tag `c:ingots/type_metal` |
| NF18 | Kupfernickel (nickel ore) NEW | Nickel the mine sprite spoiled the copper [S11] | WG mountains (S3); COE "Nickel's Lode" (S3) | crushing gives `create:crushed_raw_nickel` (EXIST), smelting gives Nickel Ingot |
| NF19 | Nickel Ingot NEW | as NF18 | CRAFT (S3) | Steel alloy additive (hardness), "German silver" (copper, zinc, nickel) cutlery for nobles, Starfall alloy |
| NF20 | Kobold Ore (cobalt) NEW | Cobalt is named for kobolds; its fumes were blamed on them [S6] | OG blue crystals on Kobold Ore (S3); COE | crushing gives Kobold Grit, smelting gives Cobalt Ingot plus 30% White Arsenic (poison, pesticide) |
| NF21 | Cobalt Ingot NEW | as NF20 | CRAFT (S3) | 8% in Crucible Charge makes "kobold steel" for drill bits and cutters; blue glass |
| NF22 | Smalt (cobalt blue) NEW | Cobalt-blue glass pigment, [recall] | CRAFT: milling cobalt-glass or ingot (S3) | Blue glass, paint palette item, noble dye |
| NF23 | Cinnabar and Quicksilver NEW (fluid) | Alchemical "quick silver" (classical) [recall]; `create:crushed_raw_quicksilver` already exists in the pack | WG badlands (S3); COE | Silvering mirrors, gold amalgam (+50% gold in mixing), barometers; not a medicine |
| NF24 | Orichalcum: Create brass (`create:brass_ingot`, `brass_nugget`, `brass_sheet`, `brass_block`, `brass_casing`), rename | Brass is the historical orichalcum [S4] | EXIST; CRAFT: `create:mixing`, 1 copper plus 1 zinc gives 2 (S2; Create's own rule is `heated`, see 6.3) | Casings, deployers, mechanical crafters, drilling machine. A lang-only rename gives the pack its orichalcum |
| NF25 | Andesite Alloy: `create:andesite_alloy` | None needed (rename optional: "Cairn Alloy") | EXIST; CRAFT: andesite plus bog iron nugget, or zinc nugget (S1) | All Create S1 parts; unchanged |
| NF26 | Litharge NEW | Lead oxide from cupellation; the flux of flint glass (general) | FACT: Cupellation Hearth (S3) | Flint glass (FI05, Chain 4); also a glaze ingredient |

## 3.3 Minerals, crystals and stone (MN)

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| MN01 | Flint ("Elf-shot"): `minecraft:flint` | Flint arrowheads were thought to be elf arrows, kept as amulets [S13] | EXIST; gravel (S1) | The Stage 1 tool tier below bog iron; `farmersdelight:flint_knife` (ID verified); Smith's Hammer head. Tooltip the lore on the vanilla item |
| MN02 | Limestone: `create:limestone` and the `limestone` Create Cobblestone generator type | Mortar, flux (general) | EXIST; WG, plus renewable by `createcobblestone` generator type (S1-2) | smelt or blast gives Quicklime (MN03) |
| MN03 | Quicklime NEW | Burnt lime [recall] | CRAFT: smelt or blast limestone, chalk or shells (S2) | Steel and refining flux, mortar, soap and tanning; slaking by `amendments:cauldron_crafting` with water gives Slaked Lime |
| MN04 | Chalk: `regions_unexplored:chalk` (block item) | Whiting [recall] | EXIST; WG (S1) | Soft lime source, blackboard chalk |
| MN05 | Selenite (Specularis) NEW | Lapis specularis: translucent gypsum panes in Roman windows [recall]; "selene", the moon | OG crystals on a gypsum host block (S1-2) | cutting (saw) gives Specularis Panes, the pre-glass window; calcining gives Plaster (casting molds); crude lens blank |
| MN06 | Rock Crystal NEW | Scrying crystals (Dr Dee, Celtic seers) [recall] | OG on a quartz-bearing host, or COE "Crystal Hollow" (S2) | sandpaper polishing (`create:sandpaper_polishing`, as rose quartz does) gives Polished Crystal, then seq to Ground Lens |
| MN07 | Rose Quartz: `create:rose_quartz`, `create:polished_rose_quartz` | Create item | EXIST; Create recipe is nether quartz plus 8 redstone, so Unseelie-lands gated (S3) | Feeds `create:electron_tube` (CP18). Option: add an overworld recipe from Rock Crystal plus redstone to bring valves into S2 |
| MN08 | Amethyst: `minecraft:amethyst_shard`, `amethyst_cluster` | Chimes and charms (general) | EXIST; geodes (S2) | Jewel Bearings (CP09), `chimes:amethyst_chimes`, Modest Magic altar items |
| MN09 | Salt (coarse) NEW | Salt is a widespread folk protection [recall; not in S1] | MERCH sacks (S2); later OG salt crystals on `biomesoplenty:dried_salt` (a block, verified) pans (S3) | mixing with water gives Brine; Potash, Soda; curing (food, leather); market preserved goods |
| MN10 | Potash (lye) NEW | Wood-ash leaching, "pot-ash" [recall] | CRAFT: splashing or mixing `supplementaries:ash` (verified) with water (S2) | Soap, glass flux (FI05), bleaching, tanning |
| MN11 | Sulfur (Brimstone) NEW | "Fire and brimstone" (general); Unseelie lands | milling `biomesoplenty:brimstone` (verified block item) (S3); COE "Brimstone Seam" | Vulcanising rubber (IM01), Greek-fire (FU11), sulfur ointment |
| MN12 | Peat: `biomeswevegone:peat` (block item) | Turf is the Irish and Scottish hearth fuel [recall] | EXIST; WG bogs (S1) | Peat Turf (FU01); also soil |
| MN13 | Kaolin NEW | Cornish china clay [recall] | WG pale clay beds (S2-3) | Porcelain insulators and fine crockery; refractory with fireclay |
| MN14 | Fireclay and Firebrick NEW | Refractory clay [recall] | CRAFT: clay, sand and ground slag, smelt (S2) | Firebrick casings for the metallurgy factory frames; furnace upgrades |
| MN15 | Magnetite Grains NEW | "Leading stone", lodestone [recall]; magnetite is black sand's mineral | CRAFT: splashing `biomesoplenty:black_sand` (verified), 15% (S2) | deploying onto a steel bar makes Bar Magnet (CP14); alt iron source (iron-sand smelting). `minecraft:lodestone` (verified) stays as a decorative block |
| MN16 | Amber NEW | Baltic amber; Greek "elektron" [recall] | WG resin pockets in taiga and swamp (S2); COE "Amber Seam" | sandpaper to Polished Amber (valve and lens mounts, insulation), mixing with plant oil gives Amber Varnish |
| MN17 | Powdered Obsidian and Sturdy Sheet: `create:powdered_obsidian`, `create:sturdy_sheet` | Obsidian points (general) | EXIST; seq `sturdy_sheet` needs lava (Unseelie lands) (S3) | Gate for drilling machine and heavy casings; unchanged |
| MN18 | Lapis and Ultramarine NEW | Ultramarine, "beyond the sea", dearer than gold [recall] | milling `minecraft:lapis_lazuli` (S3) | Painting pigment (`xercapaint`), noble dye, trade luxury |
| MN19 | Create stone types: `create:asurine`, `crimsite`, `ochrum`, `veridium`, `scoria`, `scorchia` | Create content | EXIST | Decoration; candidate host blocks for COE and OG, no lore change |
| MN20 | Black Sand: `biomesoplenty:black_sand` | Iron sand (satetsu) smelted in Japanese tatara [recall] | EXIST; WG (S1) | Magnetite source above; plus a second, optional "tatara" iron route |

## 3.4 Plants, woods and fungi (PL)

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| PL01 | Ironwood: `biomeswevegone:ironwood_planks` and logs | Jarnvidr, the Iron Wood [recall] | EXIST; WG (S1-2) | cutting (saw) gives Ironwood Dowel; Ironwood Bushing (CP03); tool handles; a second tier of woodworking (`#minecraft:planks` Create recipes still accept it) |
| PL02 | Tree Bark: `farmersdelight:tree_bark` | Tanning, tinctures (general) | EXIST; stripping logs (S1) | Tannin for leather (CR02), Willow Tincture |
| PL03 | Willow (BOP and BWG willow) | Willow has long folk-medicine use [recall] | EXIST; WG wetlands (S2) | Bark plus water plus ethanol gives Willow Tincture (fever draught WM09) |
| PL04 | Foxglove: `biomeswevegone:foxglove` | "Fairy gloves", "folk's glove" names [recall] | EXIST; WG (S2) | milling to Foxglove Powder, mixing with ethanol gives Foxglove Tincture: heart tonic (WM10) and poison. Dual-use is the point |
| PL05 | Lavender: `biomesoplenty:lavender` | Herb of home and linen (general) | EXIST; WG (S2) | cdg-dist or mixing for Lavender Water; perfume trade good |
| PL06 | Fairy Slipper: `biomeswevegone:fairy_slipper` | Name only | EXIST; WG (S2) | Posy for offerings and noble gifts (TR06) |
| PL07 | Rowan Berries NEW (needs a rowan bush or tree) | Rowan is sacred to fairies and a charm tree [S1] | PLANT: a KubeJS crop-block bush plus a datapack placed feature (S2); not in the pack today (BOP/BWG plank lists contain no rowan; Regions Unexplored not checked) | Rowan Salve (WM07, iron-burn remedy), charm wreaths |
| PL08 | St John's Wort NEW | Listed as an effective charm [S1] | PLANT flower (S2-3) | Salve base, trinket |
| PL09 | Flax: `supplementaries:flax`, `flax_seeds`, `flax_block` | Spinning folk are common in fairy tales [recall] | EXIST; farmed (S1-2) | Linen chain (Chain 7), linseed oil for CDG plant oil, paper rags |
| PL10 | Cattail and Reed: `biomesoplenty:cattail`, `reed` | Rushlights, thatch [recall] | EXIST; WG wetlands (S1) | Thatch, fibre, paper fibre; early rushlight if wanted |
| PL11 | Barley: `biomesoplenty:barley` | Bread, ale, offerings (general; baked goods are fae offerings [S1]) | EXIST; farmed (S1-2) | Bread, malt; cdg-ferment to ethanol; Ale |
| PL12 | Weeping Milkcap: `biomeswevegone:weeping_milkcap` | Milkcaps ooze milky latex (mycology); fungi rings are fae [recall] | EXIST; WG (S2-3) | Milkcap Latex (IM01): local rubber without the merchant |
| PL13 | Toadstool: `biomesoplenty:toadstool` | Fairy rings of toadstools [recall; S1 lists no rings] | EXIST; WG (S1) | "Ring-cap": altar and ritual ingredient for the Stage 4 return-gate; flavour |
| PL14 | Glowcane powders: `biomeswevegone:blue_glowcane_powder`, `green_`, `red_`, `yellow_` | Will-o'-the-wisp "wisp-light" (general) | EXIST; farmed (S2-3) | Luminous pigment, wisp-lamp fuel, glass colourant, tribute lamps |
| PL15 | Honeycomb and Honey: `minecraft:honeycomb`, `honey_bottle`, `create:honey` (fluid, verified) | The Otherworld as a "plain of honey" [S7]; mead (Norse) [recall] | EXIST; bees (S1) | pressing or compacting gives Beeswax NEW (candles, seals, polish) plus honey; cdg-ferment gives Mead (ES05) |
| PL16 | Moss and Sphagnum: `minecraft:moss_block` | Sphagnum moss dressed wounds in the First World War [recall] | EXIST; WG, bog moss (S1) | Field Dressing (WM06): moss, linen, silver |
| PL17 | Straw, Canvas, Rope: `farmersdelight:straw`, `canvas`, `rope` | Thatch, sailcloth | EXIST (S1) | Thatch, sails, cordage |

## 3.5 Creature-derived (CR)

No fae-folk mobs are installed (checked modlist 2026-10-23: only Critters and Companions, Creeper Overhaul, Enderman Overhaul, Rotten Creatures and vanilla). Fae-specific drops (brownie hair, pixie wings) need either a mob mod or are proxied by the creatures below.

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| CR01 | Tallow NEW | Rendered fat: candles, soap, grease [recall] | CRAFT: fd-pot, mutton or pork plus water (S1) | Candles, `supplementaries:soap` (verified), early grease for machines, waterproofing; gives S1 a non-wood lubricant |
| CR02 | Leather: `minecraft:leather` | Hides (general) | EXIST (S1) | Belts, armour, bellows; tanning optional via `amendments:cauldron_crafting` with bark |
| CR03 | Hide Glue NEW | Bone and hide glue (general) | CRAFT: mixing bones and water (S2; heat dropped, see 6.3) | Laminates, bookbinding, sandpaper, `create:super_glue`-class parts |
| CR04 | Spider Silk: `crittersandcompanions:silk`, `silk_cocoon` | Gossamer, fairy cloth [recall] | EXIST; critter drops (S2) | Gossamer Thread (milling then spinning), filters, noble cloth |
| CR05 | Wisp-thread: `biomesoplenty:glowworm_silk` | Wisp-light (general) | EXIST; glowworm caves (S2-3) | Luminous thread for tribute lamps and cord |
| CR06 | Dragonfly Wing: `crittersandcompanions:dragonfly_wing` | Fairy wings are a Victorian image, not older folklore [recall] | EXIST; critter drops (S2-3) | Iridescent film, lace, altar item |
| CR07 | Pearl and Clam: `crittersandcompanions:pearl`, `clam` | Nacre (general) | EXIST; coasts (S2) | Pearl powder (polish, cosmetic), inlay, noble tribute |
| CR08 | Snail Slime: `crittersandcompanions:snail_slime_bottle` | Mucilage (general) | EXIST (S1) | Adhesive for early Create glue parts |
| CR09 | Feather and Quill: `minecraft:feather` | Quills (general) | EXIST (S1) | Fletching, pens |
| CR10 | Ink Sac: `minecraft:ink_sac` | Ink (general) | EXIST (S1) | Printing Ink (ES), painting (`xercapaint`) |
| CR11 | Wool and Woolen Cloth: `minecraft:wool`, `multibeds:woolen_cloth` | Textiles | EXIST (S1) | Cloth goods, hammocks, blankets |
| CR12 | Linen Cloth NEW | Flax cloth [recall] | CRAFT: flax chain (S2) | Dressings, sails, tribute bolts, paper pulp from rags |
| CR13 | Gossamer Cloth NEW | Gossamer [recall] | CRAFT: seq from Gossamer Thread (S3) | Noble tribute, filters, medical gauze |
| CR14 | Enderman Tooth and Veil Pearls: `endermanoverhaul:enderman_tooth`, `ancient_pearl`, `soul_pearl`, `crimson_pearl`, `warped_pearl`, `icy_pearl`, `bubble_pearl`, `corrupted_pearl`, `summoner_pearl` | The edge of the realm, the Veil [recall: "thin places"] | EXIST; Enderman Overhaul variants (S4) | Return-gate materials and Waystones-class items (`waystones:warp_dust`, `warp_stone`) |
| CR15 | Breeze Rod: `minecraft:breeze_rod` (tag `c:rods/breeze`) | Wind spirits (general) | EXIST; Trial Chambers (S3-4) | "Gale-rod": bellows tier for the metallurgy factories (higher blast), fan upgrades |
| CR16 | Blaze Rod: `minecraft:blaze_rod` (tag `c:rods/blaze`) | Unseelie fire | EXIST; Unseelie lands (S3) | Create blaze burners (heated and superheated mixing), steel crucible heat |

## 3.6 Essences and magical goods (ES)

The pack's only magic engine is Modest Magic's altar (`modestmagic:enchanting`, `infusing`, `summoning`). Essences here are ingredients and trade goods, not a power network.

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| ES01 | Stardust: `modestmagic:stardust` | "Fairy dust" is Barrie's, so keep the pack's own name | EXIST; source in Modest Magic not checked (S2-3) | Altar infusing ingredient; noble goods |
| ES02 | Glamour NEW (vial) | "Glamour": fae illusion, a Scots word [recall] | NOBLE payment (S3) | The nobility's coin: altar infusing for noble-grade goods; unlocks "knowledge" recipes. Keep it a payment, not a power system |
| ES03 | Veil-shard NEW | The thin place between worlds [recall] | CRAFT: Veil Pearls at the altar (S4) | Return-gate and the Stage 4 choice; the only material the ending needs |
| ES04 | Ambrosia Honey NEW | Greek ambrosia; the honey Otherworld [S7] | NOBLE (S3) | Medicine base (Argetlam salve), top-tier food, altar |
| ES05 | Mead NEW (fluid) | Norse mead of poetry; Otherworld honey [S7][recall] | cdg-ferment: honey plus water (S2) | Tribute drink; brewing; offering |
| ES06 | Butter and Cream NEW | Cream, butter and baked goods are fae offerings [S1] | CRAFT: mixing `farmersdelight:milk_bottle` (verified) (S1) | Offerings (Stage 1 "hearth" boons if the author wants them), food, grease substitute |

## 3.7 Fuels, fluids and chemistry (FU)

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| FU01 | Peat Turf NEW | Turf fuel [recall] | CRAFT: fd-board or shovel on `biomeswevegone:peat` (S1) | Wet turf burns briefly (400 ticks); campfire_cooking to Dried Turf (1000) |
| FU02 | Peat Charcoal NEW | Peat charcoal [recall] | CRAFT: smelt dried turf (S1) | Bloom smelting fuel; 1600 ticks like charcoal; it is the backbone fuel before coal |
| FU03 | Charcoal: `minecraft:charcoal` | General | EXIST (S1) | As vanilla |
| FU04 | Coal: `minecraft:coal` | Fossil fuel: the realm has none, the merchant brings it (story) | MERCH sacks (S2); COE "Black Seam" (S3); WG coal removed | Steel, coke, blaze alternatives. Vanilla coal ore generation removed (Section 6) |
| FU05 | Coke NEW | Coke for steel [recall] | FACT: Coke Works, Coke Charge (S3) | Crucible Charge carbon; blast heat; byproduct Coal Tar |
| FU06 | Coal Tar NEW (fluid) | Coal-tar chemistry, Perkin's mauve (1856) [recall] | FACT: Coke Works fluid output (S3) | cdg-dist to Creosote (FU07), Pitch, Mauve Dye (noble trade) |
| FU07 | Creosote NEW (fluid) | Wood preservative for railway sleepers [recall] | cdg-dist of Coal Tar (S3) | Filling a sleeper: `create:sleepers` tag (verified in Create's `track` recipe) becomes Creosoted Sleeper. Trains gate here |
| FU08 | Crude Oil: `createdieselgenerators:crude_oil` (fluid, bucket verified) | Fossil fuel (story) | MERCH barrels (S2); COE extractor reservoir (S3-4); CDG chunk oil disabled by config | cdg-dist gives diesel, gasoline, naphtha |
| FU09 | Plant Oil, Ethanol, Biodiesel, Diesel, Gasoline (fluids, all verified) | CDG | EXIST; plant oil from flax (S2), ethanol from barley (S2), diesel and gasoline by import then distillation (S2-3) | Diesel engines; `createliquidfuel` blaze burner data map |
| FU10 | Asphalt and Pitch: `createdieselgenerators:asphalt_block` | "Annwn pitch" (name only) | EXIST; cdg-dist residue (S3) | Roads, waterproofing, creosote companion |
| FU11 | Naphtha (Greek fire base) NEW (fluid) | Greek fire [recall] | cdg-dist from crude (S3-4) | With sulfur: `create:filling` into `createdieselgenerators:canister` (verified) for Greek-Fire Canisters; `chemical_sprayer` is the native flamethrower (WM03) |
| FU12 | Lubricating Oil NEW (fluid) | Mineral lubricant [recall] | cdg-dist (S3) | Steel gears and bearings recipes (a real second use for oil) |

## 3.8 Human-world imports (IM)

Most imports are entries elsewhere (cold iron FE12-14, steel FE15, coal FU04, salt MN09, crude oil FU08, springs CP06, movements CP10, lenses CP12, magnets CP14). Two exist only as imports first:

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| IM01 | Rubber (vulcanised) NEW. Dual name: "the stretching resin" | Vulcanisation, 1839 [recall]; fits the ~1900 ceiling | MERCH sheets (S2); local from Milkcap Latex (PL12) plus Sulfur (MN11): mixing heated (S3) | Gaskets and seals (CP15), belts, hoses, boots, rubber-soled gear; gates fluid logistics at S3 |
| IM02 | Printed Manual (I to IV) NEW | Engineering manuals | MERCH (S2); later printed locally in the Print Works (FI09) (S3) | Knowledge items: each unlocks a recipe group via Astages or a Patchouli entry. Suggested volumes: I Assay and Smelting, II Springs and Gears, III Cementation and Steel, IV Optics and Glass |

### Merchant consignment schedule (proposal)

The merchant ferries goods per consignment. What the merchant takes is the pack's builder-track trinkets (TR01-TR07, all existing items) and, later, machine products. This lets a builder-only player still serve the merchant.

| Tier | Opens when (suggested) | Goods | Typical price |
|---|---|---|---|
| M1 (early S2) | First washed-ore batch and a working fan | Cold Iron Ingot x8, Cold Iron Nugget x16, Coal x32, Salt x16, Printed Manual I | 4 Fairy Lights or a Cuckoo Clock, or Create products (Bog Iron Sheet x16) |
| M2 (mid S2) | Delivered a clockwork or music trinket | Steel Ingot x4, Spring x8, Steel Wire spool x4, Rubber x8, Crude Oil barrel, Printed Manual II | Bell Bronze chimes, a Lute, a canvas painting, Lavender Water |
| M3 (late S2) | Delivered a bulk order (first multi-step chain) | Clockwork Movement x2, Ground Lens x4, Bar Magnet x2, Ball Bearing Set x4, Steel Plate x8, Printed Manual III | Tinplate goods, Soap x16, Mead, Orichalcum cuckoo works |
| M4 (S3 entry) | First noble contract accepted | Printed Manual IV, Crown Glass sheets, Sulfur, extra movements; the merchant now trades knowledge for output rather than trinkets | Mass-produced goods (TR08-TR14) |

---

## 3.9 Components: gears, springs, lenses and kin (CP)

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| CP01 | Nails and Rivets (bog iron) NEW | Smith work (general) | CRAFT: 1 nugget gives 4 (S1) | Carpentry; the rivets that casings and frames need, so even early frames cost something small |
| CP02 | Shaft, Cogwheel, Large Cogwheel: `create:shaft`, `cogwheel`, `large_cogwheel` | Create content | EXIST; Create recipes are andesite alloy and planks (S1) | Unchanged: the S1 backbone |
| CP03 | Ironwood Bushing NEW | Ironwood is hard enough for bearings (general) | CRAFT: saw-cut ironwood plus Tallow (S1-2) | Bearings for early casings and the Treen bearing tier; reason to value PL01 |
| CP04 | Bronze Gear and Bronze Bearing NEW | Bronze wears well (general) | CRAFT: cdg-cast mold with Bronze, or cutting (S2) | Mid machinery: Mechanical Bearing, windmill, gearboxes |
| CP05 | Steel Gear NEW | | CRAFT: steel plate, cutting (S3) | Gearboxes, factory casings, clockwork |
| CP06 | Spring NEW. Dual name: "the coiled wish" | Springs drive clocks and traps (general) | MERCH (S2); CRAFT: Spring Steel Strip, seq: deploy strip on rod, press (S3) | Deployer, movement, latches, spring launchers (`supplementaries:spring_launcher`) |
| CP07 | Steel Wire and Wire Rope NEW | Drawn wire (general) | MERCH (S2); CRAFT: cdg-wire on steel rod or plate (S3) | Springs, ropes for gantries and pulleys, filters |
| CP08 | Escapement NEW | Clock escapement (general) | CRAFT: seq: bronze plate, steel pin, jewel (S3) | Movement |
| CP09 | Jewel Bearing NEW | Clock jewels (general) | CRAFT: sandpaper-polished Amethyst (MN08) (S2) | Movement, fine instruments |
| CP10 | Clockwork Movement: `create:precision_mechanism`, rename | The engineer's clockwork | EXIST; MERCH x2 (S2); FACT or seq local (S3) | Create recipe is gold plate, 2 cogs and a nugget through seq (`create:sequenced_assembly`); re-recipe to Bronze Plate, Spring, Steel Gear, Jewel Bearing, Escapement. Downstream Create recipes keep working |
| CP11 | Ball Bearing Set NEW | Steel balls (general) | MERCH (S2); CRAFT: cdg-mold with steel (S3) | Mechanical bearings, gantries, chassis |
| CP12 | Ground Lens NEW. Dual name: "the held daylight" | Ground and polished glass (general) | MERCH x4 (S2); CRAFT: Rock Crystal or crown glass, seq: sandpaper deploy, spout water, press (S3) | Goggles, Vein Finder, spyglass, hourglass, spectacles, heliograph |
| CP13 | Achromatic Lens NEW | Dollond's crown-plus-flint doublet, 1758 [recall] | CRAFT: Crown plus Flint glass lens pair (S3-4) | Telescopes, rangefinders (war) |
| CP14 | Bar Magnet NEW | Steel needles stroked with lodestone (medieval) [recall] | MERCH (S2); CRAFT: `create:deploying` Magnetite or lodestone onto a Steel Rod (S3) | Compass parts, Create Redstone Link and sorters (gate), clutches |
| CP15 | Gasket and Seal NEW | | CRAFT: cutting rubber (S3) | Pumps, tanks, pistons, MMR fluid hatches |
| CP16 | Pressure Gauge NEW | Bourdon gauge, 1849 [recall] | CRAFT: tinplate, spring, lens (S3) | Steam engine and boiler gate; trinket |
| CP17 | Gleipnir Cord NEW | Gleipnir: six impossible ingredients, stronger than iron chains [S8][S12] | CRAFT: Gossamer Thread, Steel Wire, Wisp-thread (S4) | Top-tier rope and cable: gantries, bridge cables, war engines. A myth-true use of soft thread beating iron |
| CP18 | Valve: `create:electron_tube`, rename optional ("Glass Valve") | Tube-era component (Create item) | EXIST; polished rose quartz plus iron sheet (S2) | Gate for mechanical crafter, deployer, arm; see Section 6 re-gating |
| CP19 | Casings: `create:andesite_casing`, `copper_casing`, `brass_casing`, `railway_casing`, `shadow_steel_casing`, `refined_radiance_casing` | Create content | EXIST | Create casings; plus MMR frame blocks `modular_machinery_reborn:casing_plain`, `casing_firebox`, `casing_gearbox`, `casing_reinforced`, `casing_vent`, `casing_circuitry` (verified IDs) as factory frame tiers |
| CP20 | Steel Rail NEW | Railway steel (general) | CRAFT: steel rod and Creosoted Sleeper, seq (S3) | Replaces the iron and zinc nugget steps in `create:track` for trains and outposts |
| CP21 | Tuning Fork NEW | Tuning fork, 1711 [recall] | CRAFT: electrum, cutting and pressing (S3) | Noble goods; "tuned" filler tier for MMR; resonance trinket |

## 3.10 Factory-only intermediates (FI)

Per `knowledge/systems/factories.md`: the intermediate exists only inside the factory (no bypass), the core machine is a real block, and the factory beats its standalone equivalent on ratio. Core machines below are suggestions; whether a bus to core to bus loop works is untested (`knowledge/apis/mmr-structures.md`).

| ID | Name | Core machine (real block) | Gets produced from | Product |
|---|---|---|---|---|
| FI01 | Grist Charge | `create:millstone` | Any milling input batched with water: "grist" is grain to be ground | Meal, flour, powders at 2x standalone rate |
| FI02 | Hearth Charge | vanilla `minecraft:blast_furnace` | Bog iron, Quicklime, Black Wad, Peat Charcoal | Sound Iron plus Slag |
| FI03 | Cementation Pack | vanilla `minecraft:furnace` (long sealed burn) | Sound or bog iron bars packed in charcoal | Blister Steel |
| FI04 | Crucible Charge | vanilla blast furnace with Gale-rod bellows tier | Blister Steel, Sound Iron, Coke, Quicklime, Cobalt | Steel Ingot (kobold steel with cobalt) |
| FI05 | Glass Batch | `minecraft:furnace` or `create:blaze_burner` basin | Sand, Potash, Quicklime; plus Lead for flint glass, Cobalt or Manganese for colour | Crown, Flint and coloured glass sheets and blanks |
| FI06 | Lens Blank | `create:deployer` with sandpaper | Rock Crystal or crown glass blank | Ground Lens, Achromatic Lens |
| FI07 | Coke Charge | `minecraft:smoker` | Crushed coal | Coke plus Coal Tar (fluid hatch) |
| FI08 | Herb Charge | `minecraft:brewing_stand` (`minecraft:brewing`) or `farmersdelight:cooking_pot` | Washed, milled herbs plus ethanol | Tinctures and salves |
| FI09 | Type Forme | `create:mechanical_press` | Type Metal cast forme, Paper, Ink | Printed manuals, almanacs, schematics paper |
| FI10 | Billet | `create:mechanical_press` | Steel Plate, Adamant Ingot, Coke | Adamant-faced Plate, blades, armour plates |
| FI11 | Brine Charge | `create:basin` with fan heat | Salt, water | Brine, Potash, Soda |
| FI12 | Fibre Bale | `create:millstone` | Retted flax | Tow and fibre for linen, paper rags |

## 3.11 Trade goods, currency and knowledge (TR)

The fae are "fascinated by trinkets and human technology" (vision, stage 2). The first group is existing builder-track content, so the fiance can supply the merchant by crafting pretty things, not by automating.

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| TR01 | Fairy Lights: `fairylights:fairy_light`, `moon_light`, `star_light`, `meteor_light`, `witch_light`, `ghost_light`, `tinsel`, `garland` (all verified) | Wisp-light, the fae love lights (general) | EXIST; builder crafting (S2) | M1-M2 merchant price; noble tribute. Zero new content |
| TR02 | Cuckoo Clock: `create:cuckoo_clock`, `create:mysterious_cuckoo_clock` | Clockwork wonder | EXIST (S2) | Merchant price; premium trinket |
| TR03 | Bells and Chimes: `create:desk_bell`, `chimes:glass_bells`, `copper_chimes`, `amethyst_chimes`, `iron_chimes` (verified) | Bells ward fae but riders wear them [S1] | EXIST (S2) | Tribute with a twist: iron chimes are cold iron and sting; an in-game note |
| TR04 | Instruments: `immersive_melodies:lute`, `flute`, `bagpipe`, `vielle`, `handpan` (verified) | Fairy music and pipers (general) | EXIST; crafted (S2) | Merchant and noble tribute |
| TR05 | Paintings: `xercapaint:item_canvas`, `item_canvas_large`, `item_canvas_tall`, `item_canvas_long` | Art (general) | EXIST; the player paints (S2-3) | Noble tribute; a use for Smalt, Ultramarine and Mauve dyes |
| TR06 | Sweets and soaps: `supplementaries:soap`, `candy`, `sugar_cube`; Farmer's Delight pies; Handcrafted crockery | Offerings: baked goods, cream and butter [S1] | EXIST (S1-2) | Merchant price; bulk market goods |
| TR07 | Soft goods: `comforts:hammock_*`, `multibeds:blanket_*`, embroidery thread | Textiles | EXIST (S2) | Tribute |
| TR08 | Clockwork Songbird NEW | Automata (general) | CRAFT: Movement, Gossamer, Feather (S3) | Noble mass order |
| TR09 | Music Box NEW | Tuned steel comb (Swiss, 1796) [recall] | CRAFT: Movement, Steel comb, pinned cylinder (seq) (S3) | Noble mass order |
| TR10 | Spectacles NEW | Spectacles for "their subjects too, so bulk" | CRAFT: Ground Lens plus wire frame (S3) | Noble bulk order |
| TR11 | Mirror NEW | Silvered glass (general) | CRAFT: Crown glass plus Quicksilver or Silver (S3) | Noble order; scrying; heliograph base |
| TR12 | Pewter Tableware NEW | English pewter [recall] | CRAFT: cdg-cast Pewter (S3) | Noble order |
| TR13 | Canned Goods NEW | Canning, 1810 [recall] | CRAFT: Tinplate can, fd-pot food, salt, seal (S3) | Bulk market good and the Stage 4 ration |
| TR14 | Almanac and Pamphlets NEW | Printed word (general) | FACT: Print Works (S3) | Bulk noble order; market good |
| TR15 | Numismatics coins: `numismatics:spur`, `bevel`, `sprocket`, `cog`, `crown`, `sun` (verified) | Currency | EXIST (S3-4) | Market and vendors currency (see `knowledge/systems/stock-demand.md`) |
| TR16 | Fairy Gold (Gloam-gold coin) NEW, design option | Fairy gold turns to leaves, gorse blossom or cakes [S1] | NOBLE payment (S3) | A noble payment that decays into leaf litter after a set time unless bound at the altar into real gold. Costs a KubeJS inventory tick or an item component; marked optional |
| TR17 | Assay Notes (knowledge tokens) NEW | "Deduce the properties of the realm" (vision, stage 1) | Produced by the Stage 1 assay machines (S1) | Each raw material shows its true properties after being assayed once; hooks the ladder in Section 2 to discovery. Design only, no art needed beyond one token |

## 3.12 War and medicine goods (WM)

Stage 4 deliveries. These are products the rulers demand; they are contracts, not necessarily usable weapons.

| ID | Name | Lore basis | Obtained (stage) | Uses and chain |
|---|---|---|---|---|
| WM01 | Cold-iron Blades and Spears NEW (tool tier Steel) | Cold iron harms fae [S1] | CRAFT: Steel Ingot (S3-4) | Weapons the fae cannot forge; tag `#faetouched:cold_iron` |
| WM02 | Steel Bolt Bundles NEW | | CRAFT: steel rod, feather (S4) | Siege-bolt consignments |
| WM03 | Greek-Fire Canister NEW | Greek fire [recall] | CRAFT: `create:filling` Naphtha plus Sulfur into `createdieselgenerators:canister`; use with `createdieselgenerators:chemical_sprayer` and `chemical_sprayer_lighter` (verified) (S4) | Native flamethrower, no Java |
| WM04 | Adamant-faced Plate: see FE23 | | | |
| WM05 | Automaton Core NEW | Automata; the iron golem altar recipe already exists (`modestmagic:summoning`, `iron_golem.json`) | CRAFT: Movement, Steel frame, Glamour (S4) | Altar summoning of a clockwork sentinel (a re-skinned golem): the "machines" in the brief |
| WM06 | Field Dressing NEW | Sphagnum dressings [recall] | FACT: Apothecary (S4) | Moss, Linen, Silver: medicine |
| WM07 | Rowan Salve NEW | Rowan as the fae charm [S1] | FACT: Herb Charge (S4) | Remedy for iron burns; a medicine that only makes sense in this story |
| WM08 | Surgeon's Kit NEW | Dian Cecht's silver arm [S7] | CRAFT: Argetlam instruments (S4) | Medicine for the nobility |
| WM09 | Fever Draught NEW | Willow bark (general) | FACT: Herb Charge (S4) | Bulk medicine |
| WM10 | Heart Tonic NEW | Foxglove (general) | FACT: Herb Charge, strict ratios (S4) | Premium medicine and a poison risk if mis-dosed |
| WM11 | Heliograph NEW | Signal mirror (general) | CRAFT: Mirror, Ground Lens, tinplate mount (S4) | Field signalling goods |

---

# 4. Ore Growth and Ore Excavation

## 4.1 Ore Growth: what it is, versions, data format (confirmed from the 1.2.0 jar)

Primary sources: the NeoForge 1.21 jar downloaded into the scratchpad and unpacked (`oregrowth-1.2.0-neoforge-mc1.21.jar`, 2026-07-21), its bundled recipe files and class strings; the Modrinth API version list; the Modrinth page [S15][S14].

- **Identity.** Modrinth project `psKAO98W` ("Ore Growth"), by SuperMartijn642, mod ID `oregrowth`. License "All Rights Reserved" on Modrinth (the jar's mods.toml says the same), source at https://github.com/SuperMartijn642/OreGrowth [S15]. That repository lists branches `fabric-1.20.2` (default), `neoforge-26.3`, `fabric-26.3`, `neoforge-26.2`, `fabric-26.1`; there is no browsable 1.21.1 branch, so the jar is the primary source for this version.
- **Versions for us.** Eleven NeoForge files tagged Minecraft 1.21 and 1.21.1, `1.0.11` (2024-08-16) to `1.2.0` (2026-07-21). Latest: `oregrowth-1.2.0-neoforge-mc1.21.jar`, https://cdn.modrinth.com/data/psKAO98W/versions/WvdEVXm0/oregrowth-1.2.0-neoforge-mc1.21.jar. Its mods.toml requires `neoforge [21.0.78-beta,)` and `minecraft [1.21,1.21.2)`: NeoForge 21.1.256 satisfies both. Required libraries per Modrinth: SuperMartijn642's Config Lib (`LN9BxssP`, slug `supermartijn642s-config-lib`) and a second project `rOUBggPv` (almost certainly SuperMartijn642's Core Lib: the jar's recipes use `supermartijn642corelib:conditional`; name of `rOUBggPv` not fetched). Neither library is installed. Optional integrations: JEI, Jade, The One Probe.
- **Behaviour (from class strings; confirm in game).**
  - Two blocks: `oregrowth:ore_growth` (stages 1-3) and `oregrowth:complete_ore_growth` (fully grown; separate block since 1.1.6). Crystals attach to faces of a base block, are waterloggable, and are created and grown by random ticks.
  - The crystal block samples the BASE block's sprite and tint (classes `OreGrowthBlockBakedModel`, `baseState`, `sprite`, `tint`; the shipped model files name `block/iron_ore` only as a placeholder). So a crystal on a new ore block looks like that ore without any new model; verify in game.
  - Harvest tool and tier come from the base block's tags (`OreGrowthBlock` references `mineable/*` and `needs_*_tool`), so a shovel-mineable Bog Ore grows shovel-harvestable crystals.
  - 1.2.0: mining a base block also mines attached crystals; pistons can break crystals for drops (config); Create compatibility improved.
- **Recipe format.** A recipe file `data/<namespace>/recipe/<name>.json` of type `oregrowth:ore_growth`; 137 ship in the jar under `data/oregrowth/recipe/` (vanilla ores, ancient debris, and compat recipes for many other mods). Shape, verbatim from the shipped `iron_ore_growth.json`:

```json
{
  "type": "supermartijn642corelib:conditional",
  "conditions": [ { "type": "oregrowth:default_recipes" } ],
  "recipe": {
    "type": "oregrowth:ore_growth",
    "base": [ "minecraft:iron_ore", "minecraft:deepslate_iron_ore" ],
    "stages": 4,
    "spawn_chance": 0.2,
    "growth_chance": 0.25,
    "drops": [
      { "stage": 4, "item": { "id": "minecraft:raw_iron", "count": 1 } },
      { "stage": 4, "chance": 0.1, "item": { "id": "minecraft:iron_nugget", "count": 1 } },
      { "min_stage": 1, "max_stage": 3, "chance": 0.1, "item": { "id": "minecraft:raw_iron", "count": 1 } }
    ]
  }
}
```

  - `base`: one block ID or a list. Whether a `#tag` is accepted is unconfirmed (the serializer references `TagKey`, but that may be for loot conditions only).
  - `stages`: 1 to 4 (the block's `MAX_STAGES`). `spawn_chance`: chance a crystal appears per random tick on an exposed base block; `growth_chance`: chance a crystal advances per random tick.
  - `drops`: entries with `stage` or `min_stage` plus `max_stage`, optional `chance`, and either `item` (`id`, `count`) or `loot_table`. Loot-table drops carry loot conditions; the recipe viewer strings show match-tool (with enchantment), raining and thundering conditions, so tool-gated or weather-gated drops are possible.
  - The `supermartijn642corelib:conditional` wrapper (conditions `oregrowth:default_recipes`, `supermartijn642corelib:mod_loaded`, `supermartijn642corelib:not`) is only for conditional loading; plain recipe files need no wrapper.
  - Datapack files at the same path as a shipped recipe override it, as with any recipe.
- **Config keys (class strings, file path unconfirmed):** enable default recipes, spawn-chance scalar, growth-chance scalar, "allow piston to bypass tool requirement".
- **Recipe-viewer gap (pillar 5).** The jar ships plugins for JEI, REI, The One Probe and Waila/Jade, but no EMI plugin (`compat/` classes). The pack's viewer is EMI. Check whether the "Crystal Growth" category appears; if not, KubeJS's EMI plugin or a small EMI addon is needed, or the category is documented in a Patchouli page. Unconfirmed.
- **Dependency note.** Two new libraries and an All-Rights-Reserved license: fine for a private pack; ask before any public release.

## 4.2 Proposed use: what grows and what is drilled

Principle: **Ore Growth is the Stage 1-3 renewable garden** (hand-harvested, patient, one-block fields); **Ore Excavation veins are the Stage 3-4 bulk supply** (train-served outposts, drilled, finite or infinite); **factories scale both**. A player should never need an outpost to make survival tools.

Disable the default vanilla recipes through the config key above (or override each shipped file), then add:

| # | Growth | Host block (base) | Stages and chances | Drops | Stage | Notes |
|---|---|---|---|---|---|---|
| OG1 | Bog nodules | `faetouched:bog_ore` NEW | 4 stages; spawn 0.3, growth 0.3 (vanilla iron is 0.2 and 0.25) | stage 4: Bog Nodule x1 (100%) plus x1 (40%), Black Wad (12%); stages 1-3: Nodule 8% | S1 | Shovel-mineable via host tags. The renewable-iron loop, true to "harvested once each generation" [S2] |
| OG2 | Selenite | `minecraft:calcite` (verified) | 4; 0.2, 0.2 | stage 4: Selenite x1 plus 30% x1 | S1-2 | Calcite already occurs in mountains and geodes |
| OG3 | Rock crystal | `faetouched:crystal_stone` NEW | 4; 0.15, 0.15 | stage 4: Rock Crystal x1 | S2 | Needs worldgen of the host in caves |
| OG4 | Tinstone | `faetouched:tinstone_ore` NEW | 4; 0.2, 0.2 | stage 4: Tinstone x1 | S2 | Stage 2 renewable tin before the Streamtin vein |
| OG5 | Native silver | `faetouched:galena_ore` NEW | 4; 0.15, 0.15 | stage 4: Galena x1; stages 2-3: crushed silver 25% (native silver forms wires, [recall]) | S2-3 | The Galena Seam vein later makes it bulk |
| OG6 | Kobold crystals | `faetouched:kobold_ore` NEW | 4; 0.15, 0.1 | stage 4: Kobold Ore x1 | S3 | The blue crystals match the cobalt-blue look |
| OG7 | Salt | `biomesoplenty:dried_salt` (verified block) | 4; 0.25, 0.2 | stage 4: Salt x2 | S3 | Evaporated pans; Brine Flats vein later |
| OG8 | Adamant | `minecraft:ancient_debris` | the shipped default: spawn 0.1, growth 0.05; stage 4 scrap 40%, stage 3 10%, stage 2 5% (verified in `ancient_debris_growth.json`) | scrap, renamed Adamant Shard | S4 | Keep as shipped; the slowest crystal in the pack |

New ore block count for OG: bog_ore, crystal_stone, tinstone_ore, galena_ore, kobold_ore (5 new blocks). Everything else reuses existing blocks.

A caution on tick load: crystals are driven by random ticks on every exposed host block, so a 50x50 bog field means thousands of candidate ticks. Unmeasured; measure when the first recipe exists. Keep fields as patches, not whole biomes.

## 4.3 Ore Excavation: confirmed mechanics (installed 1.6.8)

- Veins are recipes of type `createoreexcavation:vein`; fields (from the shipped `ore_vein_type/coal.json`): `amountMultiplierMin/Max`, `biomeWhitelist`, optional `biomeBlacklist`, `finite` (`default`, `never` or always), `icon`, `name`, `placement {salt, separation, spacing}`, `priority`. `biomeWhitelist` is a biome TAG (the recipe class holds `TagKey<Biome>`/`HolderSet`); all shipped veins use `minecraft:is_overworld` or `minecraft:is_nether`.
- Drilling recipes: `createoreexcavation:drilling` with `veinId`, `drill` (tag `createoreexcavation:drills` or one item), `output [ {id, chance} ]`, `stress`, `ticks`, optional `fluid` (netherite needs lava); fluid reservoirs use `createoreexcavation:extracting` with a fluid output.
- Per-world vein chance settings live in `createoreexcavation-server.toml`, per world, and are copied into `defaultconfigs/` for new worlds (the common config's header says so).
- Gating that already exists: the Drilling Machine is a `create:mechanical_crafting` of 2 brass storage blocks, brass casing, a mechanical drill, brass tunnel, spout, 2 electron tubes, 2 precision mechanisms, 3 sturdy sheets and brass plates (verified in the jar). With Orichalcum, Valve and Clockwork Movement re-gated (Section 6), veins are naturally S3.
- Default veins (verified): coal, copper, diamond, emerald, glowstone, gold, hardened_diamond, iron, lapis, netherite, nether_gold, quartz, redstone, zinc, and a water reservoir.
- Vanilla biome tags confirmed in the 1.21.1 client jar: `is_badlands`, `is_beach`, `is_deep_ocean`, `is_end`, `is_forest`, `is_hill`, `is_jungle`, `is_mountain`, `is_nether`, `is_ocean`, `is_overworld`, `is_river`, `is_savanna`, `is_taiga`. There is NO vanilla swamp, desert or plains tag, so a swamp or wasteland vein needs a custom biome tag listing biome IDs from vanilla and the three biome mods; the dumps hold no biome registry yet (needs a dump).

## 4.4 Proposed vein and outpost plan

Replace the shipped iron vein (bog iron is not a vein) and re-aim the others. All S3 or later unless stated; performance of many outposts is B-012.

| # | Vein (lore name) | Yields | Biome tag (proposal) | Stage | Notes |
|---|---|---|---|---|---|
| V01 | Black Seam (coal) | coal | custom: old forest, dark forest, old-growth taiga | S3 | Fossil fuel outpost; finite |
| V02 | Red Lode (copper) | copper | `minecraft:is_hill`, `minecraft:is_mountain` | S3 | Bulk copper for orichalcum and bronze |
| V03 | Streamtin (tin) | tinstone; chance of amber | `minecraft:is_river` plus custom swamp tag | S3 | Knocker lore [S5] |
| V04 | Galena Seam | galena (lead), crushed silver, stibnite | `minecraft:is_mountain`, `minecraft:is_taiga` | S3 | Three-metal seam: type-metal and pewter supply |
| V05 | Calamine Seam (zinc) | raw zinc | `minecraft:is_badlands`, `minecraft:is_savanna` | S2-3 | Replaces the default zinc vein location |
| V06 | Sun-gold (gold) | raw gold | `minecraft:is_badlands` | S3 | |
| V07 | Nickel's Lode | kupfernickel, kobold ore, white arsenic | `minecraft:is_mountain` (high spacing) | S3 | Mine-sprite lore [S6][S11] |
| V08 | Brine Flats | salt, potash source | `minecraft:is_beach` plus custom dry-biome tag | S3 | Local salt |
| V09 | Amber Seam | amber | custom taiga and swamp tag | S3 | |
| V10 | Crystal Hollow | rock crystal, selenite, amethyst | `minecraft:is_hill` | S3 | Optics supply |
| V11 | Cinnabar Springs | cinnabar | `minecraft:is_badlands` | S3 | Quicksilver |
| V12 | Skyfall Scar | Starfall Iron | custom: badlands or end-edge | S4 | Very rare, always finite; also a noble gift |
| V13 | Brimstone Seam | sulfur, glowstone | `minecraft:is_nether` | S3-4 | Unseelie |
| V14 | Debris vein (netherite, shipped) | adamant shards (needs lava and the netherite drill) | `minecraft:is_nether` | S4 | Keep as shipped |
| V15 | Tar Spring (crude-oil reservoir) | crude oil (fluid, via the Fluid Extractor) | `minecraft:is_badlands` plus custom wasteland tag | S3-4 | Replaces CDG chunk oil, which is disabled by config |
| V16 | Ultramarine Seam (lapis, shipped) | lapis | `minecraft:is_overworld` | S3 | Keep as shipped |

---

# 5. Backbone chains

Eight production lines. Each spans stages and each feeds another. Ratios are proposals meant to be tuned; the pattern is Create's own (a raw item gives 1; an ore block gives 1.75) with factories beating standalone machines, per the design rule in `knowledge/systems/factories.md`. "Module" means a candidate factory module (an MMR machine; engine facts in `knowledge/apis/mmr-structures.md`).

Heat caveat that affects every chain: Create's `heated` and `superheated` mixing, and CDG's `heated` distillation (shipped `distillation/crude_oil.json`: 100 mB crude gives 50 mB diesel and 50 mB gasoline), need a Blaze Burner, which needs a captured blaze from the Unseelie lands (S3). I could not confirm any non-blaze heat source for basins (Create's `passive_boiler_heaters` tag lists campfires, fire, lava and magma, but that tag is for steam boilers). So Stage 2 alloys cannot honestly use `heated` recipes. See Section 6 and open question 5.

## Chain 1: The Bloom Road (iron to steel to adamant)

Spans S1-S4. Feeds: tools (all), Chain 5 (springs, gears, plates), Chain 8 (war). Needs: Chain 3 (peat charcoal, coke), Chain 2 (cobalt, nickel), quicklime.

1. **S1 by hand.** Bog Nodule (OG1) in a furnace with Peat Charcoal gives an Iron Bloom; the hammer (`createdieselgenerators:hammer` via `createdieselgenerators:hammering`, or a new Smith's Hammer) gives 1 Bog Iron Ingot plus 1 Slag. Rate 1.0. A pickaxe costs 3 nodules.
2. **S1 with Create.** Nodule, `create:splashing` (washed), `create:crushing` (1 crushed plus 50% second crushed plus 20% slag), smelt or fan-blast: about 1.5 ingots per nodule (Create's own raw-ore rule is 1.0 and ore blocks 1.75).
3. **S2 imports.** Cold Iron (M1), Steel and Springs (M2). Cold Iron Sheet by `create:pressing`. A rough S2 appetite (deployer, crafter, arm, drill) is about 30 cold ingots against 8 per consignment, so the player buys several consignments and wants local steel: the pressure that drives step 4.
4. **S2-3 Refining Hearth (first metallurgy factory).** Hearth Charge (8 bog ingots, 2 Quicklime, 1 Black Wad, 2 Peat Charcoal) in a blast furnace core gives 6 Sound Iron plus 3 Slag in 400 ticks. Higher filler tiers (Gale-rod bellows) lift yield to 7. No standalone equivalent: Sound Iron cannot be hand-made.
5. **S3 Cementation Works.** Cementation Pack (8 Sound Iron plus 4 Charcoal) in a sealed furnace for 1200 ticks gives 8 Blister Steel. Long and slow, so it wants parallel hatches.
6. **S3 Crucible Works.** Crucible Charge (4 Blister Steel, 1 Coke, 1 Quicklime) gives 4 Steel Ingots plus 1 Slag; add 1 Cobalt Ingot for kobold steel (drill bits and cutters).
7. **Net.** 8 bog ingots become about 6 steel. At machine rate (1.5 ingots per nodule) 8 nodules give 12 ingots, so 12 nodules make 6 steel; at factory rate (2.5) it is about 7.
8. **Springs.** 1 Steel Plate, then seq (spout water quench, press) gives a Spring Steel Strip; 1 strip gives 2 Springs.
9. **S4 Great Forge.** Billet: 2 Steel Plate, 1 Adamant Ingot and 1 Coke give 2 Adamant-faced Plates.

Modules: Refining Hearth, Cementation Works, Crucible Works, Great Forge.

## Chain 2: Bronze, Orichalcum and Bell Metal (non-ferrous)

Spans S1-S4. Feeds: casings and bearings (Chain 5), mirrors and lead glass (Chain 4), tinplate and type metal (Chains 7 and 3), Argetlam (Chain 6, 8), coin metals.

1. **S1** Copper and gold as vanilla; zinc from Create's ore. Crushing wheel rates: 1 per raw, 1.75 per ore block.
2. **S2 orichalcum.** 1 Copper plus 1 Zinc gives 2 Orichalcum (`create:mixing`, Create's brass rule; remove the heat requirement for S2, see Section 6).
3. **S2 tin.** Tinstone from OG4 (S2), then V03 Streamtin (S3). `create:crushing` to `create:crushed_raw_tin`, smelt to Tin Ingot.
4. **S2 bronze.** 3 Copper plus 1 Tin gives 4 Bronze; Bell Bronze is 2 Copper plus 1 Tin gives 3. Bronze Gears and Bearings by `createdieselgenerators:casting` in molds.
5. **S3 lead and silver.** Galena crushed gives lead plus 30% silver. Optional Cupellation Hearth: Lead-silver bullion plus a Bone Ash cupel in a blast furnace core gives 1 Silver plus 3 Litharge: the litharge is the flux for flint glass (Chain 4). A real process that gives the player a reason to refine rather than just smelt.
6. **S3 alloys.** Electrum 1 Gold plus 1 Silver gives 2; Pewter 9 Tin plus 1 Antimony gives 10; Type Metal 4 Lead plus 1 Tin plus 1 Antimony gives 6; German-silver cutlery (copper, zinc, nickel) for noble orders.
7. **S3-4 Argetlam.** 6 Silver plus 1 Sidhe-silver (noble) plus 1 Tin gives 8: the surgical metal. Sidhe-silver is scarce on purpose; it caps how much medicine-grade metal exists until the player has several noble contracts.

Modules: Foundry (alloys; core `create:mechanical_mixer` over a Basin, a candidate), Cupellation Hearth.

## Chain 3: From Peat to Petrol (carbon and fuel)

Spans S1-S4. Feeds: every smelting step (Chain 1), power (diesel engines), rubber (Chain 7), war (Chain 8).

1. **S1** Peat Turf, dried by `minecraft:campfire_cooking`, smelted to Peat Charcoal (1600 ticks, charcoal-equivalent). Vanilla charcoal as always.
2. **S1-2 bio-fuels (all native to Create Diesel Generators, shipped recipes).** Seeds to Plant Oil by `create:compacting` (`compacting/plant_oil.json`, input tag `c:seeds`, 100 mB per craft); fermentables plus bone meal to Ethanol by `createdieselgenerators:bulk_fermenting` (`fermentable.json`: 400 mB per craft); Plant Oil plus Ethanol 1:1 to Biodiesel by `create:mixing` (`mixing/biodiesel.json`). A diesel engine runs on biodiesel by fuel-type datapack. So power exists at S2 without the merchant.
3. **S2 imports.** Coal sacks, a Crude Oil barrel, diesel. Disable CDG chunk oil by config (`Disable normal oil chunks`, `Disable high oil chunks` in `createdieselgenerators-server.toml`, verified keys) so oil is an import until reservoirs.
4. **S3 Coke Works.** Coke Charge (4 crushed coal) in a smoker core gives 3 Coke plus 100 mB Coal Tar. Coke feeds Chain 1.
5. **S3 distillation.** Coal Tar to Creosote plus Pitch; Crude Oil to Diesel, Gasoline and, with new outputs added to the recipe, Naphtha and Lubricating Oil. (The shipped recipe only makes diesel and gasoline.)
6. **S3 sleepers.** Filling a `create:sleepers` item with Creosote gives a Creosoted Sleeper, which `create:track` (via Steel Rail, CP20) then needs: trains cost carbon.
7. **S4.** Naphtha plus Sulfur into a Canister: Greek-Fire (Chain 8).

Modules: Coke Works, a distillation tower (CDG's own multiblock already exists), Brine and Peat works if wanted.

## Chain 4: The Scryer's Glass (glass, crystal and optics)

Spans S1-S4. Feeds: lenses for instruments and tools (Chain 5), spectacles, mirrors (noble trade), signalling (Chain 8). Needs: Chain 2 (litharge, tin, silver, cobalt), potash, quicklime, amber.

1. **S1** Sand to glass (smelt). Selenite crystals from OG2 give translucent Specularis Panes: a window before there is glass.
2. **S2** Rock Crystal (OG3) by `create:sandpaper_polishing` to Polished Crystal. Merchant sells Ground Lenses in M3 as the example of what good optics are.
3. **S3 Glassworks.** Glass Batch: 4 Sand, 1 Potash, 1 Quicklime gives 8 Crown Glass sheets (vanilla smelting gives 4 for 4: factory doubles). Flint glass: 4 Sand, 1 Potash, 2 Litharge gives 6; cobalt or manganese colour it.
4. **S3 Lens Works.** Lens Blank (crown glass or crystal) in a deployer core with sandpaper gives a Ground Lens (about 1 blank to 1 lens, 60% success like Create's seq failure table); Crown plus Flint pair gives an Achromatic Lens.
5. **S3-4 uses.** Spectacles (TR10), Mirrors (TR11: Crown glass plus Quicksilver or Silver), Vein Finder and Goggles gating, Heliograph (WM11).

Modules: Glassworks, Lens Works.

## Chain 5: The Movement (clockwork and precision)

Spans S2-S4. Feeds: the Create gating (precision mechanism is the shared lock), noble automata (TR08, TR09), war automata (WM05). Needs: Chains 1 and 2.

1. **S1** Wood parts: shaft, cogwheel, large cogwheel from andesite alloy and planks; Ironwood Bushing for the better bearings.
2. **S2 imports.** M2 Springs and wire, M3 two Clockwork Movements and Ball Bearing Sets. Two movements are enough to build one deployer, one mechanical crafter and hint at what is possible, not a factory.
3. **S3 local Movement.** Re-recipe `create:precision_mechanism` (a seq today: gold plate, cogwheel, large cogwheel, iron nugget, 5 loops) to Bronze Plate with deploying of Escapement, Spring, Steel Gear and Jewel Bearing, then pressing, 2 loops. Keep the shared failure-table style so a stack of movements has waste.
4. **S3 mass goods.** Songbird, Music Box, Spectacles: each is Movement or Lens plus soft goods; they are the first bulk noble orders.
5. **S4.** Automaton Core: Movement plus 4 Steel Plate plus 1 Glamour at the Modest Magic altar (`modestmagic:summoning`) gives a clockwork sentinel. Gleipnir Cord (Gossamer Thread, Steel Wire, Wisp-thread) is the top cable.

Modules: Movement Works (deployer core), Spring Works.

## Chain 6: Dian Cecht's Well (herb and medicine)

Spans S1-S4. Feeds: Chain 8 (medicine contracts). Needs: ethanol (Chain 3), silver and Argetlam (Chain 2), linen (Chain 7), noble honey.

1. **S1** Moss plus honey poultice by hand (a survival heal). Flavour: knockers, brownies and hobs are offered cream, bread and honey [S1].
2. **S2** `create:milling` on herbs (Create already mills flowers to dyes), tinctures with ethanol by `create:mixing`, decoctions in `farmersdelight:cooking`, potions in the brewing stand.
3. **S3 Apothecary.** Herb Charge (8 washed and milled herbs plus 200 mB ethanol) in a brewing-stand core gives 8 tinctures against 4 per cooking-pot batch.
4. **S4 contracts.** Field Dressing (Moss, Linen, Silver Sheet), Rowan Salve (iron-burn remedy; needs Rowan Berries PL07), Fever Draught (Willow plus Ethanol), Heart Tonic (Foxglove, strict ratios), Surgeon's Kit (Argetlam). Foxglove and the heart tonic carry a poisoning risk, so the same plant is both dose and danger.

Modules: Apothecary (herb charge), Still (cdg-dist of lavender and tinctures).

## Chain 7: Flax to Folio (cloth, rubber, print)

Spans S1-S4. Feeds: linen for dressings (Chain 6), sails, paper for manuals (Chain 5 knowledge), seals for Chain 3, tinplate cans (Chain 2) for rations. Needs: tin, type metal (Chain 2), ink, sulfur (Chain 3).

1. **S1-2 flax.** Flax (PL09) retted by `create:splashing`, then Fibre Bale (FI12) in a millstone gives fibre and tow; spinning to Linen Thread, then Linen Cloth (crafting). Flax seeds double as linseed oil via `compacting/plant_oil.json` (Chain 3).
2. **S2 paper.** Linen rags to `create:pulp` by `create:mixing` (Create's pulp recipe exists), pressed to Paper. Printing Ink by `create:mixing` of ink sacs, water and ash.
3. **S3 Print Works.** Type Metal cast into a Forme by `createdieselgenerators:casting`; Forme plus Paper plus Ink in a press core gives Printed Manuals, Almanacs, and the paper that gates factory schematics.
4. **S2-3 rubber.** M2 Rubber, then local: Milkcap Latex (PL12) plus Sulfur by heated `create:mixing` (S3) gives Rubber; cut to Gaskets and belts.
5. **S3 cans.** Tinplate can plus fd-pot food plus Salt gives Canned Goods (TR13): the bulk market good and the Stage 4 ration.

Modules: Print Works, Spinning and Weaving.

## Chain 8: The Muster (war goods; the capstone)

Spans S4. Consumes every other chain, so the largest frames pay for it.

1. **Weapons.** Steel Bolt Bundles (steel rod, feather), Cold-iron Blades and Spears (steel tool tier), Greek-Fire Canisters (Naphtha plus Sulfur into `createdieselgenerators:canister`; `chemical_sprayer` is the native flamethrower).
2. **Armour.** Adamant-faced Plates (Great Forge billet).
3. **Machines.** Automaton Cores for clockwork sentinels; Heliographs.
4. **Medicine.** Chain 6 contract goods.
5. **Rations.** Canned Goods in bulk.
6. **Contract shape (suggested).** A muster roll names weekly quotas in thousands (for example 2,048 steel bolts, 512 canisters, 128 sentinels, 4,096 rations, 1,024 dressings); each is a standing order that a factory chain must hit, which is where "scale truly matters" comes from. The ratios in Chains 1-7 set how big a frame has to be to hit the roll.
7. **The ending.** The only unique material is the Veil-shard (ES03); it is not needed for victory, only for the return, which fits the choice to stay.

Module: Great Forge, plus every upstream module at scale.

## Interlock summary

| Chain | Takes from | Gives to |
|---|---|---|
| 1 Iron and Steel | 3 (charcoal, coke), 2 (cobalt, nickel), lime, wad | 5, 8, all tools |
| 2 Non-ferrous | 1 (tools), 3 (heat fuels) | 4 (litharge, silver), 5 (bronze), 6 (Argetlam), 7 (tin, type metal), 8 |
| 3 Carbon and fuel | 7 (seeds, flax oil), COE reservoirs | 1 (coke), 7 (sulfur, rubber), 8 (naphtha) |
| 4 Glass and optics | 2 (litharge, cobalt), potash, lime | 5 (lenses), noble goods, 8 (heliograph) |
| 5 Clockwork | 1 (steel), 2 (bronze), 4 (lens) | Create gating, noble goods, 8 |
| 6 Herb and medicine | 3 (ethanol), 2 (silver), 7 (linen) | 8 |
| 7 Cloth, rubber, print | 3 (sulfur, ink), 2 (tin, type metal) | 6, 8, schematics |
| 8 The Muster | all | the ending |

Candidate factory module list (names for factory design later): Refining Hearth (S2-3), Cementation Works (S3), Crucible Works (S3), Foundry (S2-3), Cupellation Hearth (S3), Coke Works (S3), Glassworks (S3), Lens Works (S3), Movement Works (S3), Print Works (S3), Spinning and Weaving (S3), Apothecary (S3-4), Great Forge (S4). That is 13, spread over S2-S4 with 9 in S3 for the "modules arrive" beat (more than a first pass of S3 needs; trim to taste).

---

# 6. Mechanical rework list

Everything below is KubeJS, datapack or resource pack unless flagged. Verified means checked this session in a jar, dump or the Minecraft client jar; "unchecked" means not read.

## 6.1 World generation and ores (datapack)

- **Remove vanilla iron and coal.** Biome modifiers of type `neoforge:remove_features` (file `data/<ns>/neoforge/biome_modifier/<name>.json`, fields `biomes`, `features`, optional `steps`) [S16]. Feature IDs verified in the 1.21.1 client jar: iron `minecraft:ore_iron_upper`, `ore_iron_middle`, `ore_iron_small`; coal `minecraft:ore_coal_upper`, `ore_coal_lower`. Candidates to thin (not remove): `ore_gold`, `ore_gold_lower`, `ore_gold_extra`, `ore_diamond`, `ore_diamond_large`, `ore_diamond_medium`, `ore_diamond_buried`, `ore_redstone`, `ore_redstone_lower`, `ore_lapis`, `ore_lapis_buried`, `ore_copper`, `ore_copper_large`, `ore_emerald`. Create's zinc feature IDs are unchecked (no placed-feature dump exists).
- **Add new ores** with `neoforge:add_features` (needs a configured feature and a placed feature JSON per ore, in `underground_ores` step). New ore blocks (KubeJS startup registry): Bog Ore, Crystal Stone, Tinstone Ore, Galena Ore, Kupfernickel Ore, Kobold Ore, Cinnabar Ore (7). Bog Ore patches go in a custom biome tag of bog, swamp and peat biomes; the dumps hold no biome registry, so a biome dump is needed first (and the biome-mod choice, B-010, changes the list).
- **Modded worldgen risk**: Biomes O' Plenty, Oh The Biomes We've Gone and Regions Unexplored can add vanilla-ore features of their own (BWG has a modified `world_generation.json` in the config folder). Not checked; after removing features, verify in a test world that no iron or coal ore spawns.
- **Old blocks stay registered.** `minecraft:iron_ore`, `deepslate_iron_ore` and `coal_ore` remain in the registry (other mods and the dumps reference them) but stop generating. Use Item Obliterator or Reliable Remover only if they should be hidden too.
- **Create Ore Excavation**: replace the shipped iron vein, re-aim the others (4.4). Vein types are recipes, so `event.remove` or a datapack override at the same path works (assumed; confirm).
- **Create Diesel Generators chunk oil**: set `Disable normal oil chunks` and `Disable high oil chunks` to true (keys verified in `minecraft/config/createdieselgenerators-server.toml`; it is a per-world server config, so copy it into `defaultconfigs/` for new worlds).
- **Renewable stone**: `createcobblestone` generator types already include limestone; add extruder recipes (`create_mechanical_extruder:extruding_type`) for chalk or selenite host blocks if wanted. Both are datapack-only.

## 6.2 Vanilla tools and armour (lang, KubeJS)

- **Rename, do not replace.** Keep `minecraft:iron_*` and `minecraft:netherite_*` IDs and relabel them Bog Iron and Adamant through lang overrides. All of vanilla's and the mods' recipes (hoppers, rails, shears, buckets, Create parts, backpacks, Farmer's Delight knives and so on) keep working, and tags (`c:ingots/iron`, `c:raw_materials/iron`, `c:plates/iron`) stay valid. Verified current tag members: `c:ingots/iron` is only `minecraft:iron_ingot`; `c:plates/iron` is only `create:iron_sheet`; `c:raw_materials/iron` is only `minecraft:raw_iron`; `c:ingots/industrial_iron` exists separately (CreateDeco).
- **Stats.** KubeJS `ItemEvents.modification` (class `ItemModificationKubeEvent`, with `setTier`, `setMaxDamage`, `setAttributeModifiers`, `overrideComponent` verified in the jar) can soften bog-iron durability; `ItemEvents.toolTierRegistry` (verified) registers new tiers; `StartupEvents.registry('item')` has `DiggerItemBuilder`, `SwordItemBuilder`, `ShearsItemBuilder`, `ArmorItemBuilder`, `SmithingTemplateItemBuilder` (verified class names; builder syntax not tested). AttributeSetter (installed) is a datapack alternative for attributes.
- **New tiers**: Bronze (S2, optional) and Steel (S3). Each is 5 tools plus 4 armour pieces. Armour materials via `ArmorMaterialBuilder` (verified class).
- **Gold and diamond unchanged**; the netherite upgrade template is renamed to Adamant by lang; `minecraft:netherite_upgrade_smithing_template` recipe unchanged.
- **Cold-iron damage hook** (optional): KubeJS `EntityEvents.beforeHurt` and `afterHurt` (verified) can add damage when the attacker's weapon is in `#faetouched:cold_iron` and the target is in an entity-type tag of fae mobs. There are no fae mobs yet (3.5), so Stage 1-3 uses vanilla targets (for instance Unseelie-lands piglins) until a mob mod is chosen.

## 6.3 Create and addon re-gating (KubeJS recipes)

Recipes read from the jar (verified): mechanical press = shaft, andesite casing, `c:storage_blocks/iron`; millstone = cogwheel, andesite casing, `c:stones`; mixer = whisk (andesite alloy, `c:plates/iron`), andesite casing, cogwheel; drill, saw and harvester = andesite alloy, iron ingots or plates, casing; encased fan = shaft, casing, propeller (`c:plates/iron`); deployer = `create:electron_tube`, andesite casing, `create:brass_hand`; mechanical crafter = electron tube, brass casing, crafting table; mechanical arm = brass casing, `create:precision_mechanism`, brass plates, andesite alloy; steam engine = gold plate, andesite alloy, copper block; `create:electron_tube` = polished rose quartz, `c:plates/iron`; `create:rose_quartz` = nether quartz plus 8 redstone; `create:brass_casing` = item application of a stripped log and `c:ingots/brass`; `create:brass_hand` = andesite alloy plus 4 `c:plates/brass`; `create:precision_mechanism` = seq on a gold plate (see Chain 5); `create:track` = seq over `create:sleepers` with two iron or zinc nuggets plus pressing; Drilling Machine as in 4.3.

| Gate | Proposed change | Stage |
|---|---|---|
| Andesite alloy, shaft, cogwheel, millstone, crushing wheel, press, mixer, basin, fan, drill, saw, harvester, spout, drain | No change: they already run on bog iron (renamed iron) and copper | S1 |
| Orichalcum (brass) | Keep Create's mixing rule but drop `heat_requirement: heated` for S2 (blaze burners are an Unseelie item); or add a non-blaze heat route | S2 |
| Brass casing and brass hand | Unchanged recipes; now S2 because orichalcum needs zinc and mixing | S2 |
| Valve (`create:electron_tube`) | Re-recipe: Polished Crystal or Polished Amber (overworld) plus Cold Iron Sheet; today it needs nether quartz | S2 |
| Deployer | Add Spring and Cold Iron Sheet to the recipe: the first merchant-gated machine | S2 |
| Mechanical Crafter | Add Cold Iron Sheet and Spring | S2 |
| Clockwork Movement (`create:precision_mechanism`) | Re-recipe the seq to Bronze Plate, Spring, Steel Gear, Jewel Bearing, Escapement; merchant sells 2 at M3 | S2 via merchant, S3 local |
| Mechanical Arm, Drilling Machine, Sample Drill | No recipe change needed: they already need movements (S3) | S3 |
| Track | Seq change: Steel Rail plus Creosoted Sleeper replaces iron and zinc nuggets | S3 |
| Fluid pumps, tanks, spout upgrades | Add Gasket (rubber) | S3 |
| Redstone Link, linked controller, sorters | Add Bar Magnet (unchecked recipes) | S2-3 |
| Speedometer and stressometer | Compass (needs magnet) instead of iron plus redstone (unchecked); optional story beat: compasses spin in the realm until a merchant magnet arrives | S2 |
| MMR casings and hatches | Re-recipe tiers: `casing_plain` bronze and timber, `casing_firebox` firebrick, `casing_gearbox` steel gears, `casing_reinforced` steel plate, `casing_vent` tinplate, `casing_circuitry` movements; hatches by tier (unchecked current recipes) | S2-4 |
| Create Diesel Generators engines, Numismatics, Create Power Loader, Mobile Packages, Stock Ticker and packager | Unchecked | |

Mechanism: `ServerEvents.recipes` with `replaceInput`, `remove`, `custom` and the `ModifyCraftingItem` events (class names verified in the KubeJS jar); `kubejs_create` has schemas for Create types. Whether `replaceInput` works on `create:sequenced_assembly` nested steps is untested; if not, remove and re-add the whole recipe with `event.custom`.

## 6.4 Tags to unify or add (datapack or KubeJS)

- Keep: `c:ingots/iron`, `c:nuggets/iron`, `c:plates/iron`, `c:raw_materials/iron`, `c:storage_blocks/iron` as bog iron. Keep `c:ingots/industrial_iron` and `c:plates/industrial_iron` as cold iron.
- Add item tags: `c:ingots` plus `/steel`, `/tin`, `/bronze`, `/lead`, `/silver`, `/nickel`, `/cobalt`, `/electrum`, `/pewter`, `/type_metal`, `/argetlam`; `c:nuggets/tin` and kin; `c:plates/steel`, `/bronze`, `/tin`, `/silver`, `/lead`; `c:rods/steel`; `c:raw_materials/tin`, `/lead`, `/silver`, `/nickel`, `/cobalt`; `c:gears` or `faetouched:gears` (the pack has no gear tag; unchecked).
- Add block and item tags for new ores: `c:ores/tin` and kin, `c:ores_in_ground/stone`.
- Faetouched tags: `faetouched:cold_iron` (harms fae), `faetouched:fae_safe`, `faetouched:trinkets` (the merchant and market price list), `faetouched:fuel/peat`, `faetouched:herbs` (Herb Charge), and one filler-tier tag per factory (`faetouched:factory_filler/<factory>/tier_<n>`, per `knowledge/systems/factories.md`).
- Biome tags (datapack `data/<ns>/tags/worldgen/biome/`): `faetouched:vein/*` and `faetouched:bog`.
- Remove nothing from Create's own tags unless a gate needs it.

## 6.5 Loot and drops

- **KubeJS 7 jar has no loot-table event** (only a `LootDataTypeMixin` class); it does have `EntityEvents.drops` (`LivingEntityDropsKubeEvent`, verified), so mob drops are scriptable. Block and chest loot is datapack JSON (override the vanilla file) or a Global Loot Modifier from a mod that supplies codecs (none confirmed).
- Changes: remove vanilla iron-ingot drops from zombies and husks (vanilla loot tables, unchecked); keep iron golem drops (now bog iron); keep piglin barter iron nuggets (now bog nuggets); strip coal from dungeon and mineshaft chest tables (unchecked).
- Additions: Ore Growth drops live in the OG recipes themselves; mob drops (feathers, silk, wings) already exist from Critters; fae-specific drops need a mob mod.

## 6.6 Art counts (the author draws; counts only)

Approximate and in the full-scope catalogue; a first slice is far smaller.

| Category | Count |
|---|---|
| New item textures (all families, ingots, nuggets, sheets counted separately) | about 125 |
| New fluids (still and flowing textures each): quicksilver, coal tar, creosote, naphtha, lubricating oil, mead, printing ink, brine (8, or fewer if some stay bottle-only) | up to 16 |
| New ore blocks | 7 |
| Optional new storage blocks (tin, bronze, lead, silver, steel, nickel, cobalt, electrum, pewter) | up to 9 |
| New tool and armour tiers (bronze, steel): 5 tools, 4 armour icons, 2 armour layers each | 22 |
| Optional reskins of existing items: the iron family (raw, ingot, nugget, 5 tools, 4 armour, horse armour, sheet, crushed ore, 2 blocks, 2 armour layers) | about 18 |
| Optional reskins of the netherite family (scrap, ingot, 5 tools, 4 armour, block, 2 layers, template) | about 15 |
| Crystal blocks (Ore Growth) | 0 expected (crystals reuse the host's sprite; verify) |
| Lang-only renames (no art): brass to orichalcum, iron to bog iron, industrial iron to cold iron, netherite to adamant, precision mechanism to clockwork movement | free |
| Reusable generic textures to save art: one tinted "charge" texture for the 12 factory intermediates, one "bundle" texture for goods stacks (needs a KubeJS tint or per-item JSON; unconfirmed) | saves about 14 |

First slice for the factory vertical slice (B-004), if the Refining Hearth is the first factory: Bog Ore (block), Iron Bloom, Bog Slag, Black Wad, Sound Iron, Quicklime, Hearth Charge, Peat Turf, Dried Turf, Peat Charcoal: 10 textures.

## 6.7 What needs a custom Java mod, and what does not

| Capability | Route | Java? |
|---|---|---|
| New items, blocks, fluids, tool and armour tiers, smithing templates | KubeJS startup registry (builders verified by class name) | No |
| Registering content under `faetouched:` instead of `kubejs:` | Unconfirmed in KubeJS 7 | Test first |
| Tool and armour stat changes, tooltips (dual names) | `ItemEvents.modification`, `toolTierRegistry`, `modifyTooltips` (verified) | No |
| Lang renames | Resource pack or `kubejs/assets` | No |
| Ore removal and addition, new biome tags | Datapack biome modifiers [S16] | No |
| Ore Growth recipes and config | Datapack and mod config | No |
| Excavation veins and reservoirs | Datapack or KubeJS (recipes) | No |
| All recipes, MMR machines and recipes | KubeJS and datapack | No |
| Stage gating of recipes and items | Astages (installed) | No |
| Cold-iron bonus damage, fairy-gold decay in inventories | KubeJS `EntityEvents.beforeHurt`, `PlayerEvents.inventoryChanged` or `tick` (class names verified) | No (unverified in practice) |
| Mob drops | `EntityEvents.drops` (verified) | No |
| Global loot additions on blocks and chests | Datapack overrides, or a mod with GLM codecs | Possibly |
| Merchant and noble NPCs with stocked, timed consignments and requests | Not found in the pack: villager trades are disabled (`mr_no_villagertrades`); candidates are Numismatics Vendors with scripted refills, Create's Stock Ticker and packager, or a Java mod | Biggest unknown (outside materials) |
| Fae mobs | No mob mod covers them | Mod or Java |
| Ore Growth in EMI | JEI plugin exists; no EMI plugin in the jar | Maybe a small addon |
| EMI structure view of MMR factories | LDLib2 (B-009) | No (install) |

---

# 7. Pillar check: no GregTech-style grind for survival tools and armour

Pillar text (vision, pillar 1): anything without a technical use is obtainable by standard means; the anti-goal is "GregTech-style gating, where even survival tools and armour take considerable grind and infrastructure".

What a Stage 1 player pays (proposal):

| Goal | Cost | Machines needed |
|---|---|---|
| Flint knife, flint-headed tools (vanilla tiers below iron) | Vanilla | None |
| Bog iron pickaxe | 3 Bog Nodules plus smelting fuel (about 3/8 of a peat charcoal) plus one hammer (durability for dozens of blooms) | None |
| Full bog iron armour set (24 ingots) | 24 nodules: one or two harvests of a small Ore Growth patch | None |
| Bucket, shears, hopper, rails (vanilla iron recipes) | As vanilla, in bog iron | None |
| First Create machines (millstone, crushing wheels, press, mixer, fan) | Bog iron and andesite alloy only, as today | The player builds them |
| Anything with steel, cold iron, orichalcum, movements | Stage 2 and later; none is needed for survival tools or armour | Merchant or factories |

Why this is not GregTech:
- **No plate, wire, rod or gear step stands between ore and a basic tool.** The one non-vanilla step is the hammer (or nothing, see below).
- **Steel, bronze and adamant tiers are optional upgrades.** The vanilla tier ladder survives; steel is a Stage 3 bonus, not a gate for armour.
- **The merchant buys things a builder can make** (TR01-TR07 are existing decoration and food), so a builder-only player is never blocked from the first imports.
- **The builder track keeps standard means** for blocks: decorative metal blocks, bars, panes and Specularis windows come from ingots by crafting, never through a factory.

Risks and mitigations:
- **The bloom and hammer step is one more step than vanilla.** If playtests find it annoying, drop it for Stage 1: let the furnace smelt Nodule to Bog Iron Ingot directly, and keep the bloom and hammer only for the Slag byproduct. Decision for the author (Open question 3).
- **Peat dependence.** A player far from bogs uses vanilla charcoal; peat is a bonus fuel, not a gate.
- **Slow regrowth.** Ore Growth crystals take time; a player impatient for nodules can also dig Bog Ore blocks directly (the host mines for 1 nodule). Crystals are the sustainable route, not the only route.
- **Armour in bulk.** Anyone who wants a full armour set early does 24 nodules; the Create crushing route (1.5 per nodule) reduces that, consistent with "machines are the better way, not the only way".

---

# 8. Open questions for the author

Ordered by how much they unlock.

1. **Is "cold iron harms the fae, bog iron does not" the spine?** It explains the missing steel, the merchant, the war goods and the medicine, and it costs only tags plus optional damage scripting (Section 2). If not, most of Chains 1, 5, 6 and 8 need another reason to exist.
2. **Reuse vanilla IDs for iron and netherite (rename plus optional reskin), or add new items?** Renaming keeps every recipe and tag working and costs no art; the downside is two languages in the registry (the ID says iron, the label says bog iron) and a vanilla recipe viewer still showing "Iron Pickaxe" in tutorials. I recommend rename.
3. **Steel: which option?** (I) merchant-only forever; (II) local from Sound Iron by Cementation and Crucible (Chain 1) once a manual is bought; (III) knowledge from a noble, then local. I recommend II unlocked by III (the noble teaches, the player builds), with the merchant's steel as seed stock. Also: should Stage 1 skip the bloom and hammer step (Section 7)?
4. **How much art?** Full scope is about 125 item textures, 7 ore blocks, 22 tool and armour textures, plus fluids. Which families do you want at launch? A suggested minimum viable cut: iron, peat and fuel, tin and bronze, orichalcum rename, silver, glass and lenses, springs and movements, and the 10-item first slice in 6.6.
5. **Heat before the Nether.** Create's `heated` mixing and CDG's `heated` distillation need a Blaze Burner (a captured blaze from the Unseelie lands). Do Stage 2 alloys drop the heat requirement, does the merchant sell a Blaze Burner, or do players visit the Unseelie lands earlier than Stage 3? (I could not confirm any non-blaze basin heat source.)
6. **Lang renames: brass to Orichalcum, industrial iron to Cold Iron, precision mechanism to Clockwork Movement, electron tube to Glass Valve.** All free, all change what Create players expect to see. Accept all, some or none?
7. **Number of metals.** Tin, lead, silver, nickel, cobalt, antimony, quicksilver is generous. A minimum set is tin and silver (bronze and mirrors); lead, nickel and cobalt can arrive in Stage 3 with noble recipes. Cut which?
8. **Ore Growth specifics.** Accept two new libraries (Config Lib and what is probably Core Lib) and the All-Rights-Reserved license for a private pack? EMI has no Ore Growth plugin in the jar: is a JEI-only category acceptable, or do we add an EMI hook? Should every default vanilla crystal recipe be disabled?
9. **Vein plan and outposts (B-012).** The 16 veins in 4.4 assume trains; how many outposts is the performance budget? Biome tags for swamp, wasteland and old forest need a biome dump, which depends on the biome-mod choice (B-010).
10. **Vanilla coal and iron removed from worldgen.** Coal arrives by merchant sacks (S2) and veins (S3), charcoal and peat cover S1. Is a fully coal-less overworld acceptable to builders (torches use charcoal or coal)?
11. **Merchant and noble NPC implementation.** Villager trades are disabled, nothing in the pack models a merchant with stock, timers and quests. Which route: scripted Numismatics Vendors or Create stock logistics, or a small Java mod? This changes what "price" and "consignment" can mean.
12. **Fae mobs and Rowan.** No fae-folk mob mod is installed, and no rowan tree exists. Add a mob mod and a rowan tree, or proxy with existing creatures (dragonfly, silk, enderman variants) and a KubeJS rowan bush?
13. **Assay mechanic.** "First machines that deduce the properties of the realm": is that a real mechanic (Assay Notes, TR17) or flavour? It could be the Stage 1 hook for the whole ladder in Section 2.
14. **Fairy Gold decay (TR16).** A coin that rots to leaves is the best folklore-to-mechanic link here and the most fiddly (inventory ticking). Wanted, or keep it a flavour name for the nobles' payment?
15. **Rubber local source.** Milkcap latex is a stretch of folklore but a good use of an existing mushroom. Keep, or leave rubber as an import until Stage 4?
16. **Dimension naming.** Nether becomes the Unseelie lands: does that rename the dimension in lang, advancements and the portal text (cheap), and do blaze rods and brimstone stay Unseelie-only? End as the Veil: are the Enderman Overhaul pearls the Veil's materials?
17. **Trademark comfort level.** The rule set bans mithril and adamantium and keeps adamant, orichalcum and electrum. Fine for a private pack; confirm the same list applies if it is ever shared.
18. **Bronze tier worth it?** Vanilla 1.21.1 has no copper tools, so a bronze tier would be the only mid-tier between stone and bog iron. It costs 11 textures. Keep or cut?

---

# 9. Sources and what could not be confirmed

## 9.1 Sources

Lore (fetched 2026-10-23 unless marked):

- [S1] https://en.wikipedia.org/wiki/Fairy (cold iron, rowan, bells, St John's wort, four-leaf clover, fairy gold, offerings, Seelie and Unseelie; the article's remaining 43k characters were not read; salt and fairy rings are not discussed in the part read)
- [S2] https://en.wikipedia.org/wiki/Bog_iron
- [S3] https://en.wikipedia.org/wiki/Mithril (trademark section not in the part read)
- [S4] https://en.wikipedia.org/wiki/Orichalcum (Hesiod's Shield of Heracles not confirmed from this page)
- [S5] https://en.wikipedia.org/wiki/Knocker_(folklore)
- [S6] https://en.wikipedia.org/wiki/Kobold (cobalt etymology via Grimm; the nickel link was not in the part read)
- [S7] https://en.wikipedia.org/wiki/Tuatha_D%C3%A9_Danann (Goibniu, Dian Cecht's silver arm, sidhe; the article does not link the sword of light to Nuada, and no healing well was found)
- [S8] https://en.wikipedia.org/wiki/Dvergr
- [S9] https://en.wikipedia.org/wiki/Adamantium and https://www.saturdayeveningpost.com/2020/05/in-a-word-the-hardest-substance-on-the-planet/ (seen via search snippets only: adamas as Greek "indomitable" and the Marvel coinage)
- [S10] https://en.wikipedia.org/wiki/Middle-earth_Enterprises and https://www.tolkiengateway.net/wiki/Middle-earth_Enterprises (search results only: the company holds merchandising and games rights to many Tolkien names; no registration for "mithril" found)
- [S11] https://en.wikipedia.org/wiki/Nickel (Nickel the German mine sprite, kupfernickel)
- [S12] https://en.wikipedia.org/wiki/Gleipnir (six ingredients; made after two iron chains failed)
- [S13] https://en.wikipedia.org/wiki/Elf-shot

Mod and technical facts:

- [S14] Ore Growth 1.2.0 NeoForge jar, downloaded to the scratchpad and unpacked: `data/oregrowth/recipe/*.json` (137 files, e.g. `iron_ore_growth.json`, `ancient_debris_growth.json`), `assets/oregrowth/lang/en_us.json`, `META-INF/neoforge.mods.toml`, classes `content/OreGrowthRecipe*.class`, `OreGrowthBlock.class`, `OreGrowthBlockBakedModel.class`, `OreGrowthConfig.class`. Source URL of the file: https://cdn.modrinth.com/data/psKAO98W/versions/WvdEVXm0/oregrowth-1.2.0-neoforge-mc1.21.jar
- [S15] https://modrinth.com/project/psKAO98W (page and datapack description); https://api.modrinth.com/v2/project/psKAO98W/version (version list, dependencies, changelogs); https://github.com/SuperMartijn642/OreGrowth (branches and README)
- [S16] https://docs.neoforged.net/docs/1.21.1/worldgen/biomemodifier
- Create 6.0.10 jar: `minecraft/mods/create-1.21.1-6.0.10.jar` (recipes under `data/create/recipe/crafting/kinetics/`, `crafting/materials/`, `sequenced_assembly/`, `mixing/`, `crushing/`, `item_application/`, `mechanical_crafting/`; tags under `data/create/tags/`)
- Create Diesel Generators 1.3.15 jar: `data/createdieselgenerators/recipe/distillation/crude_oil.json`, `compacting/plant_oil.json`, `mixing/biodiesel.json`, `bulk_fermenting/fermentable.json`, `hammering/iron_sheet.json`; `minecraft/config/createdieselgenerators-server.toml`
- Create Ore Excavation 1.6.8 jar: `data/createoreexcavation/recipe/ore_vein_type/*.json`, `drilling/*.json`, `extractor/water.json`, `drilling_machine.json`, class `VeinRecipe`
- KubeJS 2101.7.2 jar: classes `ItemEvents`, `ItemModificationKubeEvent$ItemModifications`, `ItemToolTierRegistryKubeEvent`, `EntityEvents`, `PlayerEvents`, `StartupEvents`, `ServerEvents`, `item/custom/*ItemBuilder`, `ArmorMaterialBuilder`, `BasicKubeBlock`
- Minecraft 1.21.1 client jar: `C:\Users\Ace\AppData\Roaming\PrismLauncher\libraries\com\mojang\minecraft\1.21.1\minecraft-1.21.1-client.jar` (placed features `ore_*`, biome tags `is_*`)
- Pack files: `knowledge/design/vision.md`, `knowledge/systems/factories.md`, `knowledge/apis/recipe-types.md`, `knowledge/apis/mmr-structures.md`, `reference/modlist.csv`, `reference/dumps/{item,block,fluid}.txt`, `tag-names.txt`, `full/tags.txt`

## 9.2 IDs checked against the dumps (all present, 2026-10-23)

Items (`reference/dumps/item.txt`): `create:andesite_alloy`, `brass_ingot`, `brass_nugget`, `brass_sheet`, `brass_block`, `brass_casing`, `brass_hand`, `iron_sheet`, `copper_sheet`, `copper_nugget`, `golden_sheet`, `sturdy_sheet`, `precision_mechanism`, `electron_tube`, `rose_quartz`, `polished_rose_quartz`, `powdered_obsidian`, `limestone`, `pulp`, `cardboard`, `tree_fertilizer`, `experience_nugget`, `sand_paper`, `red_sand_paper`, `super_glue`, `cuckoo_clock`, `mysterious_cuckoo_clock`, `desk_bell`, `millstone`, `deployer`, `crushed_raw_iron`, `crushed_raw_copper`, `crushed_raw_gold`, `crushed_raw_zinc`, `crushed_raw_tin`, `crushed_raw_lead`, `crushed_raw_silver`, `crushed_raw_nickel`, `crushed_raw_quicksilver`, `zinc_ingot`, `zinc_nugget`, `raw_zinc`, `asurine`, `crimsite`, `ochrum`, `veridium`, `scoria`, `scorchia`; `createdeco:industrial_iron_ingot`, `industrial_iron_nugget`, `industrial_iron_sheet`, `zinc_sheet`; `createdieselgenerators:hammer`, `wire_cutters`, `mold`, `canister`, `chemical_sprayer`, `chemical_sprayer_lighter`, `asphalt_block`, `crude_oil_bucket`; `createoreexcavation:drilling_machine`, `drill`, `diamond_drill`, `netherite_drill`, `sample_drill`, `vein_finder`; `modular_machinery_reborn:casing_plain`, `casing_firebox`, `casing_gearbox`, `casing_reinforced`, `casing_vent`, `casing_circuitry`; `numismatics:spur`, `bevel`, `sprocket`, `cog`, `crown`, `sun`; `fairylights:fairy_light`, `moon_light`, `star_light`, `meteor_light`, `witch_light`, `ghost_light`, `tinsel`, `garland`; `chimes:glass_bells`, `copper_chimes`, `amethyst_chimes`, `iron_chimes`; `immersive_melodies:lute`, `flute`, `bagpipe`, `vielle`, `handpan`; `xercapaint:item_canvas`, `item_canvas_large`, `item_canvas_tall`, `item_canvas_long`; `supplementaries:flax`, `flax_seeds`, `flax_block`, `soap`, `candy`, `sugar_cube`, `ash`, `antique_ink`; `farmersdelight:tree_bark`, `flint_knife`, `straw`, `canvas`, `rope`, `milk_bottle`; `biomesoplenty:black_sand`, `brimstone`, `dried_salt`, `toadstool`, `lavender`, `cattail`, `reed`, `barley`, `glowworm_silk`, `rose_quartz_chunk`; `biomeswevegone:ironwood_planks`, `ironwood_log`, `peat`, `weeping_milkcap`, `foxglove`, `fairy_slipper`, `blue_glowcane_powder`, `green_glowcane_powder`, `red_glowcane_powder`, `yellow_glowcane_powder`; `regions_unexplored:chalk`; `crittersandcompanions:silk`, `silk_cocoon`, `dragonfly_wing`, `pearl`, `clam`, `snail_slime_bottle`; `modestmagic:stardust`; `endermanoverhaul:enderman_tooth`, `ancient_pearl`, `soul_pearl`, `crimson_pearl`, `warped_pearl`, `icy_pearl`, `bubble_pearl`, `corrupted_pearl`, `summoner_pearl`; `waystones:warp_dust`, `warp_stone`; `multibeds:woolen_cloth`, `blanket_black` (the family); `comforts:hammock_red` (the family); `handcrafted:blue_plate` (the family); vanilla: `raw_iron`, `iron_ingot`, `iron_nugget`, `netherite_scrap`, `netherite_ingot`, `netherite_upgrade_smithing_template`, `lodestone`, `lightning_rod`, `clock`, `compass`, `breeze_rod`, `blaze_rod`, `honeycomb`, `honey_bottle`, `moss_block`, `ink_sac`, `feather`, `amethyst_shard`, `calcite`, `flint`, `coal`, `charcoal`, `bone`, `leather`, `lapis_lazuli`, `obsidian`, `ancient_debris`.
Blocks (`block.txt`): `biomesoplenty:dried_salt`, `biomeswevegone:peat`.
Fluids (`fluid.txt`): `create:honey`, `createdieselgenerators:crude_oil`, `diesel`, `gasoline`, `biodiesel`, `ethanol`, `plant_oil`.
Tags (`full/tags.txt`, `tag-names.txt`): `c:ingots/iron`, `c:nuggets/iron`, `c:plates/iron`, `c:raw_materials/iron`, `c:storage_blocks/iron`, `c:ingots/industrial_iron`, `c:plates/industrial_iron`, `c:ingots/brass`, `c:plates/brass`, `c:plates/gold`, `c:rods/blaze`, `c:rods/breeze`, `c:ores_in_ground/stone`. Not present (so proposed new): `c:ingots/tin`, `c:ingots/lead`, `c:ingots/silver`, `c:ingots/nickel`, `c:ingots/steel` and kin.

Blocks inside item dump names (for example `create:limestone`, `regions_unexplored:chalk`) were checked as item IDs; their block IDs equal the item IDs for those entries by convention but were not each checked in `block.txt`.

## 9.3 Could not confirm, or unconfirmed on purpose

- **Namespace for KubeJS-registered content.** Whether `StartupEvents.registry('item', e => e.create('faetouched:x'))` works or everything lands in `kubejs:`.
- **Ore Growth:** whether `base` accepts tags; config file name and exact key names; whether multiple recipes on one base block coexist; EMI display; the name of dependency `rOUBggPv`; performance on large fields; crystals reusing the host sprite (read from class strings, not seen in game). No source for the 1.21.1 branch exists in the public repository branch list.
- **Create heated recipes** may have heat sources other than the Blaze Burner; none found. Create 6.0.10 recipes for Redstone Link, speedometer, stressometer, Item Vault, Packager, Stock Ticker, bearings and others were not read.
- **KubeJS 7 syntax** for the registry builders, `toolTierRegistry`, `modification`, and `replaceInput` on sequenced assemblies was not tested; class names only.
- **CDG hammering recipes with two results** (bloom to ingot plus slag): shipped recipes have one result; whether a chance-based second output is allowed is unchecked. Whether the CDG hammer is early-craftable is unchecked.
- **Distillation recipes with more than two outputs** (naphtha, lubricating oil): the schema allows a results list, the number of outputs per recipe is unchecked.
- **Biome registry**: no dump of biomes exists, so custom swamp, wasteland and old-forest biome tags are unwritten. Vanilla has no swamp tag.
- **Mod loot globals**: whether any installed mod offers Global Loot Modifier codecs.
- **Folklore not fetched** (marked `[recall]`): Kipling's rhyme, Jarnvidr, glamour's etymology, lapis specularis, meteoric iron "iron of heaven", cementation steel history, Perkin's mauve, canning, music boxes, spectacle and achromat history, sphagnum moss in the First World War, the lodestone-by-lightning idea, salt as fae protection (the Fairy article part read does not mention salt), and the foxglove "fairy gloves" names. Check before using any in a tooltip.
- **Modest Magic stardust source** and what the Modest Magic altar can do beyond the shipped recipes.
- **Mod behaviour in game**: MMR bus-to-core loops (see `knowledge/apis/mmr-structures.md`), parallelism, and everything about factories here is design only.
