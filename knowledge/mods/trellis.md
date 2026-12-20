---
type: Mod
title: Trellis
description: The pack's own gardening mod; at 0.1.0 its core alone, the garden's rules in plain Java, its six data kinds and the world side's blocks, tool, seeds and pest entities, played through a test host until segment 9b wires it to Stint's live sessions.
tags: [pack-own, systems-suite, garden, stint]
mods: { trellis: "0.2.0", heddle: "0.20.0", stint: "0.13.0" }
integrates: []
testpack: test
status: draft
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T21:24:27Z }
sources:
  - id: src
    resource: ../../suite/trellis/
    title: The mod's source in this repository (the rules in src/main/java/dev/acemagex/trellis/core/rules/, the world side in core/world/)
  - id: readme
    resource: ../../suite/trellis/README.md
    title: Trellis's README
  - id: formats
    resource: ../../suite/trellis/docs/data-formats.md
    title: Trellis's six data kinds, each with a marked example
  - id: sketch
    resource: ../../suite/trellis/docs/api-sketch-0.1.md
    title: The signatures sketch, with the analyst's findings (section 14) and the answered choices F1 and F2 (section 13)
  - id: testing
    resource: ../../suite/trellis/docs/testing.md
    title: Trellis's plain tests, the test host's rows, the rule 8 marks, rows and faults, and what only a real client shows
  - id: contract
    resource: /apis/suite-garden.md
    title: Trellis, the contract (the author's words, the game piece by piece, the cut between 9a and 9b, the author's choices)
  - id: answers
    resource: ../../reference/research/2026-12-12-author-answers.md
    title: The author's answers of 2026-12-12, word for word (the rounds on the garden, questions 57 to 66 among them)
  - id: spec
    resource: ../../reference/research/2026-12-11-garden-stint-author-spec.md
    title: The gardening stint, the author's specification of 2026-12-11, word for word
files: [../../suite/trellis/, ../../tools/trellis-mutants.js, ../../tools/suite.js]
---

# What it does

Trellis is the suite's gardening mod (B-147's contract, B-163's build): a garden stint played on a staked plot of real
blocks, with four seeds, eleven tiers, crossbreeding, pests and weeds.[^contract] It is the first suite mod that
requires [Stint](/mods/stint.md), and it requires [Heddle](/mods/heddle.md) by the suite's rule. **Version 0.1.0 is the
core alone**, built before Stint's live sessions exist, on the author's "middle way" (2026-12-12). Its core names nothing
of Stint: an architecture test reads the compiled classes, and a mutant proves the test bites.[^testing]

- **`core.rules`, plain Java** with no Minecraft, NeoForge, Heddle or Stint name:[^src]
  - the board generator;
  - the begin check: four different seeds, and the tier from the highest of them;
  - every act of the gardening tool, and the tick, in the contract's order: water and wilting, growth, pollination and the defence, weeds, pests and their meals, the tier's round;
  - the checkpoint (DFU codecs) and resuming from it;
  - the staking rule and the damage filter, as pure verdicts.
- **`core.data`:** the readers and load checks for the six data kinds (below).[^formats]
- **`core.world`:**[^src]
  - six tile blocks (soil, rock, grass, weed, plant, obstacle) with a block entity for a plant's species or a weed's type;
  - the gardening tool with its modes, and the seed item;
  - three pest entities (walking, flying, burrowing) moved by vanilla navigation and goals, kept inside the board;
  - the damage filter: only a holder's fist mode harms a pest; `/kill` and the void still remove one;
  - the data loader;
  - the **test host** (`WorldHost`, `/trellis test …`), which plays a board without Stint, under `-Dtrellis.test=true` only.
- **Client:** placeholder renderers (vanilla silverfish and endermite models and textures); the tiles use vanilla textures. No new art.[^readme]

**Not yet:**
- **No player can begin a garden in a real game.** The beginning, the party, the deadline, the end and failing are built in **0.2.0** (B-211, segment 9b: [the contract](/apis/suite-garden.md), "As built in Trellis 0.2.0"), not yet installed; what begins one for a player is still a test command, until the begin screen (segment 10).
- **Client pieces move to segment 10:** the staking outline (0.1.0 tells the corners in chat), sneak and scroll (0.1.0: sneak and use in the air), the radial menu and the seed picker, and the begin screen.[^contract]

# Its data: six kinds

Each kind is a datapack file under `data/<namespace>/trellis/<kind>/`, with a JSON schema in the jar and three refused
fixtures each in the suite's schema check. All are marked `packLater`: the pack's real species and tiers are segment 11.[^formats]

| Kind | What one file holds |
|---|---|
| `species` | Each seed's tier (1 to 11), plot size, difficulty, water, growth, hardiness, fertility, mana and wilt; no `magical` key (F1, below) |
| `pairs` | Crossbreeding: two parents and a child |
| `pest` | Grade, movement (walking, flying, burrowing), speed in blocks a second, health in fist hits, strength, pattern (plain, flee, swarm), model |
| `weed` | Health, fertility, damage |
| `tier` | What the tier introduces, its timer, its rounds, and its pest and weed mixes, intervals and caps |
| `settings` | Charges, prices, harvest steps, `eat_seconds`, the weed cap, the board's shares, the party size |

The jar carries starting data under `trellis_test` (17 species, their pairs, 4 pests, 3 weeds, 11 tiers, settings), loaded only with the test switch.[^readme]

# What the world acts on, watched (the suite's rule 8)

Five data keys act in the world. Each has a server row that watches the behaviour over ticks, and a fault that the
row catches (`node tools/suite.js world-faults --mod trellis`: all five bite).[^testing]

| Key | Its row | Its fault |
|---|---|---|
| `trellis_pest.pattern=swarm` | `pest-swarm-together-240t`: a swarm stays within 4 blocks of its centre | the swarm pattern ignored |
| `trellis_pest.pattern=flee` | `pest-flee-on-board-120t`: a fleeing pest flees and never leaves its board | the clamp to the interior removed |
| `trellis_pest.movement=flying` | `pest-flying-entity-over-board-160t`: a flying entity over the board every tick | a flying type carried by the walking entity |
| `trellis_pest.movement=burrowing` | `pest-burrow-unseen-travelling-600t`: under ground and unseen while it travels, not hittable, under again after a meal | the host shows a burrower instead of hiding it |
| `trellis_pest.speed` | `pest-speed-as-data-80t`: a walking pest's speed within 0.85 to 1.15 of its data | the data speed ignored (modifier fixed at 1) |

Since 0.2.0 `settings.party` and a tier's `timer` are marked too, with behaviours that have no data key; their rows play a garden on Stint (`testing.md`, section 3b). Every other key is read by the plain rules and tested
there; `testing.md` gives each group's reason.[^testing]

**How speed was measured** (B-163, 2026-12-13): a probe pest was sent down a dry, flat 60-block run, and its speed read
each second after 20 ticks of settling, at modifiers 0.5, 1 and 2.[^contract]
- **Walking and burrowing:** 0.675, 2.698 and 10.79 blocks a second, the same every second. Speed is square in the modifier, because vanilla's `Mob.setSpeed` also sets the forward input.
- **Flying:** 0.865 and 1.73 (linear), then 3.11. Vanilla normalises a flier's input past length 1, which caps it at 3.11 blocks a second.
- **The mapping:** Trellis maps the data's blocks a second through that relation. On a board the row reads 1.47 against the data's 1.50.

# The author's calls

- **A mod of its own, requiring Stint** (C11, 2026-12-11): "Yeah, the garden can be a mod of its own, and just use Stint as a dependency to provide functionality."[^contract]
- **The plot stays after the stint, and pests are custom entities** (2026-12-11): "the plot didn't revert automatically after the stint anyways"; "pests bring custom entities is still a better solution, as long as we can keep them being damaged by anything but a fist".[^spec]
- **The core before Stint's live sessions** (2026-12-12): "The middle way for the garden sounds good."[^contract]
- **The eleven tiers and what each introduces** (2026-12-12, G1 to G15), and the placements of the second round (2026-12-12):[^answers]
  - fairy rings with small rocks at tier 2;
  - static obstacles from the start, "as simple decoratives";
  - crossbreeding from tier 1 ("Crossbreeding is the whole point");
  - "Flying pests are medium pests. Burrowing pests are hard.";
  - the trowel at tier 4;
  - only the tier matters, "B for now";
  - the edge never planted or tilled, though its weeds and pests can be dealt with.
- **The third round** (2026-12-12, questions 57 to 63): decorative obstacles from tier 1; crossbreeding rounds at tiers 1, 9 and 11; a seed's tier its own field (G19 a).[^answers]
- **"Magical" is the session's mark** (F1, 2026-12-12, question 66): "Can we not just have the stint itself apply a "doesn't respond to water acceleration" tag to each crossbreed plant's tile in the game?" A plant bred in the session is marked; no species carries a setting.[^answers]
- **Fleeing and the walking swarm at tier 7** (F2, G25 a, 2026-12-12): the Swarmlet is a medium walking swarm.[^sketch]
- **The name** (2026-12-12): "Trellis is nice." Furrow is taken on Modrinth by an unrelated mod.[^contract]
- **Every key acted on in the world is watched and broken** (B-169, the suite's rule 8, 2026-12-13).[^testing]

# What 9b adds

The wiring to Stint's live sessions (segment 9b of the contract):[^contract]
- a `LiveMechanic` that adapts Stint's `LiveContext` to Trellis's host seam (`GardenHost`);
- the party through `Stints.touch`;
- the zone's watch and expected blocks through `place` and `setExpected`;
- live views sent through `send`;
- the beginning on the staked plot, the tier's deadline, the end (the plot made ordinary, the unlocks given to holders) and failing;
- the target and sequence files: a `heddle:zone` up to 26 × 3 × 26, and one `stint:live_session` step.

The two disagreements with Stint's contract left for 9b (the contract's open questions 7 and 8) are settled by Stint 0.9.0, as 0.2.0 uses it:
- a live session keeps the checkpoint by reference, encoded only at Stint's own moments;
- the four species reach the begun hook as `Stints.begin`'s arguments.

# Test pack

`test`: Trellis adds blocks, items and entities. Its tests:[^testing]
- 60 plain tests;
- 29 rule mutants (`node tools/trellis-mutants.js`), each caught by its test;
- the test host's 87 commands on a test-tier server (staking refusals, begin, edge, timer, restart, damage sources, the five watch rows);
- the five world faults;
- a bare server with Heddle and Stint alone;
- a full-pack server run (2026-12-13).

# Open questions

- **A real server stop and start with a garden in play** is not tested yet: `testing.md`, section 3b, says what is instead, and what the row waits for.
- **In 0.1.0 a plant forgets its species** when its chunk is saved and loaded again (kept under a key the game overwrites; found and fixed in 0.2.0, B-211). No player can begin a garden in 0.1.0, so only a test board can show it.
- **Not yet seen in a game:** installed 2026-12-13 (its hold cleared after the full-pack run `2026-12-13T225934Z-pack-1`, whose non-pass rows matched a control run without Trellis), run only on headless servers. Playing it needs 9b (or the test host's commands with the test switch).
- **What only a real client shows** (`testing.md`, section 5): the flying pest's model, the magical mark's look, a fist's hits a second, other mods' area attacks, and how 500 plants render.[^testing]
- **The flee row's margin is thin:** with its fault, the pest ends about 0.2 blocks past the board's edge. A change to flee distance or speed could make the fault miss; `world-faults` would say so.[^testing]
- **A pest that both burrows and flees** would go under whenever a player comes within 3 blocks, so a fist could hardly reach it. None is in the starting data; the author's to call if one is wanted.
- **"Unless specified"** (G21): a species magical everywhere is not built; it would be a key of the species file.[^contract]
- **The registry dumps are not regenerated** for Trellis's IDs (`trellis:` blocks, items, entities, the block entity); they are confirmed only in its source.

[^src]: The mod's source under `suite/trellis/` (B-163).
[^readme]: `suite/trellis/README.md`.
[^formats]: `suite/trellis/docs/data-formats.md`.
[^sketch]: `suite/trellis/docs/api-sketch-0.1.md`, sections 13 and 14.
[^testing]: `suite/trellis/docs/testing.md`, sections 1 to 5.
[^contract]: [Trellis, the contract](/apis/suite-garden.md): "The author's words", "As built in Trellis 0.1.0", "The wiring", "The arithmetic" (the speed line), "The author's choices" and "Open questions".
[^answers]: `reference/research/2026-12-12-author-answers.md`, the rounds on the garden.
[^spec]: `reference/research/2026-12-11-garden-stint-author-spec.md`.
