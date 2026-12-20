# How others make creatures behave and find their way (B-225)

The survey behind [the proposal](../../../knowledge/proposals/state-tree.md), made on 2026-12-17. This page is the summary; the numbered files are the researchers' findings as they left them, with every link, version and tag (READ, SNIP for a search result only, NOREAD, RECALL for memory). **Where a numbered file and this page differ, this page holds:** the claims the design rests on were opened a second time ([6-recheck.md](6-recheck.md)), and four of them changed.

| File | Covers |
|---|---|
| [1-statetree-and-classics.md](1-statetree-and-classics.md) | Unreal's StateTree, behaviour trees, statecharts, SCXML, XState, GOAP, HTN, Souls-like bosses |
| [2-niche-first-pass.md](2-niche-first-pass.md) | A thin first pass: Godot, Bevy, Unity, NextBot, Sismic, Bedrock |
| [3-minecraft.md](3-minecraft.md) | The game's goals, Brain, leaps and passengers; EntityJS; Mowzie's, Alex's, Twilight Forest, MineColonies, SmartBrainLib, Vitae |
| [4a-niche-games-and-data.md](4a-niche-games-and-data.md), [4b-niche-concurrency-and-replay.md](4b-niche-concurrency-and-replay.md) | RimWorld, Bedrock, Cataclysm; Verse, Naughty Dog, ROS, Bevy; simulation testing and replay |
| [5-models-and-checking.md](5-models-and-checking.md) | What helps language models write structured files; trees and machines written by models; static checks |
| [6-recheck.md](6-recheck.md) | The second look at what the design cites |
| [7-way-finding-elsewhere.md](7-way-finding-elsewhere.md) | Any-angle search, body size, links, turning bodies, flight, legged robots |
| [8-way-finding-in-minecraft.md](8-way-finding-in-minecraft.md) | The game's path finder, MineColonies and Citadel, Baritone, mineflayer, AzureCortex and others, from source |
| [9-this-packs-movers.md](9-this-packs-movers.md) | SmartBrainLib's navigation, Alex's Caves and Alex's Mobs, Dynamic Trees, Twilight Forest and Mowzie's, leaps and ledges, moving blocks |
| [10-hard-to-find.md](10-hard-to-find.md) | Veloren, Creatura, mobkit, Vintage Story, Terasology, Goety, Leaf's threads, ledge finders, AzerothCore's leash |
| [11-second-pass.md](11-second-pass.md) | Gemini 4 Neon's second search: large bodies, boss fights, guardians, ledges, held players, flyers, cost; pages that refused the first |
| [12-author-notes.md](12-author-notes.md) | The author's ten notes on the explainer, answered (B-229): a guardian's kept map, other cores, packs and swarms, segments and walls, aims, holding a player, leaps, footing, felling trees; his questions 177 to 180. His speed note is in [the speed survey](../2026-12-17-speed/README.md) |
| [explained.md](explained.md) | **All of it in plain words, for the author:** each system with what it does, why, how, how it went and our verdict. `explained/` holds its pictures (`draw.js`) and makes [the phone page](https://claude.ai/artifact/LD4ZPKcdwSQkTrqNY6Lf3u), private to the author (`page.js`; after a change, make it again and republish it there) |

# Deciding what to do

| What | The idea worth taking | What it cost its users | Does it survive here? |
|---|---|---|---|
| **Unreal's StateTree** | A state machine with nested states whose tasks run together, outer ones under inner ones; a choice is made only when a transition fires, not every frame. Transitions are asked from the leaf outward; a priority can overrule that. | What completes a state confuses people: a state whose only task never finishes was taken as done because a state beside it had finished, and the tree fell back to its root. Epic's own answer in the thread calls it a bug (UE-384337, 2026). That any one finished task used to complete a state is said by users and was not confirmed. "Could not trigger completion transition" was the only clue. | The shape, yes. One fixed rule for "done", and a reason with every change. |
| **Behaviour trees** (Halo 2, Unreal, BehaviorTree.CPP v4) | Order is priority. Conditions beside the behaviour. | Re-asked from the root, so interrupted work must clean up after itself; people report aborts that do not fire. A reactive sequence asks every condition every tick. | Order as priority, yes. The tree itself is the wrong shape for long committed moves. |
| **Statecharts** (SCXML, XState v5) | The exact rules: the inner state's transition wins, then the order in the file. A pure step function that can be run and walked without the program. | Verbose; history, parallel regions and invoked services are a large surface. | The rules and the pure step, yes. Regions and history, no. |
| **GOAP** (F.E.A.R., Assassin's Creed) | Goals apart from actions; the cheapest plan wins. | Ubisoft: random costs made plans unreliable, and with no debugger they had to log every planning step. | Not for what to do. For which way to go, yes: that is path finding. |
| **HTN** (Humphreys, Horizon) | Fixed sequences a planner chooses between. | The troll in his own chapter lost its recovery to a replan; the cure was to make "tired" a fact. | The lesson, not the planner. |
| **Utility AI** | A choice by score where yes or no will not do. | Tuning; nothing says why without the scores. | Among doors at one moment, with every score logged. |
| **Souls-like bosses** (a modder's account) | Weighted tables by distance, cooldown as weight nought, a lifetime on every goal. | Logic lives in scripts. | The pattern, as a choice by odds with `rest`. |
| **NextBot** (Valve) | Every change of action carries its reason in words. | Printed only with debugging on. | Yes, always on. |
| **Verse, Naughty Dog** | What a state started ends with it. | Verse: a cancelled arm stops only where it waits. | Yes: `while`. |
| **Coroutines** | Reads like a story. | Luanti and others cannot save a running one. | No: a world is saved in mid-fight. |
| **RimWorld** | Fail conditions stand beside the step; the log says which fired; an error ends the job and not the creature. | It keeps which step it is at, and steps are written in code. | Yes, with a state's name in the save. That it saves an index was read in one third-party copy only. |
| **Bedrock's entity files** | Behaviour as data anyone can write. | A name that does not exist is passed over in silence: "No warnings, the events load successfully but do nothing" (MCPE-151379, open since 2021). | As the warning: refuse the file. |
| **Cataclysm: Dark Days Ahead** (the roguelike, not the Minecraft mod) | Attacks as data with cooldowns. | Asked in alphabetical order, so early ones starve later ones; its own manual warns of it. | Order is the file's own, and the checker sees a door that is always beaten. |

## In Minecraft

| What | The idea worth taking | What it cost | Verdict |
|---|---|---|---|
| **Goals** | A goal decides before the same tick's movement; flags keep two from moving one body. | No shared state; asked every second tick; each boss hides its machine in goals and counters. | Our engine runs as one goal that holds every flag. |
| **Brain, SmartBrainLib** | Memories that expire; sensors at their own rate. | Code only; nothing says why. SmartBrainLib's tracker holds sequence and priority bugs. Its 1.21 branch was not read. | Not a base. |
| **MineColonies' state machine** | First true transition wins, one a tick; rates with offsets; a ring of the last 20 changes; an error resets it. | Code only; GPL. | The nearest relative, and it has run for years. |
| **Mowzie's abilities** | A move as wind-up, active part, recovery. | Tick numbers in code; a move sent by its index broke when the lists differed (issue 55). | Marks in the clip's data; names, not numbers, are sent. |
| **Twilight Forest's yeti** | The hold: the player rides, getting off is refused while the yeti lives, a flag lets go. | A static flag. | Close to B-224's seat. |
| **Alex's Caves** | What is held is worked out again each tick, so nothing is left behind. | | Yes: `while`. |
| **Vitae** (datapack mobs) | Bosses as JSON, with phases and abilities. | Its grab and spin went back into Java; the grab keeps a static map and switches off the victim's gravity. | Not a base; it shows where data alone stops. |
| **AzureCortex** (MIT, August 2026, 1.21.1) | The one framework made for this: behaviour trees, goals, interrupt ranks, recovery from errors, its own path finder spread over ticks. | Trees are written in Java; nothing is saved; it logs what it does and not why; eight versions, two stars. Read at `4690b35c`. | Not a base: our files would still need everything above it. Its path finder is worth reading again when ours is built. |

## What helps a language model

- **A guard on every edit.** SWE-agent with GPT-4 Turbo solved 18.0% of SWE-bench Lite when a bad edit was refused, 15.0% without, 10.3% with no edit command. [Confirmed](https://arxiv.org/html/2405.15793).
- **Build errors handed back** mended 83 grammars, 86% of the faulty ones (DSL Assistant); in another study the gain levels off near the fifth round. Read again, and these are the figures as corrected.
- **Missing transitions are the fault that grows with size:** 0.43 a machine at ten states, 0.03 at five (arXiv 2603.29140). In UML machines, models leave things out more than they invent (arXiv 2604.00275). Confirmed.
- **One worked example:** in BTGenBot-2's table GPT-5 and Claude Opus 4.1 used only real actions 88 to 92% of the time with none, and 96 to 100% with one. Read again, and these are the figures as corrected.
- **Code inside JSON strings is written worse** (Aider, 133 exercises, most models; one within the margin). Confirmed. It was whole programs; ours is one line.
- **Corrected on the second look:** the RustAssistant figures compare prompt shapes, not "told where" against "not told"; arXiv 2601.12014 does not rank XML, YAML and JSON. Neither is used.
- **Nothing was found** on how deep nesting hurts, nor on what words an error message should hold.

## Checks others make

Stateflow flags an unreachable state, a transition shadowed by an earlier one, a dangling one, and a missing default, as the file is edited. itemis runs tests on a virtual clock. XState walks every path of a machine. FoundationDB's builders say they could hardly have made it without a simulation that repeats exactly from a seed.

# Finding the way

| What | The idea worth taking | What it cost | Does it survive here? |
|---|---|---|---|
| **The game's own finder** | Cheap: at most sixteen places for each block of follow range. | Eight directions; bodies in whole blocks; a search weighted so that the first way wins; "strictly follows the grid" has been Won't Fix since 2013 (MC-21109). Its region holds live chunks, so it is not safe on another thread. | For common creatures, as it is. |
| **Any-angle search** (Theta*) | Legs at any angle out of the search itself. | Not optimal; with uneven costs each leg must be priced along its length. | Our own trial: no better than eight ways pulled straight afterwards. Walking only, it took two and a half times as long or more; with leaps, from a quarter longer to six times. |
| **Baritone** | Costs in ticks. Kinds of movement as types. Each movement says when it may safely be broken off. The next few are priced again while it moves. Old routes are favoured, so a new search does not flip. | Tuned for a player; 45-degree turns; leaps are off by default as risky. LGPL. | The best model there is. All five ideas are taken. |
| **mineflayer-pathfinder** | A search spread over ticks; legs joined only if a simulated body can walk them. | That joining is off by default: "can cause bugs". | Yes: it is what our trial does. |
| **MineColonies, Citadel** | Off-thread searches; a price on turning; a rising ladder of cures for a stuck creature; after a failure it waits longer each time. | It reads live chunks from another thread and accepts the race. Citadel takes a body 1.9 wide for one block wide unless told. | The price on turning, the waiting, the cures; not the thread. |
| **Alex's Caves' giants** | Long bodies turn on the spot, 2 degrees a tick, and walk only once they face their way. Legs are for the eye. | On slopes of one-block steps they stick, and cannot get down (its issue 1579, open). Their step height of 3.2 is set by a method 1.21.1 does not have, so it seems to do nothing. Citadel searches a body 1.9 wide as one block wide. | As the warning: ours must be tested on just that. The attribute `step_height` is the way that works, and Twilight Forest's naga uses it. |
| **Mowzie's and SmartBrainLib's swept box** | A wide body takes the farthest point its whole box can be swept to. | Only along one height: a slope still goes block by block. AzureLib's MIT copy comes from closed source, so neither is to be copied. | The idea. Ours sweeps over steps as well, which nobody read here does. |
| **Veloren** (GPL) | One object owns "go there" and answers with a direction, a speed and "stuck". Searches go on over ticks, small ones first; the best part of a way is walked meanwhile; at a dead end the next search is pushed away from it. The route is checked as it is walked. | Bodies of every size are searched one block wide. | Yes, all of it but the size. |
| **Vintage Story** (its own licence) | The creature's real box against the blocks' real shapes, on a grid of whole blocks. | Straightening was switched off: creatures fell off ledges. Reaching a player on a pillar "by tolerance" made them pile up there. | Yes, and the warning: our straight legs check the floor all along. |
| **Creatura, mobkit** (Luanti, MIT) | Half a millisecond of search a call, kept on the creature; it steers toward the goal until the way is found. | A straight line is tested for a point and not for the body. | Yes: it never stands and thinks. |
| **Terasology** (Apache) | Floors and the doors between them, for each chunk. | One block changed rebuilds the chunk. | Only for a guardian's sphere, where little changes. |
| **Goety** (MIT) | Where a wide body's search begins: the corner near it on which it fits. | | Yes. It is why wide mobs walk backwards at first. |
| **Foothold-Core** (MIT) | Finding a ledge: the wall, its top, its depth, room to hang and room to stand. | | Yes, in whole blocks. |
| **AzerothCore's leash** (GPL) | A bound on the place, and a leash that does not pull while the creature is being hurt. | Bosses that reset when the player stands on a pebble are what players hate most. | Yes, for guardians. |
| **Links in Unreal, Unity, Godot** | The follower stops at a typed link and hands the body over. | The hand-over is where the bugs are: Unreal tells the start and not the end; with root motion it never tells. | Yes, with a start, an end, a limit and a way to fail. |
| **Horizon Zero Dawn** | A mesh for each class of size. | Smoothed paths left the mesh: machines stopped, turned sharply, slid. (Slides read through a summary.) | Smooth how the body steers, never the route. |
| **Hybrid A*, regulated pure pursuit** | Aim at a point ahead; slow for a curve. | 50 to 300 ms for a whole plan. | The steering, yes. The planner, no. |
| **Vintage Story's swoop** | A dive is a curve, tested whole with the creature's box, and not chosen when something is in its way. | | Yes: a crossing like a leap. |
| **Ice and Fire's dragons, Alex's flyers** | Most flyers find no path: they pick a point they can see and steer, 4 degrees a tick. | They bump and turn about. Players find free flight too cheap. | As the first cheap half of a flyer. |
| **Warframe's octree** | Flight through empty cubes of many sizes. | Paths favour open space. | When the first flyer comes. |
| **Context steering** | A ring of directions, each with its wish and its danger. | It has no memory, so it needs a route. | For flyers and for dodging. |
| **Legged robots** (ETH) | Place the body first, if every foot can reach ground; then the feet. | | It is how Tendon and this divide the work. |
| **TheCymaera's spider** (a Paper plugin) | Feet planted by looking for ground in a zone round their rest; the body sprung to their height. No path at all. | No licence. | Tendon does this for the eye already. |

# The second pass, looked at again

The second pass (file 11) marks what it only saw in a search, SAW: all of Reddit, and more. Opened again for the design on 2026-12-17:

| Claim | Result |
|---|---|
| Straight lines stop at a change of height in Saint's Dragons and CNPC-npcpathfinding; Cataclysm's (the Minecraft mod's) sweep is commented out | CONFIRMED in their code |
| AtlasEngineCa/Pathfinding leaves a node only when the body can be swept to the next; a return radius that lets a way lead in and never out | CONFIRMED in its code |
| Saint's Dragons holds by motion, without riding | CONFIRMED. That the place it pulls to is "wall-clamped" is NOT in the file: the player's own collision is what stops them |
| Stale exits are stopped by an owner and a number | CONFIRMED in its code |
| Twilight Forest 2091 and 2618, Ice and Fire 3751 and 5067, Dynamic Trees 430 and 882, Bosses of Mass Destruction 146, Medieval Origins Revival 202 | CONFIRMED as reports; 2618 is of Minecraft 1.12.2 |
| Left 4 Dead's climb; Hytale on jump points; the paper GARP on names and leaking examples; Epic's scores by least and greatest; the Conan Exiles, World of Warcraft and Enshrouded threads | CONFIRMED on the page |
| A fast creature is drawn 1 to 2.1 blocks behind at 7 blocks a second, and sending oftener cures it | HALF: about 1 block by the game's code, and the same at a steady pace whether sent every tick or every third |
| "Correction": Cataclysm's attacks are not in alphabetical order | WRONG: the first pass spoke of Cataclysm: Dark Days Ahead |
| The licences of Saint's Dragons' source, AtlasEngineCa/Pathfinding and CNPC-npcpathfinding | MIT, read |
| The figures of PathWeaver and Pathetic, the Horizon and Killzone slides, the flyers, Hazelight | NOT looked at again; nothing rests on them |

# Not read

Epic's talks; Dave Mark's talks; Harel's paper; Caves of Qud, Factorio, Dwarf Fortress, Teardown, 7 Days to Die, Valheim; Harabor and Botea on clearance (closed until 2037); D* Lite; how Assassin's Creed or Shadow of the Colossus move large bodies; MythicMobs' code; Reddit, whole, by either pass. The end of each file lists the rest.
