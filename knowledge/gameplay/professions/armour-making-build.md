---
title: Armour Making, the Build
summary: What the suite already carries of armour making, what must change and where, the clashes with older rules, frame costs, and the slices to build it in.
kind: proposal
status: draft
date: 2026-12-30
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/professions/armour-making.md
relates_to:
  - suite/haftandhelm/docs/making.md
  - suite/stint/docs/carving-and-tracing.md
  - suite/anneal/docs/architecture.md
  - suite/helve/docs/sending.md
  - knowledge/gameplay/suite-roadmap/station-contract.md
---

# Armour Making: the Build

**A draft; nothing here is built.** The plan it serves is [read sentence by sentence here](armour-making.md). Sizes are lines of Java without tests, as rough comparisons.

## What Is There and What Is Missing

| Step | Carried already by | Missing | Goes into |
|---|---|---|---|
| Pick type and piece | Helve's [ring of choices](../../../suite/helve/docs/fans.md): up to nine, so the nine types just fit | Files for types, pieces and segments | Haft and Helm |
| Heat a plate | Anneal's hearth and its glow by colour; how fast a metal cools is a number in its file | A sheet that stays workable for a whole step | Anneal, data only |
| Hit it spot by spot | Anneal's anvil counts blows, but **not where they land**. Stint's `stint:hammer` strikes several things in any order, each with a count | Spots on one piece with rings, a stake, turning, a plate that bends | The spots: Stint. The bending plate: Heddle. Heat and cracks: Anneal |
| Link rings | Nothing. Heddle can already say where a held look moves over a grid | The sheet of rings, and which pairs belong together | The step: Stint. The drawing: Heddle |
| Punch leather | Clicking marked parts, as in Nock's arrow | A row of holes to punch | Haft and Helm |
| Cut leather and cloth, sew | `stint:trace` on a flat [surface](../../../suite/stint/docs/carving-and-tracing.md) up to 4 blocks wide | The outlines, the cut-off falling away, layers | Haft and Helm |
| Workbench | Helve's surfaces with words beside the part; its close look | The block and its places, holding one half-done segment | Haft and Helm |
| Fly to the form | Helve's [sending](../../../suite/helve/docs/sending.md), half a second, by a click only | Sending by itself after the last act | Helve, a small change |
| Fitting form | [Garments built from pieces](../../../suite/haftandhelm/docs/making.md); `stint:trace` | The form, its four pieces, joins that open as segments arrive | Haft and Helm |
| Wear the result | Garments that wear by part, with chest and head built | Leg and foot garments | Haft and Helm |

**Why Haft and Helm:** the form writes what a garment is made of, and the suite's rule 2 lets no second mod do that. It would then need Stint and Helve, where today it needs only Heddle. That is one line in `tools/suite.js`, and one more thing to install for anyone who wants the wear alone.

**Heat crosses a border.** Haft and Helm may not name Anneal today. Proposed: Anneal joins Qualia and Instinct as a mod that others may use if it is there. Without it, plates are shaped cold.

**What is simply not there:** no ring item, no machine for rings, and no tanning, so "tanned leather" has no source of its own. Placeholders stand in: plain leather, `create:iron_sheet` for the plate, and a test item for rings.

## How Progress Is Kept

- **At the workbench the segment keeps it,** as Anneal's hot piece keeps its blows. A half-done plate, sheet or hide can be lifted, stored and finished by anyone at any bench.
- **On the form the form keeps it:** which segments are there and how far each join is traced. Its upper block holds head and chest, its lower block legs and feet, so two friends can work at once.
- **Stint must learn to begin a trace part-way.** A left seam stays and anyone may take it up, but one block holds one task at a time. To change to another seam, the form has to put the first one's progress away and bring it back.

## What Changes in Older Rules

The author's newer words win. Each line needs their nod, since it changes something settled or built.

| Older rule | The new text | Proposed |
|---|---|---|
| "Every job has its own block" ([the staff workshop](../diegetic-ui/staff-station.md)) | One workbench for most work | One bench, one job at a time, chosen by what lies on it. Hearth and form stay blocks of their own |
| A result moves on with one click; Helve: "Never automatic" | Segments fly by themselves | An exception for a player's own last act. Machines still send nothing |
| At the [mending bench](../../../suite/haftandhelm/docs/mending.md) a garment's pieces click together with no work | Joining is stitching, riveting and lacing on a form | Asked of the author. For tools nothing changes |
| At that bench only the owner of a laid tool adds or takes | Half-done work may be finished by anyone | The form is open to anyone, claims aside |
| Tracing gets a station of its own | Tracing happens at bench and form | That station stays for other crafts. Its zoom exists already as Helve's close look |
| The right tool in hand for every cut (2026-12-25) | The bench includes the tools | Asked of the author. Carving a log keeps its rule |
| [Smithing](smithing-by-colour.md): a bad smith can lose metal | Guided hits, mail that "winds up correct" | Only plates can be lost. Mail, leather and cloth can't |
| [Machines](reusable-patterns.md) can't reach the best grades at first | Rings come from a machine from the start | No clash: rings are stock, like bars, and carry no grade |
| [Golems](golems.md) repeat recorded work | No word on it | Traced work can be recorded today. The new steps can be made so. Hot metal can't yet |
| Drawing each piece on the body comes "last or never" ([Haft and Helm](../suite-roadmap/haft-and-helm.md)) | Nine types | Asked of the author. A look for each type costs two pictures and no new drawing |

**One danger from the research** ([hand crafting](../../../reference/research/2026-12-24-hand-crafting.md)): work gets tedious when the same stroke repeats without deciding anything, and hammered plates are what Vintage Story's players complain about. So a plate stays near 30 blows, a sheet of mail near a dozen drags, and nothing ends on a hunt for the last spot: what is left is always marked.

## Frames

| Risk | How it is carried |
|---|---|
| **Hundreds of rings** | Never one prop for each: a Heddle scene holds 64. One mesh for the whole sheet, kept on the graphics card. A link changes only its row |
| **A plate that bends** | A thin grid of about 16 by 16 fields, drawn from the spots' depths. A blow rebuilds only this small grid |
| **Sending progress** | A sheet's links fit in about 35 bytes. A blow or a link sends one small number |
| **A form full of garments** | Drawn as the game draws armour on a stand. The working detail shows only close by and only for the join in work |
| **Many benches in sight** | From some blocks away a bench shows a plain picture of its work |
| **Aim** | A ring of a 12-ring sheet 0.8 blocks wide is about 2.5 degrees across at 1.5 blocks. Anything under 1 degree is hard to hit |
| **Tiny players** | Sizes and reach are read from the player's scale, not written as numbers |

The form needs no curved tracing: bodies are boxes, so each seam lies on a flat side.

## The Slices

**First comes the plate.** It is the riskiest step for the feel: aim, count, turning, bending and cooling metal meet in one act, six of the nine types use it in this proposal, and players elsewhere tire of just this. Dragging over rings is close to tracing, which exists.

| | Slice | What it proves | Size, compared |
|---|---|---|---|
| **1** | **One plate, one stake.** A small knee plate on Anneal's own anvil, with hearth and hammer as they are: about nine spots, one to four rings each, turned by hand, bending as it is hit | Whether hammering spot by spot feels good, and whether the heat gives enough time | About 1,200. Twice Nock's arrow table (700) |
| **2** | **One sheet of mail.** About 12 by 12 rings on a plain test board | Whether dragging is pleasant, and that the rings cost no frames | About 900 |
| **3** | **The form, with the test doublet that exists.** Its cloth, lining, plate and mail are laid on by hand, stitched and riveted, taken off and worn | Joins that open as segments arrive; half-done work taken up by a friend | About 1,500. Half of Cantrip's staff workshop (3,000) |
| **4** | **Leather and cloth.** Punch, cut, lay, sew on a plain test bench | That tracing carries four different acts without feeling the same | About 700, much of it files |
| **5** | **One whole piece.** The workbench joins slices 1, 2 and 4; type and piece are picked; segments fly. A chest of rigid plate, then one of mail | The whole path from choice to wearing, and how long it takes | About 1,800 |
| **6** | **Head, legs and feet,** mixed on form and body | Four pieces at once | About 600 |
| **7** | **The nine types,** one after another | That a new type needs only files and pictures | Few lines, about 110 segment files |

Altogether that is about the size of Anneal (6,300).

**Side by side:** 1, 2, 3 and 4 need nothing from each other. 1 and 2 both add a drawing to Heddle and a step to Stint, in files of their own, so their merges are the only meeting point. 5 waits for all four, 6 for 5. In 7 every type stands alone.

**A play test by the author closes 1, 2, 3 and 5.** If the plate has to change, 2, 3 and 4 stand as they are.

## Art and Sound the Author Supplies

Agents make placeholders for all of it, so no slice waits. Final file names are given when a slice is built.

| Slice | Pictures and models | Sounds |
|---|---|---|
| 1 | 1 ball stake (model, texture); 1 sheet-metal texture 32 x 32; 1 ring mark 16 x 16; 1 item picture each for the flat and the shaped knee plate | Blow on a sheet; a spot done; plate done |
| 2 | 1 ring model for the linked and 1 for the open ring; 1 ring board (model, texture); 1 item picture each for loose rings and a mail sheet | Link closes; sheet done |
| 3 | 1 fitting form, two blocks tall (model, texture); 1 texture each for thread, rivet and lace, 16 x 16 | Stitch; rivet; lace; join done |
| 4 | 1 leather and 1 cloth texture 32 x 32; 1 stretching frame, 1 sewing place (models); 1 item picture each for cut leather and sewn cloth | Punch; cut; cloth laid; needle |
| 5 | 1 armourer's workbench, two blocks wide (model, texture) with hammer, punch, shears and needle; 3 more stakes (deep, long, edge); item pictures for each segment of the two chests | Segment flies; segment lands |
| 6 | Item pictures for the segments of the other three pieces | none |
| 7 | For each type: 2 pictures for the body, 4 item pictures, and one for each segment | none |

**No new animation clip is needed.** Hammer and tools move with the swings that exist.

## Room Kept for Later

- **How types react:** a segment's file may name its grade, material and traits. The form passes them to the garment, whose wear and causes are data already.
- **Non-metal types:** hardened leather is moulded over a form, so it can use the plate's step without heat.
- **Machines and golems:** every new step stores its acts in a form that can be repeated, except the hot ones. Which may be automated is not picked yet.
