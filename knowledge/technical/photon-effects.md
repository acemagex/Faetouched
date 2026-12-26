---
title: Photon as the Effects Backbone
summary: How spell visuals are built on Photon, which Cantrip requires: an editor of ours that extends Photon's, what Heddle plays, and the build order.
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

The author's choice (2026-12-25): "Photon should be our effects backbone. The effects editor it has should be what we are making modifications to for our own effects editor." This is the design for that. **Packages 1 to 4 are built:** the player ([Spell files](../../suite/heddle/docs/spell-files.md), Heddle 0.28), Cantrip 0.17.0, which requires Photon, the step to Photon 2.2.14, and the editor, [Gobo](../../suite/gobo/README.md), which is not in the author's game yet. No spell uses it yet. The evidence, the licence texts and the proofs are in [the research page](../../reference/research/2026-12-25-photon-backbone.md), the proofs' code in [`prototypes/photon-effects/`](../../prototypes/photon-effects/README.md). **The proofs ran on 2026-12-25 in a small client; all 30 checks held:** both elements of ours in Photon's editor with no mixin, the text file, and a cast of six moments in two gem colours. The player was tried so too, and all of it again with Photon 2.2.14. Marked **not tried** below is what both leave open.

**In one paragraph:** one file holds one spell. It is made in Photon's editor, opened as an editor of ours that adds what a spell needs: its moments, the gem's and the wood's colour, a target to aim at, and a budget. The file is text in `kubejs/assets`, so git shows what changed. In the game Heddle reads it, puts in the colours of the cast, and hands Photon plain effects, under the same effect IDs as today. So nothing changes for Stint or in the rules of magic, and spells move over one at a time.

## What the author decided

Asked on 2026-12-25:

1. **Two mods.** Heddle plays; a small new client mod under GPL-3.0 holds the editor.
2. **Photon is required for spells:** "The spell system, breaking initial intention, should use photon as a required dependency." So nothing stands in for a spell on a client without Photon: there is none.
3. **The licence question** to Photon's author: "Don't ask for now."
4. **When Photon can't play a spell's file:** "A plain mark and a message." One simple mark in the spell's colour, the same for every spell, with the reason in the chat and in the log.
5. **The editor's name:** "Gobo".

Everything else here is ours to propose. Three things are **our working assumption**, not answers of theirs: we go by the stricter reading of the licence, GPL-3.0; "the spell system" is Cantrip, so Heddle goes on without Photon; the visualizer's effect editor stays until the spell editor is complete.

## The parts

| Part | Does | Lives in | Needed by |
|---|---|---|---|
| **The spell editor** | Photon's editor in a window of its own, with our two elements, our file type and our panels | [Gobo](../../suite/gobo/README.md), a small client mod | Whoever makes effects |
| **The player** | Reads a spell file, splits it into moments, puts the colours in; moves, turns, scales, caps and ends it, and spans it between two points | Heddle; what names Photon under `compat/photon/`, the order of answers and the plain mark outside it | Every client that plays spells |
| **The assignment** | A spell's or an element's [`look`](../../suite/cantrip/docs/looks-and-sounds.md) names an effect by ID | Cantrip | The server and every client |

**Why two mods.** The player only *calls* Photon, as Heddle does today. The editor *extends* its classes, and that differs in three ways:

1. A Photon update can break the editor alone, and spells must go on playing then.
2. Read as GPL-3.0, Photon's licence makes GPL-3.0 the safe one for a mod that extends it. A jar of its own can have it; Heddle stays MIT.
3. Players need none of it. What the player hands to Photon holds no element of ours.

Heddle is the player's home: it already owns effect IDs, moments, colours, the cap and the live reading of saved files.

## What we add to Photon

No mixin and no change to its jar: Photon and LDLib2 take new elements from any mod.

| A spell needs | How it is there |
|---|---|
| **The moments of a cast** | A **Spell moment** object in the hierarchy: `charge`, `release`, `flight`, `impact`, `linger`, `fade`, Heddle's words. Everything below it plays in that moment, from a clock that starts at 0 |
| **Colour from gem and wood** | A **Spell colour** kind in the dropdown of every colour field: of the gem or the wood, how white it begins, how it fades, how it glows. Before Photon reads a file, Heddle puts a gradient of Photon's own in its place, once for each pair of colours, so it costs nothing while the effect plays. It reaches trails, beams and lights; the glow reaches sprites and lights only |
| **Its place and direction** | The player turns a moment to the anchor's direction, a flight to where it moves, and spans a line spell from the hand to its far end, as it does for a layered effect. A line's sprites keep their size: only where they begin is stretched |
| **The length of a wind-up** | A `charge` has a length in the editor and is played faster or slower, so that it is full as the spell is cast |
| **The size of a zone or a pool** | The whole moment is scaled by the radius. An emitter set to Photon's scaling mode `Shape` then covers a wider area with sprites of the same size. A light's range and a beam's width don't grow with it in Photon: the player sets the range, the width stays |
| **A preview of the whole spell** | A **Cast** panel: play one moment or the whole cast from a hand to a creature that stands in the preview, in any gem's and wood's colour |
| **A budget** | "Most particles" on each Spell moment, shared among its emitters when it starts (package 1); and Heddle's cap over all effects together, thinned by distance as today (package 6). Lights, trails and beams count as a fixed number each |
| **Sounds** | They stay in `look`, where a spell's word goes before its element's. The preview plays them. An accent of the picture can be a sound on Photon's own timeline |
| **One place to assign** | `look` is that place. The visualizer gets a table of every spell and element with its effect and sound, that says what is missing |
| **Files for git** | `assets/<namespace>/heddle_effects/<path>.spellfx`, beside the layered files: the project as sorted text, about 20 KB and 800 lines for each emitter, since Photon saves every setting; saving again changes nothing. Photon's binary `.fx` is not used, and its Export is taken out of our editor's menu, since Photon alone can't read our elements |
| **The pack's folders** | LDLib2 can give a namespace another home: `faetouched` is `minecraft/kubejs/assets/faetouched` in the editor too |

**What a spell file may not hold,** and which moment a timeline's track goes with: [Spell files](../../suite/heddle/docs/spell-files.md). The editor says so while the effect is made, and the player refuses the file, never in silence.

**What Photon still can't do for us:** the few plain colours inside a material take no spell colour, and a colour curve on the timeline doesn't either. A file opened in Photon's own editor *without our mod* loses our elements when saved; so it has a type of its own, which Photon's editor doesn't list.

## How an effect ID is answered

For `x:firebolt/impact` Heddle plays a plain effect file of that very ID if there is one. Otherwise **one file answers all of `x:firebolt`**: the spell file if there is one, else the layered file. It plays its own `fade` once, after its linger or impact. **A moment that file lacks shows nothing, and no word is said:** that is its maker's choice. `/heddle effects list` names the moments a file has, and the assignment table (package 8) will say which are missing.

**When Photon can't play a file, the spell shows a plain mark** (the author's decision): one small effect of Heddle's own for every spell, in the cast's colour, like the game's purple-and-black square for a missing picture. The player's chat and the log name the file and the reason, once until the files are read again. With Heddle's cap at 0 only the words are left. [The reasons, one by one](../../suite/heddle/docs/spell-files.md#when-it-cant-be-played).

One failure has no mark: what Photon throws **while** an effect plays stops the game with a crash report, as for any particle. It runs in the game's own particle engine, and we found no way to catch it there without a mixin (read, not seen).

Heddle's switch `photon_colour` has no say over spell files (our proposal): it was made for calls nobody had seen, and off it would leave every spell with the mark.

## Who requires Photon

**Cantrip, on both sides; Heddle goes on without it** ([what was read and run](../../reference/research/2026-12-25-photon-backbone.md)):

- **Heddle keeps Photon optional.** It loads that part only where Photon is, and nothing but spells needs it: Stint, the one other mod that plays effects, uses none of Photon's.
- **A dedicated server needs Photon too,** though it draws nothing there: a server without it turns away every client that has it. Effect files stay the client's; a server knows only the ID.
- **Cantrip stays MIT,** also under the stricter reading, as it holds and names nothing of Photon's; `node tools/suite.js check` refuses a jar that does. What changes is where it can go: only into packs that may carry Photon, and only to a Minecraft version that Photon has.
- **Its small test servers get Photon as they get LDLib2,** here and on GitHub. Such a server ran cleanly with Photon on 2026-12-25, and all 134 of Cantrip's checks passed.

## Cost and shaders

What a cloud of glowing sprites adds, in milliseconds, on the maintainer's computer in an empty world ([how it was measured](../../reference/research/2026-12-25-photon-backbone.md)). At 60 frames a second a frame has 16.7:

| | A frame, no shaders | A frame, Complementary | A tick |
|---|---|---|---|
| 2,200 of Photon's | 0.32 | 0.29 | 0.25 |
| 2,000 of Heddle's | 0.07 | 0.31 | 0.1 |
| 8,000 of Photon's | 0.84 | 0.53 | |

- **With the pack's shaders on, both cost the same to draw**: about 2% of a frame for 2,000 sprites. Without them Photon costs more, a part of it whatever their number.
- **The budget starts at** 200 sprites for a Spell moment that names no number, and Heddle's 4,000 for all effects of both kinds together: by these figures about half a millisecond a frame and as much a tick. The author can raise either.
- An emitter may hold 2,000 particles unless its file says less, and Photon has no cap over all effects. So ours is not optional.
- Photon's "GPU instance" switch gains nothing with shaders and little without: it stays off.
- **Complementary Reimagined shows the effects in their colour**, at night, with no red screen. By day, with fog and with other packs is **not tried**. Where Photon lays its picture over the finished frame, an effect misses the pack's own bloom and fog.
- **Not measured:** lights, trails, beams, many small emitters, and the whole pack. A light with shadows may be the dearest.

## What becomes of what we have

| Today | Becomes |
|---|---|
| Heddle's layered effects (format 2) | **Kept** for small effects that many things play at once, as Stint's marks and Cantrip's defaults, and for the plain mark. No new abilities |
| A Photon `.fx` named as a layer | **Kept** until nothing uses it; no file in the repository does |
| The visualizer's effect editor | **Kept** for layered files until the spell editor has every package below; then the author says whether it goes (our assumption) |
| Cantrip's `cantrip:burst` and `cantrip:line`, its test slice, Stint's `t_split` and `vein_split` | **Kept as they are.** They are defaults and tests |
| The effects of real spells | **Made new** in the spell editor, by the author, one at a time |

Nothing is converted by a script: no layered file in use is the author's art.

## Build order

Sizes: **S** an evening of one session, **M** a night, **L** more. Each package is a pull request that leaves the pack working.

| | Package | Holds | Size | After |
|---|---|---|---|---|
| 1, built | **The player** (Heddle) | Reads `.spellfx`, brought up to date by Photon's own fixer where an older version wrote it; splits by moment, with the timeline's rules; colours; place, direction, far end, size, length; the cap of a moment; the refusals, the order of answers and the plain mark; live reading as for layers. Splitting and colouring name no class of Photon's, so they are tested without it. `tools/suite.js` allows Heddle LDLib2's classes beside Photon's, as Rhino's beside KubeJS's | L | |
| 2, built | **Photon required** (Cantrip 0.17.0) | The entry in its `neoforge.mods.toml`, with Heddle 0.28 for the player; the allowance in `tools/suite.js`, which lets Cantrip require Photon and name nothing of it, with planted faults; Photon in the test pack beside Cantrip | S | 1 |
| 3, built | **A check after the pack's update** (Heddle 0.28.1) | Photon 2.2.14 and LDLib2 2.2.52 came with the author's update of 2026-12-25. The suite is built and tested against them, a spell stands exactly in its place far from the world's origin too, and the player, the editor and a Multiblocked2 machine were looked at. `tools/check-mods.js` now says when an update leaves the suite behind | S | the update, 1 |
| 4, built | **The spell editor** (Gobo 0.1.0, Heddle 0.29.0) | The window and its command, the two elements, the text file type, the warnings, the pack's folder as the namespace's home, a new spell with its six moments ready, one moment alone in the preview. It lies in `suite/` with exceptions of its own: Photon and LDLib2 required, and GPL-3.0 in place of MIT, which `tools/suite.js check` holds it to | M | 1 |
| 5 | **The Cast panel** | The whole cast in the preview against a creature or a block, gem and wood pickers from the real items, the spell's sounds, what each moment draws beside its cap | M | 4 |
| 6 | **The budget** | The cap over all, counting both kinds of effect; what a light, a trail and a beam cost, measured, and so what each counts as | S | 1 |
| 7 | **Starting points** | One plain placeholder for each element and each delivery, to copy from; the page that shows the author how to make an effect | S | 5 |
| 8 | **The assignment table** | The visualizer's page of spells, elements, effects and sounds, with what is missing | M | 1 |

**A first real spell needs packages 1, 2 and 4.** What it needs of Cantrip is there since 0.14.0: the wind-up's moment, one effect name for a whole spell, and the wood's colour.

## Risks

- **One maintainer, and now a mod that spells can't do without.** Photon is one person's work. If it stops, Cantrip stays on the Minecraft version it has until spells are drawn another way. Our files are text that a tool can read, and Cantrip knows effects by their ID alone, so the rules of magic would stay.
- **The licence says three different things** ([the texts](../../reference/research/2026-12-25-photon-backbone.md)). The design holds under each. Only Photon's author can settle it; the question stays there as a draft, unsent.
- **An update can break the editor, and the player too.** Both call classes that Photon never promised to keep, and read its saved form. A broken editor stops nobody's spells; a broken player leaves the mark on every one, with nothing to stand in. So an update of Photon gets package 3's look (the [proofs](../../prototypes/photon-effects/README.md) run again), and Photon goes back until the player is mended.
- **Shader packs.** Reports of a red screen are open for several packs, not for Complementary, the pack's own. The proof showed none. Every effect is looked at with it on, day and night.
