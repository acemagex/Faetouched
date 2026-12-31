---
title: Armour Making, the Build
summary: What the suite already carries of armour making, what must change and where, the older rules it changes, and what could cost frames.
kind: proposal
status: draft
date: 2026-12-30
updated: 2026-12-31
depends_on:
  - knowledge/gameplay/professions/armour-making.md
relates_to:
  - knowledge/gameplay/professions/armour-making-slices.md
  - knowledge/gameplay/professions/armour-making-worked-out.md
  - suite/haftandhelm/docs/making.md
  - suite/stint/docs/carving-and-tracing.md
  - suite/anneal/docs/architecture.md
  - suite/helve/docs/sending.md
  - knowledge/gameplay/suite-roadmap/station-contract.md
---

# Armour Making: the Build

**A draft; of this only the plate on Anneal's own anvil is built** ([how it works](../../../suite/anneal/docs/plates.md)). The author's plan, sentence by sentence: [here](armour-making.md). In which order it is built, with the art for each part: [the slices](armour-making-slices.md). Time, mail and the worn look: [worked out](armour-making-worked-out.md).

## What Is There and What Is Missing

| Step | Carried already by | Missing | Goes into |
|---|---|---|---|
| Pick type and piece | Helve's [ring of choices](../../../suite/helve/docs/fans.md): up to nine, so the nine types just fit | Files for types, pieces and segments | Haft and Helm reads them, the pack holds them |
| Heat a plate | Anneal's hearth and its glow by colour; how fast a metal cools is a number in its file | A sheet that stays workable for a whole step | Pack data |
| Hit it spot by spot | Anneal's anvil counts blows, but **not where they land**. Stint's `stint:hammer` strikes several things in any order, but all the same number of times | Spots on one piece, each with its own count and rings; a stake; turning; a plate that bends | The spots: Stint. The bending plate: Heddle. Heat and cracks: Anneal |
| Link rings | Nothing. Heddle can already tell where a held look moves over a grid | The sheet of rings, and which pairs belong together | The step: Stint. The drawing: Heddle |
| Many like parts: strips, scales, small plates | Nothing | One lot heated together, each part shaped in turn; laying them in rows; plates linked into mail | Haft and Helm |
| Punch leather | Clicking marked parts, as in Nock's arrow | A row of holes to punch | Haft and Helm |
| Cut leather and cloth, sew | `stint:trace` on a flat [surface](../../../suite/stint/docs/carving-and-tracing.md) up to 4 blocks wide | The outlines, the cut-off falling away, layers | Haft and Helm |
| Workbench | Helve's surfaces with words beside the part; its close look | A block with places, holding one half-done segment; tools you take off it | How it works: Haft and Helm. Block and model: the pack |
| Fly to the form | Helve's [sending](../../../suite/helve/docs/sending.md), half a second, by a click only | Sending by itself after the last act | Helve, a small change |
| Fitting form | [Garments built from pieces](../../../suite/haftandhelm/docs/making.md) and [mended](../../../suite/haftandhelm/docs/mending.md) at the mending bench; `stint:trace` | Its four pieces; joins that open as segments arrive; rows of rings; taking apart and mending there | As the workbench |
| Wear the result | Garments that wear by part, for any slot. Only a doublet is built from pieces | Head, leg and foot garments built from pieces | Pack data and items |
| See each part on the body | Nothing: the body shows the material's look | [A model put together from the parts](armour-making-worked-out.md#each-part-shows-when-worn) | Haft and Helm; models and pictures: the pack |

**Why Haft and Helm:** the form writes what a garment is made of, and our mods may not reach into each other. The mod would then need Stint and Helve, where today it needs only Heddle: one more thing to install for anyone who wants the wear alone.

**It keeps its rule of bringing no items or blocks of its own.** As with the mending bench, the mod holds how a bench works, and the pack holds the block, its model and every item.

**Heat crosses a border.** Haft and Helm may not name Anneal, and Anneal offers other mods nothing to call yet. Proposed: Anneal opens a small door ("is this hot enough, and what does a blow do to it?") and joins Qualia and Instinct as a mod that others may use if it is there. Without it, plates are shaped cold.

**What is simply not there:** no ring item, no machine for rings, and no tanning. Placeholders stand in: plain leather, `create:iron_sheet` for the plate, and a test item for rings.

## How a Plate Is Turned

On Anneal's anvil a short right click lifts the piece, and a left click strikes. That stays. **Holding the right button on the piece and looking left or right turns it.** The lift then happens as the button is let go, not as it is pressed. The first play test tells whether that is pleasant. The next mark always tells which way: when it lies on the far side, an arrow points round the stake.

## How a Tool Is Taken

A click on the hammer, punch, shears or needle takes it off the bench into an empty main hand. It is on loan and no item: nothing lies in a pack, so none can be lost, doubled or carried off. It works at the bench, the hearth and a form close by, and hangs in its place again when you put it back, pick up something else or walk away. Golems need a way of their own later.

## How Progress Is Kept

- **At the workbench the segment keeps it,** as Anneal's hot piece keeps its blows. A half-done plate, sheet or hide can be lifted, stored and finished by anyone at any bench.
- **On the form the form keeps it:** which segments are there and how far each join is traced. Its upper block holds head and chest, its lower block legs and feet, so two friends can work at once.
- **A half-sewn seam goes with its piece,** at the bench and on the form alike: Stint begins a trace [part-way](../../../suite/stint/docs/carving-and-tracing.md#beginning-part-way-0300).
- **A crash must not double or lose a piece.** The mending bench is safe because a tool on it stays in its owner's own save. A form open to anyone can't do that, so [each has a small file](../../../suite/haftandhelm/docs/forms.md) that is written with every move. A broken form drops what is on it, unfinished work included.

## What Changes in Older Rules

The author's newest words win, in the text or in [their answers](armour-making.md#what-the-author-settled) of 2026-12-30. **Yours** is a rule the author gave, **ours** one that the sessions chose. Lines marked **open** still need their nod.

| Older rule | The newer word | So |
|---|---|---|
| Yours, 2026-12-22: every job has its own block ([staff workshop](../diegetic-ui/staff-station.md)) | One workbench for most work | One bench, one job at a time, chosen by what lies on it. Hearth and form stay blocks of their own |
| Yours, 2026-12-22: a result moves on with one click. Ours, in Helve: never by itself | Segments fly by themselves | An exception for a player's own last act. Machines still send nothing |
| Ours: at the [mending bench](../../../suite/haftandhelm/docs/mending.md) a garment's pieces click together with no work, and it is mended there | "The form does it all" | Armour leaves the mending bench. Tools stay there, unchanged |
| Yours, 2026-12-24: a garment is taken apart at a bench only | The same answer | The form is that bench |
| Ours: at that bench only the owner of a laid tool adds or takes. Yours, 2026-12-22: anyone may take up half-done work that nobody attends | No word on it | The form follows your rule, unless the land is claimed |
| Yours: tracing gets a station of its own ([staff workshop](../diegetic-ui/staff-station.md)) | Tracing happens at bench and form | That station stays for other crafts. Its zoom exists already as Helve's close look |
| Yours, 2026-12-25: the right tool in hand for every cut | "Take it off the bench" | Both hold: the tool is in your hand, and it comes from the bench. Carving a log keeps its rule |
| Yours, 2026-12-22: a bad smith can lose metal ([smithing](smithing-by-colour.md)) | "Heat and missed hits" | Plates can be lost to heat; dents are hammered out. Mail, leather and cloth can't be lost |
| Yours, 2026-12-23: bog iron goes through hardening and tempering too, said of the blade | Plates are only shaped | **Open:** plates skip both, unless you say otherwise |
| Yours, 2026-12-24: [machines](reusable-patterns.md) can't reach the best grades at first | Rings come from a machine from the start | No clash: rings are stock, like bars, and carry no grade |
| [Golems](golems.md) repeat recorded work | No word on it | Traced work can be recorded today, and the new steps can be made so. Hot metal can't yet |
| Ours: armour drawn by part on the body comes "last or never" | "Down to each part" | It comes early, [before the form](armour-making-slices.md) |

**One danger from the research** ([hand crafting](../../../reference/research/2026-12-24-hand-crafting.md)): work gets tedious when the same stroke repeats without deciding anything. Vintage Story's players complain about hammered plates, and more about its chain, which is hammered there too. So the largest plate takes about 24 hits, a sheet of mail near a dozen drags, and nothing ends on a hunt for the last spot: what is left is always marked.

## Frames

| Risk | How it is carried |
|---|---|
| **Hundreds of rings** | Never drawn one by one: a Heddle scene holds 64 things. The whole sheet is drawn as one, and a link changes only its row |
| **A plate that bends** | A thin grid of about 16 by 16 fields, bent by how deep each spot is. A blow rebuilds only this small grid |
| **Sending progress** | A sheet's links fit in about 35 bytes. A blow or a link sends one small number |
| **A form full of garments, and people in armour** | Both are drawn from the same parts. [Worked out here](armour-making-worked-out.md#what-it-costs-in-frames): about 500 faces for a full suit where the game has 60, simpler from afar |
| **Many benches in sight** | From some blocks away a bench shows a plain picture of its work |
| **Aim** | A ring of a 12-ring sheet 0.8 blocks wide is about 2.5 degrees across at 1.5 blocks. Anything under 1 degree is hard to hit |
| **Tiny players** | Sizes and reach are read from the player's scale, not written as numbers |

The form needs no tracing on curves: bodies are boxes, so each seam lies on a flat side.

## Room Kept for Later

- **How types react:** a segment's file may name its grade, material and traits. The form passes them to the garment, whose wear and causes are data already.
- **Non-metal types:** hardened leather is moulded over a form, so it can use the plate's step without heat.
- **Machines and golems:** every new step stores its acts in a form that can be repeated, except the hot ones. Which may be automated is not picked yet.
