---
title: Photon as the Effects Backbone
summary: How spell visuals are built on Photon, an editor of ours that extends Photon's, what Heddle plays, what becomes of the layered effects, and the build order.
kind: proposal
status: draft
updated: 2026-12-25
depends_on:
  - suite/heddle/docs/effect-files.md
  - suite/cantrip/docs/looks-and-sounds.md
relates_to:
  - knowledge/gameplay/magic.md
---

# Photon as the Effects Backbone

The author's choice (2026-12-25): "Photon should be our effects backbone. The effects editor it has should be what we are making modifications to for our own effects editor." This page is the design for that. Nothing of it is in the pack; the evidence, the licence texts and the proofs are in [the research page](../../reference/research/2026-12-25-photon-backbone.md), the proofs' code in [`prototypes/photon-effects/`](../../prototypes/photon-effects/README.md). **The proofs compile against the installed jars and have not run in a game yet**, so whatever this page says of the editor and of playing is read from source, not seen.

**In one paragraph:** one file holds one spell. It is made in Photon's editor, opened as an editor of ours that adds what a spell needs: its moments, the gem's and the wood's colour, a target to aim at, and a budget. The file is text in `kubejs/assets`, so git shows what changed. In the game Heddle reads it, puts in the colours of the cast, and hands Photon plain effects, under the same effect IDs as today. So Cantrip, Stint and the servers notice nothing, and spells move over one at a time.

## The parts

| Part | Does | Lives in | Needed by |
|---|---|---|---|
| **The spell editor** | Photon's editor in a window of its own, with our two elements, our file type and our panels | A new small client mod | Whoever makes effects |
| **The player** | Reads a spell file, splits it into moments, puts the colours in, moves, scales, caps and ends it | Heddle, `compat/photon/` | Every client that has Photon |
| **The fallback** | Heddle's layered effect files, as they are | Heddle | A client without Photon; small everyday effects |
| **The assignment** | A spell's or an element's [`look`](../../suite/cantrip/docs/looks-and-sounds.md) names an effect by ID | Cantrip | The server and every client |

**Why two mods.** The player only *calls* Photon, as Heddle does today. The editor *extends* its classes, and that differs in three ways:

1. A Photon update can break the editor. Spells must go on playing when it does.
2. If the stricter reading of Photon's licence holds, a mod that extends it wants a licence that fits GPL-3.0. A jar of its own can have one; Heddle stays MIT.
3. Players need none of it. What the player hands to Photon holds no element of ours.

Heddle is the home of the player because it already owns effect IDs, the moments, the colours of a call, the cap and the live reading of saved files.

## What we add to Photon

No mixin and no change to its jar: Photon and LDLib2 take new elements from any mod.

| A spell needs | How it is there |
|---|---|
| **The moments of a cast** | A **Spell moment** object in the hierarchy: `charge`, `release`, `flight`, `impact`, `linger`, `fade`, Heddle's words. Everything below it plays in that moment. Its timeline tracks go with it, as each track names its target |
| **Colour from gem and wood** | A **Spell colour** kind in the dropdown of every colour field: of the gem or the wood, how white it begins, how it fades, how it glows. Before Photon reads a file, Heddle puts a gradient of Photon's own in its place, once for each pair of colours. It costs nothing while the effect plays, and it reaches trails, beams and lights too |
| **The size of a zone or a pool** | The whole moment is scaled by the radius. An emitter set to Photon's scaling mode `Shape` then covers a wider area with sprites of the same size |
| **A preview of the whole spell** | A **Cast** panel: play one moment or the whole cast from a hand to a creature that stands in the preview, in any gem's and wood's colour |
| **A budget** | "Most particles" on each Spell moment, shared among its emitters when it starts; and Heddle's cap over all effects together, thinned by distance as today. Lights, trails and beams count as a fixed number each |
| **Sounds** | They stay in `look`, where a spell's word goes before its element's. The preview plays them. An accent that belongs to the picture can be a sound on Photon's own timeline |
| **One place to assign** | `look` is that place. The visualizer gets a table of every spell and element with its effect and sound, that says what is missing |
| **Files for git** | Our file type saves the project as text, sorted, the same text for the same project. Photon's `.fx` is not used |
| **The pack's folders** | LDLib2 can give a namespace another home: `faetouched` is `minecraft/kubejs/assets/faetouched` in the editor too |

**What Photon still can't do for us:** the few plain colours inside a material take no spell colour; a colour curve on the timeline doesn't either; and a file opened in Photon's own editor *without our mod* loses our elements when saved. So the editor's file type keeps them apart (`.spellfx`), and Photon's own editor doesn't list it.

## How an effect ID is answered

Heddle looks for `x:firebolt/impact` in this order: a plain effect file of that very ID, the moment `impact` of the spell file `x:firebolt` if Photon is installed, the moment of the layered file `x:firebolt`. An effect that has both looks right with Photon and still shows without it.

## Cost and shaders

**Not measured yet.** The proof's last scene weighs 2,000 of Photon's sprites, drawn the processor's way and the graphics card's, against 2,000 of Heddle's, without and with Complementary Reimagined. The numbers of package 4 wait for it. What the source says:

- Photon moves its particles on the game's tick, as our layers do. Drawing by the card (its "GPU instance" switch) is off by default, for each emitter by itself.
- An emitter may hold 2,000 particles unless its file says less, and there is no cap over all effects. That is why ours is not optional.
- With a shader pack on, Photon chooses how to hand its picture over. Where it lays it over the finished frame, an effect misses the pack's bloom and fog.

## What becomes of what we have

| Today | Becomes |
|---|---|
| Heddle's layered effects (format 2) | **Kept** as the fallback and for small effects that many things play at once, as Stint's marks and Cantrip's defaults. No new abilities |
| A Photon `.fx` named as a layer | **Kept** until nothing uses it; no file in the repository does |
| The visualizer's effect editor | **Kept** for layered files until the spell editor has every package below; then the author says whether it goes |
| Cantrip's `cantrip:burst` and `cantrip:line`, its test slice, Stint's `t_split` and `vein_split` | **Kept as they are.** They are defaults and tests, and must show without Photon |
| The effects of real spells | **Made new** in the spell editor, by the author, one at a time |

Nothing is converted by a script: the layered files in use are placeholders, and none is the author's art.

**A server never needs any of it.** Effect files are the client's; a server knows only the ID. Heddle loads its Photon part only on a client that has Photon.

## Build order

Sizes: **S** an evening of one session, **M** a night, **L** more. Each package is a pull request that leaves the pack working.

| | Package | Holds | Size | After |
|---|---|---|---|---|
| 1 | **The player** (Heddle) | Reads `.spellfx`; splits by moment with its timeline tracks; colours; move, scale, wind down; the order of answers; live reading as for layers; tests of the splitting and colouring that need no client | M | |
| 2 | **The spell editor** (new mod) | The window and its command, the two elements, the text file type, the pack's folder as the namespace's home, a new spell with its six moments ready | M | 1 |
| 3 | **The Cast panel** | The whole cast in the preview against a creature or a block, gem and wood pickers from the real items, the spell's sounds, what each moment draws beside its cap | M | 2 |
| 4 | **The budget** | The cap of a moment and the cap over all, counting both kinds of effect; how many sprites one spell may have, set from the measured cost | S | 1 |
| 5 | **Starting points** | One plain placeholder for each element and each delivery, to copy from; the page that shows the author how to make an effect | S | 3 |
| 6 | **The assignment table** | The visualizer's page of spells, elements, effects and sounds, with what is missing | M | 1 |
| 7 | **Photon 2.2.14** | It with LDLib2 2.2.52 and KilaGraph; mends precision far from the world's origin. Tested with the machines too, as Multiblocked2 stands on LDLib2 | S | any time before 5 |

Packages 1 and 2 together let the author make a first real spell. Cantrip's open pull requests are untouched by all of them.

## Risks

- **One maintainer.** Photon is one person's work, and a busy one. If it stops, spells fall back to layers and go on working, and our files are text that a tool can read.
- **The licence says three different things** ([the texts](../../reference/research/2026-12-25-photon-backbone.md)). The design holds under each. Only Photon's author can settle it; a question is drafted there and not sent.
- **An update can break the editor.** It is a jar of its own, compiled against one Photon version and looked at with each update.
- **Shader packs.** Reports of a red screen are open for several packs, not for Complementary, the pack's own. Every effect is looked at with it on, by day and by night.
