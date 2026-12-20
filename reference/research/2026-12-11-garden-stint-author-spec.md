# The gardening stint: the author's specification (2026-12-11)

The author's own account of how the gardening stint plays, given to the suite's plan session on 2026-12-11 and kept here word for word, spelling included. It follows the author's earlier words on the garden: the Antigravity message of 2026-12-08 ([the conversation note](2026-12-10-antigravity-plantasia-conversation.md), step 26: a tool marks a flat rectangle, up to 4 seed types are consumed to start, a seedling pops out on success and the area reverts) and the answers of 2026-12-10 at the head of [Stint's contract](../../knowledge/apis/suite-stint.md) ("The garden's pace will be real time, but not three waves. It will be one timed session."; "A bred plant is a one-time species unlock, then farmed normally"; plots are not untouchable once a stint completes; a stint cannot be abandoned by a player and ends early only by failing).

The eighteen points below the first line are the author's, with nothing added, cut or reworded; below the second line are the author's follow-up answers of the same day. Nothing here is built.

---

Here is how the gardening Stint will play

1. The player marks an area with their gardening tool. This tool performs most of the actions related to the stint.
2. The player uses 4 different seeds on the marked area. Each seed type has a plot size requirement, a difficulty value, water requirement, growth speed, hardiness (pest resistance), fertility (pollination time), and mana value.
3. The game processes the combined difficulty values of all chosen plants, and generates a board state scaled to that value. There are thresholds for mechanics, so that an early game stint doesn't overwhelm a player with more than one new mechanic at a time. The board will populate with weeds, tall grass, rocks, fairy rings, soil, and static obstacles.
4. During the game, the player may use the gardening tool to execute tasks with a right click on a tile, if they have an available charge for the relevant tool. Breaking a stage of a rock or tilling the soil requires the mattock. Watering a plant to speed up it's growth or remove dehydration requires a watering can. Removing tall grass, a weed, or an existing plant requires a scythe. Killing a pest requires your good ol fist and does not have a cooldown.
5. Holding down right click pops up a radial menu where they can spend mana to summon more seeds from their pool, or increase their charge cap per tool. Which seeds they get is random, weighted towards lower difficulty seeds.
6. Right clicking on an empty tilled tile lets the player pick which of their available seed types to plant.
7. Planting in a fairy circle enchants the seed, allowing it to produce more mana on harvest.
8. Cardinally adjacent identical seed types harvest for mana all at once, for a multiplier bonus based on how many plants were harvested.
9. A harvested plant resets to it's first growth stage
10. A plant goes into a dehydrated state once it's water timer runs out. Watering a plant resets that timer. Watering a non-dehydrated plant accelerates it's growth.
11. Rocks come in big, medium, or small varieties, breaking to its smaller own when a mattock is used, clearing to soil from a small rock.
12. Grass comes in tall or short varieties. Tall cuts to short, short to soil.
13. The player may pay a large amount of mana to use the pollination brush on two adjacent fully grown plants, putting them into a pollinating state, increasing their water consumption rate and reducing their hardiness. When that state is complete, a crossbreed species seed is produced, if a valid one exists, which you may plant like normal. Planting it starts a timer, during which increased pests and weeds spawn, and the player must defend the plant while it grows. If successful, the player wins, and the plant lives.
14. Pests and weeds come in multiple varieties, with different behavior. A pest can be flying, terrestrial, or burrowing. A burrowing pest can't be hit til it surfaces. A pest can have different speed, health, strength, and movement pattern (runs from the player if nearby, moves as a swarm, for example). A pest will attempt to eat the nearest plant to it, which takes time scaling with damage. A weed can have fertility (rate of spread), health (number of scythe uses to clear), and damage (rate at which it dehydrates adjacent plants. A weed can spawn on any empty tile.
15. The outermost edge of the board is only empty tiles, so where a pest or weed can spawn. Pests should crawl out of the ground, weeds should break through.
16. In addition to upgrading maximum charges up to a cap per tool, the player can spend mana to buy spare charges if they are out, at a premium.
17. A trowel may be purchased to transplant a plant to another tilled plot.
18. Later stages with higher difficulty will require corssbreeds of crossbreeds, forcing the player to survive multiple waves while they pollinate through multiple phases.

---

## The author's follow-up answers (2026-12-11, the same day)

The plan session listed five gaps it saw in the eighteen points. The questions are the session's; each answer is the author's, word for word.

- **Exactly four seeds, or up to four?** "exactly 4 seeds"
- **What makes a session fail, and how long does it run?** "each difficulty tier has a timer. If the timer runs out, they lose."
- **Can friends work one plot?** "if multiple players can play at one plot while the charges are shared, that'd be awesome."
- **Are the five tools modes of the one gardening tool?** "the tools are allodes of one gardening tool" (read as "all modes").
- **Crossbreeds of crossbreeds against "one timed session"?** "session duration scales with difficulty, as would the crossbreed chaining levels, so they balance in tandem."

## The author's calls on the board and the pests (2026-12-11, in session f09b03a4, B-137)

The author first asked: "Will the zone not being actual blocks mean that the player can't collide with rocks? What about rendering? Would it be more effective/simpler to just have the garden ve actual blocks?" Session f09b03a4 answered that real blocks of the garden's own collide, render and sync for free, and recommended them. The author's answer, word for word:

"Actually, I think it would be cool if the plot didn't revert automatically after the stint anyways. The players can get rock deco, and harvest their actual fruits of labor. No harm.

I feel like pests bring custom entities is still a better solution, as long as we can keep them being damaged by anything but a fist, or maybe just another tool embedded in the gardening tool. That's probably best.

I definitely want to commit to real blocks."

Read as: the board is the garden's own real blocks (C10 decided); the plot does not revert when the stint ends, so its rocks and plants stay for the players; pests are custom entities, damaged only by a pest mode of the gardening tool (the author's "That's probably best"; "bring" read as "being").
