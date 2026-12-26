---
title: "Pollard: Trees Drawn as They Lean"
summary: "How a leaning tree is drawn and clicked: how far each part goes, which block is under the crosshair, what stays upright, the player's switch, what is not right."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/lean/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/mixin/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/compat/jade/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Askew.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Bend.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/Rootward.java
  - suite/pollard/src/main/java/dev/acemagex/pollard/tree/Rooted.java
  - suite/pollard/src/main/resources/pollard.mixins.json
depends_on:
  - suite/pollard/docs/tree-and-fall.md
relates_to:
  - knowledge/gameplay/professions/felling-by-the-lean.md
---

# Trees Drawn as They Lean

Every Dynamic Trees tree is drawn leaning by [its lean](tree-and-fall.md#the-lean), 0 to 7 degrees. What is looked at goes with the drawing: [the crosshair, the outline, the cracks and the chips](#under-the-crosshair). Its blocks stand where they stand, for walking, falling and arrows. A plumb line tells the same lean, and it is needed: 3 degrees are hard to see. The author chose it ("Yes, up to 7 degrees") after [a trial in a client](../../../knowledge/archive/proposals/leaning-trees-drawn.md).

A client with Sodium, Iris and Dynamic Trees shows it; what has been looked at is under [Tests](#tests).

## How Far Each Part Goes

`rules/Bend` gives the distance by the height above the foot: nothing on the ground, from the second block on as steep as the lean, higher up less and less, and never more than about a block.

| Lean | 2 up | 4 up | 8 up | 16 up | 30 up |
|---|---|---|---|---|---|
| 1.5 degrees | 0.03 | 0.09 | 0.19 | 0.40 | 0.71 |
| 3 degrees | 0.07 | 0.17 | 0.38 | 0.73 | 0.96 |
| 5 degrees | 0.11 | 0.28 | 0.61 | 0.93 | 0.99 |
| 7 degrees | 0.15 | 0.40 | 0.79 | 0.98 | 1.00 |

- **Why it stops at a block:** Sodium draws a map section (16 by 16 by 16 blocks) only while it is in view, with a little more than a block of room around it. What reaches farther out of its section is gone at the edge of the screen.
- **A trunk thicker than a block** already uses some of that room, so its tree goes less far: 0.6 for one 2 blocks wide, 0.1 for one 3 blocks wide.
- **The foot stays where it is,** so a trunk stands on its soil, and on roots, without a hole or a step.
- **The lowest block goes half a pixel at most.** The lines a notch is cut along stand upright, half a pixel before the bark, and so stay in sight.

**Wood** is slanted within its block, so a trunk has no steps. **Leaves** and what hangs on a tree are moved whole. `rules/Askew` holds this for one block, and the drawing, the crosshair and the outline all go by it.

## Which Tree a Block Belongs To

`tree/Rooted` finds the foot of a block's tree. From leaves it goes to the wood beside them, by the distance Dynamic Trees keeps in each leaf block, and keeps to its own kind of tree. A leaf that has lost those it hung on goes with the nearest wood within 4 blocks. From wood it takes the shortest way to a foot that never goes from thick wood to thin, since a tree gets thicker all the way down. Two things make it thinner, and are known: a stripped block is a pixel thinner than it grew, of some trees the one above it too, and a trunk with no room beside it is held at one block. Where two trees of one kind touch, a piece goes with the nearer foot, whatever was drawn first. Wood whose soil is gone stands upright, but for twigs that touch a neighbour of their kind. One search looks at 1,024 pieces at most.

| Block | Goes with |
|---|---|
| Wood of the family | Its own height |
| Leaves | Their own middle |
| Snow | The leaf or wood under it |
| Fruit of Dynamic Trees | The leaf over it |
| Pods, cocoa, bee nests | The wood they are on, at their own height |
| A vine | What it clings to or hangs from, up to 24 blocks above, so it hangs straight; the bark of a thick trunk is its trunk |

Roots, the cactus and the giant mushrooms of Dynamic Trees Plus, wood with no foot, and blocks a player hangs on a tree stay where they are.

## How It Is Drawn

**In the world:** when a map section is built, each block's place is worked out and stays as it is until the section is built again. Nothing is done in a frame.

- The game draws some blocks beside their place, such as flowers, and asks each block by two methods. `client/mixin/BlockStateMixin` answers there for tree blocks. Sodium asks the same methods, **after** it has worked out the light, so a tree is lit as it stands.
- The game refuses to start with a solid block that is drawn beside its place. `SolidBlockMixin` lets tree wood by.
- The game leaves out the side of a block that a solid one beside it covers: the ground under a trunk as thick as its block, or the earth beside it on a slope. Wood that leans moves off it, so to the game it covers nothing. Sodium and More Culling ask the same.
- `client/lean/SlantedWood` stands around Dynamic Trees' models of wood and slants their faces.
- **With smooth lighting off** the game lights a side from the block before it only if it lies on the edge of its own or beyond, and a slanted one doesn't. A trunk just as thick as its block would be all but black, and a thicker one a step darker. `client/lean/FlatLight` gives each such side the light it has upright.

When the client starts, all of it is tried on one block. **If another mod keeps it from working, trees stand upright** and the log says `trees are drawn upright`. A block whose place cannot be worked out is drawn upright, and the first one is logged.

**A falling tree** begins as it stood. `client/lean/FallingLean` draws Dynamic Trees' falling tree with the same bend, less of it the more the tree has turned, and none from 45 degrees on. A cut limb or a cut top bends with the tree it came from. The log on the ground is straight.

**The notch, the back cut and the saw's cut** are drawn on the bark where it is seen.

## Under the Crosshair

**The block whose wood or leaves are seen under the crosshair is the one that is outlined, struck, broken and clicked,** also where the bend has carried it before the place of the block beside it. Where a trunk stands and is not seen, one looks through to what is behind.

- `client/mixin/PickMixin` sits in the game's own look for the crosshair, and `client/lean/SeenPick` puts its hit right. It asks the blocks the ray passes and the eight beside each, for no part goes farther than a block, each with the ray moved back by as much as the block is seen beside its place.
- **The hit that goes out is an ordinary one:** the block, the side, and the place on the block as it stands. The server knows nothing of the lean.
- **No hand reaches farther.** Both the place that is seen and the block as it stands must be within reach. High on a hard lean this costs up to a block of reach on the side the tree leans to.
- **Whether a creature is nearer** goes by the place that is seen. Cut Through looks on for creatures with a ray of its own, past what one can walk through; so where a creature is found, one more look asks whether wood is seen before it. `PickMixin` comes after it, whichever loads first.
- **With the head inside seen wood,** as on a ladder on the side the tree leans to, the blocks are found and outlined where they stand. Leaves only seen round the head are looked through.
- `OutlineMixin` slants the outline with the wood, and `ChipsMixin` moves the chips that fly. The cracks are drawn with the block's own model and so go along.

**Jade's tooltip** names what is seen there too. Jade looks for itself, from the camera to the place of the hit and at blocks as they stand, so beside a leaning tree it could name an upright trunk that isn't seen. Its plugin interface asks other mods what to name instead of what it found: `compat/jade/client/SeenTarget` answers, and `client/lean/SeenAgain` looks along the same way as Jade, by `SeenPick`'s rules. Where no tree has a say, Jade's own find stays. It answers only for what Jade found itself, not where Jade Addons asks about a block of a Create contraption. Creatures and dropped items are Jade's to find: one it found off the way to what is seen is not named, and an item in the air can be missed where it hangs before seen wood or in a trunk's empty place.

The log says at the start how it stands: that Jade's tooltip goes by what is seen, that there is no Jade, or that `this version of Jade does not take Pollard's hook`. In the last two cases all else works as before.

If another mod keeps the first of these mixins out, upright blocks are picked and outlined, as without Pollard. Chips fly from the seen wood all the same.

**What stays upright:**

- **Walking, falling, climbing and arrows.** The switch is each player's own: if it moved what one bumps into, the player's game and the server would disagree.
- **What is placed against a tree** stands in the place beside the upright block, since blocks have no places between. High up on the side the tree leans to, it stands partly within the wood that is seen.
- **Whatever looks along a ray of its own:** buckets, the commands under `/pollard`, the debug screen's "Targeted Block", trees seen through a portal, and Heddle, for its scenes and for the server's look at what a player clicks.

## The Switch

`leaning_trees` in `config/pollard-client.toml`, also in the game's mod list under Pollard; `true` by default. A change shows at once: all map sections are built again. Off, trees are drawn, outlined and clicked upright. How trees fall is the same either way.

## What Is Not Drawn Right

- **The thickest trunks,** 3 blocks wide, stand all but upright.
- **Without Sodium** the game leaves no room around a section: leaves can vanish at the edge of the screen.
- **A leaf's side against a solid block** is left out, as always, and shows as a gap where the leaf leans away from it.
- **Earth beside a trunk on a slope** is dark where the trunk leans away from it: it is lit from the trunk's own block.
- **Water beside a trunk as thick as its block** has no side there, so a thin gap shows where the trunk leans away.
- **With shaders, the shade at noon** under a leaning tree is solid, and under an upright one dappled: 19% darker on the one tree measured, no darker in the morning. Why is not known.
- **A falling tree or a limb chopped off** can be missing for a frame: Dynamic Trees draws a falling piece only from its first tick on. Seen in two of seven limbs, both sent to the client in the middle of a tick.
- **A tree that grows thicker than 10 pixels' radius** can show a seam, a pixel for each step it grew, until the sections above are built again.
- **Loose twigs** and other plants at its foot do not lean.

## What It Costs

- **A frame:** for standing trees, one look along the crosshair's ray, at the few blocks beside it: 0.5 microseconds with no tree near, 0.9 at a trunk, 2.4 in a crown (measured outside the game, without the search for the foot, which is kept for half a second; the game's own look takes 0.1 to 0.2). A falling tree has its faces made anew each frame until it has turned by 45 degrees.
- **A tick:** nothing without Jade. While Jade shows a tooltip, one more look of the game's and one such look at the blocks beside, or two of each while Jade looks for fluids a second time.
- **Building a section:** a look for the foot for each tree block. What is found is kept for half a second for each building thread. The server row `rooted` writes how long a whole oak takes. A leaf with neither wood nor better leaves beside it is the dearest: it looks through up to 729 places.
- **The sides drawn beside leaning wood** add 0.04% to what Sodium holds, in a wood of 324 trees on flat ground, and nothing to a frame. On a steep slope it is more.
- **Measured on 2026-12-25,** with Sodium and Iris, in a wood of 324 trees with 141 sections in view. **A frame:** 0.358 ms instead of 0.346, and with shaders no difference. **Building all sections anew:** 45 ms instead of 34, and with shaders 127 instead of 118. **In the whole pack** (283 mods, with shaders) no cost could be told from chance, standing in a grown forest or flying over new land.

## Tests

- **JUnit:** `BendTest`, `RootwardTest`, `ShearTest` (blocks of a trunk meet without a step), `FlatLightTest` (the game's own renderer lights leaning wood of three thicknesses as upright) and `LeanHookTest` (without the mixins nothing leans; wood that leans covers nothing). `SeenPickTest`: the seen wood is hit and the empty place is not, the reach is no wider, 8,000 looks in random woods find what asking every block finds, upright trees give the game's own hit, and the drawn face, the pick and the outline lie on each other; a tooltip that looks for itself is put right beside a leaning tree and left alone elsewhere.
- **Server rows:** `rooted`, `hangs`, `bark` and `remnant` check on Dynamic Trees' own trees which tree each block belongs to.
- **The suite's build** checks that each mixin's target is in NeoForge's game classes.
- **Seen in a client** on 2026-12-25, with the pack's Sodium and Iris: five leans, the switch, the foot from all sides and on a slope (with More Culling too, and with smooth lighting off), the light with and without shaders, the start of the fall, chopped limbs, the cracks of a block, the edge of the screen, and what hangs on a tree. With smooth lighting off, a leaning trunk as bright as an upright one (38.5 against 38.9 of 255 on an oak, 22.6 against 21.3 on a dark oak). In the whole pack: a grown forest, trees seen through a portal, and a Create machine that carries a piece of a tree. By hand, with the lean and against it: the plumb line, the notch, the back cut, the wedges, the limbs, the rings and the split. In the whole pack, on a trunk leaning 6.8 degrees, 4 to 16 blocks up and from all four sides: the crosshair hits what is seen in 960 of 960 looks (252 without the correction), the outline and the cracks lie on the slanted wood, with a shader pack too, and the chips fly from it.
- **With 0.7.1, in the whole pack** (2026-12-26): the outline goes round the whole of a trunk 36 pixels thick from all four sides (800 of 800 looks hit what is seen, 442 without the correction), a block can be placed against leaning wood, felling at the foot and dragging the log work as before, and Jade names what is seen.
- **Not seen yet:** a moving train.
