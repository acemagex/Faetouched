---
title: Vein by Ear (Sounding, Plug and Feather)
summary: Design for tin veins worked by ear: tapping rock to find its flaws, then driving wedges evenly by their ring, in place of the retired memory flashes.
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-24
depends_on:
  - suite/stint/docs/veins.md
relates_to:
  - knowledge/gameplay/professions/craft-designs.md
  - knowledge/technical/suite-bridges/suite-stint.md
---

# Vein by Ear

Two acts take the place of the memory flashes, which are out of every vein (the author, 2026-12-23), in a vein ([issue 51](https://github.com/acemagex/Faetouched/issues/51)): **sounding** finds where the spikes go, and **plug and feather** drives them in evenly. Marking, chiselling and the lit finish stay as they are. Stone is the craft read by ear; the others are read by lean, colour, bend and spin.

**Every figure and sound here is a placeholder.**

## The Deep Vein, Start to Finish

| Step | The player does | Built? |
|---|---|---|
| Mark | Right-clicks the vein | yes |
| **Sound and set** | Left-clicks rock with the pick to hear it; right-clicks to set a spike where it sounds hollow | new |
| Chisel | Clicks along the web | yes |
| **Plug and feather** | Strikes whichever wedge rings slackest until all are home | new |
| Finish | The light runs, the blocks pop | yes |

## Sounding

The vein hides one flaw for each spike. A tap answers with how far it landed from the nearest flaw that has no spike yet.

| Distance to the flaw (blocks) | Heard | Seen at the tap |
|---|---|---|
| Over 2.5 | Clear, high ring | A spark, no dust |
| 1.75 to 2.5 | Ring, a step lower | 1 puff of dust |
| 1 to 1.75 | Dull, lower | 2 puffs |
| 0.5 to 1 | Dull, lower still | 3 puffs |
| 0.2 to 0.5 | Hollow | 4 puffs |
| Under 0.2 | Hollow, lowest | Dust runs out of the face |

- The bands narrow near the flaw because a spike's score falls from 1 at the flaw to 0 at 1 block. Hearing the lowest note means a score of at least 0.8.
- **Taps are free and unlimited,** at most one every 6 ticks. The cost of searching is time.
- **A flaw may lie under rock.** Its nearest open face sounds dull but never hollow, which tells the player to dig there.
- **A spike set on a flaw quiets it,** so the next taps point to the others. A spike set too far from any flaw scores 0, stays, and quiets nothing.
- **Each vein's flaws are turned by a random angle,** drawn once and kept on the server. Without it, Stint's even layout puts every three-spike vein's flaws in the same directions, and players learn them by heart.

## Plug and Feather

Each spike is a wedge between two feathers. Rock grips each one differently, so counting blows does not tell how tight it is; its ring does.

- A blow tightens a wedge by its own **grip**, drawn from 0.7 to 1.5. At tightness 4 it is home.
- The ring rises with tightness, from pitch 0.7 when slack to 1.6 when home.
- **Right-click a wedge to tap it:** it rings without being driven. **Left-click drives it.**
- A blow is **good** when the wedge struck is within 0.5 of the slackest one (about two semitones). Otherwise the rock **strains**: a crack sound, and a short dark line at that wedge.
- The score is the share of good blows. The wedge sinks as it tightens, so a careful eye can check the ear.

## Good and Bad Results

- **Good:** every spike on a flaw, the line cut whole, no strain. The ore is `clean` in Cut.
- **Bad:** spikes in solid rock and wedges driven one at a time. The ore is `rough`.
- **Never fewer items.** The full base count is always paid, by the settled builder's floor. A strain costs quality only, which replaces the issue's "costs yield".
- Cut is the plain mean of the spikes, the chiselling and the wedges.

## The Small Vein

A stone vein takes no spikes, so it has **one flaw and one blow**: tap to find it, then right-click to strike there. The distance gives the score, which sets Cut (a stone vein sets none today). It is built after the deep vein proves the ear.

## What It Uses and What Is Missing

**Uses:** Stint's `set_props` (sphere layout, accuracy score), `chisel`, `hammer` and `finish`; Heddle's picks, props and drawings; Qualia's `faetouched:cut`.

**Missing, all in Stint:**

1. A `sounding` setting on `stint:set_props`, not a step before it, so taps and spikes mix freely. Left-click is unused in that step today.
2. **Hidden places.** `set_props` sends its ideal places to every client as markers. With sounding on, it must send none, and a tap's reply must hold only its band.
3. A random turn for the sphere layout, stored in the record and never sent.
4. A `wedge` setting on `stint:hammer` (grip, home, even, pitches), and a tap that does not drive.
5. A small `stint:sound` step for the stone vein, sharing the same rule.
6. Separate sound events for ring, dull, hollow and strain, so each has its own subtitle.

Heddle and Qualia need nothing new. Station items and multiple inputs are not used.

## Smallest Version First

Sounding and wedges on the deep vein, in a **new test sequence** started by an operator. Until the author has played it, the live veins go from marking to chiselling, with no step between. The stone vein follows.

## Tests Without the Author

- **Rules (JUnit):** band edges, taken flaws going quiet, same turn after a reload, good and strained blows, scores.
- **A scripted listener** plays many vein shapes using only what a player hears. It reaches `clean` in most; a player who sets and strikes at random lands in `rough`. This tests the figures, not just the code.
- **Nothing leaks:** a server row reads what a watching client is sent and finds no flaw and no turn.
- **Server rows:** leaving and returning mid-step, a second player taking over, running out of spikes, a buried flaw dug open, full ore count at score 0.

**Only the author can judge:** whether the notes tell them where to go, whether tapping is fun, and whether the slack wedge stands out with Sound Physics Remastered's echo in a cave.

## Sounds and Art Needed

| Needed | Stand-in |
|---|---|
| Rock ringing | `minecraft:block.amethyst_block.hit` |
| Rock dull | `minecraft:block.deepslate.hit` |
| Rock hollow | `minecraft:block.decorated_pot.hit` |
| Wedge ringing, one note to be pitched | `minecraft:block.lantern.hit` |
| Rock straining | `minecraft:entity.item.break` |

Finished sounds go under `minecraft/kubejs/assets/faetouched/sounds/vein/`: `ring.ogg`, `dull.ogg`, `hollow.ogg`, `wedge.ogg`, `strain.ogg`. The spike's present model serves; a wedge with two feathers is optional art.

## Questions for the Author

1. **What becomes of the separate property the memory game fed?** Answered: nothing writes or reads it ([metals and ores](../materials/metals-and-ores.md)); sounding, chiselling and wedges all feed Cut.
2. **Does the memory step stay anywhere?** Answered: in no vein (the author, 2026-12-23); it stays in Stint for other packs.
