---
type: Scripting API
title: Trellis, the contract
description: Paper contract for Trellis, the systems suite's gardening mod and its first that requires Stint (segment 7, B-147; revised on the author's answers of 2026-12-12 by B-153, and on his third round by B-163, which built the core), written before any of its code on the author's eighteen points of 2026-12-11, their follow-ups, the answers C11 to C19 and the answers to this page's own choices (two rounds, 2026-12-12), and cut along the author's "middle way". The game piece by piece (staking, the four seeds, the eleven tiers and what each introduces, the board generator, the tile blocks, the gardening tool's modes and independently refilling charges, mana and the radial menu, planting, growth, water and wilting, harvest, fairy rings, pollination, magical crossbreeds and the defence, pests and weeds, the edge, timers, a shared plot, failing, the plot afterwards, the species unlock), starting data with the arithmetic checked by simulation, the cut between Trellis's own core and its wiring to Stint written as an interface, exactly what segment 9a builds, what it asks of Stint's live sessions and of Heddle, what is drawn and by what, segments 9a to 12, the choices still the author's and open questions.
tags: [java, stint, trellis, garden, architecture]
status: draft
mods: { stint: "0.13.0", heddle: "0.20.0" }
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:36:50Z }
sources:
  - id: spec
    resource: ../../reference/research/2026-12-11-garden-stint-author-spec.md
    title: The gardening stint, the author's specification of 2026-12-11, word for word (eighteen points, five follow-ups, the calls on the board and the pests)
  - id: stint
    resource: /apis/suite-stint.md
    title: Stint, the contract ("The author's words", "The garden, point by point", "Stint as a library", "7 to 12. The garden", the head of "The author's choices")
  - id: stintmod
    resource: /mods/stint.md
    title: Stint, the Mod concept (0.2.0 as built; "What fails a held zone"; its open questions)
  - id: stintsrc
    resource: ../../suite/stint/
    title: Stint's source and pages (api/LiveMechanic.java, LiveContext.java, StepContext.java, Party.java, Acts.java, Stints.java; run/Sessions.java, run/Zones.java; docs/api-sketch-0.1.md, docs/data-formats.md)
  - id: heddle
    resource: /apis/suite-heddle.md
    title: Heddle, the contract ("As built in 0.9.0", "As built in 0.10.0")
  - id: heddlesrc
    resource: ../../suite/heddle/src/main/java/dev/acemagex/heddle/zone/ZoneWatchesImpl.java
    title: Heddle 0.10.0's zone watch (causes from events, cancelled events ignored, the shared slow check)
  - id: suitebuild
    resource: ../../suite/README.md
    title: The suite's build, "Adding a mod" (since B-144)
  - id: log
    resource: /log.md
    title: The knowledge log, 2026-12-12 (the author's "middle way" and "Start what you think we should now.")
  - id: plantasia
    resource: ../../reference/research/2026-12-10-antigravity-plantasia-conversation.md
    title: The author's Antigravity conversation on the garden (step 26, 2026-12-08)
  - id: numbers
    resource: ../../reference/research/2026-12-12-garden-numbers-check.md
    title: The analyst's first check of this page's numbers (2026-12-12), on the rules the author has since replaced
  - id: numbers2
    resource: ../../reference/research/2026-12-12-garden-numbers-check-2.md
    title: The analyst's second check, on the author's rules and the eleven tiers (2026-12-12)
---

# Trellis, the contract

Written on paper for segment 7 of [Stint's contract](/apis/suite-stint.md) (B-147, 2026-12-12), before any of the mod's code, as [Knack's](/apis/suite-knack.md) and [Stint's](/apis/suite-stint.md) contracts were for theirs; **revised the same day (B-153) on the author's answers to its choices,** which named the mod, gave its eleven tiers and replaced three of its rules. It stands on Stint 0.2.0 and Heddle 0.10.0 as built.[^stintmod][^heddle] **Trellis** is the mod; "the garden" below is the game it plays, a garden stint on a plot. Its mod ID is **`trellis`** (no mod in `reference/modlist.csv` and no namespace in `reference/dumps/` uses it, and no project on Modrinth by that slug, checked by the plan session 2026-12-12; CurseForge not checked), its package `dev.acemagex.trellis`, and its IDs below are written under `trellis:`. **Renamed from Furrow on 2026-12-12**, by the author's choice ("Trellis is nice."): the name Furrow is taken on Modrinth by an unrelated mod. The author's words quoted on this page keep the name he used then; everything else here, and the mod itself, says Trellis (B-163).

Marks: **[spec N]** the author's point N of 2026-12-11; **[follow-ups]** the author's five answers the same day; **[board and pests]** the author's calls on real blocks, the plot staying and pests as entities; **[C11]** to **[C19]** the author's answers to Stint's choices, as Stint's contract records them;[^stint] **[middle way]** the author's call of 2026-12-12;[^log] **[answers]** the author's answers to this page's choices G1 to G15, 2026-12-12, quoted under "The author's words"; **[answers 2]** the author's answers to five of this revision's choices, the same day, as relayed there; **[answers 3]** his third round, the same day, at the head of "The author's choices" (G19, G21, G23 to G25 and the two readings of the tiers), and his answer to B-163's F1 on what "magical" is (recorded on `main` as his fourth round), both worked into the body by B-163; **[answers 4]** his answers of 2026-12-16 to B-211's two questions, under "The author's words"; **[9a]** as built in Trellis 0.1.0 (B-163; its sketch, `suite/trellis/docs/api-sketch-0.1.md`); **[9b]** as built in the wiring, Trellis 0.2.0 (B-211; its sketch, `suite/trellis/docs/api-sketch-0.2.md`); **[built]** read in Stint's or Heddle's code or pages at the versions above; **[stint]** Stint's contract; **[numbers]** the analyst's first check, on rules since replaced;[^numbers] **[numbers 2]** the analyst's second check, on the author's rules.[^numbers2] **A sentence with no mark is this session's proposal.** Every number is a starting value to tune in play. Nothing here has been run.

## The author's words

**The eighteen points** (2026-12-11), kept whole, spelling included, in [their own note](../../reference/research/2026-12-11-garden-stint-author-spec.md); each is quoted again where the page builds on it:[^spec]

1. "The player marks an area with their gardening tool. This tool performs most of the actions related to the stint."
2. "The player uses 4 different seeds on the marked area. Each seed type has a plot size requirement, a difficulty value, water requirement, growth speed, hardiness (pest resistance), fertility (pollination time), and mana value."
3. "The game processes the combined difficulty values of all chosen plants, and generates a board state scaled to that value. There are thresholds for mechanics, so that an early game stint doesn't overwhelm a player with more than one new mechanic at a time. The board will populate with weeds, tall grass, rocks, fairy rings, soil, and static obstacles."
4. "During the game, the player may use the gardening tool to execute tasks with a right click on a tile, if they have an available charge for the relevant tool. Breaking a stage of a rock or tilling the soil requires the mattock. Watering a plant to speed up it's growth or remove dehydration requires a watering can. Removing tall grass, a weed, or an existing plant requires a scythe. Killing a pest requires your good ol fist and does not have a cooldown."
5. "Holding down right click pops up a radial menu where they can spend mana to summon more seeds from their pool, or increase their charge cap per tool. Which seeds they get is random, weighted towards lower difficulty seeds."
6. "Right clicking on an empty tilled tile lets the player pick which of their available seed types to plant."
7. "Planting in a fairy circle enchants the seed, allowing it to produce more mana on harvest."
8. "Cardinally adjacent identical seed types harvest for mana all at once, for a multiplier bonus based on how many plants were harvested."
9. "A harvested plant resets to it's first growth stage"
10. "A plant goes into a dehydrated state once it's water timer runs out. Watering a plant resets that timer. Watering a non-dehydrated plant accelerates it's growth."
11. "Rocks come in big, medium, or small varieties, breaking to its smaller own when a mattock is used, clearing to soil from a small rock."
12. "Grass comes in tall or short varieties. Tall cuts to short, short to soil."
13. "The player may pay a large amount of mana to use the pollination brush on two adjacent fully grown plants, putting them into a pollinating state, increasing their water consumption rate and reducing their hardiness. When that state is complete, a crossbreed species seed is produced, if a valid one exists, which you may plant like normal. Planting it starts a timer, during which increased pests and weeds spawn, and the player must defend the plant while it grows. If successful, the player wins, and the plant lives."
14. "Pests and weeds come in multiple varieties, with different behavior. A pest can be flying, terrestrial, or burrowing. A burrowing pest can't be hit til it surfaces. A pest can have different speed, health, strength, and movement pattern (runs from the player if nearby, moves as a swarm, for example). A pest will attempt to eat the nearest plant to it, which takes time scaling with damage. A weed can have fertility (rate of spread), health (number of scythe uses to clear), and damage (rate at which it dehydrates adjacent plants. A weed can spawn on any empty tile."
15. "The outermost edge of the board is only empty tiles, so where a pest or weed can spawn. Pests should crawl out of the ground, weeds should break through."
16. "In addition to upgrading maximum charges up to a cap per tool, the player can spend mana to buy spare charges if they are out, at a premium."
17. "A trowel may be purchased to transplant a plant to another tilled plot."
18. "Later stages with higher difficulty will require corssbreeds of crossbreeds, forcing the player to survive multiple waves while they pollinate through multiple phases."

**The five follow-up answers** (2026-12-11):[^spec] "exactly 4 seeds"; "each difficulty tier has a timer. If the timer runs out, they lose."; "if multiple players can play at one plot while the charges are shared, that'd be awesome."; "the tools are allodes of one gardening tool" (read as "all modes"); "session duration scales with difficulty, as would the crossbreed chaining levels, so they balance in tandem."

**The board and the pests** (2026-12-11):[^spec] "Actually, I think it would be cool if the plot didn't revert automatically after the stint anyways. The players can get rock deco, and harvest their actual fruits of labor. No harm." "I feel like pests bring custom entities is still a better solution, as long as we can keep them being damaged by anything but a fist, or maybe just another tool embedded in the gardening tool. That's probably best." "I definitely want to commit to real blocks."

**The garden's home** (C11, 2026-12-11): "C11 - Yeah, the garden can be a mod of its own, and just use Stint as a dependency to provide functionality." And later the same day: "I agree that each system that needs Java of its own will be a mod, but otherwise can just be pack data, like ore mining."[^stint]

**C12:** "C12 - I agree with your recommended plot disturbance comparison": zones only; "intruded on" is the zone's blocks changing, never a player or creature walking through; the plot's own blocks are compared against the block the garden expects on each tile, and in the air above the plot only changes with a cause count.[^stint] And on 2026-12-12, on a change of a block's properties alone: "A change can count only if a known cause made it. That's fine for now."[^stintmod][^log]

**C13 to C19** (2026-12-11), as Stint's contract records them:[^stint] the author chose option (a) for C13 to C16, C18 and C19, and answered C17 in words. **C13 (a):** growth, water, pollination and defence timers run on the simulation's time; only the tier's timer runs on the world's clock. **C14 (a):** mana and the seed pool are the plot's, like the charges; the player who began the plot pays the four seeds; every holder present at the win receives the unlock; and on a friend's bucket failing the plot for all: "And yes, we don't have to be the arbiters of griefing and trolls." **C15 (a):** each mode's charges refill one at a time up to its cap; the pest mode spends none and has no cooldown (the refill since made per charge by the author, below). **C16 (a):** "their pool" is the four types brought to the session. **C17:** "I want the seed properties to be plain data per species with a table of pairs that result in a child. I no longer need Qualia to be integrated beyond providing the display functionality for those properties. If we use Qualia to modify properties to a seed later, those should not affect how a seed performs in the gardening Stint." **C18 (a):** mana and raised caps last for the session only. **C19 (a):** when the stint ends, won or failed, every garden block becomes an ordinary one, plants can be harvested and grow on, the bred plant stays on its tile, and a win gives every holder present the species unlock.

**Earlier words that still hold:** "The garden's pace will be real time, but not three waves. It will be one timed session." and "A bred plant is a one-time species unlock, then farmed normally" (2026-12-10); "C. A stint should not be abandonable, unless it is failed. You can't un-mine the ore." (C3); a held zone "broken or intruded on" fails its stint (2026-12-11).[^stint] From the first words on the garden (2026-12-08): the player "right clicks the area with up to 4 seed types, which consumes them, beginning the Stint", now exactly four.[^plantasia]

**The middle way** (2026-12-12): "The middle way for the garden sounds good." That is: the vein's play stop still gates Stint's live sessions (segment 8) and the garden's wiring to Stint, and no longer gates the garden's own core, which may be built once this contract exists. And: "Start what you think we should now."[^log]

**The author's answers to this page's choices G1 to G15** (2026-12-12, recorded at the head of the choices by the plan session, word for word; this revision works them in; the parentheses are the plan session's) **[answers]**: **G1, the name:** "Furrow is a good name." **The tiers,** replacing this page's thresholds (given as a list, joined here with semicolons): "Here's what each tier introduces: Tier 1 - nothing but tillable dirt tiles; Tier 2 - small rocks; Tier 3 - easy pests, medium rocks; Tier 4 - short grass; Tier 5 - easy weeds; Tier 6 - tall grass, large rocks; Tier 7 - medium pests; Tier 8 - medium weeds; Tier 9 - second crossbreeding round; Tier 10 - hard pests, hard weeds; Tier 11 - third crossbreeding round (did I miss any systems?)" **What sets the tier:** "Tier is determined by the highest tier seed brought." **G2** is settled by the tiers: tier 1 has no weeds at all. **G3:** "A right click with the fist harvests a plant" **G4:** "Weeds can spawn on any empty plot, including the outermost edge which is reserved for weeds and pest spawning and cannot be interacted with" **G5:** "Any species of the tiers level, once defended, wins. Every species bred and defended in the session unlocks and can be brought to later plots." **G6:** "I'll determine how plot size requirement looks later when testing how the game feels. Don't think I should set a hard rule yet." **G7:** "Weeds and pests vanish after the stint" **G8 and G9:** "Agree on G8 and G9" (a tile act on release under 6 ticks with the menu after 6 ticks held; modes switched by sneak and scroll). **G10:** "A dry plant stops growing, can't be harvested or pollinate, and also dies if dry too long." **G11:** "Pollinating a pair with no child is refused" **G12, G13, G14:** "Agree on G12, G13, G14" (a plot whose seeds cannot reach the tier's level is refused at the start; pests come in peaceful; the trowel moves a plant to another tile of the same board). **G15, both of the numbers check's added rules refused, with the author's own in their place:** "Watering speeds growth any time it is applied. Choosing to use it for that over preventing dehydration is the balance point"; "Each cap upgrade for now only adds to the cap, but each charge of a tool refills independently, so technically having 2 charges that are both used doubles recharge rate."; and "To prevent gaming the system, crossbreed plants are "magical" and can't be watered to accelerate growth at all, only to remove dehydration." The numbers must be checked again under these rules before the core is built on them.

**The author's answers to five of this revision's choices** (2026-12-12, relayed by the plan session to B-153; the author's own words are at the head of the choices and in [their note](../../reference/research/2026-12-12-author-answers.md), questions 11 to 14, and 5 and 6 for the held-zone edges) **[answers 2]**:
- **The defence at tiers 1 and 2 (G22):** dryness and the timer are the whole challenge; no mild threat is added.
- **The edge (G16):** the edge cannot be planted or tilled, but weeds and pests on it can be dealt with.
- **The tier against the combined difficulty (G17):** "B for now": only the tier matters. The combined difficulty sets nothing yet; the door stays open in the data, without building on it.
- **The systems the tier list had not placed (G18, G20), in the author's words:** "Fairy rings can come in with small rocks at tier 2. Static obstacles are present from the beginning. They will present as simple decoratives. Crossbreeding is the whole point, so it's present from the beginning. Flying pests are medium pests. Burrowing pests are hard. The trowel can be introduced at tier 4. Spare charges can be introduced at tier 5."
- **And on two edges of Stint's held-zone rule:** a mob standing on a plot, and a gas or fire drifting through a plot's air, both stay as Stint has them today; the author chose to leave both.

**The author's answers to B-211's two questions** (2026-12-16, relayed by the plan session; his words: "I agree with your picks for 155, 156, and 157"; 155 is another mod's) **[answers 4]**:
- **156, an old garden's ground:** ordinary Trellis soil counts as ground when a plot is staked, so a garden can be staked where one has been, once what stands on it is cleared.
- **157, creative:** a garden can be begun and joined in survival only, as every session of Stint's; nothing is added for creative.

## What each settles

| The author's words | Settles |
|---|---|
| [spec 1], "the tools are allodes of one gardening tool" | One item, the gardening tool, stakes the plot and does every act; the tools are its modes |
| [spec 2], "exactly 4 seeds" | Four seed items of four different species begin a stint; seven properties per species |
| [spec 3], the eleven tiers, "Tier is determined by the highest tier seed brought.", "B for now" | The highest-tier seed sets the tier; each tier adds what the author listed; a generator makes a board for the tier; the combined difficulty sets nothing yet |
| The placement of fairy rings, static obstacles, crossbreeding, flying and burrowing pests, the trowel and spare charges **[answers 2]** | Rings from tier 2; decorative obstacles and the first crossbreeding round from tier 1; flying pests the medium ones, burrowing the hard; the trowel from tier 4; spares from tier 5 |
| The defence at tiers 1 and 2 **[answers 2]** | Dryness and the timer are the whole of it |
| [spec 4], [spec 11], [spec 12], [board and pests], "each charge of a tool refills independently" | What each mode does to which tile; charges per mode, each refilling on its own; the fist spends no charge |
| [spec 5], [spec 16], [spec 17], [C16], [C18], "Each cap upgrade for now only adds to the cap" | The radial menu's purchases; a raise adds one to a cap; mana and caps last the session |
| [spec 6] to [spec 10], G3, G10, "Watering speeds growth any time it is applied." | Planting by choosing a seed; fairy rings; the fist's harvest of a group with its multiplier; the reset; water, dryness and wilting; every watering of an ordinary plant speeds it |
| [spec 13], [spec 18], G5, G11, "crossbreed plants are "magical"", "session duration scales with difficulty..." | Pollination (refused for a pair with no child), the crossbreed seed, magical crossbreeds, the defence, the win at the tier's level, the unlocks; tiers 9 and 11 adding crossbreeding rounds |
| [spec 14], [spec 15], [board and pests], G4, G13, the edge **[answers 2]** | Pest kinds and numbers; eating; weed numbers; arrivals on any empty tile, the edge included; the edge never planted or tilled, its weeds and pests dealt with like any other; pests as entities hurt only by the gardening tool, also in peaceful |
| "each difficulty tier has a timer...", [C3], C12, [C13] | Losing: the tier's timer, or a disturbed plot; no abandoning; which clocks run when |
| "if multiple players can play at one plot...", [C14] | A party of holders sharing charges, mana and seeds |
| "I think it would be cool if the plot didn't revert...", [C19], G7 | The plot stays; its blocks become ordinary; weeds and pests vanish |
| "I definitely want to commit to real blocks." | Tiles are Trellis's own blocks |
| [C17] | Species data and a pair table, read by Trellis alone; Qualia only displays |
| G6 | No plot-size rule yet: the requirement is data the begin screen shows |
| G8, G9, G12, G14 | A tile act on release; modes by sneak and scroll; seeds that cannot reach the tier's level refused; the trowel within the board |
| G1, C11, [middle way] | Trellis, a mod of its own requiring Stint; its core built before Stint's live sessions, its wiring after |

# The game, piece by piece

Each piece ends with how it is tested ("Test:"). "Plain test" means a JUnit test with no game; "test world" means a headless server with a stand-in player; the real client's share is in "Segments".

## The plot and the board's two layers

- **Staking.** With the gardening tool, the player clicks one corner of the plot's ground, then the opposite corner; between the clicks a ribbon outlines the rectangle (Heddle's scene drawings, 0.10.0 **[built]**). The rectangle is the **board**: its outermost ring is the **edge** **[spec 15]**, the rest the **interior**. The plot is a `heddle:zone`, a staked box within its target file's `max_size` (each axis 1 to 64, default 16 x 8 x 16 **[built: Heddle's `targets.md`]**); the board's box is its rectangle, three blocks tall, so **the plot's target file sets `max_size` to `[26, 3, 26]`**, above the default.
- **Two layers.** Layer 0 is the ground, one Trellis soil block per tile; layer 1, the block above, holds what stands on the tile (a rock, grass, a weed, a plant, an obstacle) or air; layer 2 is air for headroom. A pest walks on layer 0 through layer 1 (only rocks and obstacles collide); a flying pest flies within the box.
- **Where a plot may be staked** (the zone's `ground` condition): every layer-0 position is in `#minecraft:dirt` or is Trellis soil an old garden left **[answers 4]** and every position above it is air or in `#minecraft:replaceable`; the interior is between 4 x 4 and 24 x 24 tiles (so the box is at most 26 x 3 x 26, inside Heddle's watch of 64 x 16 x 64 **[built]**). **No rule ties the plot's size to the seeds' plot size requirements:** "Don't think I should set a hard rule yet." **[answers, G6]**; the begin screen shows the four requirements summed beside the interior's area, and the generator places fewer rocks and obstacles where it must to leave that many free tiles, or, on an interior smaller than that sum (a 4 x 4 interior holds 16 tiles, every starting set sums to 20 or more), places none of them at all.
- **The ground is replaced:** beginning the stint turns layer 0 into Trellis soil and layer 1 into the generated board. Nothing is saved to put back: "the plot didn't revert" **[board and pests]**.
- Test: plain tests on the staking rule (sizes, the ground condition, an uneven or watery rectangle refused with a reason); test world: a stand-in stakes, is refused on stone, on a slope and on a 25 x 25 interior.

## Beginning: the four seeds and the tier

- **A seed** is one item, `trellis:seed`, whose species is a data component (one item for every species, since species are data **[C17]** and items are registered before data loads).
- **Beginning:** right-clicking the staked plot with the tool opens the **begin screen**: the Trellis seeds in the player's inventory, from which the player picks four of different species ("exactly 4 seeds" **[follow-ups]**), and a preview: the tier, its timer, how many crossbreeding rounds it asks, the summed difficulty, and the plot sizes summed against the interior. **Begin** consumes the four seeds from the player who began **[C14]** and starts the stint; they never come back, won or failed **[plantasia]**. A set from which the tier's round cannot be reached through the pair table is refused, without naming pairs **[answers, G12]**.
- **The tier:** "Tier is determined by the highest tier seed brought." **[answers]** A species' tier is a field of its own in its data, `tier`, 1 to 11 (an eighth number beside point 2's seven). A crossbreed's tier is its own data too, at least its higher parent's: the load warns otherwise (G19 (a) **[answers 3]**).
- **The pool** is the four species brought **[C16]**. The session starts with **2 seeds of each** in its seed hand and **10 mana**.
- **Combined difficulty** is the sum of the four seeds' difficulty values. "B for now" **[answers 2]**: **only the tier matters; the combined difficulty sets nothing yet.** The door stays open without being built on: the generator already takes the combined difficulty as an argument and ignores it, and a tier's data may later gain a field that scales its shares and rates by it (the second check tried `s = clamp(D / D_tier, 0.75, 1.5)` **[numbers 2]**); 9a builds neither the field nor the scaling.
- Test: plain tests (four of one species refused; three refused; the tier from the highest seed; a set that cannot reach the round refused); test world: four seeds drawn, none returned on a win or a loss.

## The eleven tiers, and what the author's list leaves unplaced

"Here's what each tier introduces: ..." **[answers]** Each tier keeps everything the tiers below it introduced. The first column after the tier is the author's list; the next places the systems that list left out, by the author's later answer **[answers 2]** where he gave one and by this page's proposal (marked) where he did not.

| Tier | The author's list: introduces | Also introduces | Crossbreeding rounds to win |
|---|---|---|---|
| 1 | Nothing but tillable dirt tiles | Static obstacles, "as simple decoratives", that cannot be cleared; crossbreeding ("present from the beginning") and so the first round, with the brush and the defence **[answers 3]**; proposed: the rest of the base loop (tilling, planting, water, dryness and wilting, the fist's harvest and its groups, summoning seeds, raising caps) | 1 |
| 2 | Small rocks | Fairy rings ("with small rocks at tier 2") | 1 |
| 3 | Easy pests, medium rocks | | 1 |
| 4 | Short grass | The trowel | 1 |
| 5 | Easy weeds | Spare charges | 1 |
| 6 | Tall grass, large rocks | | 1 |
| 7 | Medium pests: flying ("Flying pests are medium pests.") | Fleeing, and the walking swarm as a medium pest **[answers 3]** | 1 |
| 8 | Medium weeds | | 1 |
| 9 | Second crossbreeding round | | 2 |
| 10 | Hard pests: burrowing ("Burrowing pests are hard."), hard weeds | | 2 |
| 11 | Third crossbreeding round | | 3 |

**"did I miss any systems?"** The author answered for fairy rings, static obstacles, crossbreeding, flying and burrowing pests, the trowel and spare charges **[answers 2]**, and the defence at tiers 1 and 2: dryness and the timer are the whole challenge there, with no mild threat added. **His third round** (2026-12-12) **[answers 3]** confirmed both readings of those answers:
- **Static obstacles** are on every board from tier 1, as decoration that cannot be cleared and holds nothing, so tier 1 is still dirt to till and nothing to fight.
- **Crossbreeding** is present from tier 1: the first round from tier 1, and the "second" and "third crossbreeding round" of tiers 9 and 11 as further rounds.

**Movement patterns** **[answers 3]**, G25 (a): fleeing comes with the medium pests at tier 7, and a swarm is a pattern any grade may carry; the starting data's Swarmlet is a medium walking swarm from tier 7, in the pest mixes of tiers 7 to 11. The rest of the base loop sits at tier 1, as the table says (implied by "Crossbreeding is the whole point, so it's present from the beginning"; the author may strike any of it).

**Crossbreeds for every tier** **[answers 3]**, G23: "There should be crossbreeding options that are unique for every tier, once we actually implement the plant species." The data allows it as it stands (every species states its tier, and the pair table may hold any pairs); the starting data below stays thin at tiers 5 to 8, whose base species are in no pair, and segment 11's real species give each tier crossbreeds of its own.

## The board generator

"The game processes the combined difficulty values of all chosen plants, and generates a board state scaled to that value." **[spec 3]** For now the board is scaled by the tier alone: "B for now" **[answers 2]**.

- **Pure and seeded:** `generate(size, tier, combinedDifficulty, tierData, seed)` returns a board (a tile list) with no world; the seed is the world's seed mixed with the plot's identity, so a board is reproducible in tests and the same for every watcher. `combinedDifficulty` is taken and not used: the place where a scaling by it would plug in.
- **What a board holds:** the edge, all empty untilled soil **[spec 15]**; the interior drawn tile by tile from shares in the tier's data, among what the tier has introduced: untilled soil (the rest), small rocks 8%, medium rocks 4%, large rocks 2%, short grass 20% (tall grass a third of it from tier 6), static obstacles 4% (from tier 1, decorative **[answers 2]**), fairy rings 1 per 50 interior tiles (at least 1, from tier 2 **[answers 2]**), initial weeds 2 per 100 interior tiles (at most 4); 10% of the interior starts tilled. **Tier 1's board is untilled dirt, that 10% tilled and its decorative obstacles** **[answers]**, **[answers 2]**.
- **Guarantees:** no obstacle on the interior's outer ring; at least the seeds' plot sizes summed of tiles not under a rock or obstacle, or, on an interior smaller than that sum, no rock or obstacle at all; every non-obstacle interior tile reachable on foot from the edge.
- Test: plain tests (each tier's mechanics off below it and on at it; tier 1 dirt and decorative obstacles only; the edge all empty; shares within a tolerance over 1,000 seeds; the combined difficulty changing nothing; the guarantees, a 4 x 4 interior included; the same seed gives the same board).

## The edge

"Weeds can spawn on any empty plot, including the outermost edge which is reserved for weeds and pest spawning and cannot be interacted with" **[answers, G4]**, made precise by the author's later answer **[answers 2]**: the edge cannot be planted or tilled, but weeds and pests on it can be dealt with.

- **No tilling, planting or trowel move onto the edge;** the scythe cuts a weed on it and the fist hits a pest on it, as anywhere.
- **What it does to weeds:** a weed on the edge spreads like any other (**[spec 14]**: "fertility (rate of spread)") and is cut like any other, so the edge is no permanent source. Under the earlier reading (nothing on the edge could be touched) the edge filled with weeds that pressed on the interior for the rest of the session, and a prompt player won tier 11 in time in 85% of the second check's runs **[numbers 2]**; with the edge weeded like the rest, a rerun of the check's scripts gave 40 of 40 (median 793 s), against 30 of 40 for the earlier rule in the same run, a control.
- **What it does to pests:** they crawl out of edge tiles and may be hit there; they eat nothing on it (no plant stands on it).
- Test: plain tests (a till, a planting and a trowel move refused on the edge; a cut and a hit there allowed); test world: a pest on the edge hurt by the fist; a weed on the edge cut.

## The tile blocks and their states

Real blocks of Trellis's own, "I definitely want to commit to real blocks." **[board and pests]** While a stint holds them they have no random ticks, take no bone meal and are not trampled; a player's break of a held tile is cancelled (the garden's acts are its tool's clicks), so a punch changes nothing and fails nothing. Pistons and explosions are not resisted: a tile one moves or destroys is a change of the zone's blocks, which fails the plot, as C12 says for any disturbance ("we don't have to be the arbiters of griefing and trolls" **[C14]**). Every block has a `held` property: `true` while the stint runs, `false` after ("The plot afterwards").

| Layer | Block | States | Collides |
|---|---|---|---|
| 0 | `trellis:soil` | `tilled` (no, yes), `ring` (no, yes: a fairy ring), `edge` (no, yes) | Full block |
| 1 | `trellis:rock` | `size` (small, medium, large) | Yes (small: a low box) |
| 1 | `trellis:grass` | `height` (short, tall) | No |
| 1 | `trellis:weed` | `health` (1 to 4); a block entity names the weed type | No |
| 1 | `trellis:plant` | `stage` (0 to 3, 3 fully grown), `dry`, `pollinating`, `enchanted`, `defended`; a block entity names the species | No |
| 1 | `trellis:obstacle` | `variant` (stump, boulder, root) | Yes |

- **Species and weed types are data, blocks are not** **[C17]**, so a plant's species and a weed's type live in a block entity, and its model is chosen on the client from the species' model name in data (segment 10's choice, open questions). Coarse visual state (stage, dry, pollinating, enchanted) is in block states, which the game sends to every watcher; exact timers stay in the simulation.
- **Every change Trellis makes to a tile goes through the host's `place`,** so the held zone's watch expects it **[built: `StepContext.place`]**, and a vanilla break of a held tile is cancelled before Heddle's watch sees it (the watch ignores cancelled events **[built: ZoneWatchesImpl]**).
- Test: plain tests of the transition table below; test world: each block's states placed and read back; a held tile not broken by a stand-in's punch, and the stint going on; a piston pushing a held tile, and an explosion on the plot, each failing the stint through the watch (C12); Heddle reports only a block that changed **[built: ZoneWatchesImpl]**, so a tile that resisted would fail nothing.

## The gardening tool and its modes

"the tools are allodes of one gardening tool" **[follow-ups]**. One item, `trellis:gardening_tool`, with its mode in a data component. **Switching modes:** sneak and scroll **[answers, G9]**. A tile act fires on release of a right-click held under 6 ticks; held longer, the radial menu opens **[answers, G8]**. The mode shows on Heddle's HUD row with its charges.

| Mode | Right-click on | Does | Charge |
|---|---|---|---|
| **Mattock** | Untilled soil (layer 1 empty) | Tills it | 1 |
| | A rock | Large to medium, medium to small, small cleared to soil **[spec 11]** | 1 |
| **Watering can** | An ordinary plant | Dry: no longer dry, water timer full. Not dry: water timer full and growth advanced by `water_boost` (5 s) **[spec 10]**: "Watering speeds growth any time it is applied." **[answers]** | 1 |
| | A crossbreed plant | Dry: no longer dry, water timer full; never sped: crossbreed plants "can't be watered to accelerate growth at all, only to remove dehydration" **[answers]** | 1 |
| **Scythe** | Grass | Tall to short, short to soil **[spec 12]** | 1 |
| | A weed | Health minus 1; at 0, cleared to the soil beneath | 1 |
| | A plant | Removed; the tile is tilled again **[spec 4]** | 1 |
| **Pollination brush** | A fully grown plant, then a fully grown plant beside it | Both pollinate ("Pollination"); a pair with no child refused **[answers, G11]** | None: mana a use, 6 x the child's difficulty **[spec 13]** |
| **The fist** (**[spec 4]**, a mode **[board and pests]**) | A pest (an attack, left-click) | 1 damage, no cooldown **[C15]** | None |
| | A fully grown plant (right-click) | Harvests it with its group: "A right click with the fist harvests a plant" **[answers, G3]** | None |
| **Trowel** (bought **[spec 17]**) | A plant, then an empty tilled tile of this board **[answers, G14]** | Moves the plant, its stage and timers kept | 1 trowel use |

- **Any mode** on an empty tilled tile opens the seed picker **[spec 6]**; a click the tile's mode cannot use, or a till, a planting or a trowel move onto the edge, is refused with a short reason and spends nothing.
- **Magical plants** are the crossbreeds a session bred: ""magical" plants are any crossbreeds within a session. Those species are standard for sessions they are used a normal seed in, and in the world, unless specified." **[answers 3]**, G21. The session marks each plant grown from a seed its own pollination gave, a "doesn't respond to water acceleration" tag on its tile (the author's answer to B-163's F1 **[answers 3]**); the mark follows the plant (a trowel move keeps it), and watchers see it as the plant block's `magical` state **[9a]**. The same species brought to a later plot, or summoned, grows as a standard one. No species carries a setting of its own: "unless specified" is not built until the author asks for a case (open questions).
- **Charges** **[C15]**, **[answers]:** each of mattock, watering can and scythe has a cap, shared by the whole party "while the charges are shared" **[follow-ups]**. "each charge of a tool refills independently": a spent charge comes back `refill` seconds of the simulation's time after it was spent, each on its own timer, so n charges spent together come back together and a mode's throughput is its cap per `refill`. Starting caps: mattock 3, watering can 4, scythe 3; `refill` 15 s for each charge; caps raised to at most 8, a raise adding one to the cap and nothing else: "Each cap upgrade for now only adds to the cap" **[answers]**.
- **The vanilla attack cooldown** does not apply to the fist: every attack counts its full damage.
- Test: plain tests of every row (and every refused click spending nothing); two charges spent together both back after one `refill`; a crossbreed watered while not dry gaining no growth; charges never past the cap and never refilling while the session is unheld.

## Mana and the radial menu

"Holding down right click pops up a radial menu where they can spend mana to summon more seeds from their pool, or increase their charge cap per tool. Which seeds they get is random, weighted towards lower difficulty seeds." **[spec 5]**

| Purchase | From tier | Price (mana) | What it does |
|---|---|---|---|
| **Summon a seed** | 1 | 8 | One seed of the pool's four species into the seed hand, chosen by weight `1 / difficulty` **[spec 5]** (Heddle's weighted pick **[built]**) |
| **Raise a cap** (per mode) | 1 | 10 x (that mode's raises so far + 1) | That mode's cap +1, up to 8 **[spec 5]**, **[spec 16]**, **[answers]** |
| **A spare charge** (only for a mode at 0) | 5 **[answers 2]** | 4 | One charge of that mode, even at its cap **[spec 16]**, "at a premium"; used once and never refilled (a spare that refilled like a charge would be a permanent raise for 4 mana **[numbers 2]**) |
| **A trowel** | 4 **[answers 2]** | 12 | 3 trowel uses; the trowel mode appears **[spec 17]** |

- **Mana** is the plot's **[C14]**, starts at 10, comes from harvests only, and lasts the session **[C18]**.
- The brush is paid at its use (6 x the child's difficulty), not in the menu: "pay a large amount of mana to use the pollination brush" **[spec 13]**.
- Test: plain tests (prices; a purchase refused without enough mana or before its tier; the weights over 10,000 draws; a spare charge refused at a mode above 0).

## Planting, growth, water and wilting

- **Planting:** the seed picker lists the seed hand's species with counts **[spec 6]**; picking one spends a seed and puts a plant at stage 0 on the tile. On a fairy ring the plant is **enchanted** **[spec 7]** (below).
- **Growth:** three steps (stage 0 to 1 to 2 to 3), each `growth` seconds of the simulation's time **[spec 2: "growth speed"]**, **[C13]**.
- **Water:** a plant's water timer starts full at `water` seconds and runs down one a second, plus each adjacent weed's `damage` a second ("Weeds"); at 0 the plant is **dry** **[spec 10]**. "A dry plant stops growing, can't be harvested or pollinate, and also dies if dry too long." **[answers, G10]** **Wilting:** a plant dry for `wilt` seconds (data per species; 45 s for tiers 1 and 2, 30 s from tier 3, to start) dies: it is removed and its tile left tilled and empty. Watering a dry plant before then saves it. Watering a plant that is not dry fills its timer and, for an ordinary plant, speeds it by `water_boost` (5 s); "Choosing to use it for that over preventing dehydration is the balance point" **[answers]**.
- **Harvest** **[answers, G3]:** the fist's right-click on a fully grown plant, not dry and not pollinating, harvests it **with every fully grown, not dry, not pollinating plant of its species joined to it through cardinal neighbours** **[spec 8]**. The group of n gives `n x mana_value x multiplier(n)`, `multiplier(n) = 1 + 0.25 x (n - 1)`, at most 3 (n = 9 or more), each enchanted plant counting double its own share. Each harvested plant goes back to stage 0, its water timer untouched **[spec 9]**.
- **Fairy rings** (from tier 2 **[answers 2]**): a plant planted on a ring tile is enchanted for its life on that tile (kept across harvests and a trowel move); the ring stays for the next plant.
- Test: plain tests (a group's shape: an L, a line, two groups touching at a corner only; the multiplier; enchanted shares; dry plants left out of a group; growth halted while dry and resumed; a plant dying at `wilt` and saved one second before).

## Pollination, magical crossbreeds and the defence

"The player may pay a large amount of mana to use the pollination brush on two adjacent fully grown plants, putting them into a pollinating state, increasing their water consumption rate and reducing their hardiness. When that state is complete, a crossbreed species seed is produced, if a valid one exists, which you may plant like normal. Planting it starts a timer, during which increased pests and weeds spawn, and the player must defend the plant while it grows. If successful, the player wins, and the plant lives." **[spec 13]**

- **The brush:** on two cardinally adjacent interior plants, both fully grown and neither dry nor pollinating, whose pair has a child in the pair table; **6 mana x the child's difficulty** (Moonbell 30, Sunthistle 42, Wyrdrose 60, Faerune 72). "Pollinating a pair with no child is refused" **[answers, G11]**, before any mana is spent.
- **Pollinating:** for the average of the two plants' `fertility` seconds; while pollinating each plant's own water drain doubles (weeds' damage is added undoubled) and its hardiness is halved **[spec 13]**; neither grows or can be harvested. It pauses while either parent is dry. When it ends, both are fully grown again and one seed of the child goes into the seed hand **[spec 13]**. A parent eaten, wilted or scythed ends it with no seed and the mana spent.
- **Rounds within a session:** a species brought in is round 0; a child is one more than its higher parent. The tier asks a round: 1 at tiers 1 to 8, 2 at tiers 9 and 10, 3 at tier 11 **[answers]**.
- **Crossbreed plants are magical** **[answers]:** watering only lifts their dryness; their growth is never sped. Which plants count: those the session bred, marked on their tiles ("The gardening tool and its modes"; G21 and F1 **[answers 3]**). **Watering never shortens a pollination,** of any plant: the brush's time is the parents' `fertility`, never sped, so nothing bought shortens a round (the second check found the author's rules hold only with this said **[numbers 2]**).
- **The defence:** planting a crossbreed seed bred in this session starts its defence ("Planting it starts a timer" **[spec 13]**: the seed the pollination produced); a crossbreed brought to the plot as one of the four is planted like any seed and starts none (read literally, the other way cost a prompt tier-11 player a third of its wins **[numbers 2]**). Until that plant is fully grown, the arrival of weeds and pests is multiplied by the tier's `defence_multiplier`; its growth stops while it is dry, so the defence lasts as long as the player lets it **[spec 13]**, and never less than its three growth steps. The plant is marked `defended`. Two defences at once share one multiplier. At tiers 1 and 2 there is nothing to multiply: dryness and the timer are the whole challenge, with no mild threat added **[answers 2]**.
- **The win:** "Any species of the tiers level, once defended, wins." **[answers, G5]**: a defended plant of the tier's round reaching stage 3 **[spec 13]**, **[spec 18]**. A defended plant of a lower round reaching stage 3 ends its defence and is a parent for the next round: "survive multiple waves while they pollinate through multiple phases" **[spec 18]**.
- **A defended plant eaten or wilted** ends that defence without a loss; the player may pollinate again while the timer allows **[stint]**.
- Test: plain tests (the brush's refusals; pollinating's doubled water and halved hardiness; the child into the hand; rounds through a chain of three; a crossbreed's watering never speeding it; a defence ending at stage 3, on being eaten and on wilting; the win only at the tier's round).

## Pests

"A pest can be flying, terrestrial, or burrowing. A burrowing pest can't be hit til it surfaces. A pest can have different speed, health, strength, and movement pattern (runs from the player if nearby, moves as a swarm, for example). A pest will attempt to eat the nearest plant to it, which takes time scaling with damage." **[spec 14]** Pests are Trellis's own entities **[board and pests]**.

- **Three entity types** in Java, one per movement: `trellis:walking_pest`, `trellis:flying_pest`, `trellis:burrowing_pest`; each pest's **type** (data) gives its speed, health (fist hits), strength, pattern and model. Easy pests **[answers]** are read as the walking kind, the one movement left; "Flying pests are medium pests. Burrowing pests are hard." **[answers 2]** Vanilla navigation and goals move them **[stint]**, kept inside the board's box.
- **Goals:** go to the nearest plant and eat it; with the pattern `flee`, run from any player within 3 blocks first, to an interior tile; with `swarm`, keep within 2 blocks of the swarm's centre, and go for the plant nearest that centre, all of them the same one (the author's "the nearest plant to it" read for a swarm as the nearest to the swarm, so it stays together; **[9a]**). A burrowing pest travels unseen with no hit box and surfaces beside its plant with an emerging animation; only then can it be hit or eat **[spec 14]**, **[spec 15]**.
- **Eating** takes `8 x hardiness / strength` seconds of the simulation's time **[spec 14: "time scaling with damage"]**; the pest must stay beside the plant the whole time (a hit does not reset it); then the plant is gone and the tile tilled again.
- **The damage filter** **[board and pests]:** a pest's hurt check accepts only a player's attack made with the gardening tool in its fist mode, by a holder of this plot, wherever the pest stands, the edge included **[answers 2]**; it refuses everything else (other weapons, arrows, fire, lava, falling, drowning, explosions, other mobs, area attacks from other mods); the damage type of `/kill` and falling out of the world still remove it.
- **Rules for the entity:** no drops and no experience; no despawning; not a `Monster`, so peaceful keeps it **[answers, G13]**; other mobs do not target it; it never makes the game's griefing check (so it never names itself a cause to Heddle's watch); **not saved with its chunk**: the checkpoint holds each pest's type, position, health and eating progress, and Trellis makes them again whenever the plot's chunks load (an unload removes them by itself, their types being never saved **[9b]**) and removes them when the stint ends **[stint]**; their goals stop while nobody holds the plot **[C5, stint]**.
- **Arrivals:** a pest crawls out of an edge tile **[spec 15]**, one group every `pest_interval` seconds (the tier's data), multiplied in a defence; at most `pest_cap` alive.
- Test: plain tests (eating time; the filter's verdict for every damage source in a list, and on the edge); test world: each type spawned on a test board, walking to a plant and eating it in the stated time; the filter against a sword, an arrow, lava, a TNT and a wither's attack (nothing), the fist (1), the fist on the edge (1) and `/kill` (removed); a server restart making no double; the session unheld freezing them.

## Weeds

"A weed can have fertility (rate of spread), health (number of scythe uses to clear), and damage (rate at which it dehydrates adjacent plants. A weed can spawn on any empty tile." **[spec 14]** "weeds should break through" **[spec 15]**.

- **A weed type** (data) gives `fertility` (seconds between spreads), `health` (scythe uses) and `damage` (extra seconds a second taken from each cardinally adjacent plant's water timer). Easy, medium and hard weeds **[answers]** are three types (starting data).
- **Spread:** every `fertility` seconds each weed puts a new weed on one random empty cardinal neighbour (an empty tile: soil, tilled or not, with nothing on it, edge or interior) **[spec 14]**; a weed on the edge spreads and is cut like any other **[answers 2]**.
- **Arrivals:** "Weeds can spawn on any empty plot, including the outermost edge" **[answers, G4]**: new weeds on random empty tiles of the whole board, one every `weed_interval` seconds for each 100 board tiles, counting at most 196 tiles (a 14 x 14 board), multiplied in a defence; the block placed with a short effect, breaking through **[spec 15]**. Where a tier has two or three weed types, its data gives their mix.
- **A weed cut** leaves its tile as it was beneath it, tilled or not.
- Test: plain tests (spread only to empty tiles; arrivals on the edge and the interior; the water timer's rate with 0 to 4 weeds around); test world: a weed spreading across a test board.

## Timers

"each difficulty tier has a timer. If the timer runs out, they lose." and "session duration scales with difficulty, as would the crossbreed chaining levels, so they balance in tandem." **[follow-ups]** Each tier's timer is in its data; starting values are in "Starting data".

- **The timer** runs on the world's game time from the moment the stint begins, held or not **[C13]**; Stint's deadline **[built]**. Everything else runs on the simulation's time, which moves only while a holder is present and the plot loaded **[C13]**, **[C5]**.
- Test: plain tests (the tier's timer, round and mechanics from the highest seed); test world: a timer running out while the plot is unheld and unloaded, resolved as a loss at load.

## A shared plot

"if multiple players can play at one plot while the charges are shared, that'd be awesome." **[follow-ups]**

- **Who:** up to 4 holders (data). Another player joins by using the gardening tool on the held plot while the party has room; leaving is walking away, logging out or dying, which ends only their own place **[stint]**.
- **Order:** acts are applied on the server in the order they arrive; two acts on one tile in one tick: the first applies, the second is refused with a reason and spends nothing.
- **Shared:** charges, mana and the seed hand **[C14]**. **Own:** each holder's radial menu, seed picker and mode.
- **What each sees:** the same board and pests (blocks and entities, sent by the game); the same timer, mana, charges and seed hand (Trellis's live view, "What is drawn").
- **The last to leave:** the simulation stops, the timer runs on **[C5]**; anyone may take it up again.
- Test: plain tests (two acts on a tile in one tick; a charge spent by one is gone for all); test world: two stand-ins on one plot, one leaving, the other playing on; a fifth refused.

## Failing, and what it costs

- **Two ways only:** the tier's timer running out before the win **[follow-ups]**, and the plot disturbed (C12 as built in Stint **[stintmod]**). No player can abandon it **[C3]**; a defended plant eaten or wilted is not a loss.
- **The cost:** the four seeds (already consumed), the session's mana and raised caps **[C18]**; the plot stays and its blocks become ordinary, as after a win **[C19]**. "we don't have to be the arbiters of griefing and trolls" **[C14]**: a friend's bucket fails it for all.
- Test: test world: water poured on a held plot and a block placed on it each fail the stint and tell every holder; a player and a pest walking across fail nothing.

## The plot afterwards

"The players can get rock deco, and harvest their actual fruits of labor. No harm." **[board and pests]** When the stint ends, won or failed **[C19]**:

- Every Trellis block turns `held` false: rocks and obstacles become decoration a pickaxe or axe breaks (dropping themselves); soil stays tilled or untilled Trellis soil (the edge's mark gone); grass becomes breakable like vanilla grass; plants become ordinary crops that grow by random ticks and drop their species' produce and seeds when harvested by hand **[C19]**.
- "Weeds and pests vanish after the stint" **[answers, G7]**: every weed is removed, leaving its soil, and every pest.
- The bred plant stays on its tile **[C19]**; it is an ordinary crop of its species from then on.
- Test: test world: after a win and after a loss, every Trellis block in the box has `held` false, no weed and no pest is left, a pickaxe breaks a rock.

## The species unlock

"A bred plant is a one-time species unlock, then farmed normally" **[stint, G2b]**; "Every species bred and defended in the session unlocks and can be brought to later plots." **[answers, G5]** On a win, every holder present **[C14]**, **[C19]** unlocks every species bred and defended in that session. An unlock is kept per player in Heddle's `PlayerData` **[built]**, kept on death. It lets the player bring the species' seeds to later plots and plant them as an ordinary crop; the bred plant's harvest gives its seeds.

- Test: plain test (the unlock's saved form); test world: two holders both unlocked with every defended species of a two-round session, a player who left before the win not.

# Starting data

Starting values in data, the author's to tune in play. Species names are this session's; the models are placeholders.

## Species

`water`, `growth`, `fertility` and `wilt` are in seconds of the simulation's time: `water` is the water timer (lower is thirstier), `growth` each of the three growth steps, `fertility` the time spent pollinating, `wilt` the time a dry plant lives (45 s for the species of tiers 1 and 2, 30 s from tier 3, where pests and weeds also take plants: at 30 s on tier 1 a sloppy player lost too often, mostly to pollinations stalled by a dry parent **[numbers 2]**). `hardiness` multiplies a pest's eating time. "Plot" is the plot size requirement, in tiles. A species with parents is a crossbreed; a plant of it is magical only where a session bred it (G21, F1 **[answers 3]**).

| Species | Tier | Parents | Plot | Difficulty | Water | Growth | Hardiness | Fertility | Mana |
|---|---|---|---|---|---|---|---|---|---|
| Dewcap | 1 | | 4 | 1 | 50 | 20 | 2 | 40 | 2 |
| Glimmerbean | 1 | | 4 | 2 | 45 | 20 | 1 | 45 | 3 |
| Thimbleroot | 1 | | 6 | 2 | 65 | 25 | 3 | 50 | 3 |
| Hushmoss | 1 | | 6 | 3 | 80 | 30 | 4 | 60 | 4 |
| Brindlewort | 2 | | 8 | 4 | 50 | 30 | 2 | 70 | 6 |
| Emberpod | 3 | | 8 | 5 | 40 | 35 | 3 | 80 | 7 |
| Saltreed | 5 | | 6 | 4 | 55 | 30 | 3 | 60 | 5 |
| Ghostcap | 6 | | 6 | 5 | 50 | 35 | 3 | 70 | 6 |
| Bramblethorn | 7 | | 8 | 6 | 45 | 35 | 4 | 75 | 7 |
| Owlclover | 8 | | 8 | 7 | 45 | 40 | 4 | 80 | 8 |
| Moonbell | 2 | Dewcap x Glimmerbean | 6 | 5 | 50 | 30 | 2 | 60 | 8 |
| Fernwhistle | 3 | Thimbleroot x Hushmoss | 8 | 6 | 70 | 35 | 4 | 70 | 9 |
| Sunthistle | 4 | Glimmerbean x Brindlewort | 8 | 7 | 45 | 35 | 3 | 80 | 11 |
| Ashblossom | 9 | Hushmoss x Emberpod | 10 | 8 | 55 | 40 | 4 | 90 | 12 |
| Wyrdrose | 10 | Sunthistle x Ashblossom | 12 | 10 | 45 | 45 | 4 | 100 | 16 |
| Starglass | 11 | Moonbell x Fernwhistle | 10 | 9 | 50 | 45 | 3 | 100 | 15 |
| Faerune | 11 | Wyrdrose x Starglass | 12 | 12 | 40 | 50 | 5 | 120 | 20 |

**The pair table** is the "Parents" column, unordered pairs to one child **[C17]**. **Paths:** tier 1, Dewcap, Glimmerbean, Thimbleroot, Hushmoss, one round by Moonbell or Fernwhistle; tier 2, Brindlewort with Glimmerbean and two others, one round by Sunthistle; tier 3, Emberpod with Hushmoss and two others, one round by Ashblossom (or Moonbell and Fernwhistle brought, by Starglass); at tiers 2 to 8 a set holding Dewcap and Glimmerbean can always take the quickest round, by Moonbell (about 225 s, against 295 s by Sunthistle and 367 s by Ashblossom **[numbers 2]**); tiers 5 to 8, the tier's base species with any pair of lower ones; tier 9, Ashblossom (brought) with Glimmerbean, Brindlewort and one other, two rounds by Sunthistle then Wyrdrose; tier 10, Wyrdrose (brought) with the same path; tier 11, Glimmerbean, Brindlewort, Ashblossom and Starglass (both brought), three rounds by Sunthistle, Wyrdrose, then Faerune. So tiers 9 to 11 ask for species bred earlier, which is what "can be brought to later plots" **[answers, G5]** is for. Ashblossom and Starglass carry tiers above their parents', so a tier-3 win unlocks a seed of tier 9 or 11: the starting data's way of making later tiers wait on breeding, as G19 (a) allows **[answers 3]**.

## Tiers

| Tier | Timer | Rounds | Weeds (mix) | `weed_interval` per 100 tiles | Pests | `pest_interval` | Defence x | Pest cap |
|---|---|---|---|---|---|---|---|---|
| 1 | 9 min | 1 | | | | | 3 | |
| 2 | 11 min | 1 | | | | | 3 | |
| 3 | 13 min | 1 | | | Nibbler | 40 s | 3 | 6 |
| 4 | 13 min | 1 | | | Nibbler | 40 s | 3 | 6 |
| 5 | 13 min | 1 | Creepvine | 40 s | Nibbler | 40 s | 3 | 6 |
| 6 | 13 min | 1 | Creepvine | 40 s | Nibbler | 40 s | 3 | 6 |
| 7 | 13 min | 1 | Creepvine | 40 s | Nibbler, Mothling, Swarmlet (2:1:1) | 30 s | 3 | 8 |
| 8 | 13 min | 1 | Creepvine, Thornrush (2:1) | 35 s | Nibbler, Mothling, Swarmlet (2:1:1) | 30 s | 3 | 8 |
| 9 | 22 min | 2 | Creepvine, Thornrush (2:1) | 35 s | Nibbler, Mothling, Swarmlet (2:1:1) | 30 s | 3 | 8 |
| 10 | 23 min | 2 | Creepvine, Thornrush, Strangleroot (2:1:1) | 30 s | Nibbler, Mothling, Grubling, Swarmlet (2:1:1:1) | 25 s | 3 | 12 |
| 11 | 33 min | 3 | Creepvine, Thornrush, Strangleroot (2:1:1) | 30 s | Nibbler, Mothling, Grubling, Swarmlet (2:1:1:1) | 25 s | 3 | 12 |

The Swarmlet joins tiers 7 to 9 by the author's G25 (a) **[answers 3]**; the ratios the table had left open (tier 9's and 11's weeds, tiers 8 and 9's pests) are as the tier above or below, which is what the second check assumed **[9a]**.

**The timers** are the second check's monotonic compromise: one crossbreeding round is about the same work at every tier from 1 to 8 (a prompt player wins in 222 to 367 s), so timers that grew through tiers 1 to 8 left the prompt player 56% of tier 3's and 27% of tier 8's; these keep the share between 33 and 47% and still grow with the tier, as "session duration scales with difficulty" asks **[numbers 2]**. In the starting data tiers 5 to 8 add hazards but no chain work of their own, since their base species are in no pair; the author wants crossbreeds unique to every tier once the real species are made (G23 **[answers 3]**), so segment 11's data gives them their own and the timers are checked again then.

## Pest and weed types

| Pest | Grade | Movement | From tier | Speed (blocks/s) | Health | Strength | Pattern |
|---|---|---|---|---|---|---|---|
| Nibbler | Easy | Walking | 3 | 1.5 | 2 | 1 | Plain |
| Mothling | Medium | Flying | 7 | 3 | 1 | 1 | Flee |
| Grubling | Hard | Burrowing | 10 | 1 underground | 3 | 2 | Plain |
| Swarmlet | Medium (G25 (a) **[answers 3]**: a swarm is a pattern any grade may carry) | Walking, in threes | 7 | 2 | 1 | 1 | Swarm |

| Weed | Grade | From tier | Fertility (s) | Health | Damage |
|---|---|---|---|---|---|
| Creepvine | Easy | 5 | 60 | 1 | 1 |
| Thornrush | Medium | 8 | 40 | 2 | 2 |
| Strangleroot | Hard | 10 | 30 | 3 | 3 |

## The arithmetic, under the author's rules

Checked by an analyst's simulation of the rules above in 1-second steps, with pests that walk from the edge and eat, and a player who walks and reaches (100 boards a tier, 40 to 60 a variant, 200 for tier 1's sloppy players; the trowel, the use of fairy rings, pathing round rocks, a party and the time menus take not modelled) **[numbers 2]**. The first check's figures were for rules since replaced **[numbers]**.

**The author's three rules hold.** Nothing a player buys shortens a defence or a pollination: the floor that no mana moves (pollinations and magical growth) is 133 of a prompt player's 222 s at tier 1, 383 of 522 s at tier 9 and 633 of 846 s at tier 11. Raising the can to 8 (100 mana) moves no tier's finish by more than 20 s; spares spent on boosts, by 8 s or less. Dryness keeps its teeth where weeds press: 18 to 37 waterings a minute at tiers 10 and 11. This holds only with two things said, now said above: a spare is used once and never refills, and watering never shortens a pollination **[numbers 2]**.

**Each tier, won and lost** (the starting data's sets on a 10 x 10 interior; medians in seconds; the check ran the earlier, untouchable edge, which mattered only from tier 10, and the tier-11 prompt range is over its three fixes to that edge; "Prompt share" is the median against the timers as now proposed):

| Tier | Path | Prompt player | Slow player | Timer | Prompt share |
|---|---|---|---|---|---|
| 1 | Moonbell | 222 | 318 | 9 min | 41% |
| 2 | Sunthistle | 295 | 393 | 11 min | 45% |
| 3 | Ashblossom | 367 | 450 | 13 min | 47% |
| 5 | Sunthistle | 294 | 393 | 13 min | 38% |
| 8 | Sunthistle | 278 | 375 | 13 min | 36% |
| 9 | Sunthistle, then Wyrdrose | 522 | 645 | 22 min | 40% |
| 10 | Sunthistle, then Wyrdrose | 540 | 682 | 23 min | 39% |
| 11 | Sunthistle, Wyrdrose, Faerune | 792 to 802 | one win in time, under the untouchable edge | 33 min | 40% |

The prompt and slow times are the check's medians. **Won in time** was counted against the timers the check read (8 to 40 minutes), so against the shorter timers now proposed for tiers 6 to 11 (13, 13, 13, 22, 23 and 33 minutes against 14, 16, 17, 26, 28 and 40) its shares of runs won are upper bounds: the slow tier-10 player won 60% under the untouchable edge and 72% under fix (b), both against 28 minutes **[numbers 2]**. "Slow" is the check's player looking every 6 s from the first minute, not the scripts' built-in `slow` profile; the player options `'{"every":6,"start":60}'` match it (the scripts' `README.md`). **With the edge weeded like the rest** (the author's later answer), reruns of the check's scripts in a scratch copy, 40 boards each against the check's timers: a prompt tier-11 player won 40 of 40 in time (median 793 s; 30 of 40 for the untouchable edge in the same run); a slow tier-10 player won 22 of 40 (median 650 s), against 21 of 40 for the untouchable edge and 29 of 40 under fix (b) in the same runs, which reproduce the check's 60% and 72% within the noise of 40 boards. So weeding the edge does not lighten tier 10 for a slow player as fix (b) did: the edge's weeds still spread along it and inward, and must be cut. The losing runs were not traced, so how many losses are the design's and how many the simulated player's is not known.

- **Tier 1 is won comfortably by a newcomer:** a player who looks every 5 to 15 s and waters what is due wins every time, in 280 to 371 s. **It is lost** by never watering (every time), and by a sloppy player (looking every 15 to 30 s, or missing a quarter of acts), who wins in time 25 to 100% of runs with `wilt` 45 and a 9-minute timer. The sloppy player loses mostly to a stalled pollination, not to wilting: a pollinating Glimmerbean dries 22.5 s after watering, and one 42.5 s pollination took 281 s for a player who watered only what looked dry **[numbers 2]**.
- **Pests are trivial or fatal:** an attentive player lost no plant to them in any run (a walker takes 4 to 40 s to eat, and the plants sit three tiles in); they cost about 8 points of the player's busy time at tier 10 (52% against 44%). A player who ignores them loses every tier: at tier 3, six Nibblers eat all eight plants by about 150 s **[numbers 2]**.
- **Weeds bite late:** a player who never scythes, otherwise prompt, still won tiers 5 and 8 every time in time (against the check's 13 and 17 minutes; tier 8's is now 13, so an upper bound there; tiers 6 and 7 not run), tier 9 in 97% of runs, tier 10 in 82% and tier 11 in 5%, at tiers 5 to 9 because the session ends before spreading matters (choice G24) **[numbers 2]**. A player who never scythes cuts nothing on the edge either, so these figures stand with the edge now touchable.
- **Large plots:** at tier 11 a 24 x 24 interior took arrivals of about 12 weeds a minute (36 in a defence) when they were counted per 100 board tiles, and prompt players won in time 53% of runs; counting at most 196 tiles, with fix (b) on the edge, they won every time, at 798 s **[numbers 2]**. The touchable edge was not rerun on a large plot.
- **The combined difficulty** sets nothing for now **[answers 2]**; had it scaled the board, the check found a prompt player's finish moved by 7 s or less, and a slow player's tier-10 wins fell from 58% to 30% at the top of the scale **[numbers 2]**.
- **The seed hand and mana** (2 seeds each, 10 mana) do not bind a player who loses nothing (the first brush at 89 s at tier 1, 154 s at tier 10); after losses they do: the tier-11 stalls the check saw (9 to 15%, under the untouchable edge) ended with too little mana for Faerune's 72 and no seeds **[numbers 2]**.
- **A pest's speed** is the data's blocks a second of steady travel on the board's ground, set through vanilla's own relation and measured in the game **[9a]**: a probe pest sent down a dry, flat 60-block run, its position read each second after 20 ticks of settling, at modifiers 0.5, 1 and 2. Walking and burrowing pests went 0.675, 2.698 and 10.79 blocks a second (the same every second): square in the modifier, as vanilla's ground movement is. Flying pests went 0.865 and 1.73 (linear), and vanilla caps them at 3.11, which the data's `speed` then stops at. The server held 50 ms a tick; the host rows' speed watch checks it on a board.

## What the second check changed

From [the second check](../../reference/research/2026-12-12-garden-numbers-check-2.md), its scripts kept in [`prototypes/garden-numbers/`](../../prototypes/garden-numbers/):[^numbers2] the timers set to its monotonic compromise (finding 1); the edge's siege (2), since answered by the author: the edge's weeds and pests are dealt with like any other; weed arrivals counted over at most 196 tiles (3); its within-tier scale (9), since set aside by the author ("B for now"); a spare used once and never refilled, and watering never shortening a pollination, both said (4); only a seed bred in the session starting a defence (5); 9a's "never scythes" test limited to tier 11, and choice G24 (6); `wilt` 45 for the species of tiers 1 and 2 and tier 1's timer at 9 minutes (8); the quickest round at tiers 2 to 8 noted (11); choice G23, for tiers 5 to 8's work (1). Not changed: the author's three rules, which hold (4). The figures above are the check's, on these rules except where it says otherwise and except what the author placed since: it ran static obstacles from tier 8, fairy rings from tier 4 and spare charges from tier 2, where the author has since put them at tiers 1, 2 and 5, and its untouchable edge; the rerun of its scripts with the page as it now stands is 9a's first plain test.

# The cut: Trellis's core and its wiring to Stint

"The middle way for the garden sounds good." **[middle way]** The vein's play stop still gates Stint's live sessions (segment 8) and Trellis's wiring to Stint; Trellis's own core may be built once this contract exists.

## What segment 9a builds (the core, buildable now)

Everything that is the garden's game, with no call to Stint's live sessions, as one mod in the suite's build:

1. **The mod's frame,** as `suite/README.md`'s "Adding a mod" lays out since B-144 **[suitebuild]**: `suite/trellis/` (`gradle.properties` with `mod_id=trellis`, `mod_name=Trellis`; `build.gradle` with `implementation project(':heddle')` and `implementation project(':stint')`; `neoforge.mods.toml` requiring Heddle and Stint; the entry class in `dev.acemagex.trellis`; `api/package-info.java`; a `README.md`; `schemas/kinds.json` with a schema per data file, each kind marked `"packLater": true` since the pack's Trellis data comes only in segment 11, and, for `tools/suite-schemas.js`, at least one marked example per kind in the mod's docs and three refused fixtures per kind); `trellis` on `suite/settings.gradle`'s include line; one `SUITE_MODS` line in `tools/suite.js` with `requires: ['heddle', 'stint']`. It names nothing of Stint in 9a.
2. **Data loaders and schemas,** under `data/<namespace>/trellis/`: species (the seven properties, `tier`, `wilt`, model name, produce), the pair table, pest types, weed types, tiers (mechanics introduced, timer, rounds, rates, mixes, shares), prices and charge settings. Load checks: a child whose parents are missing; a pair listed twice; a child's tier below a parent's (a warning); a tier with no path to its round from any four species of its tier or lower (a warning).
3. **The rules** (`dev.acemagex.trellis.core.rules`), plain Java: the board generator; `GardenSession` and every act and tick (charges each on its own timer, mana and purchases, planting, growth, water, wilting, the fist's harvest, rings, spares used once, the brush, pollination never sped, rounds, magical crossbreeds, defences started only by a seed bred in the session, weed arrivals (counted over at most 196 tiles) and spread with the edge's rule, pest arrivals, pest reports, the timer's verdict when told, the end); the checkpoint's and the view's codecs; the begin check (four different species, the tier, a reachable round).
4. **The world side** (`dev.acemagex.trellis.core.world`): the six tile blocks with their states and `held` rule and their conversion to ordinary blocks; the gardening tool with its modes, staking (a corner pair, the outline drawn through Heddle's scenes), the begin screen's server side and the release-or-hold rule's server half; the three pest entity types, their goals, their damage filter, their making again from a checkpoint; the test host.
5. **The test host** (`-Dtrellis.test=true`, `/trellis test begin|tick|end`): runs a session on a staked plot with no Stint, placing blocks itself, so the whole game is played in the test world before Stint's live sessions exist.

Not in 9a: the wiring (9b), the screens, models and renderers (10), the pack's real species and tiers (11).

**As built in Trellis 0.1.0 (B-163)** **[9a]**: the items above, from a signatures sketch an analyst checked (`suite/trellis/docs/api-sketch-0.1.md`, whose section 14 lists its findings). Four pieces of item 4 moved to segment 10, being client input or drawing: the staking outline through Heddle's scenes (0.1.0 tells the corners in chat); switching modes by sneak and scroll (0.1.0: sneak and use the tool in the air); the release-or-hold input and the seed picker (0.1.0: a click is an act on use; any mode on an empty tilled tile plants the first seed in the hand, bred ones first; the brush and the trowel take a first tile, then a second); and the begin screen (0.1.0 begins through the test host's command, taking the four seeds from the player). The test host keeps its boards in memory, keeps the tier's timer on the world's clock, saves and resumes a board through its checkpoint (`/trellis test restart`) and keeps unlocks in memory only; 9b keeps them in Heddle's player data. The pests are drawn with vanilla's silverfish and endermite models and textures, and the tiles with vanilla textures: placeholders, no new art. The pests' goals, played on a server by the test host's world rows (B-169; `suite/trellis/docs/testing.md`, section 4) but not yet seen in a game: each goes for the nearest plant and eats beside it, and a swarm for the plant nearest its centre, all of it the same one (the Goals line above); a fleeing pest runs from a player within 3 blocks to an interior tile, never off its board; a swarm keeps within 2 blocks of the mean of its type's pests on the board; a burrowing pest surfaces to eat and goes under again whenever it moves off its plant, whichever pattern moves it, and the moment its meal ends. The test host holds a board while a holder is within 16 blocks of it, and its party counts the holders present, so one who left frees a place. A board is staked only where both corners are on the ground itself, at one height. Mana keeps its fractions, as the harvest gives them, and is shown rounded down. Small choices this page left open, made by the sketch: a pest's meal counted as a share (a pollination ending mid-meal changes only its rate, and leaving the plant starts the next meal from nothing), a bred seed planted at its highest round, a ring tile never starting tilled, the generator's order (blockers first, each kept only if every open tile stays reachable from the edge).

## The wiring (waits for Stint's live sessions: segment 9b)

- **The live mechanic:** a class implementing Stint's `LiveMechanic<TrellisSettings, GardenState, GardenAct, GardenView>` **[built: api/LiveMechanic.java]** that adapts Stint's `LiveContext` to the host below.
- **The party** (`party` from data), joining through `Stints.touch`, and the activity per holder (Stint's).
- **The zone's watch and expected blocks** through `LiveContext.place` and `setExpected` **[built]**.
- **Sending live views** through `LiveContext.send`, and Trellis's client receiving them through Stint's client half.
- **The beginning** (`Stints.begin` on the staked plot, the session's length set from the tier), **the deadline** (the tier's timer: a loss), **the end** (the plot made ordinary, weeds and pests removed, the unlocks given to holders), **failing** (`failStint`).
- **The target and sequence files** for the plot (`heddle:zone` with `max_size` `[26, 3, 26]`, one `stint:live_session` step).

**As built in Trellis 0.2.0 (B-211)** **[9b]**, from a sketch an analyst checked (`suite/trellis/docs/api-sketch-0.2.md`), on Stint 0.9.0. The garden is the live mechanic `trellis:garden` on the target file `trellis:plot` and the sequence `trellis:garden`, both in Trellis's jar; `dev.acemagex.trellis.wiring` is the only package that names Stint. Where it adds to the list above:
- **The party** is Trellis's own setting `party`, not the sequence's. A friend joins with the gardening tool in either hand.
- **Beginning** (`GardenBegins`, what segment 10's screen will call) refuses, with nothing changed: a player more than 8 blocks from the plot, a plot that may not be staked, a set that cannot reach its round, **a crossbreed the player has not unlocked** ("The species unlock"), and seeds they do not carry. The seeds go only once the garden has begun.
- **The unlocks** are kept on the player in Heddle's `PlayerData`, through death.
- **A client may send two acts only,** a purchase and a planting within reach; clicks and hits are made on the server.
- **A garden whose data is gone** as its plot loads (its tier, or a species, weed or pest type it names) stands still whole, goes on if the data comes back, and is lost in good order when its timer runs out. A garden that runs keeps the rules and numbers it was made with through a `/reload`, but for `party`, read as it is now: a smaller one sends nobody away and lets nobody more in.
- **A plot that was a garden can be staked again** once what stands on it is cleared: the ground asked for is the block tag `#trellis:plot_ground`, dirt and Trellis soil **[answers 4]**. And a garden is begun and joined in survival only **[answers 4]**.

## The boundary, as an interface

The core names nothing of Stint; the wiring is a thin adapter. An architecture test in Trellis's own tests refuses any `dev.acemagex.stint` name in the core's packages. `tools/suite.js check` does not: its rule 2 lets a mod that requires Stint name `dev.acemagex.stint.api` from any package, and it has no rule per package **[suitebuild]**; 9a writes Trellis's own test, and adding a per-package rule to the tool is not 9a's work.

The core has two layers. **The rules** (`trellis.core.rules`) are plain Java in Trellis's own types (tiles by board coordinates, tile states, pest states, species): no Minecraft world and no Stint, so plain tests with no game drive them through a fake host. **The world side** (`trellis.core.world`) needs the game: the tile blocks, the tool, the pest entities and the test host; it turns the rules' tile changes into block states at real positions, their pests into entities, and the pests' goals into reports back to the rules; it is tested in the test world. Stint's adapter (`trellis.wiring`, segment 9b) implements the same host by wrapping the world side and `LiveContext`.

```java
// trellis.core.rules: the game's rules. Plain Java and Trellis's own types; no Minecraft world, no Stint.
public final class GardenSession {
    static GardenSession begin(BeginInput in, GardenHost host);   // four species, the board's size, the tier, the combined difficulty, the board's seed; generates the board and places every tile through the host
    static GardenSession resume(GardenState checkpoint, GardenHost host);
    void tick();                                  // one tick of simulation time; called only while held and loaded
    ActOutcome act(UUID player, GardenAct act);   // applied, or refused with a reason (nothing spent)
    void pestReport(UUID pest, PestReport report); // from a pest entity's goals: moved, began eating a tile, ate it, was hit
    void timerRanOut();                           // the tier's timer: the loss
    void end(EndKind kind);                       // won or failed: tiles made ordinary, weeds and pests removed
    GardenState checkpoint();                     // the whole state, for the record (never sent)
    GardenView view();                            // what clients are shown: mana, charges and caps with each charge's refill, seed hand, defence, round reached
}

// What the rules ask of whoever runs them: a fake in plain tests, the world side's test host in the test world, Stint's live session later.
public interface GardenHost {
    Set<UUID> holders();                          // online holders now
    void place(Tile at, TileState state);         // a tile change; the world side makes the block and has the zone's watch expect it
    void spawnPest(PestState pest);               // the world side makes the entity (and again after a chunk load)
    void removePest(UUID pest);
    void send(GardenView change);                 // at most a few a second; coalesced by the rules
    void win(Set<UUID> holders);                  // after the unlocks are given
    void fail(String reasonKey);
}
// Randomness comes from the board's seed in BeginInput, kept in the checkpoint, so a resumed board draws as it would have.
```

**What each side tests:** the rules' plain tests (on a fake host) and the world side's test world (on its test host) play every rule, including a full tier-1 session by a stand-in; the wiring's tests check only the adapter: that Stint's tick, acts, deadline, party, checkpoint and end reach the core as the test host's did, against Stint's released jar (Stint's discipline **[stint]**).

# What Trellis asks of Stint

For Stint's live sessions release (segment 8), each with why. "Exists" is read in Stint's api, unchanged in this part by 0.2.0 **[built: suite/stint]**.

| # | Need | Why | Today |
|---|---|---|---|
| S1 | **`LiveMechanic.tick` called once a server tick while at least one holder is online in the session and every chunk of the zone is loaded; never otherwise** | The simulation's time is the garden's clocks **[C13]**; it must stand still when unheld **[C5]** | Declared, not called |
| S2 | **The session's length set by the mechanic when it begins** (a default hook returning ticks, or `LiveContext` setting the deadline once) | The tier, and so the timer, comes from the four seeds the player picks; the sequence's `length` is fixed in data before the seeds are known | `length` is a data quantity only |
| S3 | **Default hooks:** begun (with the acting player, before the first tick), holders changed, the zone's chunks loaded and unloaded, and ended (completed or failed, **with the last checkpoint**, the zone still placeable) | The board is generated at begin; pests stop or move with the party; pests are made again at chunk load and removed at unload; the plot is made ordinary at the end | Planned for segment 8 as default methods |
| S4 | **Acts reach `LiveMechanic.act` from any holder,** from a client (`stint:act`, at most 1 KiB) and from the server (`Stints.act`), in arrival order | Tile clicks arrive as block uses on the server; the radial menu's purchases and the seed picker's choice come from the client | `stint:act` and `Stints.act` exist; the live session's routing is the stub's |
| S5 | **Checkpoints** written at Stint's own moments: when the last holder leaves, when the zone unloads, before the world saves; and `LiveContext.checkpoint()` on demand | A crash or a restart resumes the board as it was; pests are made again from it | `StepFormat` and `checkpoint()` exist; Stint's own moments are segment 8's |
| S6 | **Live changes sent** to every player watching the zone, holders or not, and **a full view to a player who starts watching** (a default `view(checkpoint)` hook giving one `L`), never the checkpoint itself | The checkpoint holds the random state and timers clients should not get; a watcher joining needs mana, charges and the seed hand at once | `send` exists, sends nothing; `stint:live` and the client's `LiveClient` are segment 8's |
| S7 | **A capped party** (`Party.upTo`, Trellis's 4): each holder an activity around the zone; joining by a touch while there is room; one leaving while the others play on | "if multiple players can play at one plot while the charges are shared" **[follow-ups]** | `Party` exists; one holder admitted |
| S8 | **Idleness that suits a garden:** a holder who stays within the session's distance is not ended for idleness while the session is live (or `touch()` per holder, which the mechanic calls for every holder in range) | A player watching plants grow acts nothing for a minute; 1,200 idle ticks would end them **[built: Sessions.IDLE_TICKS]** | Idle time is a constant; `touch()` covers only the acting holder |
| S9 | **`place` and `setExpected` callable from begin, tick, act and the hooks,** about 1,400 at a begin (a 26 x 26 box, two layers) in one tick | Generation places the whole board; every tile change must be expected **[stint]** | On `StepContext`, so on `LiveContext`; its use from a tick is segment 8's |
| S10 | **Completion with no acting player** (`pass` from a tick) and **failing** (`failStint`) from a tick or a hook, each running the ended hook | The win happens in a tick (a plant reaching stage 3); the loss at the deadline | `failStint` and the deadline exist; `pass` from a tick is untested |
| S11 | **The yield is the mechanic's to share:** the sequence carries no outcomes; the mechanic gives the unlocks to `holders()` before passing | "every holder present at the win receives the unlock" **[C14]**; Stint's own yield goes to the resolving player **[stint]** | `holders()` exists |
| S12 | **The deadline while unloaded** resolved at load as a loss, the ended hook run when the zone next loads | The timer runs regardless **[C13]** | Deadlines across unloads exist; the ended hook does not |

## What Stint 0.9.0 gives, need by need

Read in Stint 0.9.0's code before the wiring was written (B-211, 2026-12-16; `api/LiveMechanic`, `LiveContext`, `Stints`, `StintRecords`; `run/Engine`, `Lives`, `Sessions`, `Zones`) **[9b]**. **All twelve are there, and nothing more is asked.** Where what it gives differs from what the table above asked, or says more:

| # | Given | What differs, and what the wiring does about it |
|---|---|---|
| S1 | Yes | "Loaded" is the whole watched box, loaded **and** compared with its expected blocks since. Far chunks can stop being loaded with no unload told: the session then stands still and `unloading` is not heard, so a pest may not take "the session cannot be read" for "the garden ended" |
| S2 | Yes, `setLength`, once, in `begun` only | The sequence still needs a `length` of its own (the load refuses a live session without one): the garden's is a cap that `begun` always replaces |
| S3 | Yes: `begun`, `holders`, `loaded`, `unloading`, `ended` | `unloading` may change nothing in the world, and nothing is asked of it: the pests' entity types are never saved, so the unload itself removes them. `ended` is not called by `/stint prune`, for a checkpoint that cannot be read at all, nor for a garden not in memory that is reset while its sequence does not load (after a restart or an unload with the data broken): the plot's tiles then stay held, and from 0.2.0 they break by hand where no garden stands. `ended` may come with no `loaded` before it (a plot changed while nobody watched it). `holders` is not called for the beginner, nor for anyone at the end |
| S4 | Yes | A client's acts come from a bucket of 20, refilled one a tick. An act is refused while any part of the plot is not loaded, and from inside another call on the same garden. `Stints.act` answers `Taken` once the mechanic has seen the act, even when the garden's rules refuse it: the rules' reason goes to the player through `ctx.refuse`. And every act type a codec can carry may come from a client, so the garden's codec carries only what a client has reason to send: a purchase and a planting |
| S5 | Yes, and the server stopping too | The checkpoint is kept by reference (open question 7), so the live session itself is what Stint holds, and it is turned into `GardenState` only when Stint writes it |
| S6 | Yes | At most 4 KiB a view and `changes_per_second` a second (4 unless the file says otherwise, which is the rules' own every 5 ticks). The tier's timer is not in the view: a client reads the step's deadline from Stint's record |
| S7 | Yes | A holder keeps their place within **8** blocks of the plot (the test host had 16), and only in **survival**: a player in creative can neither begin a garden nor join one. `mayJoin` is the mechanic's: the garden asks for the gardening tool in either hand |
| S8 | Yes: a live session's holder has no idle limit | None |
| S9 | Yes | Up to 2,028 blocks at a begin, not 1,400: layer 2 is cleared as well. `place` sets a block with no neighbour or shape updates, and nothing about its block entity: the garden writes a plant's species after it. Measured (2026-12-16, a bare server, a 26 x 26 board): 7 to 13 ms in the tick, 83 ms for the first garden after the server started |
| S10 | Yes, both | A pass with no acting player is finished by the first holder who is alive and in survival; with none, the stint waits, won, for the next touch, by any player in survival, the tool in hand or not. Until then a disturbance still fails it; the unlocks were given at the win |
| S11 | Yes | None |
| S12 | Yes | At the load `loaded` is heard first and then the deadline, so pests are made and usually removed within one tick; one not yet seen by the level goes by itself a few ticks later |

**Begin arguments** (`Stints.begin` with `args`, not in the table): how the four species and the board's seed reach `begun`.

**World acts** (`Stints.worldAct`, not in the table): how a pest's report reaches the rules. Refused while nobody holds the garden, so a pest removed by `/kill` on an unheld plot is made again when somebody takes the plot up.

**Considered and not asked:** the seeds as Stint inputs. Stint's `input` draws one item or tag in a count **[built: data-formats.md]** and cannot ask for four different species; the seeds never come back, won or failed; so Trellis takes them itself at begin and keeps their species in its checkpoint. **Not needed:** anything about the board's tiles in the summary: they are blocks. The author's answers change none of these needs.

# What Trellis asks of Heddle

Nothing new. What it uses exists in Heddle 0.10.0 **[built]**: `heddle:zone` and its `ground` condition and `max_size`; the zone watch with `place` and `setExpected`; scenes for the staking outline and short-lived effects; the effect slot; `PlayerData` for unlocks; the weighted pick for summons; the HUD row for the tool's mode and charges; a describer (H4) for a seed's properties, which Qualia formats **[C17]**. One known fault touches it: the watch compares fluid types by identity, so a source forming or water flowing inside a held zone is a disturbance; already queued for Heddle's next release **[heddle]**. The plot holds no water by its own doing (the watering can changes a plant's timer, not a block), so the fault matters only where water flows in, which fails a plot anyway.

# What is drawn, and by what

| What | Drawn by |
|---|---|
| The tiles (soil, rings, the edge, rocks, grass, weeds, plants by stage, obstacles) | The game, as blocks; plants and weeds by species or type from data (a block entity renderer or model data, segment 10's choice) |
| Pests, their emerging and eating | The game, as entities, with Trellis's renderers |
| The staking outline; a tile's change played briefly (a rock cracking, a weed breaking through, a harvest's burst, pollen, a plant wilting) | Heddle's scenes and effect slot **[built]** |
| The radial menu, the seed picker, the begin screen | Trellis's own screens on its client |
| The timer, mana, charges and caps with each charge's refill, the seed hand, the defence | Trellis's live view, drawn on Heddle's HUD row and in the menu |
| A seed's properties and tier in its tooltip | Heddle's describer, in Qualia's colours **[C17]** |

**Placeholders the author replaces** (kinds; each file listed by path in segment 10): the gardening tool (one model, a texture per mode); soil (untilled, tilled, ring, edge); three rocks; two grasses; a weed model per weed type; a plant model per species and stage (4 stages), with a wilted look; three obstacles; a seed item texture per species; a model and texture per pest type, with an emerging and an eating animation; the menu's icons; effect files. Sounds are the author's alone.

# Segments

| # | Segment | Waits for | Model, effort |
|---|---|---|---|
| 9a | **Trellis's core:** "What segment 9a builds" above | This page merged (B-144's tools are merged) | Opus, xhigh |
| 9b | **The wiring:** the live mechanic, the party, the zone's expected blocks, live views, begin, deadline, end, the plot's target and sequence files | 9a; segment 8 (Stint's live sessions, which wait for the vein's play stop) | Opus, high |
| 10 | **The client:** the radial menu, seed picker and begin screen; the release-or-hold input; the HUD row; tile and pest renderers with placeholders; transitions | 9a (formats, and the test host's view to drive the screens); Heddle 0.10.0 | Opus, high |
| 11 | **The pack's data:** species with tiers, pairs, pests, weeds, the eleven tiers, prices; loot for the plot afterwards; the tool's recipe left out (progression put off **[C6, stint]**); placeholders listed | 9a's formats | Sonnet, xhigh |
| 12 | **The garden's play stop** | 9b, 10, 11 | The author |

**9a's tests, recut for the author's rules:**

- **Plain tests:** every "Test:" above, among them: the tier from the highest seed; tier 1's board dirt and decorative obstacles only, and each tier's mechanics appearing exactly at its tier (rings at 2, the trowel at 4, spares at 5); the combined difficulty changing no board; each charge refilling on its own timer (two spent together both back after one `refill`); a raise adding one charge and nothing else; every watering of an ordinary plant speeding it, never one the session bred (a crossbreed brought in is ordinary); wilting at `wilt` and saved a second before; the fist harvesting a group; no till, planting or trowel move onto the edge, and a cut and a hit there allowed; rounds through three; a tier-9 win needing two rounds and a tier-11 three; the unlocks of every defended species.
- **A scripted session per tier from the starting data,** with the numbers check's scripts (`prototypes/garden-numbers/`) updated to the rules above and rerun as plain tests: a prompt player wins tiers 1, 5, 9 and 11 within the shares the arithmetic gives (about 36 to 47% of the timer; tier 11 with the edge weeded like the rest, as the author answered); a player who never waters loses tier 1; a player who ignores pests loses from tier 3; a player who never scythes loses tier 11 in most runs (the check: 5% won; 82% at tier 10, so no loss is asserted there, and none earlier: the author kept weeds gentle, G24 (a) **[answers 3]**); a brought crossbreed starts no defence; nothing bought shortens a pollination or a magical crossbreed's growth. A loss counts only after a trace (the scripts' `README.md`).
- **Mutants** of the suite's kind; **the test world** on the test host: a full tier-1 session by a stand-in, a tier-5 session with weeds, each pest type, the filter's sources and the edge, a restart with no doubled pests, the plot afterwards; **the bare server.**
- **9b's tests:** the adapter's rows against Stint's released jar (tick only while held; acts from two holders; a checkpoint across a restart; the deadline while unloaded; a disturbance; completion from a tick); the bare server.
- **Only a real client shows:** the tool's feel (a click against a hold), the menu and picker, how a board reads, pests surfacing and fleeing, shaders on and off, a friend's view.

## The play stop's question and page

**The question:** after four plots (a tier 1 alone, a tier 5 with a friend, a tier 9 for two rounds, and a tier 5 left to the weeds on purpose), do you want to stake the next one, and which part of a session dragged or rushed?

**The page** (segment 12 writes it): set-up (the pack's seeds, a staked plot in survival, a friend on the joinable server); the steps: staking and beginning (the tier shown from the highest seed); tilling, planting, watering, wilting, harvesting groups with the fist; the radial menu's every purchase; a fairy ring; pollinating, a magical crossbreed's defence; pests of each kind, a pest hit on the edge, and a sword, an arrow and lava doing nothing to them; weeds cut on the edge; two players sharing charges, one leaving; water poured on a held plot failing it for both; walking across it failing nothing; the timer running out; the plot afterwards (a rock broken for decoration, a plant harvested, no weed left); the unlocks; shaders on and off. Then the question.

# The author's choices

**The mod is renamed Trellis (the author, 2026-12-12: "Trellis is nice. Start Lode's build.")**, since the name Furrow is taken on Modrinth by an unrelated mod. Mod ID `trellis`; the rename is made on `task/B-163` before the mod is merged or installed, so nothing saved carries the old name. Where this page and the record quote him on "Furrow", the words stay as he said them.

**On which overrides a species may carry for "magical" (2026-12-12, the fourth round; `reference/research/2026-12-12-author-answers.md`, question 66; B-163):** "Can we not just have the stint itself apply a "doesn't respond to water acceleration" tag to each crossbreed plant's tile in the game?" So "magical" is a mark the stint puts on each crossbreed plant's tile when it is bred, not a property of a species.

**The author's answers to this page's seven (2026-12-12, the third round; word for word in `reference/research/2026-12-12-author-answers.md`, questions 57 to 63; being worked into the page by the session building 9a, B-163):** decorative obstacles from tier 1 that cannot be cleared, tier 1 still only dirt to till; the first crossbreeding round from tier 1, with tiers 9 and 11 as further rounds; **G23:** "What do you mean? There should be crossbreeding options that are unique for every tier, once we actually implement the plant species." (so every tier gets crossbreeds of its own when the real species are designed; the placeholder data of the first build may stay thin); **G24:** weeds stay gentle, "A is fine for now."; **G19:** each species states its own tier in data, a crossbreed's at least its higher parent's; **G21:** ""magical" plants are any crossbreeds within a session. Those species are standard for sessions they are used a normal seed in, and in the world, unless specified." (so a crossbreed is magical only in the session that bred it, and a species may be marked otherwise in data); **G25:** fleeing comes with the medium pests at tier 7, and a swarm is a pattern any grade may carry.

**The author's answers of 2026-12-12, later the same day** (to the plan session's consolidated list; word for word in `reference/research/2026-12-12-author-answers.md`; worked into this page by B-153): at tiers 1 and 2 dryness and the timer are the whole challenge; the outer edge cannot be planted or tilled, but weeds and pests on it can be dealt with; tier against combined difficulty: "B for now" (only the tier matters); and on the systems his tier list had not placed: "Fairy rings can come in with small rocks at tier 2. Static obstacles are present from the beginning. They will present as simple decoratives. Crossbreeding is the whole point, so it's present from the beginning. Flying pests are medium pests. Burrowing pests are hard. The trowel can be introduced at tier 4. Spare charges can be introduced at tier 5." A mob standing on a plot, and a gas or fire drifting through a plot's air, stay as Stint has them.

Only what is still the author's, most consequential first. Each has options and a recommendation. The answers to G1 to G15 are under "The author's words"; the numbers continue from them.

**Answered since this revision was drafted** **[answers 2]**: G16 (the edge: dealt with like the rest, never planted or tilled), G17 (only the tier, "B for now"), G18 and G20 (the systems and the pest grades, placed in "The eleven tiers"), G22 (no threat added at tiers 1 and 2). **And in the third round** **[answers 3]**, worked into the body by B-163: G19 (a); G21, which the author answered in words of his own, nearest (b), and then made a mark on the tile (B-163's F1); G23, crossbreeds of its own for every tier once the real species are made, which is (b) for segment 11; G24 (a); G25 (a). **Nothing below is open;** the options as they were put stay for the record:

**G23. The work of tiers 5 to 8.** One crossbreeding round is about the same work at tiers 1 to 8, and tiers 5 to 8's own species (Saltreed, Ghostcap, Bramblethorn, Owlclover) are in no pair, so those tiers add hazards but no breeding of their own **[numbers 2]**. "session duration scales with difficulty, as would the crossbreed chaining levels" **[follow-ups]**.
- (a) **Keep it: tiers 5 to 8 are harder by their hazards, their timers held at 13 minutes.** **Recommended** for 9a: it needs no new data, and the play stop shows whether those tiers feel samey.
- (b) Give tiers 5 to 8 crossbreeds of their own (pairs that use their species, children of those tiers), so the round each asks grows with the tier; segment 11's data, the timers re-checked.

**G24. Weeds at tiers 5 to 10.** A player who never scythes, otherwise prompt, still won tiers 5 and 8 every time (tier 8 against the check's 17 minutes, now 13, so an upper bound) and tier 9 in 97% of runs; at tier 10 in 82%, at tier 11 in 5% **[numbers 2]** (tiers 6 and 7 not run). Tier 1 has no weeds at all, by the author's tiers (which settled G2), so the author may want weeds gentle while they are new too.
- (a) **Keep them gentle: weeds teach at tiers 5 to 10 and decide at tier 11.** **Recommended:** a new hazard teaches before it decides, and pests already punish neglect from tier 3; 9a's test asserts a loss for a player who never scythes at tier 11 only.
- (b) Give them teeth sooner: more initial weeds, or faster arrivals in a tier's first minutes.

**G19. A seed's tier.** "Tier is determined by the highest tier seed brought." **[answers]** A species needs a tier.
- (a) **Its own field in the species' data, 1 to 11, and a crossbreed's tier also its own, at least its higher parent's** (the load warns otherwise). **Recommended:** the pack sets each species where it belongs; the starting data puts two crossbreeds high (Ashblossom 9, Starglass 11), so tiers 9 to 11 wait on breeding.
- (b) A crossbreed's tier is its higher parent's plus one, never written in data.
- (c) A species' tier follows from its difficulty in bands.

**G21. Which plants are "magical".** "crossbreed plants are "magical" and can't be watered to accelerate growth at all" **[answers]**.
- (a) **Every plant of a species that has parents in the pair table, wherever its seed came from,** so a crossbreed brought to a later plot is magical there too. **Recommended:** the rule is visible in data and the same on every plot.
- (b) Only a plant grown from a seed bred in this session.

**G25. Movement patterns, and where a walking swarm belongs.** "Flying pests are medium pests. Burrowing pests are hard." **[answers 2]** placed two movements; point 14's patterns ("runs from the player if nearby, moves as a swarm") are not placed, and the starting data's Swarmlet, a walking swarm, was put with the hard pests at tier 10.
- (a) **Fleeing comes with the flying (medium) pests at tier 7; a swarm is a pattern any grade may carry, and the Swarmlet is a medium walking pest at tier 7.** **Recommended:** it keeps "hard" for burrowing as the author said, and tier 7 already brings patterns.
- (b) The Swarmlet stays a hard pest at tier 10, beside the burrowing ones.
- (c) The swarm pattern goes to the burrowing pests (a burrowing swarm at tier 10).
- And the rest of the base loop (tilling, planting, water, dryness and wilting, the fist's harvest, summons and cap raises) is placed at tier 1 by this page, unanswered but implied by "Crossbreeding is the whole point, so it's present from the beginning": the author may strike any of it.

# Open questions

- **Where this page disagrees with Stint's contract** (for the plan session; Stint's contract is not edited here): (1) Stint's says a live board's checkpoint "is sent in that live message" at about 2 bytes a tile; here the checkpoint is never sent, clients get a small view, and the tiles reach them as blocks (S6). (2) Stint's lists seeds among a step's inputs; here Trellis takes its own seeds, since `input` cannot ask for four different species. (3) The session's length: Stint's comes from sequence data; Trellis needs it set at begin from the seeds (S2). (4) Idleness: Stint's 1,200 ticks would end a gardener watching growth (S8). (5) Segment 9 there is one segment in two slices waiting for 7 and 8; here it is 9a (the core, waiting for this page) and 9b (the wiring, waiting for 8), by the middle way. (6) Stint's reads weeds as arriving at the edge and its garden as a stub with "difficulty" thresholds; here weeds arrive anywhere and the author's eleven tiers stand. And in Heddle's contract (not edited here either): `heddle:zone` is given as "at most 64 x 8 x 64", where Heddle 0.10.0 reads a `max_size` of each axis 1 to 64, default 16 x 8 x 16.
- **For 9b, from B-163's sketch check** **[9a]**: (7) S5 said narrowly: Stint's live session keeps the garden's checkpoint in memory by reference, hands the same instance back each call, and encodes it only at its own moments and on `checkpoint()`; read literally, `StepContext.state(next)` ("encoded and written into the record at once") would encode a board of about 700 tiles 20 times a second. (8) The four species reach the begun hook through Trellis's own pending begin per player, since `Stints.begin` carries none. **Both are settled in Stint 0.9.0 and used by 9b:** a live session's state is kept by reference, and `Stints.begin(player, file, touched, args)` carries the species to `begun`.
- **"unless specified"** (G21 **[answers 3]**): a species magical everywhere, not only where a session bred it, is not built; when the author asks for a case, it is a key of the species file (`trellis/species/<path>.json`), read where the plant is made (`GardenSession`'s planting).
- **The damage filter in a real game:** hits arrive through the pest's `hurt`, so vanilla's invulnerability frames after a hit do not apply (the filter refuses before them); four fist hits a second each counting, other mods' area attacks and a TNT doing nothing are a real client's rows.
- **Plants and weeds by species from data:** a block entity renderer or baked model data per species; how either performs with 500 plants on screen; segment 10.
- **The damage filter against other mods' harm** (the pack's combat mods' area attacks, thorns, magic): segment 9a's test rows, as Stint's contract asks.
- **Pathing on the board:** whether vanilla navigation crosses a board of non-colliding layer-1 blocks and low small rocks as intended, and whether a flying pest keeps inside the box; segment 9a's test world.
- **How Qualia displays a seed's properties** through a describer of Trellis's component (Qualia formats; Trellis registers): segment 10 with Qualia's pages.
- **Vanilla mobs, gas and fire on a held plot:** settled by the author: a mob standing on a plot, and a gas or fire drifting through its air, stay as Stint has them today **[answers 2]**. A Trellis block a mob stands on changes only through Trellis's `place`, which is expected, so no change of Trellis's own counts.
- **Not read:** the 2011 game itself (nothing here is taken from it beyond the author's points); Heddle's `scenes.md` in detail; how other mods' tools interact with Trellis blocks while held (to read in 9a).

[^spec]: [The gardening stint, the author's specification](../../reference/research/2026-12-11-garden-stint-author-spec.md), 2026-12-11: the eighteen points, the five follow-up answers and the calls on the board and the pests, word for word.
[^stint]: [Stint's contract](/apis/suite-stint.md): "The author's words" (C3, C11, C12 to C19, G2a, G2b), "The garden, point by point", "Stint as a library", "Phase 2b in segments" and the head of "The author's choices".
[^stintmod]: [Stint](/mods/stint.md), as built: "What fails a held zone" (with the author's words of 2026-12-12) and its open questions.
[^heddle]: [Heddle's contract](/apis/suite-heddle.md), "As built in 0.9.0" and "As built in 0.10.0".
[^log]: [The knowledge log](/log.md), 2026-12-12: the entry with the author's answers to Gemini's six questions and the go for the parallel push, and the entry on what counts as disturbing a held zone ("A change can count only if a known cause made it. That's fine for now.").
[^plantasia]: [The author's Antigravity conversation on the garden](../../reference/research/2026-12-10-antigravity-plantasia-conversation.md), step 26 (2026-12-08), as Stint's contract quotes it.
[^numbers]: [The analyst's first check](../../reference/research/2026-12-12-garden-numbers-check.md) of this page's numbers, 2026-12-12, on rules the author has since replaced (G15).
[^numbers2]: [The analyst's second check](../../reference/research/2026-12-12-garden-numbers-check-2.md), 2026-12-12, on the author's rules and the eleven tiers.
