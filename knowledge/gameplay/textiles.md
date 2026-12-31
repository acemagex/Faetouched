---
title: Textiles (Fibre to Magical Cloth)
summary: "Textiles: flax, wool and thistledown as built, from raw stuff to cloth, and the author's design for the rest: moon silk, sea silk, Jacquard loom, woad vat."
kind: proposal
status: draft
updated: 2026-12-30
covers:
  - prototypes/textiles/plan.md
  - minecraft/kubejs/startup_scripts/faetouched_textiles.js
  - minecraft/kubejs/server_scripts/faetouched_textiles.js
  - minecraft/kubejs/server_scripts/faetouched_textile_machines.js
  - minecraft/kubejs/server_scripts/faetouched_thistledown.js
  - minecraft/kubejs/data/faetouched/thistledown.json
  - minecraft/kubejs/data/faetouched/textile_machines.json
  - minecraft/kubejs/data/faetouched/handandhearth/**
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
relates_to:
  - knowledge/gameplay/professions/index.md
  - knowledge/gameplay/gases/reactions.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/gameplay/suite-roadmap/effluvia.md
---

# Textiles (Fibre to Magical Cloth)

No Create addon on 1.21.1 NeoForge covers a full textile pipeline, so Faetouched builds its own. Settled as the author's craft design on 2026-11-29, this chain also sets the **target complexity baseline** for all other [Professions](professions/index.md). **Flax, wool and thistledown are built**, from [stalk](#flax-by-hand-built), [fleece](#wool-built) and [seed](#thistledown-built) to cloth; the rest is design. Implementation targets the **Systems Suite** (`Qualia`, `Hand and Hearth`, `MBD2`, `Create compat`, `Effluvia`), superseding the earlier KubeJS-only feasibility sketch in `prototypes/textiles/plan.md`.

## Core Principles (Author Spec, 2026-11-29)

1. **Layered processing:** Every stage works in **layers** — up to 8 layers condense into one full block.
2. **Specialty harvest:** Items are obtained only by harvesting layers or blocks with **shears** or another specialty tool.
3. **Direct machine handoff:** One machine's output can feed straight into a compatible next machine, skipping manual shearing.
4. **Graded products:** Every textile product carries a **grade** and a **quality** (implemented via [Qualia](../technical/suite-bridges/suite-qualia.md)), stacking only when identical. Each has **three levels**: poor, plain, fine.
   - **Grade** is the fibre itself. The plant and the retting set it, and nothing raises it later.
   - **Quality** is the work. The weakest step counts.

## The Six Fibre Chains

- **Flax (water retting only):** Uses `supplementaries:flax` / `supplementaries:flax_seeds`. Submerged retting gradually emits `bog_miasma` — if the miasma has nowhere to vent, the batch fouls and is destroyed. Once started from a block or partial layers, retting cannot be interrupted or harvested early. It is done in **both a pond and a vat**: the pond comes first and is slower, the vat is the better way later. In a pond the gas comes up at the surface, so a covered pond fouls too. A vat or a pond frame that is broken while it rets ruins what is in it, which drops as rotten stalks. With nobody near, retting stands still.
- **Scutching & hackling:** Small animated Create-powered machines that take stalks of any fibre and give fibre and tow ([built for flax](#flax-by-machine-built)).
- **Thistledown:** Growing thistle drops back to stage 1 and releases collectible **thistledown gas** when blown by a Create fan at full maturity. Blowing a fan during a growth tick **kills** the plant, so automation must time full maturity. A loom weaves thistledown gas into thistledown silk ([built](#thistledown-built)).
- **Moon moths & moon silk:**
  - Wild moon moths periodically eat a specific plant to lay eggs, laying strictly on one leaf type.
  - Using that leaf on a horizontal bamboo frame creates a **leaf-lined frame** holding up to **16 eggs**, each on an independent timer.
  - Eggs hatch into visible moon silkworms that eat leaves and spin cocoons. Cocoons harvest by right-click or drop through the frame when **steam** passes through (`GAS_SENSORS` / Effluvia hook).
  - Heated basin mixing boils cocoons into sterile cocoons (name TBD); a custom reeling machine spins thread, and a loom weaves moon silk.
- **Fae clams & sea silk:**
  - Fragile, waterloggable underwater clam clusters generated as world features (cannot be harvested or moved).
  - Fed the right gas from an air pocket beneath their supporting block, clams grow an unharvestable underwater strand upward like kelp; where it touches air at the surface, it converts into a single harvestable layer of **byssus**.
  - Fed a more expensive gas, a clam instead grows a valuable **pearl** periodically and opens to display it.
- **Wool:** Washed with a Create fan into washed wool + **lanolin** (also an Alchemy input for enfleurage; see [Craft Designs](professions/craft-designs.md)), then follows the standard thread/weaving sequence ([built](#wool-built), but for what lanolin is good for).

## Flax by Hand (Built)

Placeholder content on [Hand and Hearth](suite-roadmap/hand-and-hearth.md) stations (it needs 0.8.1). Every number is a line of a file in `minecraft/kubejs/data/faetouched/handandhearth/`; test `TX1` plays the chain up to the cloth, and `TX2` the bleaching.

| Step | Station | What the player does | What decides |
|---|---|---|---|
| Retting, slow | Retting frame, under water | Lays up to 8 stalks, each with its own time | Rets for 1 day, then **grade** by when it is lifted: plain, fine after 5 more minutes, poor after 10 |
| Retting, faster | Retting vat | 4 stalks for each time over, up to 8, in one bucket of water | The same in half a day. Under a lid the gas stays in and the batch fouls |
| Scutching | Scutching board | Works the blade | **Quality** by the blows: poor from 8, plain from 12, fine from 16; at 19 the fibre breaks to tow |
| Hackling | Hackle | Pulls the stalks through the teeth | Two long fibres, then one tow. Half combed (6 pulls) is plain at most, 12 keep the quality |
| Spinning | Spinning wheel | Turns the wheel | **Grain** by when it is taken off: coarse, plain, fine, snapped. Tow makes coarse thread alone |
| Weaving | Create deployer and press | A warp thread and three more | The weakest thread counts, for grade, quality and grain |
| Bleaching | The ground | Lays up to 8 linens out, and lifts them with shears | 5 minutes with glimmermist over them, open sky and daylight turn **colour** from raw to white, and the heap lies white. The rest stays as it was |

- **Eight layers** of any fibre make a heap on the ground, lifted with shears.
- **The mist fades** in the same daylight that bleaches (rule `R35` of [Gases Reactions](gases/reactions.md)): eight layers last about 24 seconds, so one heap takes about 100 layers (12.5 buckets) from a vent that keeps it covered. While it is gone the linen waits and loses nothing.
- **Flax itself** is Supplementaries' wild flax and its seeds. The plant sets no grade yet: retting alone does.
- **Glimmermist rises,** so it leaves an open meadow. Clear glass holds it in and lets the sky through.
- **Colour** is a third scale on the one linen item (`textile_colour`), where the vat's dyes can follow.
- **As a lining,** linen makes a doublet dry fast, and wears by the weaker of its grade and quality ([Haft and Helm](../technical/suite-bridges/suite-haftandhelm.md#the-garments)).
- **Rotten stalks** are what a fouled or broken batch leaves. Three make one bone meal.

## Flax by Machine (Built)

A **scutcher** and a **hackler** on [Multiblocked2](factories.md), on placeholder goods. Every number is in `minecraft/kubejs/data/faetouched/textile_machines.json`; test `TX3` runs them with nobody near.

- **The frame** is the same for both, 3 wide, 2 deep and 2 high: the controller at the front between two fillers, two more fillers behind it, and over it a drum on a Create shaft that runs from side to side. The rest is andesite casing.
- **Work:** stalks go in at the controller, by hand, hopper or chute. The drum needs 32 RPM and works faster the faster it turns.
- **What comes out** goes to whatever stands right behind the machine: a chest, or the next machine's controller. With nothing there it lies down as a heap, eight layers at most, and then the machine waits.
- **Grade** stays the fibre's. **Quality** is plain at best with plain fillers and fine with a full set of brass ones, and a hackler never betters the stalk it was given. Tow is poor, as by hand.
- **When it stands still,** a click with an empty hand says why: what is missing from the frame, a shaft that is still or too slow, no room behind it. A sneaking click takes out what is in it.

## Wool (Built)

On flax's own stations and machines, with placeholder numbers beside flax's. Tests: `TX4` from the sheep to the thread and the bleaching, `TX1` the loom, `TX3` the hackler.

| Step | Where | What decides |
|---|---|---|
| Breeding | Sheep | A sheep's fleece has the **grade**, plain in the wild. A lamb has one parent's; of five, one is a step finer. Of the other four, one in eight is a step poorer |
| Shearing | Shears, by hand or deployer | The wool has the sheep's grade. A dispenser's shears and a killed sheep give plain wool |
| Washing | A Create fan through water | White wool comes clean and keeps its grade; one in four leaves **lanolin**. Dyed wool only turns white, so it is washed twice |
| Combing | Hackle | **Quality** by the pulls: poor from 8, plain from 12, fine from 16; at 19 it tears to noils. Two combed wool, then one tuft of noils |
| Combing | Hackler | As its fillers allow: plain, or fine with brass |
| Spinning, weaving, bleaching | As flax | Noils are wool's tow: coarse thread alone |

- **Quality starts at the combing:** wool has no scutching, so nothing before it counts.
- **A heap holds one material.** A machine that finds flax lying behind it waits with its wool.
- **As a lining,** wool cloth stops what plain wool does, and wears by the weaker of its grade and quality.

## Thistledown (Built)

Placeholder numbers in `minecraft/kubejs/data/faetouched/thistledown.json`; test `TX5` plays it from the seed to the silk.

| Step | Where | What decides |
|---|---|---|
| Seeds | Short grass, one tuft in 40 | Nothing yet: no thistle grows wild |
| Growing | Farmland, in light of 9 or more | Four stages in still air, on wet ground twice as fast. A ripe plant left standing turns **silver** |
| Blowing | A Create fan, pushing or pulling | A ripe thistle gives 2 layers (250 mB) of plain down, a silvered one of fine down: that is the **grade**. Both are young again |
| Collecting | Gas collector, under a roof | Plain down mixed into fine makes it plain sooner or later |
| Weaving | Create spout and press, three times over | A linen thread is the warp, 750 mB of down the weft. The weaker of the two gives the grade; quality and grain are the thread's |

- **In the wind a growing thistle withers,** and bone meal there kills it too. So the fan stands still until the bed is ripe: a clutch and a lever will do.
- **A nozzle** on the fan scatters the wind, and then it neither sheds nor withers.
- **With no room** for its down a plant keeps it.
- **As a lining,** the silk softens a fall.

## Thread, Weaving & Finishing

- **Thread:** A **spinning wheel** (hand station), where the grain is chosen by **when the spinner stops**: coarse, then plain, then fine, and too long snaps the thread; progressing to a **spinning frame** (powered) with variable thread grain; a **rope plyer** machine; and **spinning gold** (endgame straw into gold thread, linked to fae debts — exact contract link open).
- **Weaving:** **Warp and weft** via Create sequenced assembly, plus a **Jacquard loom** multiblock whose rune cards select patterns — **every pattern applies with every thread type to every fabric type**.
- **Finishing & magical colour:**
  - **Fulling mill:** Dedicated animated MBD2 multiblock.
  - **Grass bleaching (settled 2026-12-20):** **Linen and wool cloth** laid out under **glimmermist + sky/day** bleaches in place while **preserving its Qualia (`grade` / `quality`)**. Both are [built](#flax-by-hand-built) as Hand and Hearth stations. It stands apart from live gas rule `R24` (which needs chlorine and skips block entities; see [Gases Reactions](gases/reactions.md)).
  - **Magical woad vat:** The sole dye system — specific fluid mixtures yield magical dyes restricted to pack textiles. On equipment/linings ([Haft and Helm](suite-roadmap/haft-and-helm.md)) dyes grant real gameplay effects; on placed cloth blocks they trigger dynamic visuals (animated texture overlays or sparkle particles).

### Explicit Author Cuts (2026-11-29)

Cut from scope: **teaseling / shearing the nap**, **felt (for now)**, **the rope walk**, **Habetrot / moonthread**, and **dew retting**.

## Data-Driven Registry Footprint

Variety lives in Qualia/item data rather than thousands of registry IDs:

| Axis | Representation | Registry Cost |
|---|---|---|
| Material (`flax`, `wool`, `thistledown`, `moon silk`, `sea silk`, `gold`) × Stage (`fibre`, `tow`, `thread`, `fabric`) | Real items + 1 layer block per material | ~24 items, 6 layer blocks |
| Grade & quality | [Qualia](../technical/suite-bridges/suite-qualia.md) discrete levels | None |
| Rune pattern, thread type, magical dye | Item data on 1 fabric item/material + blockstate/host data on 1 placed cloth block/material | None extra |
| Visual appearance | Layered tinted models (base + pattern overlay + dye/effect overlay) | Generated JSON only |

## Systems Suite Implementation Alignment

Reconciles the pre-Suite `prototypes/textiles/plan.md` (2026-11-29) with settled Systems Suite decisions (2026-11-30+):

- **Qualia (`0.9.1`, built):** Replaces `minecraft:custom_data` hacks for grade/quality storage, tooltips, Jade, EMI display, and MBD2 carry rules.
- **Hand and Hearth (Phase 3b, Tailor is first client):** Owns real-shape 8-layer blocks, retting vats and pond frames that vent their gas, 16-slot moon-moth bamboo frames with visible silkworms/cocoons, underwater clam hosts, and the hand spinning wheel — eliminating KubeJS `noCollision` / no-BER workarounds.
- **Multiblocked2 (`21.1.3`, built):** Owns recipe-shaped animated kinetic machines (scutchers, hacklers, spinning frame, rope plyer, fulling mill, Jacquard loom, magical woad vat; [ADR 0013](../decisions/0013-factories-use-mbd2.md)).
- **Create Compatibility Mod (Phase 3b):** Supplies Qualia carry hooks on Create washing, heated basin mixing, sequenced assembly, and spout filling — **no 3×3 generated recipe variants** (rejected 2026-11-30).
- **Effluvia (Phase 3a):** Supplies `thistledown`, steam cocoon-drop sensing, and glimmermist + sky/day Qualia-preserving cloth bleaching.
- **Trellis boundary:** [Trellis](../technical/suite-bridges/suite-trellis.md) live-session gardening uses plain species properties; if flax/thistle ever come from Trellis, fibre grade/quality enters at harvest or retting.

## Open Questions

1. What is left of the author questions in `prototypes/textiles/plan.md` §5: `Q4` to `Q6` (lanolin, frame visuals, clams), `Q8` (fulling) and `Q10` (equipment).
2. EMI discoverability (Pillar 5) for failure/world mechanics (fouled retting, steam-dropped cocoons); the seeds of thistle and its down have a page each.
3. Whether thistle seeds come from grass or thistles grow wild. Exact gases for sea-silk growth vs pearl production; exact leaf, host plant, and moon-phase rules for moon moths.
4. Full magical woad dye list (fluid recipes, equipment effects, and placed-block visual effects) and spinning gold's fae-debt link.

## Sources

- Refactored from archived [textiles.md](../archive/proposals/textiles.md) (2026-11-29) and aligned with `ADR 0013`, [systems-suite-gameplan.md](../archive/proposals/systems-suite-gameplan.md), and 2026-12-20 grass-bleaching call.
- The author's six answers of 2026-12-30: levels, grade and quality, pond and vat, a broken vat, the hand wheel's grain, which cloth bleaches.
