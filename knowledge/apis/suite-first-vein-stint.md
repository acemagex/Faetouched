---
type: Scripting API
title: The first vein stint, written as data
description: Deprecated 2026-12-10 (B-133), overtaken by the tiered vein in Stint's contract. Phase 0 paper test of the Qualia and Stint contracts against the one stint already agreed, an ore vein mined on a steady beat, with the two qualia the author chose for ore (Richness, a percentage, and Cut, levels). The data as it would be written, and ten things the exercise found that the contracts did not say, three of them questions the author has since answered; and the same data rewritten for phase 2b (B-132, 2026-12-10) against what Heddle, Qualia and Knack built, with the target as a file of its own. Nothing is built. A statement marked [author] quotes the author, one marked [plan] is in the gameplan, and anything unmarked is the session's proposal.
tags: [stint, qualia, mining, ore, architecture]
status: deprecated
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-11T04:43:33Z }
sources:
  - id: plan
    resource: /proposals/systems-suite-gameplan.md
    title: The systems suite, the gameplan (sections "Where it stands", "Qualia", "Ore and the builder", "Stints are resumable" and "What professions as data means")
  - id: qualia
    resource: /apis/suite-qualia.md
    title: Qualia, the contract on paper
  - id: stint
    resource: /apis/suite-stint.md
    title: Stint, the contract on paper
---

# The first vein stint, written as data

**Deprecated, 2026-12-10 (B-133).** The author's answers of 2026-12-10 overtook this page: the vein is tiered, with a sequence per ore that arranges Java mechanics ("the goal is flexibility, so we can have specific processes for specific ores"), spikes drawn from the inventory, any one of the pack's ores for testing in place of copper, enchantments with no effect on a vein, and the market and its smelter out of phase 2b. Its successor is [Stint's contract](/apis/suite-stint.md), "The kit tested on paper", "The tiered vein", which carries forward what still holds here: the target as a file of its own, the yield's two outcomes (Cut from the score, Richness from the vein), the built names of Heddle's numbers and Qualia's outcomes, and the rule that a vein is marked only when its fill ends by itself. The page is kept as the record of phase 0's paper test and B-132's rewrite; nothing below is current.

Part of phase 0 of [the gameplan](/proposals/systems-suite-gameplan.md) (backlog B-086).[^plan] The gameplan first asked for the Prospector's whole script on paper in phase 0, and the author has since narrowed that to the first vein stint. **[plan]** This page is that piece: the one vein stint that is already agreed, written out in the formats of [the Qualia contract](/apis/suite-qualia.md) and [the Stint contract](/apis/suite-stint.md), to see where those formats fall short.

**Approved by the author on 2026-12-01:** the rest of the Prospector's script is written just before phase 2b, the phase that builds Stint. The session had proposed it as a narrowing of the gameplan, and the author answered: "The narrowing of the gameplan looks fine". **[author]**

**Marks.** **[author]**: the author's own words, in quotation marks, as the gameplan records them. **[plan]**: stated in the gameplan, which names who reached it. A mark covers the sentence it follows. **A sentence with no mark is the session's proposal,** and so is every line of the data below: it is a sketch to test the formats, not a decision.

# What is already fixed

- Ore's first two qualia. The author: "Let's run with Cut and Richness; richness as a percentage, cut as levels". **[author]**
- What Richness measures. The author: "Richness means "richer than ordinary"". **[author]**
- Cut's steps. The author: "Rough, fair, and clean are good steps for Cut". **[author]**
- Where a vein's Richness comes from. The author: "vein richness for now is just chance, random whole value from 0-100%". **[author]**
- The first vein stint is one steady beat; in the world, reusing the timed cue Tempo striking already draws on a block face, with a small progress ring on the HUD; placed props later. **[plan]**
- It lasts six to twelve seconds for an ordinary vein, growing with its size to a ceiling near thirty, as a number in data. **[plan]**
- It has one or more open stages (find the seam, set up) and one time-gated stage (the beat). **[plan]**
- Leaving during the beat fails the beats not played, and what that costs is in the stint's data. **[plan]**
- Both floors hold: loose surface deposits stay normally mineable, and a stint can always be finished with no skill for the full count at the lowest level. **[plan]**

The second, third and fourth items answer findings 1 to 3 below, which this page first put to the author as questions. That Cut is how little waste rock came out with the ore, and that it comes from the stint while Richness comes from the vein, was the session's description in the list the author chose from.

# The data

Every type name below (`qualia:percentage`, `stint:beat`, `heddle:clamp` and the rest) is made up for the sketch: the mods that would register them do not exist yet. `<pack>` stands for the pack's own namespace.

## The two qualia

```json
{
  "format": 1,
  "shape": { "type": "qualia:percentage" },
  "default": 0,
  "carriers": ["item"]
}
```

Richness. A default of 0 means ordinary ore, by the author's answer to finding 1.

```json
{
  "format": 1,
  "shape": { "type": "qualia:levels", "steps": ["rough", "fair", "clean"] },
  "default": "rough",
  "carriers": ["item"]
}
```

Cut. The three steps are the author's, by the answer to finding 2; that rough is the default is the session's reading, as the lowest.

Neither names a combine rule, since both sit on items only.

## The kind of target

An ore vein: the blocks reached by a flood fill through one block tag, starting from the block the player touched. It offers two numbers to a sequence: its `size` (how many blocks) and its `richness`, which for now is a whole number from 0 to 100 picked by chance, by the author's answer to finding 3. The session's addition: the pick is fixed when the vein's record is first written, so the same vein never gives two values.

## The sequence

```json
{
  "format": 1,
  "target": "<pack>:ore_vein",
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    {
      "id": "strike",
      "type": "stint:beat",
      "timed": true,
      "beats": { "type": "heddle:clamp", "min": 6, "max": 24,
                 "of": { "type": "heddle:product", "of": [ { "type": "stint:target_number", "name": "size" }, 0.75 ] } },
      "on_fail": "count_as_missed"
    }
  ],
  "yield": {
    "count": "all",
    "then": [
      { "score": { "strike": 1 },
        "run": { "type": "qualia:set_from_score", "quale": "<pack>:cut" } },
      { "run": { "type": "qualia:set", "quale": "<pack>:richness",
                 "value": { "type": "stint:target_number", "name": "richness" } } }
    ]
  }
}
```

The yield names no quale itself. It runs outcomes, which are Heddle's and which Qualia registers, so Stint's data never needs Stint to know about Qualia (finding 10). `score` says which steps' scores, with what weights, make the score an outcome is given.

A step is required unless it says it is optional, as in the Stint contract's own sketch. Read aloud: touching the vein with a tool that may mine it marks it and opens its record. The player may leave at that point. Striking on the beat is timed; a beat not played counts as missed. When the beat ends the whole vein is harvested: every piece carries the Cut that the share of beats hit earned and the Richness the vein had.

# What the exercise found

Ten things the contracts did not say. The first three were questions for the author, who answered all three on 2026-12-01 (the answers are quoted under "What is already fixed").

1. **A default of 0 for Richness needs a meaning. Answered: it means ordinary ore.** A plain piece of ore stores no Richness, so it reads as the default. If Richness were the ore's whole metal content, plain ore would read as holding none. If the default were set to an ordinary value such as 50, a vein poorer than that would give ore worse than plain ore, and passing that ore through any ordinary recipe would raise it back to 50 for nothing. The reading that avoids both: **Richness measures how much richer than ordinary the ore is.** Plain ore is ordinary and shows no Richness line; a good vein's ore shows "Richness 40%", and something of the pack's own turns that into extra metal. Losing the value can then only lower it, which is the reasoning the gameplan gives for a missing value being the lowest level.
2. **How many steps Cut has, and their names. Answered: rough, fair and clean.** Three was the sketch. With a score from the share of beats hit, even thresholds give "fair" from one third and "clean" from two thirds; a top step that only a perfect run earns needs thresholds written in the data.
3. **Where a vein's Richness comes from. Answered: chance for now, a whole value from 0 to 100.** The session had listed depth, biome, the kind of ore, plain chance or a mix, and had suggested few distinct values (tens, not every whole percent), because each distinct value is a separate stack for the player. The author chose every whole percent, for now.
4. **A quale can come from the target, not from a score.** The Stint contract's "From scores to a yield" only knows scores. The yield needs a second source: a number, here one the target offers.
5. **A kind of target must offer named numbers.** The contract lists a size. Richness is a second, and a tree would have its own. So "what a kind of target supplies" gains: named numbers a sequence may read.
6. **The floor's wording.** The Stint contract said a vein's stint can be finished for the full count with every quale at its default. With Richness coming from the vein that is wrong: the unskilled finish gives Cut at its default and Richness as the vein has it. The floor is about what skill sets.
7. **The open stages have no step type.** The plan names "find the seam, set up" and designs neither. The sketch uses one plain step, `mark`: touching the vein with a tool that may mine it. It is where the record is first written and the target's identity fixed, so it is needed even if nothing else is.
8. **A step's settings need numbers, not only constants.** The count of beats grows with the vein's size, so a step's settings must accept Heddle numbers. The same will be true of a window's width or a wedge's count.
9. **What a failed beat does is a named choice.** "Count as missed" is one; "end the stint with what was scored" is another. The Stint contract leaves a failure's consequence to the data; the format needs a short list of named consequences for step types to offer, each checked against the floor when the data loads.

10. **A stint's yield cannot name a quale directly.** The Stint contract's own sketch wrote the yield as a map of qualia, which only Qualia could read, so Stint would have had to know about Qualia. The yield is a list of outcomes, each given a score made from named steps. A reviewer of this page's first version caught it; the sketch above and the Stint contract's sketch are both corrected.

Findings 4, 5, 6 and 10 are amendments to [the Stint contract](/apis/suite-stint.md). Findings 8 and 9 go into the format when it is written for real.

# Rewritten for phase 2b (B-132, 2026-12-10)

The data above was written before any mod existed. Checked against Heddle 0.8.0, Qualia 0.9.0 and Knack 0.2.2 ([Stint's contract](/apis/suite-stint.md), "Checked against what was built"), it changes in five ways; the sketch above is kept as phase 0 wrote it.

1. **The built names.** Qualia's outcomes are `qualia:set_quale_from_score` and `qualia:set_quale_from_number` (the sketch's `qualia:set_from_score` and `qualia:set`), each taking `"carrier": "item"` so the yield's items, not an entity in the context, are written ([Qualia's rules](../../suite/qualia/docs/rules.md)). Heddle's own types have no namespace: `clamp`, `sum`, `random` ([Heddle's rules](../../suite/heddle/docs/rules.md), "Heddle's own types"). A levels quale takes its `thresholds` in its shape ([Qualia's quale files](../../suite/qualia/docs/qualia-files.md)).
2. **The target's numbers** are read through `target_number`, a Heddle quantity proposed as H2 in Stint's contract; the sketch's `stint:target_number` would have kept the reading inside Stint.
3. **The target is a file of its own,** naming its kind, its block tag, its size limit, the numbers it draws once, and its sequence, so the same sequence can serve several ores.
4. **Whether a step is time-gated is the step type's,** not a key in the data: a beat is timed by nature. The sketch's `"timed": true` goes.
5. **The beat's count** follows the proposal in Stint's contract, "The numbers", and its period and window are settings of the step. The sketch's `"count": "all"` goes: on ore every member is harvested, always.

Every ID below in `<pack>:` is the pack's, not yet made; the type names under `stint:` belong to a mod not yet built. Nothing here is a decision: the values are the session's proposals, for the author's choices in Stint's contract.

## The two qualia

Richness, as before (a percentage, default 0, on items). Cut, with the thresholds of choice B3's recommendation:

```json
{
  "format": 1,
  "shape": { "type": "levels", "steps": ["rough", "fair", "clean"], "thresholds": [0, 0.6, 0.9] },
  "carriers": ["item"]
}
```

## The target

`data/<pack>/stint/target/copper_vein.json`:

```json
{
  "format": 1,
  "kind": "stint:ore_vein",
  "blocks": "#<pack>:veins/copper",
  "max_size": 64,
  "numbers": { "richness": { "type": "random", "min": 0, "max": 100, "whole": true } },
  "sequence": "<pack>:vein"
}
```

`numbers` are drawn once, when the vein's record is first written, and stored in it; `size` is the kind's own number and needs no line.

## The sequence

`data/<pack>/stint/sequence/vein.json`:

```json
{
  "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    {
      "id": "strike",
      "type": "stint:beat",
      "period": 10,
      "window": 2,
      "beats": { "type": "clamp", "value": { "type": "sum", "terms": [ { "type": "target_number", "name": "size" }, 4 ] }, "min": 12, "max": 60 },
      "score": "hits",
      "on_fail": "count_as_missed"
    }
  ],
  "yield": [
    { "score": { "strike": 1 },
      "run": { "type": "qualia:set_quale_from_score", "quale": "<pack>:cut", "carrier": "item" } },
    { "run": { "type": "qualia:set_quale_from_number", "quale": "<pack>:richness", "carrier": "item",
               "number": { "type": "target_number", "name": "richness" } } }
  ]
}
```

Read aloud: a right-click with a tool that may mine the vein marks it, draws its Richness and opens its record (an open step; the player may leave). The beat comes every half second, with a window of a tenth of a second either side; a vein of 14 blocks gets 18 beats. A beat not played counts as missed. When the beat ends, every member is harvested with the player's own tool: each piece carries the Cut the share of beats hit earned and the Richness the vein drew.

# What it shows about stacks

One vein gives one stack: every piece has the same Richness and the same Cut. Two veins give two stacks unless both values match. With three steps of Cut and Richness in whole percents (101 values, 0 to 100), which is what the author chose for now, an ore has up to 303 kinds; in tens it would have 33. The gameplan records the author's view of that cost: "storage system problems are for the player to solve". **[author]**

[^plan]: The gameplan: "Where it stands" (ore's first qualia), "Qualia" (the author on stacking), "Ore and the builder" (both floors; the first vein stint to build), "Stints are resumable" (the Prospector's first stint, read this way) and "What professions as data means" (the paper scripts).
