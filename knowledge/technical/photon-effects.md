---
title: Photon as the Effects Backbone
summary: How spell visuals are built on Photon, an editor of ours that extends Photon's, what Heddle plays, what becomes of the layered effects, and the build order.
kind: proposal
status: draft
date: 2026-12-25
updated: 2026-12-25
depends_on:
  - suite/heddle/docs/effect-files.md
  - suite/cantrip/docs/looks-and-sounds.md
relates_to:
  - knowledge/gameplay/magic.md
---

# Photon as the Effects Backbone

The author's choice (2026-12-25): "Photon should be our effects backbone. The effects editor it has should be what we are making modifications to for our own effects editor." This page is the design for that. Nothing of it is in the pack; the evidence, the licence texts and the proofs are in [the research page](../../reference/research/2026-12-25-photon-backbone.md), the proofs' code in [`prototypes/photon-effects/`](../../prototypes/photon-effects/README.md). **The proofs ran on 2026-12-25 in a small client, and all 30 checks held:** both elements of ours in Photon's editor with no mixin, the text file, and a cast of six moments in two gem colours. Marked **not tried** below is what they leave open.

**In one paragraph:** one file holds one spell. It is made in Photon's editor, opened as an editor of ours that adds what a spell needs: its moments, the gem's and the wood's colour, a target to aim at, and a budget. The file is text in `kubejs/assets`, so git shows what changed. In the game Heddle reads it, puts in the colours of the cast, and hands Photon plain effects, under the same effect IDs as today. So Cantrip, Stint and the servers notice nothing, and spells move over one at a time.

## The parts

| Part | Does | Lives in | Needed by |
|---|---|---|---|
| **The spell editor** | Photon's editor in a window of its own, with our two elements, our file type and our panels | A new small client mod | Whoever makes effects |
| **The player** | Reads a spell file, splits it into moments, puts the colours in; moves, turns, scales, caps and ends it, and spans it between two points | Heddle, `compat/photon/` | Every client that has Photon |
| **The stand-in** | Heddle's layered effect files, as they are | Heddle | A client without Photon; small everyday effects |
| **The assignment** | A spell's or an element's [`look`](../../suite/cantrip/docs/looks-and-sounds.md) names an effect by ID | Cantrip | The server and every client |

**Why two mods.** The player only *calls* Photon, as Heddle does today. The editor *extends* its classes, and that differs in three ways:

1. A Photon update can break the editor. Spells must go on playing when it does.
2. If Photon's licence is read as GPL-3.0, a mod that extends it is best under GPL-3.0 too. A jar of its own can be; Heddle stays MIT.
3. Players need none of it. What the player hands to Photon holds no element of ours.

Heddle is the home of the player because it already owns effect IDs, the moments, the colours of a call, the cap and the live reading of saved files.

## What we add to Photon

No mixin and no change to its jar: Photon and LDLib2 take new elements from any mod.

| A spell needs | How it is there |
|---|---|
| **The moments of a cast** | A **Spell moment** object in the hierarchy: `charge`, `release`, `flight`, `impact`, `linger`, `fade`, Heddle's words. Everything below it plays in that moment, from a clock that starts at 0 |
| **Colour from gem and wood** | A **Spell colour** kind in the dropdown of every colour field: of the gem or the wood, how white it begins, how it fades, how it glows. Before Photon reads a file, Heddle puts a gradient of Photon's own in its place, once for each pair of colours, so it costs nothing while the effect plays. It reaches trails, beams and lights; the glow reaches sprites and lights only |
| **Its place and direction** | The player turns a moment to the anchor's direction, a flight to where it moves, and spans a line spell from the hand to its far end, as it does for a layered effect. Moving is seen; turning and spanning are **not tried** |
| **The length of a wind-up** | A `charge` has a length in the editor and is played faster or slower, so that it is full as the spell is cast. **Not tried** |
| **The size of a zone or a pool** | The whole moment is scaled by the radius. An emitter set to Photon's scaling mode `Shape` then covers a wider area with sprites of the same size. A light's range and a beam's width don't grow with it in Photon: the player sets the range, the width stays |
| **A preview of the whole spell** | A **Cast** panel: play one moment or the whole cast from a hand to a creature that stands in the preview, in any gem's and wood's colour |
| **A budget** | "Most particles" on each Spell moment, shared among its emitters when it starts; and Heddle's cap over all effects together, thinned by distance as today. Lights, trails and beams count as a fixed number each |
| **Sounds** | They stay in `look`, where a spell's word goes before its element's. The preview plays them. An accent that belongs to the picture can be a sound on Photon's own timeline |
| **One place to assign** | `look` is that place. The visualizer gets a table of every spell and element with its effect and sound, that says what is missing |
| **Files for git** | `assets/<namespace>/heddle_effects/<path>.spellfx`, beside the layered files: the project as sorted text, about 20 KB and 800 lines for each emitter, since Photon saves every setting; saving again changes nothing. Photon's binary `.fx` is not used, and its Export is taken out of our editor's menu, since Photon alone can't read our elements |
| **The pack's folders** | LDLib2 can give a namespace another home: `faetouched` is `minecraft/kubejs/assets/faetouched` in the editor too |

**What a spell file may not hold** (the refusals are **not tried**). The editor says so while the effect is made, and the player refuses the file with a line in the log, never in silence:

- An object under no Spell moment, or a second moment of the same kind. A moment's own place and turn count for all that is under it.
- Another `.fx` placed inside it: the file keeps only its name, and Photon reads that one past Heddle, without our colours.
- A sub-emitter that points into another moment.
- Sections of the timeline: they belong to the whole project, not to a moment.

**Timeline tracks** go with the moment of the object they move. In a control track that is each clip's own object. Sounds, post effects and signals have no object: they go by the track group they lie in, one for each moment.

**What Photon still can't do for us:** the few plain colours inside a material take no spell colour, and a colour curve on the timeline doesn't either. A file opened in Photon's own editor *without our mod* loses our elements when saved; so it has a type of its own, which Photon's editor doesn't list.

## How an effect ID is answered

For `x:firebolt/impact` Heddle plays a plain effect file of that very ID if there is one. Otherwise **one file answers all of `x:firebolt`**: the spell file if Photon can play it, else the layered file. A moment that file lacks shows nothing, and it plays its own `fade` once, after its linger or impact.

**Without Photon a spell must still show.** An ID that no file answers plays nothing at all, and the server, which knows only the ID, can't step in. So a spell file names a layered effect as its **stand-in**, which Heddle reads without Photon, as the file is text; a new spell begins with its element's plain one. It plays when Photon is missing, when it is switched off for Heddle (`photon_colour`), and when it fails on the file. **Not tried.**

## Cost and shaders

What a cloud of glowing sprites adds, in milliseconds, on the maintainer's computer in an empty world ([how it was measured](../../reference/research/2026-12-25-photon-backbone.md)). At 60 frames a second a frame has 16.7:

| | A frame, no shaders | A frame, Complementary | A tick |
|---|---|---|---|
| 2,200 of Photon's | 0.32 | 0.29 | 0.25 |
| 2,000 of Heddle's | 0.07 | 0.31 | 0.1 |
| 8,000 of Photon's | 0.84 | 0.53 | |

- **With the pack's shaders on, both cost the same to draw**: about 2% of a frame for 2,000 sprites. Without them Photon costs more, a part of it whatever their number.
- **The budget starts at** 200 sprites for a Spell moment that names no number, and Heddle's 4,000 for all effects of both kinds together: by these figures about half a millisecond a frame and as much a tick. The author can raise either.
- An emitter may hold 2,000 particles unless its file says less, and Photon has no cap over all effects. That is why ours is not optional.
- Photon's "GPU instance" switch gains nothing with shaders and little without: it stays off, as it is by default.
- **Complementary Reimagined shows the effects in their colour**, at night, with no red screen. By day, with fog and with other packs is **not tried**. Where Photon lays its picture over the finished frame, an effect misses the pack's own bloom and fog.
- **Not measured:** lights, trails, beams, many small emitters, and the whole pack. A light with shadows may be the dearest of them.

## What becomes of what we have

| Today | Becomes |
|---|---|
| Heddle's layered effects (format 2) | **Kept** as stand-ins and for small effects that many things play at once, as Stint's marks and Cantrip's defaults. No new abilities |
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
| 1 | **The player** (Heddle) | Reads `.spellfx`, brought up to date by Photon's own fixer where an older version wrote it; splits by moment, with the timeline's rules; colours; place, direction, far end, size, length; the refusals; the stand-in and the order of answers; live reading as for layers; tests of splitting and colouring that need no client | L | |
| 2 | **Photon 2.2.14** | It with LDLib2 2.2.52 and KilaGraph; mends precision far from the world's origin. Tested with the machines too, as Multiblocked2 stands on LDLib2 | S | |
| 3 | **The spell editor** (new mod) | The window and its command, the two elements, the text file type, the warnings, the pack's folder as the namespace's home, a new spell with its six moments ready, the mod's licence | M | 1, 2 |
| 4 | **The Cast panel** | The whole cast in the preview against a creature or a block, gem and wood pickers from the real items, the spell's sounds, what each moment draws beside its cap | M | 3 |
| 5 | **The budget** | The cap of a moment and the cap over all, counting both kinds of effect; what a light, a trail and a beam cost, measured, and so what each counts as | S | 1 |
| 6 | **Starting points** | One plain placeholder for each element and each delivery, to copy from, and each element's plain stand-in; the page that shows the author how to make an effect | S | 4 |
| 7 | **The assignment table** | The visualizer's page of spells, elements, effects, stand-ins and sounds, with what is missing | M | 1 |

**A first real spell needs packages 1 to 3 and Cantrip 0.14.0** (its pull request 331): the wind-up's moment, one effect name for a whole spell and the wood's colour come with that version. The table reads that name too. The order of answers fits what Cantrip's open pull requests ask Heddle for.

## Risks

- **One maintainer.** Photon is one person's work, and a busy one. If it stops, spells play their stand-ins, and our files are text that a tool can read.
- **The licence says three different things** ([the texts](../../reference/research/2026-12-25-photon-backbone.md)). The design holds under each. Only Photon's author can settle it; a question is drafted there and not sent.
- **An update can break the editor.** It is a jar of its own, compiled against one Photon version and looked at with each update.
- **Shader packs.** Reports of a red screen are open for several packs, not for Complementary, the pack's own. The proof showed none with it. Every effect is looked at with it on, by day and by night.
