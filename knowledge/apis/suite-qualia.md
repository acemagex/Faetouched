---
type: Scripting API
title: Qualia, the contract on paper
description: Phase 0 paper contract for the Qualia mod of the systems suite, before any code. What a quale and its shape must declare (how a value is stored, its order, its reading as a number, its default, its combine rules, how it is shown), the three first shapes (levels, percentage, number), the rule that a default is never stored, carry rules as data with an aggregate over inputs, how a score sets a value, where qualia are lost, and the format's version. Nothing is built; each statement is marked with its source (the author, a reviewer, the second round), and a statement with no mark is the session's own.
tags: [java, qualia, library, recipes, architecture]
mods: { create: "6.0.10", mbd2: "21.1.3" }
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-13T03:48:25Z }
sources:
  - id: plan
    resource: /proposals/systems-suite-gameplan.md
    title: The systems suite, the gameplan (sections "Qualia" and "The third review")
  - id: fable5
    resource: ../../reference/research/2026-11-30-gameplan-round3-fable.md
    title: Third round, Claude Fable 5.2 (the shape contract, section 2; the classes read, section 5)
  - id: gemini5
    resource: ../../reference/research/2026-11-30-gameplan-round3-gemini.md
    title: Third round, Gemini Neon XHigh (the shape contract and Multiblocked2's recipe handling)
---

# Qualia, the contract on paper

Part of phase 0 of [the gameplan](/proposals/systems-suite-gameplan.md) (backlog B-086).[^plan] This page fixes what Qualia promises before any code is written, so that Knack, Stint, Hand and Hearth and a profession's script can be written against it. It becomes the mod's own documentation when the mod exists.

Marks: **[author]** the author's call; **[both]** found separately by both third-round reviewers;[^fable5][^gemini5] **[Fable]** or **[Gemini]** found by one of them; **[round 2]** agreed by both in the second round and carried in the gameplan; **[proposal]** the session's, not yet confirmed by anyone. A mark covers the clause or sentence it ends: the text since the previous mark, or since the start of the sentence. In a table with a Mark column, that column says where each part of the row comes from; in a table without one, a mark covers its own cell. **A statement with no mark is the session's own wording or explanation and counts as a proposal.** Quotation marks beside an [author] mark are the author's own words; elsewhere they quote this page, the gameplan or a data value. Nothing here has been run.

# Terms

- A **quale** is one named property a thing can carry (purity, grit, fineness). Several are **qualia**. "Quality" is free to be the name of one quale. **[author]**
- A **shape** is the kind of value a quale holds. **[author]**
- A **kind of carrier** is what the value sits on: an item stack, a fluid stack, or gas in a cell. **[author]**

# What a quale declares

A quale is data, declared by a pack, with an ID in the pack's own namespace, never the mod's. **[Fable; Gemini asks only for a build check that keeps the pack's namespace out of the mods' code]**

| Field | Meaning | Mark |
|---|---|---|
| `shape` | Which shape, with that shape's own settings | [author] |
| `default` | The value a carrier is taken to have when it stores none. Usually the lowest | [author] |
| `carriers` | Which kinds it may sit on: `item`, `fluid`, `gas` | [both] |
| `combine` | How two amounts with different values become one. The author's answer, as the gameplan records it: every quale of a kind that can merge requires a combine rule. Which kinds merge is a reading: the gameplan's session named fluids in a tank, gas clouds meeting and items blended in a vessel; Fable narrowed it to carriers. Taken here: **required** when `carriers` names `fluid` or `gas`, and Qualia refuses the definition without it. An item-only quale may leave it out; a carry rule that reads several units of it must then name its own `aggregate` (see "Carry rules") | [author] for the rule; the narrowing to carriers is Fable's reading; letting an aggregate stand in for a combine on items is Fable's, where Gemini would require a combine |
| `name` | The translated name | [proposal] |
| `colour` | Optional. The colour this quale's name is drawn in, wherever qualia are shown; left out, the name is drawn plain. The value after it keeps its own colouring (its band's, or plain) | [author, 2026-12-01] for a colour per quale; [author, 2026-12-02] that it is optional: "Each label (each quale) should have an optional assignable color value for the quale's text, followed by the appropriate coloring for the value."; the field is a [proposal] |
| `bands` | Optional. Ranges of the quale's values, each range the pack maker's to define, each drawn in its band's colour: bad red, middle yellow, good green. Left out for a quale whose values each have their own use | [author, 2026-12-01] for the three colours, for ranges the pack maker defines, and for leaving some qualia without them; the field's written form is a [proposal] |

The cue that is not colour belongs to the shape's display, below. **[both]**

Loading checks, each a refusal with the file named: a default that the shape cannot store; a combine rule the shape does not allow. **[both]** Also refused: a gas carrier with a combine rule other than the amount-weighted average, unless the rule carries a minimum share (since 2026-12-02: "A minimum share on a combine rule", below). **[proposal]** The reason is Fable's: under "lowest" one stray layer drags a whole cloud down, under "highest" mixing is a free upgrade; Fable offered two courses, accepting the others on a gas with a warning or refusing them. **[Fable]**

# What a shape supplies

Shapes are a registry, so a mod can add one. Every shape supplies all of these; they are Qualia's public interface. **[both]**

| A shape supplies | Used by |
|---|---|
| **A stored form:** whole numbers with bounds | Equality, stacking, saving, sync |
| **An order,** or the mark "unordered" | "This or better", filters, sorting |
| **A reading as a number** | Heddle's quantities registry, curves, rules |
| **A way back from a number,** landing on the stored form | "A score sets a value"; the result of a combine |
| **The combine rules it allows** | Fluids, gases, a carry rule's aggregate |
| **A display:** text, exactly what is stored, with a cue that is not colour | Tooltip, Jade, recipe viewers |
| **A way to read a value written in data** ("fine", "70") | Conditions and filters a pack maker writes |

Two rules hold for every shape:

- **What is shown is what is stored. [both]** Two stacks that read the same are the same. A shape never stores more precision than it shows.
- **Landing on the stored form rounds down. [Fable; proposal as a rule]** So a combine can never give a value higher than the best that went in.

## The first three shapes

| Shape | Settings | Stored as | Reads as a number | From a score of 0 to 1 |
|---|---|---|---|---|
| `levels` | An ordered list of named steps, any number of them | The step's position, from 1 | Its position | The highest step whose threshold the score meets; thresholds are even unless the settings give them **[proposal]** |
| `percentage` | None | A whole number from 0 to 100 **[author: "A percentage is always a whole number"]** | 0 to 100 **[proposal]** | The score times 100, rounded down **[proposal]** |
| `number` | A lowest and a highest value **[both: bounds are required]**, and how many decimal places, 0 by default **[proposal]** | A whole number of the smallest unit | The value | Along a straight line from lowest to highest, unless a curve is named |

A `number` shape needs bounds because without them "a score sets a value" has no answer. **[both]**

A weighted average of two `levels` values averages their positions and rounds down. It matters the first time a levels quale is put on a fluid. **[Fable]**

Thresholds for `levels` are even unless the settings give them. **[author, 2026-12-02: "Even by default is fine."]**

## A fourth shape: labels

The author (2026-12-02): "We should account for merge rules and just add the label type now, like labels that can be removed on merging or label strengths+group, so that as long as it's in the same group, a stronger label removes the weaker one, ore labels that are non-exclusive, and when they merge, both labels exist on the output." **[author]**

So segment 3 (B-097) builds a `labels` shape with the first three. The rest of this section is the session's proposal for it, sent to that segment's session to sketch before it is built. **[proposal]**

- **A value is a set of labels,** from a list the quale's file gives. It is not ordered: no label is above another, so "at least" tests and "set from a score" are refused on it.
- **Stored as one whole number,** a bit per label by its place in the list, so the stored form stays a whole number with bounds. That caps one quale at 30 labels **[author, 2026-12-02: "30 is enough"]**; a pack that needs more declares a second quale. Labels are added only at the end of the list, as steps are.
- **Groups with strength.** The settings may name groups, each a list of labels from weakest to strongest. After every write and every combine a group keeps only its strongest label present: the author's "a stronger label removes the weaker one".
- **Two combine rules,** chosen per quale: `union`, where a label on either side is on the result (the author's "both labels exist on the output"), and `shared`, where only labels every side holds survive (the author's "labels that can be removed on merging"). Amounts are ignored.
- **Combining moves onto the shape:** a combine rule is a name the shape accepts and the shape computes, over any number of inputs, so a carry rule's aggregate over several input units is the same call (its `mean` is `weighted` with every amount equal).
- **Carriers:** items and fluids; gas only with a minimum share (next section), since without one a stray layer would relabel or strip a whole cloud.
- **Tests and writes:** "has this label" and "exactly this set"; writing the whole set, adding one label, removing one.
- **Bands** are refused on it for now; whether one label gets a colour or band of its own is for the display's segment.

One thing it replaces: an unordered shape was to be refused on fluids. It now goes wherever it allows a combine.

## A minimum share on a combine rule

`lowest`, `highest`, `union` and `shared` ignore amounts, so one bucket drags down or relabels a whole tank. The author, on a rule "that ignores a side below some share of the total" (2026-12-02): it "sounds wise to go ahead and implement now." **[author]** Built in segment 3 (B-097); the rest of this section is the session's proposal for it, sent to that segment's session to sketch first. **[proposal]**

- **Written on the quale's combine,** as a whole number of percent from 1 to 50 beside the rule's name. Left out, a rule behaves as before.
- **`union`:** a label is on the result when the amount carrying it is at least the share of the total. **`shared`:** a label is removed only when the amount lacking it is at least the share.
- **`lowest`:** the lowest value, passing over values from the bottom while the amount at or below them is still under the share, so many small low sides that together reach the share do count. **`highest`:** the same from the top.
- **`weighted`** already accounts for amounts; a share with it is refused.
- **Gas:** the loading check becomes "`weighted`, or any allowed rule with a minimum share", so a labels quale may sit on gas when its combine carries one.
- **A limit, stated in the docs:** the share is judged at each merge and the result remembers nothing. A tank filled in many small pours, each under the share, never takes the label even if most of what went in carried it. Whether that bites on gas, where clouds meet cell by cell, is for Effluvia's port to test.

# How a value is kept

- One data component on the stack, holding a small sorted map from quale ID to stored whole number. **Only Qualia writes it. [round 2]** Since 0.8.0 there is also a temporary one, `qualia:demand`, on the example stacks recipe viewers show, never saved and holding no value.
- **A value equal to the quale's default is never stored, and a component left empty is removed. [Fable]** A stack "at the default" is then a plain stack and merges with any other plain stack. Without this, the ore a new player gets from the builder's floor would not stack with ordinary ore.
- A fluid stack carries the same component. **[checked by Fable in NeoForge's classes]** A bucket does not, so it loses it **[checked by Fable]**; a fluid block in the world holds no data either **[both; Gemini read it in Multiblocked2's source, Fable marks it unverified]**.
- Gas: Effluvia keeps a saved table per chunk, holding only cells whose values differ from the defaults. **[both]** Effluvia owns the table and must apply a quale's combine without naming Qualia; how it reaches it is the first open question below. **[proposal]**
- No quale is hidden. Every value on a thing is shown. **[author]**
- Values that change over time are allowed only for a quale whose `carriers` is `item` alone. **[Fable; proposal as a rule]**

# How qualia are shown

The author's wish (2026-12-01): "jade hover text lines that show the present qualia and their values, with a different color text per qualia, and red/yellow/green for values that are definitely bad/middle/good (so, like, probably not for coarse/fair/fine regarding coarseness, since in theory those will each have a distinct use)". **[author]**

The rest of this section is the session's proposal for it. **[proposal]**

- **One line per quale a thing carries:** the quale's name in the quale's own colour, then its value. A value at the default is never stored, so it shows no line, and a thing at every default shows none.
- **Bands are a separate thing from order.** A `levels` quale always has an order, since its steps have positions, but only some qualia have a better end. A quale that has one declares `bands`, and its value is drawn red, yellow or green. A quale with no `bands` draws its value in the plain text colour. Coarse, fair and fine, each with its own use, is ordered and has no bands.
- **Bands are ranges the pack maker defines. [author, 2026-12-01]** "A band should separate by color as well, and be definable ranges, that way red doesn't HAVE to be rare." So where red, yellow and green begin and end is set per quale, and red can cover as much of a quale's values as its maker wants. The written form is a proposal: a list of ranges, each with its band, given in the quale's own written values (a step's name for `levels`, a number for the others); two ranges that overlap are refused when the file loads; a value in no range is drawn plain. **[proposal]**
- **A small triangle beside a good or a bad value, and no mark beside a middle one. [author, 2026-12-01]** "A small triangle mark next to good or bad values to solve colorblindness is fine. Yellow will need no additional mark." This is the cue that is not colour which the agreed rule asks for beside anything read by colour. **[both]** Taken here: the triangle points up for good and down for bad. **[proposal]**
- **A value at the default still shows no line,** whatever band it would fall in, since it is never stored. A quale whose default sits in its red range therefore shows red only on the stored values in that range. **[proposal: a consequence, not a new rule]**
- **One formatter.** The lines are built in one place in Qualia from a carrier's values. The item tooltip, Jade and the recipe viewers all call it, so they cannot disagree.

Where the lines appear, and when each place is built:

| Phase | What shows qualia | Built by |
|---|---|---|
| 1 | The item tooltip, wherever a stack's tooltip is drawn (under Tooltip Overhaul: the spike's check C2). In Jade: a dropped item, and a block's fluid tanks | Qualia, and its Jade plugin |
| 2b | Jade on an ore vein: its Richness, and how far its stint has got | Stint's Jade plugin |
| 3a | Jade on a gas cloud and on a collector's contents | Effluvia's Jade plugin |
| 3b | Jade on a hand-worked block's and a vessel's contents | Hand and Hearth's Jade plugin |

Each suite mod carries its own Jade plugin, found only when Jade is present, as the gameplan decided. **[author, 2026-11-30]** What Jade allows was read in its source at the installed version, 15.10.6 (`reference/research/2026-12-01-phase1-jade-and-attachments.md`, 2026-12-01; nothing run in game):

- **A dropped item needs no plugin.** Jade draws the item's own tooltip lines for an item entity, so the lines Qualia adds to the item tooltip appear there too. Three things follow for the formatter: the tooltip event arrives with no player, which it must tolerate; Jade strips the colour of a line's root text and keeps its children's, so a line is an unstyled root with coloured children; and a line wider than 250 pixels is cut to plain uncoloured text, so lines stay short.
- **A tank's line can be replaced, not added to.** A plugin can replace the text Jade draws for each tank, colours kept, hide tanks, or add a separate block of lines; it cannot add lines under each tank. The fluid's data does reach the client in what Jade syncs, though Jade's own reader drops it, so the plugin reads it from the synced tag itself. The proposal: replace each tank's line with the fluid's name and amount followed by its qualia, and fall back to a separate block when that would pass the width. **[proposal]**
- **A block that is not Qualia's own** (a vein) is served by a server data provider registered for its block class; Jade asks at most once every 250 milliseconds, and at once when the target changes.
- **Text** is ordinary game text, so the colours and the triangle work; an explicit colour wins over Jade's theme, and the pack's Jade config overrides none.

One open point goes to Heddle's contract: Stint, Effluvia and Hand and Hearth must draw these lines without naming Qualia. As with the merger, Qualia would register the formatter with Heddle ("the lines for these quale values") and the others would ask Heddle for them. To settle before phase 2b, the first phase where a mod other than Qualia shows a quale.

# Reading and testing a value

Qualia registers into Heddle, so no other mod names it:

- **A number:** "the value of this quale on this carrier", through the shape's reading as a number. A carrier that stores none reads as the default, never as zero. **[both]**
- **A condition:** "this quale is at least X" (or at most, or exactly), with X written the way the shape reads data. Refused when the data loads if the shape is unordered and the test is not "exactly". **[both]**
- **Outcomes:** "set this quale from this score" and "set this quale to this value". **[both]**

# Carry rules

A recipe or process that is not designed for Qualia gives its ordinary result with no qualia. **[author]** A graded input is still accepted by it. **[checked by Fable: an ordinary ingredient tests the item or the fluid alone, in vanilla, Create 6.0.10 and Multiblocked2 21.1.3]**

A **carry rule** is data that makes one recipe or process keep or set qualia. **[author]** It can sit on: a Hand and Hearth process, a stint's harvest, a Multiblocked2 recipe **[proposal: the session's list of what the author's "our own places" covers]**, a crafting-grid recipe of the pack's own **[author]**, and, in the Create compatibility mod, the Create machines the Tailor's chain uses **[author]**.

For each quale it writes, a carry rule names:

| Part | Meaning | Mark |
|---|---|---|
| `from` | Which inputs it reads | [author] |
| `aggregate` | How several units at different values become one reading: `lowest`, `mean`, or `weighted` by amount. Defaults to the quale's combine rule. A rule that reads several units of a quale with no `combine` and names no `aggregate` is refused when it loads; with an `aggregate` named it is allowed | [both] that several units need an aggregate; that an aggregate may stand without a combine is Fable's (Gemini would require the combine); the refusal is a [proposal] |
| `through` | Optionally a curve or an offset applied to the reading | [proposal] |
| `to` | Which outputs receive the value | [author] |

A sketch, to be settled when the format is written for real:

```json
{
  "format": 1,
  "target": "<a recipe or process ID>",
  "carry": [
    { "quale": "<pack>:purity", "from": ["input.ore"], "aggregate": "lowest", "to": ["output.ingot"] }
  ]
}
```

- An input that stores no value reads as the default. **[author]**
- An output not named by any rule is plain. **[author]**
- **A stint gives one value per quale to its whole yield. [both]** One vein, one stack.
- A rule describes itself to recipe viewers ("purity: carried from the ore"), generated from the rule, so a viewer shows one recipe and says what it keeps. **[both]**
- Gas reactions carry by the same rules; a reaction with no rule gives a product at the defaults. **[Fable]**

# Entities as carriers: built in 0.4.0

The author (2026-12-02): "I would like to add implementing qualia for entities that can affect behavior, loot, and look (texture, overlay, particles) as a goal where appropriate. (not right now) We will likely utilize this for a breeding system with trait inheritance/mutation, and scaling enemies based on player quest progress." **[author]**

Later the same day the author moved it up: "I guess, honestly, we should probably just do the entity implementation now. I noticed that mutation will add a layer of complexity, but it's just a rule (for example parent a has to have quale x, parent b quale y, if true, offspring has modulatable chance to get outcome z) with conditions and an outcome, right?" **[author]** So it joins phase 1 before the review round, in three segments the author approved the same day ("I approve the entity layout changes and the folding of the additions"): **6,** Heddle 0.4.0: a context that names more than one subject, entities included, a chance with a repeatable random source, and an outcome that runs only when a condition holds (B-099); **7,** Qualia 0.4.0: entities as a fourth carrier, the rule types and the script object working on them, carry rules from parents to offspring and at spawn, Jade lines on an entity, a way for loot tables to test a quale, and the two additions below; **8,** to be sketched after research: what a quale does to an entity's behaviour and look. **[author]**

The two additions folded in, from the author's question whether a machine taking two gases, a fluid and an item can set several qualia calculated from different qualia of each input: a carry rule entry whose value comes from a formula over named inputs, and an outcome that sets a quale from a number directly. Segment 6's named subjects are designed for a machine's inputs as well as for parents and offspring. Gas inputs still read at their defaults until the gas engine stores values (phase 3a). **[author for the additions; the forms are a proposal]**

The answer given on mutation: yes in shape, a condition and an outcome, with three pieces the library lacks today: a context that can name more than one subject (two parents and an offspring; it holds one item, one fluid and one acting player), a chance (every type is deterministic), and an outcome that runs only when a condition holds (the one joining outcome is `sequence`). **[proposal]**

What follows is the session's first reading of what the goal asks of the suite, nothing more. **[proposal]**

- **A fourth kind of carrier,** `entity`, beside item, fluid and gas, with its values kept on the entity and sent to the clients that see it.
- **Behaviour and loot** would read a quale the way everything else does, through Heddle's rules, with the entity in the context. Heddle's context names an actor today and no target; a rule about "this animal" needs one.
- **Look** (texture, overlay, particles) is client drawing, which Qualia has none of so far. The author has said creatures will be made with EntityJS, so this may be a compatibility part, not Qualia's own.
- **Inheritance** is close to what exists: two parents as the inputs and the offspring as the output of a combine over several inputs. **Mutation** is not: every rule today is deterministic, so a random term would be new.
- **Scaling enemies by quest progress** is "set this quale from a score" at spawn, with the progress as the score.
- **Players are carriers too, and what death and respawn do to a value is set per quale. [author, 2026-12-02]** "What the effect of player death/respawning has on qualia should be something that can be defined per qualia." Segment 7's sketch (B-101) gives it three forms in the quale's file: kept, cleared, or either and then a rule run at respawn. **[proposal]** for the form. **Cleared is the default. [author, 2026-12-02]** "'cleared on death' should be the default for a player's values".
- **A script hears a value change on an entity, not on a stack. [author, 2026-12-02: "Both are fine for now"]** A write to an entity is a real spawn, birth or respawn; most writes to a stack act on copies that are not yet anything in the world, such as a crafting preview, so an event there would fire for items that never exist. A script that cares about a stack acts where the change is made: its recipe's callback, a machine's finish, or Heddle's "made" notice.
- **"Take one input's value" (`pick`, `pick_each`) is a way to aggregate in a carry or breeding rule, never a quale's own combine. [author, 2026-12-02: fine for now]** A merge has no random source and repeats at every pour, so a tank's value would flip. The author: "If we run into a scenario where using pick on combine is something we care about, we can adjust then."
- **Nothing in 0.3.0 is known to stand in its way.** That is a reading, not a check: to be put to the review round at the end of phase 1 as a question, since a stored form or an interface is cheaper to bend before other mods are written against it.

# Where qualia are lost

Stated on a graded thing's tooltip in one line. **[both]**

- Any recipe or machine with no carry rule, which includes every vanilla machine and every Create machine the compatibility mod does not hook. **[author]**
- Being placed as a block that is not one of the pack's own. **[author, from the gameplan's "what loses its qualia"]**
- A bucket **[checked by Fable]**; a fluid or a settling gas placed in the world **[both]**.
- Two fluids of one kind with different values do not share a pipe or a tank in another mod. They are not lost: the second is refused. Only the pack's own vessels and Effluvia's collectors blend. **[checked by both]**

## Where a value is kept but not understood

Nothing is lost in these places; another mod simply treats each value as a different item. Read in Create 6.0.10's bytecode on 2026-12-01 (`reference/research/2026-12-01-spike-a2-code-reads.md`; nothing was run, and the screens' drawing code is unread).

- **Create's stock keeper lists one entry per value** (`InventorySummary` splits by item and components). An ore with Richness and Cut can be up to 303 lines.
- **A factory gauge counts only stacks equal to the one it is set to,** components included (`FactoryPanelBehaviour.getLevelInStorage`). Set to plain ore it counts plain ore alone; it cannot ask for "any grade" or "this quale at least X".
- **A Create filter set not to respect data matches by item alone** (`FilterItem.testDirect`), so it passes every value of an ore together; set to respect data it matches one exact value.

The author on the first two (2026-12-01, the spike's check A5): "Yes, those are tolerable for now." **[author]** The filter that reads "this quale at least X", which the gameplan names as the first compatibility hook likely to crop up, stays where the spike plan put it: needed once graded items reach the pack's stock keepers and gauges, phase 2b at the earliest. **[proposal: that phase 2b is when it is built]**

# The format's version

Every data file carries one whole number, `format`. The loader reads the current number and the one before it; an older file is refused with a line naming the file and what changed. A change that breaks a file is a new number and a line in the mod's change list. **[Fable]**

Every saved form carries one too. Since Qualia 0.8.2 (B-114, the phase 1 review round's finding 4) that holds for all three: `qualia:values` (`{format: 1, values: {...}}`, since 0.2.0), and the entity attachments `qualia:effects` (`{format: 1, applied: {...}}`) and `qualia:health` (`{format: 1, health: ...}`), which 0.5.0 to 0.8.1 saved bare; the bare forms are still read and rewritten at the next save.

# As built in 0.2.0 (segment 3, B-097, 2026-12-02)

Qualia 0.2.0 builds everything above except carry rules, the display and gas storage. This section is taken from the building session's report and the mod's own pages in `suite/qualia/docs/`, where the full detail and the design record (`api-sketch.md`, four revisions) live. Nothing is drawn yet.

- **A quale's file** is `data/<namespace>/qualia/quale/<path>.json`, format 1: `format`, `shape`, `default`, `carriers`, `combine` (a rule's name, or the rule with a `min_share`), `name`, `colour`, `bands`. An unknown key is refused, and every refusal names its file. Only the namespaces `minecraft` and `qualia` are refused, so a mod can ship qualia in its own. `colour` is required in 0.2.0 (optional from 0.3.0, by the author's call of 2026-12-02); `default` left out is the shape's lowest value. A script declares a quale by writing this file through KubeJS's data generation; there is no second way in.
- **Four shapes:** `levels`, `percentage`, `number` and `labels`, in a lookup of Qualia's own that a mod adds to in `RegisterShapesEvent`. A shape declares by name the combine rules, the tests and the write modes it accepts, and computes them, so Qualia's rule types never ask what kind of shape they hold.
- **Combining** takes any number of inputs in one call and rounds once. The rules are `weighted`, `lowest`, `highest` for ordered shapes, and `union`, `shared` for labels, each but `weighted` with an optional minimum share.
- **The stored form** is one data component, `qualia:values`, on item and fluid stacks, saved as `{format: 1, values: {...}}`. A default is never stored and an empty component is removed. A value of a quale no longer declared stays on the stack untouched; a value whose shape changed is read landed on the new shape. A stack saved by a newer format loads without its qualia. The network form is guarded by a version NeoForge compares at login.
- **Into Heddle:** the quantity `qualia:quale`; the condition `qualia:quale_is`, whose test is its one extra key (`at_least`, `at_most`, `exactly`, and `has` on labels); the outcomes `qualia:set_quale_from_score` and `qualia:set_quale` (with `mode`: `replace`, and on labels `add` and `remove`); the merger for `qualia:values`; and the sync channel `qualia:definitions`, which carries each definition's source to the client. About 160 to 440 definitions fit under 64 KiB (the report's figure).
- **The carrier a rule uses:** a `carrier` setting; left out, a quantity or a condition reads the kind the quale lists, the item before the fluid when it lists both, and an outcome writes the outputs of every kind the quale lists.
- **Rules resolve their quale late,** since another mod's data may load before the definitions. A rule is never checked against the previous load's definitions. Not seen: a reload or a datapack switch run from inside a function, and a reload another mod starts in code.
- **Scripts:** a `Qualia` object in KubeJS server scripts reads, tests, sets, adds, removes and clears values. KubeJS stays optional, as for Heddle.
- **Commands:** `/qualia`, each returning a number, for the test world.
- **Tested** by 74 plain Java tests and the test world's H3 (22 rows on a headless server; the row for the client side of the sync is left for a run with a client). Test files to take out before a release: the three `h3_` quales in `minecraft/kubejs/data/faetouched/qualia/quale/` and the `generateData` block at the top of the test world's `h3_qualia_core.js`.

For segment 4: a carry rule's aggregate is the shape's combine with many inputs; the formatter reads a carrier's values together with those of undeclared qualia, so none is hidden; and every read takes a context, which needs a level, so a tooltip drawn with no level loaded is a point to settle there (a read that skips the context would reverse a shape the author approved).

# As built in 0.3.0 (segment 4, B-098, 2026-12-02)

Qualia 0.3.0 adds carry rules and the display. Taken from the building session's report and the mod's pages (`suite/qualia/docs/carry-rules.md`, `display.md`, and the design record `api-sketch-0.3.md`). The author judged the look of the lines at the play stop on 2026-12-02, in the test world's H5 (the tooltip under Tooltip Overhaul, Jade on dropped items and on a tank): "Looks great". **[author]**

- **A carry rule's file** is `data/<namespace>/qualia/carry/<path>.json`, format 1: a `target` (the recipe's or process's ID) and a list of entries, one per quale written. An entry names `from` (which inputs it reads) or a fixed `value`, an optional `aggregate` and `through`, and `to` (which outputs receive it). Inputs and outputs are named by what they are: an item or a fluid, by ID, by tag or any. There is one rule per target, and every refusal names its file.
- **`aggregate`** is any combine rule the quale's shape accepts, with its optional minimum share, or `mean` (the weighted average with every input counted once, so refused on labels). Left out, it is the quale's combine. An entry that reads a quale with no combine must always name one: whether a craft hands over one unit or several is not known when the file loads.
- **`through`** is an offset or a list of points applied to the reading as a number, landed rounding down. An output no entry names is left as it is.
- **Three ways in, one function.** A KubeJS crafting callback and a Multiblocked2 machine's script call `Qualia.carry(target, inputs, outputs)`; a mod raises Heddle's "made" notice, which Qualia listens to. The two script routes raise no notice, because KubeJS runs the crafting callback for the result's preview too.
- **The machine route's limit:** the script grades the output slot's whole stack and the whole tank, so a machine whose outputs carry qualia needs them emptied each run. It keeps a run's inputs in the machine's own saved data, so a restart mid-run loses nothing.
- **The formatter** is one function (`QualiaApi.lines`) that the tooltip, Jade and a command all call. A line is the quale's name in its optional colour, then the value: red, yellow or green by its band with a triangle beside good (up) and bad (down), or plain. A value at the default has no line. A value whose quale is not declared comes last, dimmed, as its ID and stored number. Lines are in quale ID order. Every colour and both triangles are constants in one class.
- **The tooltip** puts the lines right under the item's name. It reads the level NeoForge hands the tooltip, so Qualia has no client-only code; with no level there are no lines. With advanced tooltips (F3+H) a graded stack adds "Kept only by the pack's own recipes".
- **Jade** (optional, as KubeJS): a dropped item shows the tooltip's lines with no plugin; a block's tanks show their fluid's qualia as lines of their own under the tank bar. The proposal above to replace the tank's own line was not taken, since this pack draws tanks as bars.
- **The public surface** gains `QualiaApi.carry`, `hasCarry`, `lines` and `line`. `Quale.colour()` became optional, the one change to a 0.2.0 signature.
- **Tested** by 104 plain Java tests and the test world's H4 (9 rows on a headless server). H5 sets up the play stop and ends asking for the author's judgment. The test machine and its recipes exist only when a local gate file is present, which the headless run supplies; a normal world has neither.

Test files to take out before a release, beyond 0.2.0's: `h4_grit.json` and the two `carry/h4_` files in `minecraft/kubejs/data/faetouched/qualia/`, `minecraft/kubejs/startup_scripts/suite_test.js`, the test world's `h4_suite_test.js` and its H4 and H5 tests, and `mbd2/machines/h4_machine.json`.

# As built in 0.4.0 (segment 7, B-101, 2026-12-02)

Qualia 0.4.0 makes entities a carrier. Taken from the building session's report and the mod's pages in `suite/qualia/docs/` (design record: `api-sketch-0.4.md`, three revisions, whose reads of the game's classes its reviews checked). The author ran its play stop on 2026-12-02 (the test world's H9: Jade's lines on mobs, then a death and respawn): "Everything worked in game with the tests." **[author]** The game's log shows the respawn as designed, a `keep` quale's value kept and a `clear` quale's gone.

- **Values on an entity.** A quale's `carriers` may list `entity`. Its values sit on the entity as a stack's do: saved with it, sent to every client that sees it and to a player itself, never storing a default, written only by Qualia. An entity-only quale needs no combine.
- **What keeps a value.** A mob that converts (a zombie drowning) keeps every value, and its spawn rules for `conversion` run after the copy. A change of dimension keeps them. Another mod's pick-up keeps them when it saves the whole entity; a bucketed fish comes out plain.
- **Players and death.** `on_death` in the quale's file: `clear` (the default, the author's call), `keep`, or either and then a rule run at respawn. It is refused on a quale that does not list `entity`. Leaving the End keeps every value and runs no rule.
- **The rule types on an entity.** `carrier` may be `entity`, and a `subject` focus on an entity reads it with no new key. With `carrier` left out the entity is chosen only for a quale that lists it, so every rule written for 0.3.0 answers as before. An outcome also writes the context's entity when the quale lists `entity`: in a loot table a rule meant for the drops alone names `"carrier": "item"`.
- **`qualia:set_quale_from_number`,** a fifth rule type: any Heddle quantity, rounded down onto the shape and held in its bounds. Its own type, since `set_quale` refuses a value the shape cannot hold exactly.
- **Carry rules** gain named inputs (`inputs`, by selector, a caller's own names winning), entries computed from a formula over them (`number`), and the aggregates `pick` (by amount) and `pick_each` (each input equally), one draw each. A named input that matched nothing reads 0, Heddle's stand-in, not the quale's default.
- **Breeding rules** (`data/<namespace>/qualia/breeding/`): for an entity type or tag, run when a child is born, with `parent_a`, `parent_b` and `offspring` as subjects. `inherit` lists qualia each taken whole from one parent or the other. Every matching file runs.
- **Spawn rules** (`data/<namespace>/qualia/spawn/`): for an entity type or tag, run when a mob first spawns, with the mob and the nearest player (within 128 blocks by default) as subjects. A spawn with no matching rule costs one lookup.
- **What the two do not cover:** mobs placed by world generation, `/summon` with data, villagers' children (which reach spawn rules with no parents named), a child made by a spawn egg used on a grown mob, and an entity that is not a mob. A script runs the rules by hand for these.
- **EntityJS creatures are covered** with nothing extra: read in the installed jar, its animals breed through the game's own call and spawn through its own paths.
- **A change event for entities only** (the author's call): a NeoForge event and `QualiaEvents.entityChanged` for scripts. Stacks get none.
- **Jade** draws an entity's qualia with the stack's formatter, from the synced values.
- **Compatibility:** no 0.3.0 signature or file changes meaning. The network version is 2, so a 0.3.0 client cannot join a 0.4.0 server. It depends on Heddle 0.4 or later.
- **Tested** by 123 plain Java tests and the test world's H8 on a headless server, including the author's mutation example repeating over seeds 1 to 32. A player's respawn cannot be shown headless.

Test files to take out before a release, beyond 0.3.0's: the three `h8_` quales and the `breeding/`, `spawn/` and `carry/` `h8_` files in `minecraft/kubejs/data/faetouched/qualia/`, and the test world's H8 and H9 tests.

# As built in 0.5.0 (segment 8a, B-102, 2026-12-03)

Qualia 0.5.0 gives a quale something to do: an effect file says what a value does to the entities or items that carry it. Taken from the building session's report and the mod's pages in `suite/qualia/docs/` (`effects.md` for pack makers; design record `api-sketch-0.5.md`, whose section 12 lists where the build left the sketch). It is the effects half of segment 8, as the author cut the research's menu (E1 to E6 and L10); the look half is 0.6.0. It has no client code and adds nothing to Heddle. Its play stop was folded into 8b's, which the author ran on 2026-12-03: "Milk did not remove regen. I respawned with the regen effect, 30 health, and 100 life. Life_clear none went as expected." **[author]** So a player's respawn at full health under a kept quale, and the cleared case, are seen; the item tooltip's bonus line and the server's particles are not yet reported.

- **Effect files** (`data/<namespace>/qualia/effect/`): each names one quale and what carries it, `entities` (a type or tag) or `items` with the `slots` it counts in, and holds up to three lists: `attributes`, `effects` and `particles`.
- **Attribute modifiers.** An entry names an attribute and an operation, and its amount either follows the quale through a Heddle curve (`through`) or is a Heddle formula over any of the carrier's qualia (`number`, the narrow form the author chose). Every modifier is transient, so nothing of Qualia's is saved in an entity's attributes, and each has an id of its own (`qualia:effect/<namespace>/<path>/<entry>/<entity or slot>`), so two armour pieces never share one. An item's modifiers come through NeoForge's item attribute event.
- **A formula is sampled, not watched.** A `number` amount is recalculated when any quale on the carrier changes and at the other reconcile moments below, not every tick: "stronger at night" needs something to ask for a refresh. An item's formula sees only the stack, not who holds it.
- **Health keeps its share.** When a Qualia modifier changes maximum health, the entity keeps the share of health it had. Because the modifiers are not saved, the entity's real health is kept aside in an attachment (`qualia:health`) and put back after a load, so a loaded mob does not lose the health above its base maximum. A fresh spawn under a curve that is not zero at the quale's default stands at full health.
- **Mob effects while a value holds.** An entry gives a mob effect while its `when` holds: infinite, recorded in a server-only attachment (`qualia:effects`) so that Qualia removes only what it gave, and cured by nothing unless the file lists `cures`. A potion of the same effect on top is left alone. Glowing comes through this path.
- **Particles everyone sees,** sent by the server to players within 32 blocks, every so many ticks or once when the value is gained.
- **When Qualia reconciles:** on every write to an entity's value (through 0.4.0's change event), when an entity joins a level, when the rules reload, and by hand. A write reconciles the whole entity.
- **Commands and scripts:** `/qualia effect list|refused|check`, `/qualia effects <target> [modifiers|effects|particles]`, `/qualia effects refresh <targets>` and `/qualia effects reload` (the reload pass by hand, added for the tests); `Qualia.refreshEffects(entity)` and `Qualia.hasEffects(entity)` for scripts.
- **Compatibility:** a new sync channel, `qualia:effect_files`, carries the effect files to clients; the network version is 3, so a 0.4.0 client cannot join a 0.5.0 server.
- **Known limits.** With a stronger potion on top of a quale's effect and a weaker one hidden under it, milk can clear the quale's effect once the top potion ends, until the next reconcile (the fix needs reflection, ruled out for this half). A `number` entry's bonus is missing from an item's tooltip on a client until 0.6.0; a `through` entry's shows.
- **Tested** by 136 plain Java tests and the test world's H10 on a headless server (23 rows: health and damage following a value, the share kept, save and load, a stray modifier removed, conversion, mob effects against milk and potions, items in slots, formulas, the reload pass). Not shown headless, and left to 8b's play stop: a player's respawn at full health, the tooltip on a client, and particles and the glow as drawn.

Test files to take out before a release, beyond 0.4.0's: the six `h10_` quales and the eight `effect/h10_` files in `minecraft/kubejs/data/faetouched/qualia/`, the test world's H10 test, and H10's lines in `tools/headless-test.json` and `reference/dumps/extra-ids.txt`.

# As built in 0.6.0 (segment 8b, B-102, 2026-12-03)

Qualia 0.6.0 adds how a value looks, all of it on the client. Taken from the building session's report and the mod's pages in `suite/qualia/docs/` (`look.md` for pack makers, with "Which mode do I want"; design record `api-sketch-0.6.md`, whose section 18 is the tint modes). It is the look half of segment 8 as the author cut the research's menu, with three tint modes at the author's request of 2026-12-03 ("standard tint, colorize, hue shift"). Nothing crosses the network and nothing changes in Heddle. **The author ran its play stop on 2026-12-03** (H11, below, after the launch crash's fix). Passed by the author's eye: "All 3 shading modes (multiply, colourise, hue shift) look right"; `recolour = false` falls back to the multiply; `look = false` removes every look and leaves the server's white outline, on the cow whose outline had been gold too; the high-purity ingot shows its other texture. **[author]** Faulty: with `tint = "wash"` the wash z-fights on the cows, the Alex's Mobs bison and kangaroo lose their tint, and the bison's overlay and wash interfere; the test's silver tint is too subtle to judge by; and the author could not find the "released" count in `/qualia look status`. These go back to the building session; whether the wash is kept at all is with the author. Not reported, so still unseen: night and a shader pack, the overlay, glow and EntityJS rows one by one, `/qualia look at`, the swords' damage lines, and the frame rate. The client log shows the read-only `Qualia` object present in client scripts, with the right values for each mob.

- **Look files** (`assets/<namespace>/qualia/look/`, in a resource pack): each names one quale and the mobs it applies to, and holds lists of `tint`, `overlays`, `glow`, `particles` and `name` entries, each with 0.5.0's `when` test; with no `when` an entry applies when the mob stores a value. Read at each resource reload and checked against the definitions the server sent; a file naming an unregistered entity type or an undeclared quale is refused whole and named. Across files: multiplies multiply, every overlay is drawn, and the first glow, name and texture mode win.
- **A tint in three modes.** `multiply` (the default) multiplies the mob's texture by a colour: it can darken or shift, never brighten; `by: vertex` does it for a model that ignores the colour it is passed. `colourise` keeps each pixel's brightness and dresses it in the entry's colour, so a mid-grey pixel becomes exactly that colour and the shading survives. `hue_shift` turns each pixel's hue by `degrees` and leaves greys, black and white alone. The last two recolour a copy of the mob's texture on the client and draw the mob with it (cached, capped at 256 textures and about 4 million pixels, released on leaving a world), so they need no shader and reach models that ignore the passed colour. A texture with no file behind it (a player's downloaded skin) gets the entry's colour as a multiply instead.
- **The colour wash** is only the multiply's fallback, drawn where a mob's renderer skips the call the tint sits on (Alex's Mobs' tiger).
- **Overlays:** a texture drawn over the model by a layer Qualia adds to every vanilla-style renderer, `cutout`, `translucent` or `emissive`.
- **A glow on the client,** beside 0.5.0's server glow: the outline is drawn when either says so, and a look file's colour wins over the team's.
- **Particles from the client and name tag text,** the name shown while the mob is looked at or always, only where the game's own checks pass; a mob a player named keeps its name.
- **Items by value:** one item property per item quale, named by the quale's ID (and one per label), which a pack's item model overrides read. No item tint.
- **The tooltip, as 0.5.0 left it:** a client now computes an item's `number` formula with its own level, so the bonus shows, and Qualia's modifiers at exactly 0 are skipped from the tooltip, so a merged base line stays green.
- **Scripts:** a read-only `Qualia` in KubeJS startup and client scripts (`read`, `written`, `isStored`, `test`, and `recoloured`, which hands a script a recoloured texture), never throwing. It is how an EntityJS creature's own script gives it a look by value.
- **Invasive code:** three client-only mixins in one package (the tint and the texture swap on the living-mob renderer; the glow; the outline's colour), each failing back to the game's own drawing. `config/qualia-client.toml` has a switch per mechanism, read without a restart, and `mixins = false` stops the mixins being applied at all. The build's rule on client classes now covers mixins. A dedicated server loads none of it.
- **`/qualia look list|refused|status|at`,** a client command: the files, the switches, the recoloured textures held, and for the mob under the crosshair what holds and how it was drawn.
- **What it does not reach.** Layers keep their own colours (a sheep's wool, armour, a slime's shell). GeckoLib mobs with no script get the glow, particles and names only (a compatibility mod's work, the author's call). Under a shader pack a multiply may look different, and a recoloured mob is drawn flat by a pack with normal and specular maps.
- **Tested** by 214 plain Java tests, the build's 19 rule breaches all caught, and a bare and a full headless server load. Measured: a first `colourise` of the cow's texture takes 0.84 ms, and the largest mob texture in the pack's mods (512 by 512) 1.15 ms, 5.42 ms for a `hue_shift`. Not checked by anything: the release of recoloured textures at a resource reload.

**0.6.1** (merged 2026-12-03, `9a6f06ea`) is 0.6.0 with the launch crash's fix and three things from the play stop: the test's tint is an overt magenta, `/qualia look status` gives one fact per line, and `look.md` says what NeoForge does with a config file caught half-saved (it backs it up, rewrites the defaults, and the edit is lost: finish the edit, then save once). The suite's rule for versions, taken here: a fix to an installed release with no change to a file format is a patch version.

**The wash, diagnosed from the code** (the building session, 2026-12-03; the first two causes inferred from the render code, not measured). The wash is a second, see-through copy of the mob drawn over the same surface. On a vanilla mob the body goes through Sodium's fast path and the wash through the game's own, and the two compute depths that differ in the last bits, so the film z-fights. Beside an overlay it is one more pass on the same surface and can never give stripes over a tinted body. And it is half strength by design, so the bison and kangaroo the author saw "lose their tint" were tinted about half as much as the true tint gives. Replacing it with a multiplied copy of the texture through the recolour cache would remove the wash, `tint = "wash"` and probably `by: vertex`, at about a day's work and as 0.7.0, since the file format changes; a few edge cases would get no tint where they now get a weak wash. **The author chose the replacement on 2026-12-03: "Replacing wash sounds correct. Run with that."** **[author]** It is sketched first, then built as 0.7.0; not built yet.

**The first launch crashed, and why** (the author's launch of 2026-12-03, 11:30; fixed and merged the same day, `74743fc4`). The client config's `tint` setting listed its allowed values with Java's `List.of`, which throws when asked whether it contains null; on a first launch there is no file, NeoForge builds the defaults by asking each setting about a missing value, and the throw left `qualia-client.toml` unloaded. NeoForge recorded it without printing it ("Failed to wait for future Config loading, 1 errors found"), loaded no client config after it, and Photon crashed reading its own, so the crash report named Photon. Nothing caught it because a headless server registers no client config. Fixed with a null-safe list, a plain Java test that loads every config of the mod as a first launch does, and a guard on each client listener so a fault of Qualia's cannot leave mod loading broken. **The rule for every suite mod:** a config validator never gets `List.of` or `Set.of`, and every config gets a first-load test.

**The play stop, H11:** `/testworld watch start H11` in a single-player test world. Sixteen mobs under labels: cows for the tint, the overlay, the two glows and the three tint modes side by side; an Alex's Mobs bison, kangaroo and tiger; a GeckoLib mob; two EntityJS creatures. Then ten steps: by day, at night and with a shader pack; `/qualia look status` and `at`; the switches in the config file; the items' tooltips; and milk, `/kill` and a respawn at full health, which is 0.5.0's step. The full table and steps are in `suite/qualia/docs/testing.md`.

Test files to take out before a release, beyond 0.5.0's: `suite/qualia/docs/testing.md`, "And 0.6.0's", lists them (the `h11_` quales, effect and look files, an override copy of the iron ingot's model, three placeholder textures and their script, H11's scripts).

# As built in 0.7.0 (B-102, 2026-12-03): the wash replaced

Qualia 0.7.0 replaces the colour wash with a multiplied copy of the mob's texture, at the author's call after the play stop: "Replacing wash sounds correct. Run with that." **[author, 2026-12-03]** Taken from the building session's report and the mod's pages (`look.md`; design record `api-sketch-0.7.md`). Merged as `34dba766`. **The author looked at H11 again on 0.7.0 the same day:** "Everything looks correct; regarding setting recolour to false, cows 11 and 12 reverted to standard tint. I presume that is expected behaviour. Complementary shaders' auto-generated normals and coated textures appear to work just fine with every entity, as-is." **[author, 2026-12-03]** The reverting cows are as designed (the stand-in of `colourise` and `hue_shift` is a multiply by the entry's colour). The shader pack's generated normals work on recoloured mobs, so the flat-drawing loss named below is not seen with that pack; it would need a resource pack that ships its own normal and specular maps, which is untried. The launch log's only line of Qualia's is NeoForge correcting the old `tint` value, as expected.

- **What a pack maker writes:** a `multiply` tint takes a colour and nothing else. The `by` key is gone, and a look file that still has it is refused with a hint.
- **The route, chosen by Qualia:** the texture first. Where the mob's texture can be read, the body is drawn once with a copy already multiplied by the colour, through 0.6.0's recolour cache. Only where no copy was made in that draw does Qualia multiply the colour the game passes to the model. A mob is never tinted twice. The cheap route cannot come first, because Qualia cannot tell when a model ignores the colour it is passed.
- **Same colours either way:** the copy uses the same arithmetic as the colour route, checked over every pair of channel values; the two match at full light and differ by at most one step per channel in shade.
- **Beside the other modes:** a `multiply` beside a winning `colourise` or `hue_shift` is made into the same copy in one pass.
- **Gained:** the Alex's Mobs models that ignore the passed colour, and the tiger, get the true tint; no z-fighting; an overlay reads as stripes over a tinted body.
- **Removed:** the wash, the per-vertex route with its consumer and Sodium's slow-path warning, and the `tint` setting's three values. `tint` in the client config is now `true` or `false`; NeoForge corrects an older file itself at first load and keeps a backup.
- **Lost, as accepted with the choice:** a mob whose renderer makes neither of Qualia's two calls gets no tint where it had a weak wash (the tiger while stealthed; perhaps two more Alex's Mobs mobs, unread). A model that ignores the colour gets no tint whenever its texture cannot be recoloured: an unreadable texture, `recolour = false`, or the frame or three before its copy exists when many new mobs come into sight at once.
- **New since the author chose, and put to the author:** under a shader pack with normal and specular maps, every `multiply`-tinted mob is now drawn flat, as `colourise` and `hue_shift` already were. **[proposal: accepted by the plan's session, for the author to overrule]** So is the mob drawn plain for its first frames.
- **Measured:** one multiply of the cow's texture takes about 1 ms cold and 0.01 ms warm; of the largest mob texture in the pack's mods (512 by 512), under a millisecond warm.
- **Tested** by 219 plain Java tests (two fewer than 0.6.1: the removed consumer's), twelve deliberate breaches all caught, a bare and a full headless server load, and the first-load test, which also shows 0.6's `tint` strings corrected.
- **The play stop H11, changed:** the bison is magenta with untinted stripes over it; the kangaroo and the tiger are magenta by their textures; the wash step is gone; with `recolour = false` the cows and the bison stay tinted and the kangaroo and tiger go plain.

# As built in 0.8.0 (segment 9, B-108, 2026-12-03): qualia in recipes

Qualia 0.8.0 lets a recipe require a grade and lets a recipe viewer say so. Taken from the building session's report and the mod's pages (`docs/recipes.md` for pack makers; design record `api-sketch-0.8.md`, whose section 15 lists where the build left the sketch; research in `reference/research/2026-12-03-phase1-qualia-in-recipes.md`). Merged as `5448d2d4`. The author cut the research's menu and answered its eight questions on 2026-12-03 (the gameplan, segment 9's row). **The author ran its play stop on 2026-12-03** (H12, below): the game launches with it, and the first client launch found no crash. Right, by the author's eye: the ingredient slots' lines ("90 or more", "89 or less"), the info page ("shows everything as expected"), the `recipe_viewer` switch, and the mark's glyph, which draws as a diamond. Confirmed as the stated limit: EMI's fill button moves plain ingots into both recipes' grids, which then craft the plain block. **Faulty, and back with the building session:** the mark shows only on the recipe that keeps a value, so a recipe that only demands gets none; on the smithing layout the mark sits on a slot and cannot be hovered; the Create mixing recipe with a graded fluid is not shown in EMI at all; and the test machine's screen is unusable. The client's log also shows the recipe index could not read 7,506 of 17,436 recipes (43%, across most mods), in 74 ms; the cause is being found. Not reported, so unseen: the marker's leak through creative mode. **[author]**

- **Two ingredient types,** which a recipe in any recipe type may use: `qualia:quale` for items and `qualia:fluid_quale` for fluids. Each names the items or fluids it takes (IDs and `#tags`) and a `require` list; a stack matches when it is one of them and passes every requirement. A requirement is written as `qualia:quale_is` writes a test. The test reads only the stack and the definitions, so a server and a client always agree.
- **A recipe may demand a grade anywhere** (the author: "A recipe may demand a grade anywhere"). The settled call that a designed recipe runs only in the pack's own places is about results: a furnace or a Create press that requires a graded input still gives a plain result unless a carry rule keeps a value.
- **Where it works,** read from each mod's code and tested headless: vanilla shaped and shapeless crafting, smelting and its kin, smithing and stonecutting; KubeJS's recipes; Create's pressing, milling, crushing, cutting, deploying, filling, mixing, compacting, mechanical crafting and the rest of its single-input types; Multiblocked2's item and fluid inputs. Limits: Create's sequenced assembly tests only its first step, and its conversion is unread.
- **The opposite tests,** so that an ordinary twin never wins the first match: `stored` (whether a stack carries any value for the quale; the ingredient only) and `lacks` (on labels, one label; also in `qualia:quale_is` and effect files). A graded recipe asks for purity 90 or more and its twin for 89 or less, and no stack matches both at any station. `stored` is now a reserved test name.
- **What a pack maker must know:** a grid of mixed grades matches neither recipe of such a pair, so a third recipe is written if mixed grids should work; a pack removes vanilla's own recipe beside a graded pair, or it can still win; and a station that keeps a stack it cannot use still takes it in (Create's crushing wheels delete it).
- **The demand marker.** The example stacks a recipe viewer shows carry a second Qualia component, `qualia:demand`, holding the recipe's tests. It travels in packets and is never saved. The item tooltip reads it and says "Purity: 90 or more", through the one formatter. A stack taken from the viewer in creative mode keeps that line and will not stack with plain ones until the world is next loaded; in every rule it is a plain item.
- **In EMI** (an optional, client-side dependency; EMI only, by the author's call): a small mark in the corner of each recipe that demands or keeps a value, whose tooltip lists "Needs" and "Keeps"; and an info page per graded item with each quale's name, description, shape, bands and the recipes that keep it. It finds a recipe's demands by encoding the recipe through its own codec, so it names no other mod and reaches Create's recipes too. It shows only with EMI's `show-recipe-decorators` setting on, which this pack ships on. A switch, `recipe_viewer`, turns it off.
- **Carry rules reach clients** on a third sync channel, `qualia:carry_files`, to be described, never run. A rule aimed at a machine or a process, not a recipe, has no recipe to show it on and gets no "Keeps" line.
- **Stated limits:** vanilla's recipe book, and probably EMI's fill button, place items by kind, so they move plain ingots into a graded recipe's grid; nothing wrong is crafted, since the server's test decides. Fluids show no line on their slot and get no info page; the mark says what a fluid must be.
- **A quale's file may carry a `description`,** shown on its info page.
- **Scripts:** `Qualia.ingredient`, `Qualia.fluidIngredient` and `Qualia.sizedFluid`; the last two are the only way to write a fluid ingredient from KubeJS. **Commands:** `/qualia ingredient check` and `/qualia carry channel`.
- **Compatibility:** the network version is 4, so a 0.7.0 client cannot join a 0.8.0 server. A recipe using these ingredients does not parse without Qualia.
- **Tested** by 233 plain Java tests, a first-load test of the EMI plugin and of the client config, and the test world's H12 on a headless server (26 rows, every recipe type named above). The full server run has one known, accepted failure: a check that every recipe ID a script writes out exists, which H12's 15 gated test recipes fail by design and which does not read the tool's exception list; the fix is in the tool, queued as reserve R-052.

**0.8.1** (merged 2026-12-03, `1df0e5f3`) answers the play stop. Three of its faults had one cause: on a client every recipe arrives over the network, and a shaped recipe that did so has lost its written pattern, so the game refuses to write it back out; the EMI plugin found demands by writing each recipe out, and so missed every shaped recipe of every mod (the 43%). The building session proved it by matching the failures per mod against the shaped recipes in the pack visualizer's export of the same launch. The index now asks each recipe for its item ingredients directly, for every recipe type, and writes a recipe out only to find fluid ingredients; no recipe type that holds fluids is known to fail. The mark now takes the first spot clear of every slot (it reads one of EMI's internal lists to learn where slots are, since EMI's public interface has nothing for it; if that list is ever unavailable it says so in the log and in `/qualia look recipe`, and draws at the old spot). The test machine is worked by clicks, since a Multiblocked2 machine with no screen layout shows only the player's inventory. `/qualia look recipe <id>` says where a recipe is: on the client, in the index, and under which name in EMI. **Not explained:** the Create mixing recipe the author could not find; it reached the client and was indexed, and EMI lists recipes it borrows from JEI under a rewritten ID (`jei:/faetouched/h12_mix`), so it may have been there. Tested by 239 plain tests and H12's 30 headless rows, four of them on recipes passed through the network as a client receives them; a control with the fix switched off fails three of those and finds 15 recipes, the play stop's own count. That test cannot be a plain Java one, since a recipe's network form needs the mod loader. **The author's second look, on 0.8.1 (2026-12-03):** "The block of iron recipes work correctly"; "The smithing recipe is correctly positioned and displays the "Needs" info on hover"; and "The coal+water=charcoal mixing and spout filling recipes appear correctly. They have the requirement symbol displaying right." **[author]** So the three mark faults are fixed, and the mixing recipe was in EMI all along, hard to find under the name EMI gives a recipe it borrows from JEI. The author noticed two things that are as designed: a result slot shows no line for what the recipe keeps, and a fluid's slot shows no line for what it demands; the mark says both. Both are recorded as wishes beside the slot tooltip the author placed with a compatibility mod. **The play stop was finished on 2026-12-04,** after the test was changed to hand the author a machine with a chest of what it needs: "Everything works as expected for the machine." **[author]** And the marker's leak cannot happen through EMI as installed: "Clicking ingredients in the recipe grid does not give a stack of that item. That only operates in the sidebar." **[author]** So an example stack never leaves the viewer here; what the docs say of a stack "taken from the viewer" describes a route that does not exist in this pack (another viewer, or a mod that makes a recipe's example stacks real, is untried), and their wording is corrected at the review round. Segment 9 is finished.

**The play stop, H12,** for which the author allowed the suite's test gate in their own instance for one launch ("Yeah switch it it on for the play stop"; the gate stays off otherwise): in a throwaway test world, an ingredient slot reading "90 or more" and its twin "89 or less"; the mark on a crafting recipe ("Needs" and "Keeps") and on a Create mixing recipe; a fluid's demand; the iron ingot's info page; the marker gone after leaving and rejoining; the recipe book's limit and what EMI's fill button does; the switch; and the log's line for how long the recipe index took. The full script is in the session's report and `suite/qualia/docs/testing.md`.

**Later, by the author's calls:** a Heddle condition in a recipe ("only at night") as a Multiblocked2 recipe condition, the one safe home the research found for it; the demand in a slot's own tooltip for fluids, as a compatibility mod's feature; a JEI plugin, left until another pack needs it.

# As built in 0.8.2 and 0.9.0 (the review round's fixes, B-114, 2026-12-04)

The same round as [Heddle's](/apis/suite-heddle.md) "As built in 0.5.1 and 0.6.0", which says how it was run and checked. The sketch is `suite/qualia/docs/api-sketch-0.9.md`. Installed 2026-12-04 with Heddle 0.6.0.

- **0.8.2, no signature changes:**
  - **Saved forms:** `qualia:effects` and `qualia:health` are saved as `{format: 1, ...}`; the old bare form is still read.
  - **A stored value:** "stored" means the landed value differs from the default, so a stack holding an explicit default entry shows no line and fails `stored: true`; a write to an empty stack is refused.
  - **Recipes:** a demand on a quale that does not sit on the ingredient's carrier fails and logs once; a quale written with no namespace, or in `minecraft:` or `qualia:`, is refused at load; a Heddle `qualia:quale` quantity inside a recipe is no longer taken for an ingredient.
  - **Effects:** a quale's infinite effect hidden under a stronger timed potion is looked at again when the potion ends; an entity with nothing of Qualia's is not reconciled on joining when no effect file covers its type.
  - **The viewer:** EMI info pages mark the recipe's own result for a carry rule written with `"*"`, a slot or a tag; a shape's summary counts in `long`.
  - **Leaving a world** drops the client's definitions, effect files, carry rules and the viewer's hook.
- **The merger (0.9.0), the author's call A1:** it rounds once over every portion (levels 1, 2 and 3 give 2 in any order) and reads the definitions of the context's side. For a `weighted` quale of Qualia's own shapes it keeps the holder's exact figure as a remainder, `{format: 1, qualia: {"<id>": {total, over, shown}}}`: `total` is the sum of value times amount, taken over the amount `over`. A tank of 1,000 mB at 70 fed 200 pours of 10 mB at 90 stores 83 with it, 70 without. A remainder that cannot be used (another `shown`, another format, a malformed tag) is ignored, never an error. **A part never stores more than its holder showed:** a portion's scaled figure is held within what its `shown` allows. **Its precision:** under transfers of a millibucket or so the carried figure can sit up to half a stored unit from the true mean, on the low side after a small part is poured back; the stored value stays within one unit and never above what went in. Both reviewers judged this to keep the call; a finer figure is a question for Effluvia's port (a tag with a scale would read this form as scale 1). No holder exists yet, so nothing in a game keeps a remainder.
- **`gas` (0.9.0), the author's call A3:** the merger reads the context's kind and treats `GAS` as `FLUID` until Effluvia sets the mark.
- **Reserved names (0.9.0):** `Shape.reserved(name)` is Heddle's reserved names and Qualia's own (`quale`, `carrier`, `mode`, `value`, `score`, `outputs`, `stored`, `subject`); a shape may not name a test or write mode with one, and a recipe requirement refuses one as a test.
- **A shape lists its values (0.9.0):** `Shape.namedValues()` and `Shape.summary(quale)`, default methods. A label's item property is named from the written label, as before; a mod's own shape that offers `has` now gets per-value item properties too. A levels shape with more than eight steps lists every step.
- **On a client (0.9.0), the author's call A2:** `qualia:quale` and `qualia:quale_is` declare that they answer on a client. An item file's `number` is computed for a tooltip only when its rule answers there; otherwise the tooltip shows no bonus for that entry (the server still applies it) and the client logs once per file. `/qualia effect check` and `list` say which. A known limit: the server asks such a formula with the overworld and a client with the player's own level.
- **`breed` and `spawned` (0.9.0)** take a `RuleContext` and leave it unchanged; the builder forms are gone; a context of another level is refused. What a script writes is unchanged.
- **`QualiaApi.install` checks its caller (0.9.0);** `Services`, `install` and `Quale`'s constructors are marked internal.
- **The network version is 5 (0.9.0):** a 0.8 client cannot join a 0.9 server. Qualia asks for Heddle `[0.6,)`.
- **Checked by:** 293 plain tests; the test world's module H, 175 rows; both bare servers.
- **Not done as the ledger asked:** a wider first-load test of the EMI plugin and one Heddle mutant need real item stacks, which a plain test cannot make; "stacks with a plain one" became a sentence in a page.
- **Left for later by the round** (the ledger's last section): the join guard stops helping once any effect file names an attribute; tag copies per merge on a path Effluvia will run every tick; a looser-than-needed bound in the 64-cell test.
- **Seen by no automated run:** every tooltip, info page, model override and logout above. The play stop for them is H13 (B-114; written by a Gemini write run, loaded and run headless by the branch's session, merged as `44d3c203` on 2026-12-04; rows, steps and what the session reads from the log afterwards are in `suite/qualia/docs/testing.md`, "For the eye: H13"). **Run by the author on 2026-12-05 [author]:** "Everything seems to work, with the sole exception of the attack damage line color still being green for the wooden and netherite swords. Their damage values are correct. I tested the regen effect with the h11_life quale and it behaves as expected." So the tooltips of server-only formulas, the real bonuses, `/qualia effect list`, the gold ingot's model by label, the EMI pages, leaving and coming back, the looks on 0.9.0 and the potion step are seen. `latest.log` agrees: one server-only line per file for each time the files reached the client (a join, two rejoins and a `/reload`), written from EMI's index thread and never per hover; four sync rounds of four channels; three mixins applied; no warning naming `h13` or an item property; `/attribute` read 9, 10, 12, 13, 9 and 9. **The one difference, explained:** the Attack Damage line of the two rows whose formula a client can answer was green, where the page expects gold, and showed the right figure (9 on the wooden sword, the author's screenshot). Not Qualia's doing: AttributeSetter 2.3 redraws the attribute lines of every item tooltip (`AttributeSetterClient.mergeTooltips`, on `ItemTooltipEvent`): for the main hand it adds every modifier on attack damage and attack speed to the player's base value and writes one line, always green. It means to stand down when Apothic Attributes is installed, but looks for that mod under its 1.20 ID, `attributeslib`; here the ID is `apothic_attributes`, so it runs, and NeoForge's merged gold line never reaches the screen ([AttributeSetter](/archive/mods-legacy/attributesetter.md)). The client holds the bonus, as the 9 shows. That a real bonus turns the line gold is true of NeoForge with merged tooltips and no such mod; in this pack it was green until AttributeSetter stood down. The author chose the fix (B-116: [Faetouched Fixes](/mods/faetouched_fixes.md) 1.4.0, `attributesetter_apothic_id`), and with it installed: "The line is now gold." [author, 2026-12-05]. **H13 is passed,** and with it everything a client shows of 0.9.0 that the play stop covers. It has no row for a carry rule written with a slot: no recipe in the test world names an output slot, so that form's page is covered by the first-load test only.

# Open questions

- **Two calls from the review round [author, 2026-12-04], built as far as 0.9.0 can ("As built in 0.8.2 and 0.9.0")** (the ledger, `reference/research/2026-12-04-phase1-review-ledger.md`, questions A1 and A3):
  - **A repeated blend: "The holder keeps the remainder."** Found by the round: `weighted` rounds down at every merge and remembers nothing, so 200 pours of 10 mB at 90 into 1,000 mB at 70 stay at 70, and a cloud of mean 70 evens out to 50. The author's call: whatever holds a blend (a vessel, a tank, a gas cell) keeps the exact running figure inside itself, and a stack taken out carries the rounded one. So a stack still shows what it stores, a merge still has no random source, and every holder a suite mod makes must carry that remainder. Heddle's `Merger` is opened for it in the round's fixes (more than two portions, a context); the behaviour itself is built with the first holder.
  - **`gas` as a carrier: "Keep it with the mark."** Found by the round: gas reaches Qualia as a fluid stack and is classed as `fluid` by its Java type, so a quale that lists only `gas` could never be read or written. The author's call: `gas` stays in the file format and means a fluid stack that the asker marks as gas in the context; Qualia believes the mark. The mark is built with Effluvia's port (phase 3a); until then a gas-only quale still reads as its default.
- **A2, rules on a client, is answered in [Heddle's contract](/apis/suite-heddle.md), "Open questions" [author, 2026-12-04]:** a type is server-only unless it declares otherwise, and Heddle supplies a service that asks the server. For Qualia it means the item tooltip's bonus is computed on a client only from types that have declared it, and is asked from the server otherwise; not yet built.
- **Still with the author from the round:** the ledger's A4 to A9.

- **Segment 8b's sketch (Qualia 0.6.0, the look half), agreed by the plan's session on 2026-12-03 while the author was away** (`suite/qualia/docs/api-sketch-0.6.md`; since built, "As built in 0.6.0" above). Answered by the author on 2026-12-03: (1) the play stop's two striped overlay test textures, neither kind of placeholder the rules name (a recoloured template, or flat fills painted in Blockbench), may be drawn by a script: "Yes, script them." **[author]** The call is for these two test textures; the rule in `AGENTS.md` is not reworded. **Asked for by the author the same day:** a tint should offer three modes, "standard tint, colorize, hue shift" ("ideally, I'd like to be able to pick from any of the three options") **[author]**. The sketch's tint is the first only: it multiplies the texture by a colour, and a multiply cannot desaturate or turn a hue. The multiply was already built when the request reached the building session, and stays as the first mode. The other two are sketched in the sketch's section 18 and agreed by the plan's session the same day: a tint entry takes `mode` (`multiply`, `colourise` or `hue_shift`), and the two new modes recolour a copy of the mob's texture on the client and draw the mob with it, with no shader, so they also reach models that ignore the colour they are passed; a texture with no file behind it (a player's downloaded skin) gets the multiply instead, and layers (wool, armour) keep their own colours. Built in 0.6.0; whether `colourise` is what the author meant by colourising is for the author's eye at the play stop. **Answered by the author on 2026-12-12:** the mods' files accept American spellings (`color`, `colorize`) beside the British ones; not yet built, the files spell `colour` and `colourise` today. Taken by the session, for the author to overrule: (2) an item's look by value is a model chosen by the quale, with no tint, though the cut said "model or tint" (a tint needs a third mixin, and shows only on a model written for it); (3) when a look file's glow names a colour it wins over the team colour of the server's glow; (4) the build's rule on client classes grows to hold mixins inside the client package, which is the fence the author asked for. For the author's eye at the play stop: whether the colour wash is good enough to keep as the tint's fallback. **[proposal]**
- **Three points of 0.5.0 the plan's session settled while the author was away** (2026-12-02), which the author may overrule: a `number` entry's bonus is missing from an item's tooltip until 0.6.0; the test cow gets only a shimmer and a glow in 0.5.0; and a player's respawn at full health is a step in 8b's play stop, not a test of 8a's own. **[proposal]**
- **How do other mods draw qualia lines without naming Qualia?** Proposed by segment 4, to settle before phase 2b: Heddle gains a describer per data component type, on the pattern of its mergers, and Qualia registers its formatter there ([Heddle's contract](/apis/suite-heddle.md), open questions). The formatter is built so that this changes no caller.
- **Recipe viewer text for a carry rule** ("purity: carried from the ore"): answered, built in 0.8.0 for carry rules whose target is a recipe ("As built in 0.8.0", above); not yet seen in a game.
- **How does another mod reach a quale's combine?** Effluvia's table, its collectors and Hand and Hearth's vessels must blend values, and no suite mod may depend on Qualia. The registrations above (a number, a condition, outcomes) do not cover it. Candidates: a fourth thing Qualia registers into Heddle ("merge these two carriers' data, weighted by these amounts"), or Heddle's medium and vessel services calling a merge hook that Qualia fills. To settle in Heddle's contract, before the port is designed. Proposed there since: mergers, and a "made" notice for carry rules ([Heddle, the contract on paper](/apis/suite-heddle.md), "Two things the registries do not cover").
- **May a shape have no order** (an origin, a maker's mark)? Fable: yes, marked unordered, refused on fluids and gases and in any "at least" test. Segment 3 (B-097) takes: the shape interface says whether a shape is ordered, and none of the first three shapes is unordered, so a label-like shape can be added later without changing the interface. Answered by the author on 2026-12-02: yes, and built now, as the `labels` shape ("A fourth shape: labels", above), with combine rules of its own, so it is allowed on fluids.
- **Even thresholds for `levels`, or always written out?** Answered by the author on 2026-12-02: even by default.
- **Should a combine be able to ignore a side below some share of the total?** Answered by the author on 2026-12-02: yes, built now ("A minimum share on a combine rule", above). Still open for Effluvia's port: whether judging the share at each merge is enough where gas clouds meet cell by cell.
- **Does one label get a colour or a band of its own?** Bands are refused on an unordered shape. Put to the author on 2026-12-02 with the display's segment (B-098); the answer made a quale's own `colour` optional, and the author then answered the rest: no. "every quale gets the option for it's own color for it's name, be it a "label" type, or a percentage, or a tier, for differentiation. This color does not apply to the coloring of the values, those are always colored separately (good/average/bad)." **[author, 2026-12-02]** So the colour is per quale and colours its name only; a label inside a labels quale gets none.
- **Does a graded thing's tooltip say where qualia are lost?** Both reviewers agreed one line. Segment 4 proposes "Kept only by the pack's own recipes", shown only with advanced tooltips. Answered by the author on 2026-12-02: "We can implement the tooltip as f3+h only." **[author]**
- **Left to the plan's session by the author** (2026-12-02: "For you to decide", to each of three questions): what a quale's file looks like for each shape, bands included; what happens to a stored value whose quale is no longer declared or whose shape changed; and which carrier a rule reads when its context holds both an item and a fluid. Taken, as segment 3's sketch has them (`suite/qualia/docs/api-sketch.md` on `task/B-097`): the file as sketched there; an undeclared quale's values stay on the stack untouched and are read by nothing, and a changed shape's values are read clamped onto the new bounds; a rule may name its `carrier`, a quantity or a condition otherwise reads the kind the quale lists if it lists one and the item before the fluid if both, and an outcome writes the outputs of every kind the quale lists. This page takes them in full when the segment is merged. **[proposal]**
- **Does Multiblocked2 let a script write a value on one run's output?** Answered 2026-12-01 by the spike's B2: yes, for an item and a fluid, by stamping the outputs in the machine's script after the run; they leave the recipe plain. Run on a headless dedicated server and in single-player in the author's instance. ([The spike plan](/archive/proposals/systems-suite-spike.md), "Tier B's results".)
- **Can a KubeJS callback change a crafting-grid result per craft?** Answered 2026-12-01 by the spike's B1: yes, with `event.success(stack)` in `ServerEvents.modifyRecipeResult`, by the recipe's own call and in a Create mechanical crafter. Same run.
- **Which gas, in which planned process, has a quale that something reads?** Wanted before Effluvia's port is designed.

[^plan]: The gameplan: "Qualia", "The third review" and the author's answers of 2026-11-30.
[^fable5]: Fable's third round, sections 2 ("Free shapes with no rounding", "The registries against shapes", "Fluids", "Gases"), 5 and 7.
[^gemini5]: Gemini's third round, sections 2 ("The registries against shapes", "Free shapes with no rounding") and 5.
