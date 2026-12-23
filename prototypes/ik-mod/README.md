# Prototypes for the IK mod (B-214)

Throwaway scripts behind the numbers in [the plan](../../knowledge/archive/proposals/ik-mod.md). The game never loads them.

- `walk.js`: the Leshy's legs in side view, walking over blocks with the stand-in Blockbench walk, with each part of the plan switched on in turn. `node prototypes/ik-mod/walk.js [path to leshy.bbmodel]`. *Hangs* and *sunk* are the shares of planted time a foot is more than a tenth of a block above or below the highest ground under its sole, *slides* the planted foot's speed over the ground in blocks a second, *body rises* and *foot* the fastest the body goes up and a foot moves up or down.
- `step.js`: a one-block step as a client sees it, raw and eased. `node prototypes/ik-mod/step.js`.
- `Bench.java`: the cost of two legs and eight ground points, and what `VoxelShape.max` answers on a stair. Compiled and run with Prism's Java 21 on the game's libraries: Prism's `libraries/net/minecraft/client/1.21.1-*/client-*-srg.jar` (classes) and `-extra.jar` (the language file the game's start needs), the newest of each library there (joml, fastutil, datafixerupper, guava, gson, netty, log4j, slf4j and the rest), and the installed GeckoLib jar.
- `CostBench.java`: what one creature costs a frame on the mod's own code, warm and as a game runs it. `node prototypes/ik-mod/cost-bench.js <scratch folder> [git revision of suite/tendon]` puts it beside the mod's tests in a copy of `suite/`, made in the scratch folder, and runs it, about three minutes. It refuses while the game is open, and where a `suite` folder it did not make is in the way. With a revision it benches that version, to compare two.
- `knees.js`: which installed GeckoLib creature models have a two-part leg and an empty top bone. `node prototypes/ik-mod/knees.js` from the main folder (it reads the jars).

What they leave out: turning, side-steps, the creature's width from side to side, finding the chunk of a block, and anything else the game does in the same frame. The hitbox in `walk.js` (1.9 wide, steps up one block) is the one B-213 was working with on 2026-12-16.
