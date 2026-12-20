# What can remove a vein block: the unread mods (B-146, 2026-12-12)

An addition to `2026-12-10-stint-unbreakable-reads.md`, whose "Not read" list it works through. A vein block is
`faetouched:tin_vein` or `faetouched:deepslate_tin_vein`: destroy speed -1, the highest blast resistance, a full solid
cube, no item, tags `faetouched:veins/*`, `minecraft:wither_immune`, `minecraft:dragon_immune`,
`create:non_breakable`, and no `mineable/*`, `c:ores` or `c:stones`.

"Read" means the installed jar's classes or data were read (a `model-router:researcher`, with `tools/jar.js`).
"Inferred" means it follows from what was read or from vanilla behaviour, and was not opened.

**Result: no ordinary survival path was found that removes a vein block.** The edge cases are below.

## Can remove or replace one

| What | How | Weight |
|---|---|---|
| BetterEnd's forced portal (and, inferred, the vanilla Nether portal) | picks and clamps a spot, then builds with no check of what it replaces | rare: the spot has to fall on a vein (read) |
| Vanilla End spawn platform | rebuilds its space | only veins in the End, where none generate (inferred) |
| Create: Bits 'n' Bobs chain pulley `removeRopes` | a fluid-cell edge case | narrow (read) |
| Mowzie's Elokosa leap | places a temporary block, then restores | restores what it took (read) |
| Heddle `allowUnbreakable` | the harvest's own way in | by design |
| Creative players, `/setblock`, `/fill`, structure placement, a pack script or NPC command at permission level 2 | vanilla authority | by design; Easy NPC command actions and the pack's `/gas` debug build are of this kind |

## Read, and does not

- **Bits 'n' Bobs disassemble:** skips blocks of destroy speed -1.
- **Twilight block-and-chain (Destruction):** needs a `mineable/*` tag, and `wither_immune` excludes it too.
- **Twilight crumble horn:** works from a data map that does not name the veins.
- **Twilight giant pickaxe:** takes the same block only. **Carminite reactor and ice core:** no.
- **Mowzie ice breath:** no. **Sculptor swapper:** unused. **ServerEventHandler hook:** cancels breaks.
- **Mowzie tunnelling:** a KubeJS block built without copying another has no base block to be matched by.
- **Earthrend Gauntlet:** appears unobtainable here (its loot sources are the sculptor test and the monastery, which
  `structurify.json` disables; no recipe).
- **ProgressionEvents:** only cancels.
- **Sophisticated Building:** its placement check refuses destroy speed -1.
- **Supplementaries** cannonball, pulley, brick, slingshot: no.
- **BetterEnd Resonance:** needs destroy speed 0 or more.
- **Zombie Break and Build (`zbb` 1.7.0, missed by the earlier note):** lets monsters break blocks, and refuses a
  destroy speed below 0 unless its `blockHealthOverrideMap` names the block. The map is empty. **Adding a vein block
  there would open it.**

No relevant call was found in: Waystones, Sophisticated Backpacks, Framed Blocks, Multiblocked2, Create Struts, Create
Diesel Generators, Modest Magic, Artifacts, Unium, Knack, Stint, Qualia, InControl, Collective, Longwings, Dramatic
Doors, Bells and Whistles, Critters and Companions, Variants and Ventures, Keeper's Wisps. Not enabled, so not read:
Carry On, Sable, Aeronautics, Quark, FallingTree, Mekanism, FTB Ultimine.

## Inferred none, not opened

The rest of BetterNether and BetterEnd, Rotten Creatures, Amendments, Farmer's Delight, Copycats+.

## Still not read

- **BetterNether and BetterEnd tree growth:** what a grown sapling's feature may replace. This is the main open item:
  a tree could overwrite a vein it grows into, though both mods' trees grow where these veins do not generate.
- Twilight Forest's Hydra, Naga, Yeti and Snow Queen breaking branches (the general test they may share refuses a
  vein: see the rows below).
- Amendments' fireball explosion, Rotten Creatures' mixins, the rest of Supplementaries' pulley mover.
- The vanilla End platform and Nether portal code itself; worldgen, decoration and client-only mods.

## Shown in the test world

`/test start N3` (`server_scripts/test_world/tests/n3_tin_vein_removers.js`). Each row also shows that the same remover
takes a control block, so a remover that simply did nothing fails.

All nine rows passed in a headless run on 2026-12-12 (168 jars of the test tier, plus the Zombie Break and Build
jar added with `--extra-mod`):

| Remover | Control it takes | Vein block |
|---|---|---|
| Deployer, punching with a diamond pickaxe | loose tin ore | stays |
| Mechanical drill | loose tin ore | stays |
| Piston | pushes stone | unmoved |
| TNT | stone | stays |
| Blue wither skull | obsidian | stays |
| Wither's and Ender Dragon's own tests | stone | refused |
| Mowzie's geomancy test | stone | refused |
| Twilight Forest's `canDestroyBlock` | stone | refused |
| Zombie Break and Build's unbreakable test | dirt | counts as unbreakable |

The last four rows ask the mod's own method; no monster or boss was made to dig. Not shown in the test world: the
portal and spawn platform cases above.

## A tool quirk met on the way

`node tools/jar.js` matches the start of a jar's file name, not the mod ID: Zombie Break and Build needs
`ZombiesBreak`, Keeper's Wisps `keeper-wisps`, and `create`, `kubejs` and `easy_npc` each match several jars.
