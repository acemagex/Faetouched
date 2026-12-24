---
title: "Haft and Helm (Faetouched Pack Integration)"
summary: "How Faetouched uses Haft and Helm (0.3.0): three test tools, the pieces they are made of, the mending bench, what wears and mends them, and the art to come."
kind: reference
status: active
updated: 2026-12-24
covers:
  - minecraft/kubejs/startup_scripts/faetouched_haft.js
  - minecraft/kubejs/server_scripts/faetouched_haft.js
  - minecraft/kubejs/data/faetouched/haftandhelm/**
  - prototypes/haft/commands.json
depends_on:
  - suite/haftandhelm/docs/index.md
---

# Haft and Helm (Pack Integration)

Haft and Helm (`haftandhelm`) gives tools parts that wear one by one, faults that show, and mending by hand. How it works is in [suite/haftandhelm/docs/index.md](../../../suite/haftandhelm/docs/index.md); this page holds only what the pack adds. The design is [Haft and Helm](../../gameplay/suite-roadmap/haft-and-helm.md).

Everything here is a placeholder: names, numbers, sounds, looks, and which piece goes where. No recipe makes these items and no other tool changes. `/haftandhelm kit` gives the tools and what mends them, `/haftandhelm kit pieces` what they are put together from.

## The Items

| Item | Parts | Worn out |
|---|---|---|
| `faetouched:haft_pickaxe`, `faetouched:haft_axe` | edge, head, haft, finish | a dull edge is slow and weak; a loose head rattles, then flies off; a cracked haft is slower and a little weaker; a grimy finish is a little slower |
| `faetouched:haft_sword` | edge, hilt, finish | a dull edge is weak; a loose hilt rattles and weakens the blow |
| `faetouched:haft_mending_bench` | | the block tools are laid on and worked at by hand |
| `faetouched:haft_whetstone`, `faetouched:haft_rag` | | the edge and the finish |

Breaking a block and hitting wear every part, the wrong block for the tool wears edge and haft twice, using the tool on a block wears edge and finish, and any other damage wears the edge. A dull edge shakes the head and the haft loose sooner.

Sound, each tool mines and hits as the game's iron one does. Without the mod's jar the scripts register nothing, and the tag entries are optional.

## The Pieces

Laid on the mending bench in any order they become the tool, and flint or shears take it apart again ([how](../../../suite/haftandhelm/docs/making.md)). The kit's tools are made of the first of each.

| Tool | Needs | Can have |
|---|---|---|
| Pickaxe | `haft_pickaxe_head` or `haft_soft_pickaxe_head`; a handle; a wedge or glue | a wrap |
| Axe | `haft_axe_head`; a handle; a wedge or glue | a wrap |
| Sword | `haft_sword_blade`, `haft_sword_hilt` | a wrap |

| Piece | Brings | Out with |
|---|---|---|
| heads and blade | the edge. The soft head digs slower, hits one weaker and gets nothing from what needs iron | |
| `haft_handle`, `haft_long_handle` | the haft. The long one reaches a block farther and swings a little slower | |
| `haft_wedge` | a head that works loose and flies off | flint |
| slime ball | a glued head: it never flies off, only works loose late, and more slime mends it | nothing: for good |
| `haft_sword_hilt` | the hilt | flint |
| leather or a carpet | a slightly quicker swing | shears |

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

## Testing

`prototypes/haft/commands.json` asks a server with the pack's `test` tier of mods for the files, the tools, the mends, the bench and what the kit gives:

```bash
node tools/headless-test.js run --tier test --drop-mod immersive_portals_core --commands prototypes/haft/commands.json --wait 60
```

While the main folder does not hold the two jars, add `--extra-mod` for each and `--drop-mod` for an older Heddle.

## Enchanting

The tools take the enchantments for mining, loot, sharp weapons and swords through the finer `minecraft:enchantable/*` tags. They stay out of `minecraft:pickaxes`, `minecraft:axes` and `minecraft:swords`, which would also offer Unbreaking and Mending: nothing uses these tools up, so both would do nothing.

EMI writes a repair recipe for every item with durability. `minecraft/kubejs/assets/emi/recipe/filters/faetouched_haft.json` hides the false ones for these three.

## Art to Come

A tool that was put together is drawn from its pieces ([how](../../../suite/haftandhelm/docs/making.md#how-a-made-tool-looks)). One that never was borrows `minecraft:item/iron_*`, and `minecraft:item/stick` without its head; the bench borrows the smithing table. `tools/placeholder-art.mjs` draws the rest, all in `minecraft/kubejs/assets/faetouched/textures/item/`, 16 by 16:

- `haft_pickaxe_dull.png`, `haft_axe_dull.png`, `haft_sword_dull.png`: laid over the tool while its edge is dull
- `haft_seam.png`: laid over the haft once it was filled with gold
- `haft_pickaxe_head.png`, `haft_axe_head.png`: the head as it flies off
- `haft_whetstone.png`, `haft_rag.png`
- `haft_soft_pickaxe_head.png`, `haft_sword_blade.png`, `haft_sword_hilt.png`, `haft_handle.png`, `haft_long_handle.png`, `haft_wedge.png`: the other pieces, each lying alone
- `haft_on/`: `pickaxe_head.png`, `soft_pickaxe_head.png`, `axe_head.png`, `sword_blade.png`, `sword_hilt.png`, `handle.png`, `long_handle.png`, `wedge.png`, `glue.png`, `wrap.png`: each piece where it sits on a tool. Their models are in `models/haftandhelm/piece/`

A picture laid over the tool may reach its edge: the models that use one name the loader `haftandhelm:layers`, without which it would flicker there ([marks](../../../suite/haftandhelm/docs/mending.md#what-stays)).
