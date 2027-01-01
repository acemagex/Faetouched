---
title: Moon Silk (Moths, Worms, Cocoons)
summary: "Moon silk as built: moths that come by night, the leaf-lined frame they lay on, worms and cocoons, steam, boiling, the reeler and the cloth."
kind: spec
status: active
updated: 2027-01-01
covers:
  - minecraft/kubejs/startup_scripts/faetouched_moon_moth.js
  - minecraft/kubejs/server_scripts/faetouched_moon_moth.js
  - minecraft/kubejs/data/faetouched/moon_moth.json
  - minecraft/kubejs/data/faetouched/instinct/moon_moth.tree.json
  - minecraft/kubejs/data/faetouched/handandhearth/process/raising_moon_silkworms.json
  - mbd2/machines/reeler.json
depends_on:
  - knowledge/gameplay/textiles.md
relates_to:
  - knowledge/gameplay/textiles-built.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
---

# Moon Silk (Moths, Worms, Cocoons)

The fourth fibre of the [textile craft](textiles.md), from the moth to the cloth. Goods, numbers and pictures are placeholders. It needs Hand and Hearth 0.9.0. Test `TX6` plays all but the weaving, which is flax's.

| Step | Where | What decides |
|---|---|---|
| Lining | A bamboo frame, clicked with silver birch leaves | Each leaf is one of 16 the frame holds. More go on by hand or hopper |
| Laying | A moon moth, on a lined frame under the open sky | 2 to 4 eggs, 16 to a frame. An egg has no grade |
| Hatching, eating | The frame | 5 minutes, then 10 while it eats three leaves. **Grade** by how long it went hungry in all: up to 30 seconds fine, up to 5 minutes plain, longer poor |
| Taking the cocoon | By hand, or steam under the frame | 5 seconds in steam, and it drops through as an item |
| Boiling | A heated Create basin with a mixer, 250 mB of water | The grade stays |
| Reeling | The reeler | One cocoon, one thread. **Quality** as its fillers allow: plain, or fine with brass |
| Weaving | Create deployer and press, as flax | The weakest of four threads |

## The Moth

- **It comes by night** in the woods of the biome tag `faetouched:moon_moth_woods` (birch and flower forests and their like), at most three round a player, and goes when everybody has gone. One with a name stays.
- **It is fed first:** it looks for a lily of the valley or a glowflower within 32 blocks and drinks; the flower stays. Then it looks for a lined frame with a leaf and a free place, and lays. A minute later it is hungry again.
- **It lays on nothing else,** neither on a bare bamboo frame nor on a tree, and it sees no frame or flower under a roof. By day it rests; by night no lamp holds it.
- **The wait is chance:** a look takes in every second block, so it hits a single flower or frame one time in four, and after a look in vain it rests 10 seconds. Two moths with single flowers and one frame need 1 minute for half of all layings and up to 3 for nearly all (worked out, not measured). Two by two of each are found at the first look.
- **Its wits** are an [Instinct](../../suite/instinct/README.md) tree. The frame is found by Hand and Hearth's rule `handandhearth:station`.
- **What many cost:** 48 in one view take 0.37 ms of a frame on the maintainer's PC; three round a player are a fortieth of a millisecond.

## The Frame

- **Care is the keeping full.** One filling of 16 leaves feeds five worms; sixteen worms eat it bare in a little over 3 minutes, and 48 in all. A hopper with leaves does it too. The moon has no say in it.
- **Time away spoils nothing.** With nobody there hunger stops at half of what the worm's grade can bear. Worms with no leaves wait and say so, and so does a cocoon that nobody takes. A worm can't be lifted.
- **Eggs can be moved** to another lined frame by hand.
- **A broken frame** drops what lay on it. A half-grown worm goes on where it was on the next frame.
- **Steam** is the gas steam or scalding steam, in the block right under the frame. No hopper or deployer takes a cocoon that steam has not loosened. No recipe makes steam: it comes from [reactions of gases](gases/reactions.md). By hand no steam is needed.

## The Reeler

Built and driven like the [scutcher and hackler](textiles-built.md#flax-by-machine-built). It lays no heap on the ground: with no chest or machine behind it, it waits and says so. There is no reeling by hand.

## As a Lining

Moon silk stops some of magic, and wears by the weaker of its grade and quality ([Haft and Helm](../technical/suite-bridges/suite-haftandhelm.md#the-garments)).

## The Author's Calls (2027-01-01)

- Silver birch leaves, lily of the valley and glowflowers stay, and so does the name "Boiled Moon Cocoon".
- Moths come by themselves at night. A wait of up to three minutes for a laying is fine.
- A cocoon gives one thread, a cloth takes four.
- Care sets the grade, whatever the moon.

## Open Questions

1. Whether a moth may lay on wild leaves too.
2. An easy source of steam for a farm that runs by itself.
