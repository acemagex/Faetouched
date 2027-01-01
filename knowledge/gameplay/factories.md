---
title: Factories
summary: Factorio-scale schematic multiblock frames with tiered fillers and real core machines, MBD2 architecture, ADR 0013 Hand and Hearth boundary, and open questions.
kind: spec
status: draft
updated: 2027-01-01
covers:
  - mbd2/README.md
  - mbd2/machines/*.json
  - tools/mbd2-gen.js
  - minecraft/kubejs/data/faetouched/factories.json
  - minecraft/kubejs/*/faetouched_factor*.js
depends_on:
  - knowledge/decisions/0013-factories-use-mbd2.md
relates_to:
  - knowledge/vision/pack-vision.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - knowledge/technical/mbd2/mbd2-machine-design.md
  - knowledge/technical/mbd2/mbd2-file-format.md
---

# Factories

## Goal

Make bases feel like sprawling, growing Factorio-style plants without the tick cost of hundreds of active machines: a factory looks like a large industrial structure, while only a few core and port blocks do real processing ([Vision Pillar 2](../vision/pack-vision.md#design-pillars)).

## Factory Module Design (Author Spec)

Settled by the author (2026-10-22 & 2026-10-23; the rules of the first slice 2026-12-30):

1. **Skeleton from a schematic:** Each factory is a premade frame placed from a Create schematic. Schematics never include filler blocks.
2. **Tiered filler blocks:** The frame defines slots the player fills with valid blocks from that factory's filler category. Every slot must hold a filler, even the plainest. Better fillers help as **one step, once the whole set is better**: a factory counts as its plainest filler.
3. **Real core machine & visible logistics:** One real core machine sits at the heart (e.g., a millstone in a milling factory), surrounded by frame blocks that only form when paired with valid fillers. Where possible, the core machine really runs and real logistics blocks (hoppers, chutes) form part of the structure so material flow is visible.
4. **Ports & factory-only intermediates:** Real input/output ports convert inputs into a factory-only intermediate item, feed it to the core machine, collect the result, and output the product.
5. **No bypass:** Because the intermediate item exists only inside the factory loop, factory recipes cannot be bypassed outside the structure.
6. **Non-linear growth:** More modules, larger frames, and higher-tier fillers interleave so players make real scaling tradeoffs rather than climbing one linear upgrade tree.
7. **Clear build previews:** a click on the controller names the first wrong place and what fits there, or how the block there should be turned. A sneaking click starts a building mode: every missing block is a ghost under a blue tint that gently brightens and dims, all together and in full light, each goes as it is built, and when the player leaves the area the rest fade out smoothly with a sound. Each factory also has its pages in the recipe viewer and, the same ones, in a guide book that one can carry ("A guide book as well", the author, 2027-01-01).
8. **Blueprint distribution:** schematics are **found, bought or earned**, not crafted. A Factorio-style blueprint library (or Patchouli index) is desirable.
9. **Broken at work:** the batch being worked on is lost; everything else stays.

### Design Rules

- Every factory recipe must beat its standalone-machine equivalent on **ratio** or **merge several steps into one** — speed alone is never enough justification. How much is a number of each factory, "super variable dependent on process" (the author): the first gives twice the single machine's yield.
- Standalone machines teach the early game with intuitive recipes; factories take over as scale matters.
- Frames, fillers and modules also raise the best grade a machine can make of a process that players do by hand ([Machines and Handwork](professions/reusable-patterns.md#machines-and-handwork-settled)).
- Each factory gets its own distinct casing look (author-owned art).

## MBD2 vs. `Hand and Hearth` Capability Boundary (`ADR 0013`)

Per [ADR 0013](../decisions/0013-factories-use-mbd2.md) (amended 2026-11-30 & 2026-12-19):

- **Use [Multiblocked2](../technical/mods/core-and-tooling/mbd2.md) (`21.1.3` + LDLib2 `2.2.52` + Photon `2.2.14`)** for any machine that is **recipe-shaped and only needs to run while chunk-loaded** — including both large factory modules and smaller animated kinetic machines (such as textile scutchers, hacklers, fulling mills, and Jacquard looms).
- **Use planned [Hand and Hearth](suite-roadmap/hand-and-hearth.md)** for interactive or world-process blocks needing **multiple clickable parts, player-read physical states, or progression while unloaded**.

## Implementation Architecture (`Multiblocked2` + `Create`)

> **Build status:** the first factory, the [Bone Works](#the-first-factory-the-bone-works), works on placeholder goods and is off in normal play. `mbd2/machines/` also holds one live single-block machine (`gas_vent.json`) and test machines. `tools/mbd2-gen.js` writes the machine files, GeckoLib renderers and a factory's schematic ([how to draw a structure](../../mbd2/README.md)).

- **Text-generated specs:** Machine definitions live as JSON specs in git compiled to MBD2 plain-NBT files by `tools/mbd2-gen.js`, never hand-edited in the in-game GUI ([MBD2 file format](../technical/mbd2/mbd2-file-format.md), [MBD2 kinetic machines](../technical/mbd2/mbd2-kinetic.md)).
- **Fillers & tiers:** Filler slots match one block tag (any block state counts). A script finds the plainest filler when the structure forms, keeps the tier in the controller's own data, and sets a recipe's output from it (`onStructureFormed`, `onBeforeRecipeModify`).
- **Recheck cost (read in `21.1.3`):** a formed structure is checked again when a block **state** in it changes, never when items move. A working millstone, a full hopper and a chute change no state; a hopper switched by redstone does. Such a check doesn't disturb the recipe at work, and takes about 0.02 ms for the 36 blocks of the first factory; switching a hopper inside it takes 0.04 ms, outside 0.002 ms.
- **Core machines, layers & power:** Real logistics blocks and the core machine match by block alone (so running millstones and full hoppers stay formed). Bigger frames use repeatable layers; throughput scales via `max_parallel`; power runs natively on Create stress and RPM.
- **Block requirements & world effects:** Unlike retired MMR, MBD2 has no built-in structure block edits, XP outputs, or command/loot outputs — a shared data-driven KubeJS recipe-event script handles them ([MBD2 machines](../technical/mbd2/mbd2-machine-design.md)).
- **Data-component & Qualia outputs (verified):** Default MBD2 recipe builders strip item components unless copied, but **KubeJS MBD2 hooks and live [Qualia](../technical/suite-bridges/suite-qualia.md) (`0.9.1`) MBD2 carry rules reliably write components onto both item and fluid outputs** (verified in `b2_machine_stamps_output.js` and `h4_machine.json`).
- **Additive frame + filler looks:** While formed, filler slots swap to proxies rendering each filler's formed model synchronized to controller state (GeckoLib animations + Photon VFX supported), so required models add (`frames + fillers × roles`) instead of multiplying. Cross-filler connected textures are not possible this way.
- **Create schematics:** Create `6.0.10` reads the server's copy at `schematics/uploaded/<owner>/<file>` and the player's at `schematics/<file>`. `tools/mbd2-gen.js` writes both from the machine's drawing, without the filler slots. A `create:schematic` that names the file, the owner `faetouched` and the bounds in its components works like an uploaded one, so a loot table hands it out, to a chest, a trade or a quest alike.
- **Guide pages:** each factory's controller and ports have three short pages in EMI (what it makes and a full set, how to build it, how it runs and what stops it). `client_scripts/faetouched_factory_guide.js` makes them from the data file and the schematic; only the line `info.faetouched.factories.<name>` is written for each factory. `tools/test-factory-guide.js` fails for a factory without it.
- **The guide book:** one Patchouli book for all crafts of the pack, `faetouched:guide`, with factories as its first chapter. The same script makes its pages from the same lines, and the test holds the two against each other, so a number is never right in one and wrong in the other. A picture shows the schematic with the plainest parts in the open places. [Faetouched Fixes](../../fixes/docs/guide-book.md) brings the title. A changed number is in EMI after `/reload`, in the book after a restart. Patchouli shows only the first part of a text whose first part isn't empty, so a page's text begins with an empty one. Another craft gets its chapter by making `entries/<craft>/...` and a `categories/<craft>` in the same way. For now it comes from the creative menu and the kit: how a player gets it is the author's to design.

## The First Factory: the Bone Works

A tower 3 wide, 3 deep and 4 high, on placeholder goods: bones in at the intake on top, bone meal out at the outlet at the bottom front. Every good and number is in `minecraft/kubejs/data/faetouched/factories.json`.

- **Line:** intake (4 bones become a charge) → hopper → Create millstone (grinds the charge) → hopper → outlet (the ground charge becomes bone meal). A cogwheel at the back turns the millstone. The controller runs only the first and last step, so nothing gets past the core.
- **Yield:** 4 bones give 30 bone meal with plain fillers (bricks), twice the 15 of a single millstone, and 36 with a full set of brass blocks.
- **No bypass:** a charge taken out by hand is good only for going back in at the intake. The ports take goods from hoppers, chutes and hands.
- **Proven on a server with nobody near** (test `FAC1`): it forms within a second, also from its schematic and turned; all goods come out, none too many; a break costs one batch for each step at work.
- **What it costs the server** (test `FAC2`, 2026-12-30, 100 factories against 400 millstones that grind the same number of bones, each with its hoppers and barrels):

  | A tick, over the empty land | Round 2 | Round 3 | For one |
  |---|---|---|---|
  | 100 factories at work, 3,000 bone meal in 100 ticks | 2.1 ms | 1.4 ms | 0.017 ms |
  | 100 factories without goods | 1.7 ms | 1.8 ms | 0.018 ms |
  | 400 millstones at work, 1,497 bone meal in 100 ticks | 1.6 ms | 0.8 ms | 0.012 ms for four |

  For the same bones a factory costs somewhat more than its four millstones, for the same bone meal somewhat less. So a structure is no burden, but it saves tick time only through its yield and through how many raw goods one run of its core stands for (`raw_per_charge`). Waiting costs as much as working. The run had no Lithium, which the pack has.
- **The building mode:** the server says which blocks are missing, looking every 5 ticks, and tells the player's game only when that changes. The game draws them as [Heddle](../technical/suite-bridges/suite-heddle.md) scenes under one tint, which needs Heddle 0.33.0; with an older one the player is told so and sees no ghosts. A scene holds 64 blocks and there are two, so in a larger frame the 128 lowest show first. Reach, colour, strengths, pulse, fade and sound are the `ghosts` part of the data file. The blue is the author's pick: a paler one turns pinkish at night under the shader pack.
- **The switch:** it exists only while `minecraft/local/first-factory.json` does. `/faetouched_factory kit` gives everything for one.
- **Files:** `mbd2/machines/bone_works*.json`, the `faetouched_factor*.js` scripts, and the loot table `faetouched:factories/bone_works_schematic`.

## Open Questions

1. Which specific processes receive factory modules, at which progression stage, and do standalone recipes remain afterward?
2. Which sides of other core machines take and give items? The millstone is the same on every side, takes only what it can mill and gives only its output. Chutes have an item handler, funnels have none. The other machines are unread.
3. Where is each schematic found, bought or earned?
4. Per factory, does casing variation use repeatable layers alone or controller-state rules?
5. Blueprint library solution for 1.21.1 NeoForge (a chapter of the guide book vs future mod).
6. How does a player get the guide book?

## Sources

- Refactored from archived [factories.md](../archive/wave3-v1-systems/factories.md) (Create `6.0.10`, Patchouli `93`, PonderJS `2.4.0` jar audits; reconciled with `ADR 0013` and `Qualia 0.9.1` B2/H4 verification).
