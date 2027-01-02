---
title: Sea Silk (Clams, Methane, Byssus)
summary: "Sea silk as built: methane pockets under warm and mild seas, the fae clam that lives on one, its strand, the byssus and the cloth."
kind: spec
status: active
updated: 2027-01-01
covers:
  - minecraft/kubejs/startup_scripts/faetouched_sea_silk.js
  - minecraft/kubejs/server_scripts/faetouched_sea_silk.js
  - minecraft/kubejs/data/faetouched/sea_silk.json
  - minecraft/kubejs/data/faetouched/effluvia/emission/**
  - minecraft/kubejs/data/faetouched/worldgen/configured_feature/methane_pocket.json
  - minecraft/kubejs/data/faetouched/worldgen/placed_feature/methane_pocket.json
  - prototypes/textiles/paint-sea-silk.js
depends_on:
  - knowledge/gameplay/textiles.md
relates_to:
  - knowledge/gameplay/textiles-built.md
  - knowledge/gameplay/gases/catalog-and-simulation.md
  - knowledge/gameplay/suite-roadmap/effluvia.md
---

# Sea Silk (Clams, Methane, Byssus)

The fifth fibre of the [textile craft](textiles.md), from the clam to the cloth. Goods, numbers and pictures are placeholders. It needs Effluvia 0.1.0: with an older one none of it is there. Test `TX7` plays all but the combing, spinning and weaving, which are wool's and flax's.

| Step | Where | What decides |
|---|---|---|
| Finding a clam | Warm and mild seas (biome tag `faetouched:clam_seas`), on a black patch of the floor where bubbles rise | Only land made after they came has them |
| Growing | On the clam, by itself | A layer of methane for each block of strand, up to the air, and one for the byssus. **Grade** by how often it found no gas while this strand grew: never fine, once or twice plain, more often poor |
| Cutting | The byssus on the water, with shears, by hand or deployer | The grade is kept, and the clam begins anew |
| Combing | Hackle or hackler, as wool | **Quality** as wool's. Two combed byssus from one, and no tow |
| Spinning | Spinning wheel, as wool | **Grain** as wool's |
| Weaving | Create deployer and press, as flax | The weakest of four threads |

## The Pocket

- **Methane from rot** ([the gas](gases/catalog-and-simulation.md)) lies in a hollow one block under the sea floor, walled with clay, with a cluster of fae clams, one block, over its middle.
- **What shows it from above:** the floor is blackened silt, and some of it, seeping silt, bubbles as long as gas lies right under it and water over it.
- **What lies in it:** rotting wrack, wasting wrack and spent wrack. The first two give off methane, and after about an hour each has become the next; spent wrack gives none. So a pocket found early still has rot in it, and it rots only while somebody is near.
- **Opened from above,** the gas goes up through the water and is lost.

## The Clam

- **It can't be moved.** Broken by anything it gives nothing, and its strand goes with it. So does a clam with no solid block under it or no water round it.
- **It is open** when it found gas at its last try, and shut when it did not. It tries about once in 68 seconds (the game's random ticks), and takes from the cell under the block it sits on.
- **Its strand** pushes seagrass and kelp aside. Broken, it gives nothing and grows again from there. Byssus broken without shears is lost.
- **Keeping it going:** lay fresh rotting wrack on the pocket's floor (two from eight kelp and a rotten flesh), or lead methane in through a Create pipe. Shut out of gas it waits, and what it missed before a strand began never counts.
- **Time away spoils nothing:** with nobody near neither clam nor rot goes on.

## As a Lining

Sea silk keeps a doublet from ever soaking ([Haft and Helm](../technical/suite-bridges/suite-haftandhelm.md#the-garments)).

## The Author's Calls (2026-12-30 to 2027-01-01)

- Clams grow in warm and mild seas. A broken one gives nothing.
- The gas is methane from rot, in a pocket that the land makes, with signs of it on the sea floor.
- A clam may be kept going by pipe too.
- Steady feeding sets the grade.
- Pearls come later, on glimmermist.

## Placeholder Pictures

Drawn by `prototypes/textiles/paint-sea-silk.js`, in `minecraft/kubejs/assets/faetouched/textures/`:

- `block/`: `rotting_wrack`, `wasting_wrack`, `spent_wrack`, `blackened_silt`, `seeping_silt`, `fae_clam`, `fae_clam_flesh`, `sea_silk_strand`, `byssus_poor`, `byssus_plain`, `byssus_fine` (`.png`)
- `item/`: `byssus`, `combed_byssus`, `sea_silk_thread`, `sea_silk_on_the_loom`, `sea_silk` (`.png`)
- The clam's shapes are `models/block/fae_clam.json` and `fae_clam_open.json`.
