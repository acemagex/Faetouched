---
title: "Haft and Helm (Faetouched Pack Integration)"
summary: "How Faetouched uses Haft and Helm (0.7.0): three test tools and two garments, their pieces, a smith's grades, linings and dyes, wear, mending, and the art to come."
kind: reference
status: active
updated: 2027-01-01
covers:
  - minecraft/kubejs/startup_scripts/faetouched_haft.js
  - minecraft/kubejs/server_scripts/faetouched_haft.js
  - minecraft/kubejs/data/faetouched/haftandhelm/**
  - minecraft/kubejs/data/faetouched/qualia/quale/haft_*.json
  - prototypes/haft/commands.json
  - minecraft/kubejs/server_scripts/test_world/tests/hh1_metal_grades.js
depends_on:
  - suite/haftandhelm/docs/index.md
relates_to:
  - knowledge/gameplay/enchantment-ledger.md
---

# Haft and Helm (Pack Integration)

Haft and Helm (`haftandhelm`) gives tools and armour parts that wear one by one, faults that show, and mending by hand. How it works is in [suite/haftandhelm/docs/index.md](../../../suite/haftandhelm/docs/index.md); this page holds only what the pack adds. The design is [Haft and Helm](../../gameplay/suite-roadmap/haft-and-helm.md).

Everything here is a placeholder: names, numbers, sounds, looks, and which piece goes where. No recipe makes these items (the two iron heads come off the anvil), and no other tool or armour changes. `/haftandhelm kit` gives the tools and what mends them, `/haftandhelm kit pieces` what they are put together from, `/haftandhelm kit armour` the garments, with all that goes into them and mends them, `/haftandhelm kit cloth` a doublet with a fine dyed lining and other linings to change it for, `/haftandhelm kit graded` a sword and a pickaxe each of a poor, a middling and two fine pieces of metal.

## The Items

| Item | Parts | Worn out |
|---|---|---|
| `faetouched:haft_pickaxe`, `faetouched:haft_axe` | edge, head, haft, finish | a dull edge is slow and weak; a loose head rattles, then flies off; a cracked haft is slower and a little weaker; a grimy finish is a little slower |
| `faetouched:haft_sword` | edge, hilt, finish | a dull edge is weak; a loose hilt rattles and weakens the blow |
| `faetouched:haft_mending_bench` | | the block tools are laid on and worked at by hand |
| `faetouched:haft_whetstone`, `faetouched:haft_rag` | | the edge and the finish |

Breaking a block and hitting wear every part, the wrong block for the tool wears edge and haft twice, using the tool on a block wears edge and finish, and any other damage wears the edge. A dull edge shakes the head and the haft loose sooner.

Sound, each tool mines and hits as the game's iron one does. Without the mod's jar the scripts register nothing, and the tag entries are optional. With a jar before 0.3.0 the new pieces are left out, with one before 0.4.0 the garments, with one before 0.5.0 the two silks, and so are their kits.

## The Pieces

Laid on the mending bench in any order they become the tool, and flint or shears take it apart again ([how](../../../suite/haftandhelm/docs/making.md)). The kit's tools are made of the first of each.

| Tool | Needs | Can have |
|---|---|---|
| Pickaxe | `haft_pickaxe_head`, which [Anneal's anvil](../../gameplay/professions/smithing-by-colour.md#what-it-becomes-a-pattern) makes too, or `haft_soft_pickaxe_head`; a handle; a wedge or glue | a wrap |
| Axe | `haft_axe_head`, from the anvil too; a handle; a wedge or glue | a wrap |
| Sword | `haft_sword_blade`, or a blade from [Anneal](../../../suite/anneal/docs/index.md)'s anvil (the item tag `faetouched:smith_blades`); `haft_sword_hilt` | a wrap |

| Piece | Brings | Out with |
|---|---|---|
| heads and blade | the edge. The soft head digs slower, hits one weaker and gets nothing from what needs iron | |
| `haft_handle`, `haft_long_handle` | the haft. The long one reaches a block farther and swings a little slower | |
| `haft_wedge` | a head that works loose and flies off | flint |
| slime ball | a glued head: it never flies off, only works loose late, and more slime mends it | nothing: for good |
| `haft_sword_hilt` | the hilt | flint |
| leather or a carpet | a slightly quicker swing | shears |

### How well a blade or a head was made

What the grades are to do is settled in [Grades by Craft](../../gameplay/professions/grades-by-craft.md#blade). Anneal leaves them on the piece as qualia, and twelve [trait files](../../../suite/haftandhelm/docs/traits.md) read them there:

| Files in `trait/` | Read | Change |
|---|---|---|
| `forged_rough`, `_plain`, `_well`, `_finely` | `anneal:forging` | how long the edge lasts, and how long a head sits tight. One curve in all four; they differ in their words |
| `temper_none_blade`, `_straw_`, `_bronze_`, `_blue_` | `anneal:temper` | how hard a sword hits, and how long its edge lasts |
| `temper_none_head`, `_straw_`, `_bronze_`, `_blue_` | `anneal:temper` | how fast a tool digs, and how long its edge lasts |

Purple has no file, since it changes nothing. `anneal:purity` has none either: it works on the smith. The curve stands in four files, so change all four together. The test-world test `HH1` holds the numbers against the page's. `HH2` asks what each pattern at the anvil makes.

### Another metal for a head

As the soft pickaxe head is made. For a bronze one:

1. **The item:** its ID in the `plain.push(...)` list of `startup_scripts/faetouched_haft.js`, a name in `assets/faetouched/lang/en_us.json`, and a line in `reference/dumps/extra-ids-haftandhelm.txt`.
2. **The piece:** `minecraft/kubejs/data/faetouched/haftandhelm/piece/bronze_pickaxe_head.json`. The pickaxe's build asks for the shape `pick` at `head`, so no build file changes. What each key does: [pieces](../../../suite/haftandhelm/docs/making.md).

   ```json
   {
     "format": 1,
     "items": "faetouched:haft_bronze_pickaxe_head",
     "place": "head",
     "shape": "pick",
     "parts": { "edge": "faetouched:edge" },
     "mining_speed": 0.9,
     "sound": "minecraft:block.copper.place"
   }
   ```

3. **Its looks:** `models/item/haft_bronze_pickaxe_head.json` for the loose item and `models/haftandhelm/piece/bronze_pickaxe_head.json` for the head on a tool, each a copy of the soft head's with a picture of its own.

With the part `faetouched:edge` it wears and is mended as the iron one. **To wear otherwise** it needs a part file of its own in `part/`, with the states `worn` and `keen`, and that part's name under `parts` in `mend/whet.json` and `mend/regrind.json`: a part that no mend file names can't be mended.

The item and its looks need a restart, the data files `/reload`.

## The Garments

| Item | Parts | Worn out |
|---|---|---|
| `faetouched:haft_doublet` | cloth, lining, points, damp, and those of the plate or the mail on it | torn cloth, a packed lining, a dented plate and rust protect less; a staved-in plate and a soaked doublet slow its wearer; slack points rattle, then come undone, and torn mail opens: both let some blows through |
| `faetouched:haft_cap` | cloth, damp | the same |

The doublet is put together on the bench: `haft_doublet_cloth`, a lining (wool, [wool cloth](../../gameplay/textiles-built.md#wool-built), rabbit hide, [linen](../../gameplay/textiles-built.md#flax-by-hand-built), `haft_sea_silk`, `haft_moon_silk`, [moon silk](../../gameplay/textiles-moon-silk.md) or [sea silk](../../gameplay/textiles-sea-silk.md)), and string or iron nuggets to fasten it. It can have a `haft_plate` or `haft_mail` over it, which bring the armour of their own. A stick takes the lining out, flint the plate or the mail, shears the string. Nuggets are riveted for good. Bare, both garments protect as the game's leather does.

| Piece | Stops |
|---|---|
| wool, wool cloth | some of what is blunt (falls, falling blocks, creatures' blows: the tag `#faetouched:blunt`), half of the frost |
| rabbit hide | some of an arrow, most of the frost, and packs down sooner |
| `faetouched:linen` | nothing, but a doublet lined with it dries three times as fast (the item tag `faetouched:haft_dries_fast`). The number is a placeholder that the author has not settled yet; it stands in `worn_dry_fast.json` |
| `haft_sea_silk`, `faetouched:sea_silk` | nothing, but a doublet lined with it never soaks (the item tag `faetouched:haft_never_soaks`). Its iron rusts as before |
| `haft_moon_silk`, `faetouched:moon_silk` | some of magic (`#neoforge:is_magic`: potions, poison, wither, dragon's breath) |
| `haft_mail` | some of an arrow |

A blow wears every part a little, the lining most. Over a packed lining plate and mail take far more, and arrows tear cloth and mail. Water, and rain that falls on whoever wears it, soak a garment and rust its iron slowly; under a roof, in a desert and in snow it dries.

### How fine a lining is, and its dye

Two qualia sit on the cloth itself, whichever it is, and stay with it as it goes in and comes out. Nothing makes them yet but `/haftandhelm kit cloth` and a command (cloth of the textile craft has its own scales, below): `/give @s faetouched:haft_moon_silk[qualia:values={format:1,values:{"faetouched:haft_cloth":3,"faetouched:haft_dye":2}}]` is the finest, dyed blue. A cloth counts from 1; a dye is 1 red, 2 blue, 4 green, or their sum.

| Quale | Values | What it does |
|---|---|---|
| `faetouched:haft_cloth` | plain, fine, finest | a blow wears a finer lining less, down to half, and the plate or mail over it too; a dye takes better on it |
| `faetouched:haft_dye` | red, blue, green, or several | red takes some of fire and blasts off, blue gives breath and speed under water, green pricks whoever strikes from close by |

**Cloth of the textile craft** (the item tag `faetouched:textile_cloth`: linen, wool cloth and thistledown silk, which as a lining softens a fall) counts by its own grade and quality in place of `haft_cloth`: the weaker of the two, poor as plain, plain as fine, fine as finest.

The dyes are [trait files](../../../suite/haftandhelm/docs/traits.md). Red and green hold at a garment's places alone, as nothing else stops or answers a blow; blue holds for a tool's wrap too. The cap is not put together, so it can have neither.

### Another cloth as a lining

One new file, `minecraft/kubejs/data/faetouched/haftandhelm/piece/lining_<name>.json`, copied from `lining_wool.json` beside it. The doublet asks for the shape `lining`, and the part `faetouched:lining` wears as wool does:

```json
{
  "format": 1,
  "items": "othermod:cloth",
  "place": "lining",
  "shape": "lining",
  "parts": { "lining": "faetouched:lining" },
  "against": { "#faetouched:blunt": 0.15 },
  "out_with": "minecraft:stick",
  "sound": "minecraft:block.wool.place"
}
```

The dyes and the fineness then work on it with no further file, since both sit on the stack. No file makes every stack of an item fine: each stack is given its `faetouched:haft_cloth`. A new cloth of the textile craft joins the tag `faetouched:textile_cloth` instead.

### What stands in for armour's enchantments

The [Enchantment Ledger](../../gameplay/enchantment-ledger.md) hands five enchantments to linings and dyes. Each has a placeholder:

| Enchantment | Stands in for it |
|---|---|
| Protection | a plate or mail, and a lining that is kept lofty |
| Fire and Blast Protection | the red dye |
| Projectile Protection | rabbit hide, and mail |
| Thorns | the green dye |


## Mending

| Where | With | What it does |
|---|---|---|
| in the hand | whetstone | brings the edge back to worn, no further |
| in the hand | rag | cleans the finish |
| in the hand | nothing | knocks a lost head back on, still loose |
| at the bench | whetstone | grinds the edge keen, and takes a little metal for good |
| at the bench | stick | wedges a head or a hilt tight |
| at the bench | slime ball | glues a head again |
| at the bench | gold nugget | fills a cracked haft and leaves a gold seam |
| in the hand | string | stitches cloth, and leaves stitches |
| in the hand | nothing | ties slack points again |
| in the hand | rag | scours rust off |
| at the bench | wool | stuffs the lining anew |
| at the bench | cobblestone | beats dents out of a plate, and takes a little metal for good |
| at the bench | iron nuggets | closes the links of mail |

## Testing

`prototypes/haft/commands.json` asks a server with the pack's `test` tier of mods for the files, the tools, the mends, the bench and what the kits give, has an arrow strike a husk that wears a doublet, and asks what a fine blue lining gives another, and how a linen one wears by its weaker scale. (That linen dries a doublet faster is not asked: a creature's garments do not age.)

```bash
node tools/headless-test.js run --tier test --drop-mod immersive_portals_core --commands prototypes/haft/commands.json --wait 60
```

An older jar refuses the files it does not know and logs a line for each (0.6 the grades', 0.4 the two silks', 0.3 the garments', 0.2 the pieces' and builds' too): the tools go on working, but the data and the new jar belong together. While the main folder does not hold the two jars, add `--extra-mod` for each and `--drop-mod` for an older Heddle.

## Enchanting

The tools take the enchantments for mining, loot, sharp weapons and swords, and the garments those for armour, through the finer `minecraft:enchantable/*` tags. They stay out of `minecraft:pickaxes`, `minecraft:axes`, `minecraft:swords`, `minecraft:chest_armor` and `minecraft:head_armor`, which would also offer Unbreaking and Mending: nothing uses these items up, so both would do nothing.

EMI writes a repair recipe for every item with durability. `minecraft/kubejs/assets/emi/recipe/filters/faetouched_haft.json` hides the false ones for these five.

## Art to Come

A tool that was put together is drawn from its pieces ([how](../../../suite/haftandhelm/docs/making.md#how-a-made-tool-looks)). One that never was borrows `minecraft:item/iron_*`, and `minecraft:item/stick` without its head; the bench borrows the smithing table. `tools/placeholder-art.mjs` draws the rest, all in `minecraft/kubejs/assets/faetouched/textures/item/`, 16 by 16:

- `haft_pickaxe_dull.png`, `haft_axe_dull.png`, `haft_sword_dull.png`: laid over the tool while its edge is dull
- `haft_seam.png`: laid over the haft once it was filled with gold
- `haft_pickaxe_head.png`, `haft_axe_head.png`: the head as it flies off
- `haft_whetstone.png`, `haft_rag.png`
- `haft_soft_pickaxe_head.png`, `haft_sword_blade.png`, `haft_sword_hilt.png`, `haft_handle.png`, `haft_long_handle.png`, `haft_wedge.png`: the other pieces, each lying alone
- `haft_on/`: `pickaxe_head.png`, `soft_pickaxe_head.png`, `axe_head.png`, `sword_blade.png`, `sword_hilt.png`, `handle.png`, `long_handle.png`, `wedge.png`, `glue.png`, `wrap.png`: each piece where it sits on a tool. Their models are in `models/haftandhelm/piece/`
- `haft_doublet_cloth.png`, `haft_plate.png`, `haft_mail.png`: what a doublet is made of, lying alone and drawn over one another as the doublet
- `haft_sea_silk.png`, `haft_moon_silk.png`: the two cloths, lying alone. In a doublet a lining is not seen
- `haft_on/points.png`, `haft_on/rivets.png`: what fastens it. `haft_on/rust.png`: laid over a rusted plate or mail

A doublet that never was put together, and the cap, borrow the game's leather ones, pale as undyed wool, and on a body both always do.

A picture laid over the tool may reach its edge: the models that use one name the loader `haftandhelm:layers`, without which it would flicker there ([marks](../../../suite/haftandhelm/docs/mending.md#what-stays)).
