---
type: Proposal
title: One system for how the pack's creatures behave and move
description: The plan for one new suite mod that holds a creature's behaviour as a file of states (what it knows, what it does, when it changes its mind), finds its way over block land in straight legs with slopes, ledges and leaps priced in ticks, and moves its body, box and clips to match, for walkers, climbers and flyers alike. How others do both, read from their sources, and whose work each part is built on; each piece with the options and a pick; a format made for AI agents and tried on models; the Leshy's whole behaviour run without a game, with a second creature; the line between states and way-finding; four bodies as they would be written; guardians and the judging of a place; where it lives, the build order, the cost and the author's choices.
tags: [mobs, boss, ai, pathfinding, suite, java, entityjs]
status: draft
verdict: adopted
generated: { by: claude-code/claude-fable-5-2, at: 2026-12-18T03:55:24Z }
mods: { entityjs: "1.5.3", geckolib: "4.9.6", kubejs: "2101.7.2-build.381", heddle: "0.20.0", tendon: "0.3.1", cantrip: "0.5.0", citadel: "2.7.1", alexscaves: "2.0.4", dynamictrees: "1.7.2" }
files: [../../../prototypes/state-tree/README.md, ../../../prototypes/state-tree/FORMAT.md, ../../../prototypes/state-tree/leshy.tree.json, ../../../prototypes/state-tree/wisp.tree.json, ../../../prototypes/state-tree/test.js, ../../../prototypes/state-tree/hold.js, ../../../prototypes/state-tree/second-pass-brief.md, ../../../prototypes/way-finding/README.md, ../../../prototypes/way-finding/BODIES.md, ../../../prototypes/way-finding/way.js, ../../../prototypes/way-finding/trial.js, ../../../prototypes/way-finding/judge.js, ../../../prototypes/way-finding/area.js, ../../../prototypes/way-finding/compare.js]
sources:
  - id: survey
    resource: ../../../reference/research/2026-12-17-state-tree-survey/README.md
    title: The survey of states, planners, checks and way-finding, with every link, what was confirmed on a second look and what was not read (2026-12-17)
  - id: game
    resource: ../../../suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar
    title: The game's code as NeoForge 21.1.265 patches it (PlayerList, MinecraftServer, Entity, Mob, GoalSelector, WrappedGoal, Level, PathNavigation, WalkNodeEvaluator, NodeEvaluator, PathNavigationRegion, AttachmentType), read 2026-12-17
  - id: moves
    resource: ../../../prototypes/leshy-moves/states.md
    title: B-224's list of the Leshy's states and its sketch of the three moves (on task/B-224 until it is merged)
  - id: tree
    resource: ../../../prototypes/state-tree/README.md
    title: The trial of the format, with its figures and how to run it
  - id: way
    resource: ../../../prototypes/way-finding/README.md
    title: The trial of the way-finding and of judging a place, on made-up land, with its figures
  - id: notes
    resource: ../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md
    title: His notes on the explained survey, answered (B-229, 2026-12-17), with what Dynamic Trees, the game's block changes, riding and segmented creatures were read to show
  - id: speed
    resource: ../../../reference/research/2026-12-17-speed/README.md
    title: How much speed the game can give us (B-229, 2026-12-17): the speed mods for NeoForge 1.21.1, a verdict each, and what the suite can build
  - id: cortex
    resource: https://github.com/AzureDoom/AzureCortex
    title: AzureCortex at 4690b35c (1.21.1, MIT), its runtime and path finder, read 2026-12-17 in reference/source/azurecortex
---

# In plain words

One new mod that decides what a creature like the Leshy does, and how it gets to you. Today both are spread through scripts, and the walking is the game's own. I have designed it and tried it outside the game. Nothing is built.

## What you get

- **A Leshy that hunts as you described it.** It notices you, walks, jogs, sprints on all fours, gores, grabs, and throws you at a wall. It leaps when it has a run-up. When you break free or it misses, there is an opening for you.
- **Walking that looks right.** It goes up a hill in a straight line and lets its legs take the steps. It weighs walking round against leaping, climbing a ledge of up to three blocks, or letting itself down.
- **What your guardians need.** Before one is placed, the mod judges whether it can really move about there, and whether there is a rock you could stand on where it can never get you. It never leaves its area, heals when nobody is in it, and comes back where it stood.
- **Other creatures, cheaply.** Each gets one file that says what it does, which reads like notes: "Sprint. If the player is within 5 blocks and ahead: gore." Walkers and four-legged ones fit as it is; flyers have their place in the design. Only creatures you choose use it; all others stay as they are.
- **Reasons, not guesses.** When it does something odd in your game, the log says why: "did not gore, because the gore rests two more seconds". I can play that same fight again without the game, and mistakes in a creature's file are caught before the game starts.

## What it costs you

- **One more mod** in your suite to keep.
- **Building sessions: some 19 to 22,** one after another, each with its tests and review. You can stop after any step and keep what is there:

| After session | You see in the game |
|---|---|
| 2 | Nothing yet: the part that runs without the game |
| 5 | It hunts you by the new file, warns you first, and gives up when it cannot get at you |
| 6 or 7 | **It leaps at you by itself** |
| 8 to 10 | **The whole fight:** gore, grab, throw. It still finds its way as it does today |
| 9 to 11 | You can ask it why, and turn its numbers while you play |
| 14 to 16 | It goes over hills in straight lines, and lets itself down ledges |
| 16 to 18 | **It keeps to its area,** heals when you leave it, comes back where it stood, and a command says whether a place is good for it |
| 18 to 20 | It climbs ledges |
| 19 to 22 | A second creature |

- **Not in that count:** the rest of the guardians (placing them in the world, and nobody building in their area), the clips for the gore, the grab, the throw and the climb, and way-finding for a flyer, which would come with the first one.
- **Since your notes of 2026-12-17** ([section 12](#12-his-notes-of-2026-12-17)): what they add to the Leshy (its head and hands following targets of their own, holding you flat with your camera turned if you pick it, footing checked as ETH's robots do, felling trees at a sprint, a shared budget and slower thinking far away) brings its path from 19 to 22 sessions to **some 24 to 27**. Packs and swarms, walls and ceilings, bodies in segments and the speed step come after it, **some 11 to 12 more**, in the order you want those creatures.
- **What could be left out with no harm to the Leshy:** the second creature, and asking it why and turning its numbers while you play (the log still says why, and you would ask me to change a number, as now). That left 17 to 19 before your notes of 2026-12-17, some 22 to 24 with them. The climb can wait as long as you like: until then it leaps a ledge or walks round it.
- **Your own time:** a short look in the game after each step that shows something, and later your own hand on the climb's animation, if you want it.

## What I need from you

The first three questions (one new mod, its name Instinct, what it does when it cannot get at you) were answered on 2026-12-17. The six asked after your notes were answered the same day, in your words:

- **177.** How it holds you: you ride the Leshy itself. "we can do A and if it looks wrong we can go fromt here"
- **178.** Your camera turned while held: always, with no setting ("B").
- **179.** The new kinds after the Leshy: packs and swarms, then walls and ceilings, then bodies in segments ("A, then B, then C").
- **180.** "A guardian may feel trees in its own area, causing standard breaking behavior. They don't grow back. Nothing natively replants them. That is fine." So nothing in the design counts on felled trees returning.
- **181.** Speed mods: "I'm working on a bit of a revamp for what is in the pack, so I'll solve this." No session adds or tries one.
- **182.** The suite's speed work: "A, as necessary, not for literally every change or whatever. We will later do some granular profiling to see where we can find more optimizations." So: measure with spark where it matters, a shared budget and slower thinking far away when the measurement calls for them, a worker thread only if measured.

The next free question is 183.

Each is written out in [the notes file](../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md#his-questions-from-177) and [the speed survey](../../../reference/research/2026-12-17-speed/README.md#his-questions).

## How sure I am

- **Tried outside the game, and it holds:** the Leshy's whole behaviour, hundreds of fights in a few seconds; the way-finding, on made-up hills; the file format, with other AI models writing creatures from a short guide.
- **Not known:** what the way-finding costs in the real game, and how any of it looks. Going straight over steps with so wide a body is something I found nobody doing. That is why the fight comes first and does not depend on it.
- **Looked at twice:** Gemini searched again after me. It mended details and changed none of the choices. What players say on Reddit neither of us could read.

The rest of this page is for whoever builds it. Some words it uses: a **state** is what the creature is doing; a **door** is a way out of a state, with its condition; a **move** is something it finishes once begun; a **tick** is a twentieth of a second.

# What was asked

The state tree: "research state tree implementations (including more recent, potentially niche, ones that might have useful innovations) and how we should design each piece of it, accounting for the infrastructure we have and the systems we are working within. Keep in mind AI agents will be the primary user of the system we build."

The way over the land: "Mobs having to calculate paths block by block, especially going up hills, is just lacking. I'd like for mobs to be able to switch pathfinding states based on environmental conditions. [...] He should be able to physically climb up to three block tall ledges by lifting himself up. He should be able to path up slopes that are in one block increments, without having to do any right angle turning at all, by just placing the inverse kinematic points along the straight line up that slope."

Both as one: "I don't plan to do all of this for every mob in the pack, but I do want to design this system to be as broadly usable as reasonable. Flyers, quadrupeds, humanoids, whatever, should be able to plug into this system when we specify and utilize the more complex pathfinding. [...] one solution that includes everything regarding movement and states, that takes the best parts of what others have solved in their own projects where possible."

# The shape: four parts and a seam

| Part | Its job | Reads | Gives |
|---|---|---|---|
| **The mind** | Which state the creature is in, and why it changed | Facts | The state, what holds in it, which tasks run |
| **The way** | How to get from here to there; whether a place is good | The land, the body, the ways allowed now | A route of typed legs; the next crossing, offered; a judgement |
| **The body** | Moves it, turns it, sets its box, holds a player | The state and the route | Where it really is; what it ran into |
| **The show** | What players see | A short note from the server | Clips, and points for hands and feet |

**The mind never touches the world.** Everything it knows arrives as a named fact, and everything it does leaves as a task. That one seam is why it can run without a game, be checked, and be played again from a log. People who test whole databases by simulation say the same of theirs: time, chance and the outside must pass through one narrow door from the start, for it is hard to add later.[^survey]

**Moving is not drawing.** The server moves the box that collides and is hit, in a straight line over the steps. Tendon, on each player's computer, puts hands and feet where they belong. Each way of going has both halves, and only the first decides anything.

# Whose work it is built on

The full survey is [beside this page](../../../reference/research/2026-12-17-state-tree-survey/README.md), with a second pass by Gemini worked in ([what it changed](#what-the-second-pass-changed)). The same in plain words, system by system, is [the explainer](../../../reference/research/2026-12-17-state-tree-survey/explained.md).

| Part | Built on | Taken | Changed | Left |
|---|---|---|---|---|
| States and their order | Unreal's StateTree; statecharts (SCXML) | Nested states whose tasks run together; inner doors before outer; a choice only when a door opens | One fixed rule for "done", and a reason with every change: the lack of both is what its users complain of | Priorities by number, side-by-side regions, events |
| One change a tick, a short history, errors begin again | MineColonies' state machine | All of it | Files and not code | |
| Reasons in words | Valve's NextBot | Each change says why | Always on; and refusals too | Its stack of suspended actions |
| What holds ends with its state | Verse's rule of scope; Alex's Caves, which works the hold out each tick | | Written as `while` | |
| Testing | Sismic, itemis, FoundationDB | A run with no world on a made-up clock, repeatable from a seed | A log that is also a test | |
| Checks | Stateflow's list | Unreachable, shadowed, no way out | Flickering, unanswered ways, a limit on every move | |
| Costs in ticks, kinds of movement, looking again as it goes | Baritone | All | Costs from the body's own clips | Its player, its 45 degrees |
| One "go there" that answers direction, speed, stuck; small searches first; walk the best part meanwhile | Veloren | All | Searched at the body's own width, which Veloren's are not | |
| Search spread over ticks, steering until it is found | Creatura; AzureCortex | All | One budget for all kinds of search | |
| The body's real box against real block shapes | Vintage Story | All | | Its thread |
| Straight legs for wide bodies | Mowzie's Mobs and SmartBrainLib (the idea only) | Sweep the whole box | Over steps too, checking the floor all along: nobody we found does | |
| Corners for wide bodies | AtlasEngineCa/Pathfinding | Leave a leg only when the body can go straight on | The pace is bound to the turning circle | |
| Where a wide body's search begins | Goety | The corner on which it fits | | |
| Finding a ledge | Left 4 Dead's climbing horde; Foothold-Core | Feel with the body's own box: something ahead, room above, the first opening, its height, its edge | In whole blocks, so one clip for two high and one for three, not dozens | |
| Leaps | The game's goat and frog; B-224 | The arc, swept with the body's box | B-224's plan, played on both sides | |
| Swoops | Vintage Story's flying boss | A curve tested whole, not chosen when blocked | As a crossing | |
| Guardians | Your design (B-227); AtlasEngineCa's return radius; AzerothCore as a warning | Bound to a place, whole again when it is empty; a way may start outside and must lead in | Bound by its routes and its senses, not by being pulled back | Giving up and healing while you still stand there, what players of other games hate most |

Ideas are free. Of these only MIT, Apache and BSD projects may be copied from, and nothing has been. Supplementaries' licence forbids even rewriting its code, so it is left out altogether.

**One framework does much of this already: AzureCortex** (MIT, 1.21.1, four months old).[^cortex] Its trees are written in Java, it saves nothing, and it logs what and not why. We would still write everything this page is about, on top of someone else's young code. I would not build on it.

**Nobody we found makes a wide creature go straight over one-block slopes.** Mowzie's and SmartBrainLib's straight lines stop at every change of height, and so do those of the mods the second pass read. Alex's Caves' dinosaurs get stuck on exactly that.[^survey] It is the first thing to prove in the game.

# 1. The mind, piece by piece

The format is written out in [FORMAT.md](../../../prototypes/state-tree/FORMAT.md), one page and a half. A piece of the Leshy:

```json
"hunt.sprint": {
  "says": "Runs on all fours, and does not slow as it comes near.",
  "while": { "pace": "sprint", "box": "all_fours" },
  "stays": true,
  "go": [
    { "to": "gore", "when": "gap <= gore_range and rise < 1.5 and off < 25" },
    { "to": "hunt.walk", "when": "off > 45" },
    { "to": "hunt.jog", "when": "ahead != 'open' or gap < 2.5" }
  ]
}
```

| Piece | Pick | Why | Rejected |
|---|---|---|---|
| **States** | A flat list; a dot in the name means inside (`hunt.sprint` is in `hunt`) | Each name is a key that stands once, so an edit finds its place and a diff stays small | States nested in the JSON. No study was found of how nesting hurts models: this reason is opinion |
| **Nesting** | An outer state's tasks, doors and settings go on under the inner one | The hunt keeps its course while the pace beneath changes | |
| **Parallel parts** | Nesting, and several tasks in one state; and **aims**: what each part (head, each hand) follows, held in `while` like the pace ([section 12](#12-his-notes-of-2026-12-17)) | Enough for "walks while it holds you", and for "looks at you while it backs off to a tree" | Separate regions, which need rules for when two want the body; Vintage Story's task slots, which need priority numbers |
| **Ways out** | `anytime`; `go`; `otherwise` when something failed; `then` when all that can end has ended; `otherwise` when the time ran out. Each asked of the innermost state first | Priority can be read off the page | Priority numbers |
| **Choosing** | In a list, the first that opens | | |
| **One change a tick** | Always | Two states that send each other back and forth cost a tick each and cannot hang the server | Going on until nothing changes |
| **Moves** | `commits`: nothing around it breaks it off. Outer tasks wait, and go on when it ends. Only its own doors count, and `anytime`, but for what it `ignores` | A leap inside the hunt keeps the hunt and its route | "A state with no doors is a move", my first rule. The analyst showed an outer door breaking it |
| **Time** | Every state says `stays`, or has an end: `most`, or a task that ends by itself | The checker can prove nothing hangs | Limits by custom |
| **Going wrong** | One way: `otherwise`. All of them lead, in a few steps, to a state that stays | One path to test for a lost target, a failed task, a hold that broke | A handler for each cause |
| **Cooldowns, conditions to enter** | On the state entered: `rest`, `needs` | Written once, whoever comes; a refusal is logged | On each door |
| **Scores and chance** | `pick` among doors, at the moment a door is taken: `best` by score, or by `odds` | Every score is in the log. A creature in the middle of something is never pulled out by a number | Scores asked each tick, which dither |
| **Repeatable chance** | Draws come from a seed kept with the creature. A test names what chance gave | A fight can be played again | The game's own random source |
| **Facts** | Named, typed, declared in the file, rounded to two decimals as they are read | What the log shows is exactly what was decided on | |
| **Nobody there** | A distance to nobody is 999. No empty values | An empty value in a comparison is a trap | |
| **Things that happen** | A fact that counts ticks since: `hurt_ago < 20` | One mechanism, and a blow during a move is still there after it | Events, which are lost or pile up |
| **Conditions** | One line of text, `gap < 5 and off < 25`, typed against the file's own names | A Heddle rule says the same in some ten lines of JSON, and needs a world to answer. Models do write code worse inside JSON:[^survey] that was whole programs. In the first trial below the checker found 25 faults, repeats counted, and none was in how a condition was written | JSON for conditions; scripts for conditions |
| **Heddle's rules** | As facts: `{ "type": "rule", "condition": ... }` | All of Heddle's, Qualia's and Cantrip's vocabulary, without the mind needing a world | |
| **What holds** | `while`: pace, box, pose, whom it holds, labels; if need be only between two marks of a clip. Worked out from the states that are active, so it ends with them however they end | Nobody can forget to let go. Vitae's grab, broken off by an unload, leaves its victim without gravity;[^survey] this cannot | Switching on at the start and off at the end |
| **What it does** | `do`: tasks from a list the mod prints. A pack script may add its own | | Script code inside the file |
| **Animation moments** | A clip's length and its marks (`hook`, `let_go`) come from the exporter. A task says `"at": "hook"` | Moving a key in Cascadeur moves the blow. Mowzie's keep tick numbers in code[^survey] | Numbers in the tree |
| **Shared pieces** | None yet. Copy | A file stands by itself. With five creatures we shall see what repeats | Included files |

# 2. Made for agents

An agent reads text, writes files and cannot watch the game. What that led to:

- **One obvious way to write a thing.** Where there were two, one went.
- **The file is complete.** The Leshy's is some 335 lines, 14 KB, 29 states, with its numbers, its facts and its memory.
- **The checker refuses, with the place and the cure.** For example: `anytime[3]: and anytime[2] can both be open at once: it would go to and fro between fall and flounder every tick. Say in one of the two which it "ignores"`. In the trial 39 kinds of fault are each refused in the right words.[^tree]
- **It checks what models leave out.** Missing transitions are the fault that grows fastest with size in machines models write.[^survey] So it asks for every way out, and for an answer to each thing way-finding may say.
- **A random run finds the rest.** A million and a half ticks take some ten seconds. It bends the facts toward doors not yet taken: before it did, it never once gored. It found three ways the Leshy would have flipped back and forth every tick, in water, when called while told to be calm, and when called from where it could not come. Each is now a check or a rule.
- **Stories are the tests:** facts by tick, and the state expected. 25 are written.
- **The log is sentences, and plays again.** From the trial:

```
t=40 hunt.sprint -> gore because gap (4.6) <= gore_range (5) and rise (0) < 1.5 and off (2) < 25 [hunt.sprint.go[1]]
t=332 hunt.baffled -> leave_be because time_here (100) >= 100 [hunt.baffled.go[3]]
```

  `ask fight.log gore 35` answers why it did not gore at that tick. A hunt writes some 65 bytes a tick, 5 MB an hour for each creature that is logged in full.

**Tried on models,** twice. Each got the guide, the list of types, two examples and a designer's paragraph, and was told not to read the code.

| | Model | Checks until good | What it got wrong at first |
|---|---|---|---|
| A bridge troll, first guide | Haiku | 6, one for a hidden byte PowerShell writes | Ways out, limits; invented a name for the light |
| | Sonnet | 3 | The same, and the same invented name |
| | Opus | 4 | Read a sentence of the guide as it stood, and the checker did not |
| A moor hound, the guide rewritten | Haiku | 4, one spoilt by its own editing; then twice more, when the random run showed it going back and forth | No answer to `arrived`, `no_way` and the leap |
| | Sonnet | 3, one spoilt the same way | No answer to `arrived`; a hold that can fail, and no way out |

On the hound both stumbled on the same two gaps, and both said so and did not make something up: how far the *player* is from a place, and a rest after a miss only. Both can be said now. A good file can still be wrong: Haiku's hound gives up eight seconds after it starts to run, where the designer wanted eight seconds of not getting at you. No checker sees that.

After the troll each was given a fight's log and the words "It never gored me. It just jogs up and grabs." I had planted one fault. All three found another that stood before it, which I had made without knowing. They believed the log.

These are a handful of runs, not a study. They show the format can be learnt from a page. Their complaints were worked in after each round. The papers are kept in `prototypes/state-tree/trial/`.

**What the checker cannot know.** It runs on the command line, without the game. Types that a pack's script adds must be declared in a data file beside the script, so that both the checker and the game read the same declaration. Heddle's own rules are checked against the schema Heddle's jar carries; a rule a script registers can only be listed as unknown.

**You come second, and need little:** the picture (`tree.js picture`), the numbers with a line each, and in the game `why` and a way to set a number while you play.

# 3. The way, piece by piece

| Piece | Pick | Why | Rejected |
|---|---|---|---|
| **The land** | Floors: for each column, every height a body can stand on, with the room above, from the blocks' real shapes. Worked out where the search looks, and kept a few seconds | Other engines turn their worlds into just this | A navigation mesh, rebuilt at every block changed |
| **The body in it** | Its real box, at the height of its pose. On all fours a route may go under what it must then leave before it can stand | The game takes a body in whole blocks and one height[^game] | |
| **Its arms** | A route must hold the box, and pays a little where it does not hold the room the model fills, which the exporter measures for each pose | A way two blocks wide holds the Leshy's box and not its arms; it wants four[^moves] | Closing such ways: it could no longer follow you into a narrow one |
| **Cost** | Ticks, for everything, worked out from the paces and the clips | "Walk round, 90; rear and leap, 55" needs no tuning | Points |
| **The search** | Eight ways, then the route pulled straight | In the trial it found routes as short and as straight as a search at any angle, in two fifths of the time or less when it walks, and never slower with leaps[^way] | Theta*. I expected it to win |
| **Straight** | A leg is joined only if the body's box, swept along it, finds a floor at most a step up or down all the way, with room above to be lifted by that step. An eighth of a block at a time | Vintage Story switched its straightening off because creatures fell off ledges. This cannot leave its floor | |
| **Ways of going** | Kinds of leg, each with what it needs, its ticks, its box and its plan: walk, wade, drop, let itself down, climb, leap, push through leaves; later swim, fly, land. A body looks for leaps only where the rest give no way or one half as long again, unless its file says always | The search weighs them together. A new kind is one entry. Leaps are dear to look for: they made a search on steep hills three times as long | A search for each |
| **While it thinks** | It steers toward the goal, and walks the best part of a route as soon as there is one | It never stands and thinks, as Creatura's do not | |
| **Turning** | A price on each turn, and a follower that aims a few blocks ahead, leaves a leg early only when it can go straight on, and never goes faster than the pace whose turning circle still meets its mark. A long body keeps its length clear of the corner | At a sprint and 4 degrees a tick the Leshy's circle is 5 blocks in radius. Horizon smoothed the route itself, and machines left the mesh and slid[^survey] | Smoothing the route |
| **A budget** | So many places a tick, the same for all its fallbacks; small searches first, larger ones only when it stands at the end of a small one. **One budget for all creatures together as well as each,** and slower thinking far from players | No hitch | Another thread, for now: the game's view of the land for a search holds the live chunks, not a copy.[^game] The search reads only a map handed to it, never the world, so a worker thread is a switch later ([section 12](#12-his-notes-of-2026-12-17), notes 2 and 8) |
| **A changing world** | The next few legs are looked at again as it goes; a leg that closed ends the route there. A new route must be clearly better, so it does not flip between two | Baritone's two rules | |
| **Stuck** | Moved much less than it was told to, for a second: try a step aside, then search again; again: say `no_way`. After a failure it waits longer each time | Veloren's and MineColonies' rules | Teleporting |
| **Unloaded land** | The edge of the world. The best place so far is the goal | It never loads a chunk | |
| **Trees** | Round them. Leaves are full blocks in this pack; a body that may push through pays for it and leaves them standing. Branches and roots by their real shape, read when needed and never kept, for trees grow. **A body that may fell trees** (the Leshy at a sprint) has a leg kind, **fell**, priced as the time its swipe loses, within its file's limits ([section 12](#12-his-notes-of-2026-12-17), note 10) | In Dynamic Trees every branch, thin or thick, is closed to the game's finder, and a root of radius 5 or more is too high to step over[^survey] | Breaking them, for bodies not given the move |
| **Which creatures** | Only those with a body file | | |

**The trial, on made-up land** (200 lands of each kind, some 70 blocks to go, the Leshy's width, speeds and turn; heights only, no caves; a program, not the game):[^way]

| Land | In eight ways, and pulled straight | Gets there walking | With climbs and letting itself down | With leaps too |
|---|---|---|---|---|
| Steep hills | 71 block steps become 5 legs | all | all | all |
| Wooded hills | 70 become 1.5 | all | all | all |
| Terraces three high | 83 become 8 (on the 14 it can walk) | 14 of 200 | all | all: 224 leaps, 246 climbs, 43 times let down |
| A gorge seven wide | becomes 3, one a leap | none | none | all |

- **A slope of twenty steps taken slantwise** is four legs that turn 7 degrees in all; in eight ways it is 18 pieces and 138 degrees.
- **It leaps when it can run up, and climbs when it cannot,** with nobody telling it to: a leap must have six clear blocks behind it, and a landing on its feet costs the 25 ticks of B-224's clip. That is also what you asked for, a leap "when in a sprint". The climb's price is a placeholder until it has a clip.
- **A search takes under a millisecond on easy land; on steep hills 3, or 10 with leaps looked for; on terraces 9, or 32,** in a program that reads made-up heights. Real blocks cost more, and how much is not known: the first thing to measure.

# 4. The line between the mind and the way

**The mind asks, by a task and by what holds in the state:**

| | Where it is written | The Leshy |
|---|---|---|
| A goal | `go_to`, with how near | the player; the foot of a wall |
| How urgent | `pace` | walk, jog, sprint: the top pace |
| What is allowed now | `ways` | hunting: walk, leap, climb. With a player in its hand: walk. A state that hunts quietly would leave out the leap |

**The way answers, as facts:**

| Fact | Says |
|---|---|
| `going` | looking, under way, arrived, no way |
| `ahead` | the hardest of the next 12 blocks, as far as the next crossing: open, steep, round |
| `crossing` | a leap or a climb may be begun now |
| `stage`, `landed` | how far the crossing it is on has got; on its hands or on its feet |
| `why_no_way` | walled in, too high, too far, the land is not loaded |

**Who owns a crossing?** The plan session leaned to "way-finding proposes it, the tree plays it as a committed move". I argued it both ways, drew it, and the analyst broke the first drawing. Where it stands:

- **The tree owns whether, what may break it, and what comes next.** It takes the offer through a door, into a state that commits: `hunt.leap`. It says there that a stagger waits until the landing, and what follows on hands or on feet.
- **The way owns how, from the first stride to the last, clips and box included.** My first drawing split the leap into five states, each with its clip. But B-224's leap is one plan, played alike on both sides, whose landing clip begins ten ticks before the ground.[^moves] Two owners of one clock would pull it apart.
- **So the way gets one task, `cross`,** which always ends: done, or failed with a reason. Unreal tells the start of a link and not its end, and that is where its users suffer.[^survey]
- **An offer is always good.** It opens a little before the take-off, is looked at again each tick, and lapses when the place is passed or the land changes. Not taken, the way seeks another. A creature can never stand before a gap waiting for a door that will not open.
- **The checker keeps both sides honest:** a state that allows leaps, with no door that answers one, is refused. So is one with no answer to `no_way` or `arrived`.
- **Against it:** Baritone gives the crossing to the way alone, and so has no hand-over at all. But its player has no clips, and nobody needs to read its tells or stagger it.

So your "pathfinding states" are both: the kinds of leg the route is made of, and the states the creature shows while it goes over them.

**What a test without a world can stand in for.** The answers above are facts, so a story simply says them: there is no way, a leap is offered, the plan failed. That proves the mind. It says nothing about whether the route is good, which the way proves by itself, on land written as rows of heights, also without the game. What neither can judge: real block shapes, the two clocks of server and client, and how it looks.

# 5. The body and the show

| Piece | Pick |
|---|---|
| **In the creature's tick** | One goal, first in rank and not to be interrupted, that holds every flag, so vanilla's goals do not run beside it. Goals decide before the same tick's movement.[^game] The game takes those flags away while a mob rides it, so it lets no mob ride. A creature that thinks with the game's Brain is refused with a message |
| **Speed and clips** | As now: the server sets the pace, and the client picks the clip from how far the creature really moved, changing at the moment of the stride the exporter worked out |
| **A clip played once** | The server sends its name and when it began. Names, not numbers in a list: Mowzie's broke on those[^survey] |
| **The box by pose** | As B-224 has built it: laid anew after the creature's own tick, on both sides, and never grown into a block. The game's size event is not used: it comes for every entity on every thread, and already while the creature is being made |
| **Leaps, climbs, letting itself down** | B-224's plan: a list of numbers made once on the server, played by the same function on both sides |
| **Slopes and steps** | The body goes up in a straight line; the game lifts it a block at a time, and Tendon eases that and places the feet, as now |
| **A climb** | A clip for ledges two high and one for three. The plan moves the body up and over; Tendon holds the hands to the edge and bends the rest, which is the first piece of its third stage ([its plan](/proposals/ik-mod.md), section 7). Hit halfway, it goes on unless Cantrip breaks it; then it falls. A player standing on the edge is pushed |
| **Holding a player** | B-224's seat, as what holds in a state (`grip`), from the mark where the hand closes to the mark where it opens. It lets go at the state's end, at death, unloading and log-out. **His call of 2026-12-17 (177 A, to be looked at again if it looks wrong; 178 B, the camera always turned):** the player rides the Leshy itself, placed each tick at the hand from the hold tables on both sides, with no unseen seat; the held body turned past upright and the held player's camera turned by hooks on the players' computers ([section 12](#12-his-notes-of-2026-12-17), note 6) |
| **Hits** | A `hit` covers the way its reach has come since the last tick, and nothing solid may lie between. The same for the hand that grabs |
| **A fast body on screen** | It is drawn where it was three ticks ago, about a block behind at a sprint, so a blow lands before it is seen to touch. What is played as a plan on both sides has no such lag, as B-224's leap. So the gore, which runs straight and cannot be broken off, should be a plan too |
| **Cantrip** | Asked of Cantrip: two things in Heddle's rules, "is it broken" and "give a stun". Then neither mod names the other |
| **Tendon** | It needs to be told what to hold, and by the suite's rules neither mod may name the other. The smallest way: Tendon's planned public interface, reached as an optional mod's is. That is a change to a rule of the build, for the plan session |
| **Sent to players** | One short note when a creature's look changes: clip, when it began, pose, box, plan. To all who see it, and to one who comes later. Never the state or the facts |

**Seated or pulled?** Saint's Dragons holds its prey without riding: each tick it sends them, as motion, the way that is left to the claw.[^saints] Its hold lasts half a second; ours is up to eight. Weighed for the held player:

| | Seated (the pick) | Pulled |
|---|---|---|
| **How still they are** | Their own computer sets them on the seat each tick. In the sum, within a tenth of a block of the hand, however slow the line[^hold] | Their own walking and falling go on beneath. Pulled the whole way, as it does, they swing by some six tenths of a block at best, and ever wider once the line is two ticks late. Pulled by a third of the way it settles, and lags by up to half a block in the lift |
| **On a server** | | The game throws out whoever hangs in the air for 80 ticks unless they ride, or the server allows flight[^game] |
| **Walls** | They go where the seat goes, so the hand must keep clear of walls | They stay behind a wall by themselves: its one real gain |
| **Faults seen elsewhere** | Getting on something else while held; a holder that vanishes; being saved with the seat[^saints] | Fewer |

**His call of 2026-12-17 (question 177, A, to be looked at again if it looks wrong): the seat is the Leshy itself,** not an unseen stand: every mod read that grabs players does it so (Twilight Forest's yeti, Alex's Mobs' tarantula hawk, Alex's Caves, Carry On), and it leaves no extra entity behind. What the table says of "seated" holds for it unchanged. Logging out is sharper: the game saves what a lone player rider rides into the player's file, so the grip must let go in the log-out event, proven on a server ([section 12](#12-his-notes-of-2026-12-17), note 6).

**Three rules make the seat safe.** While held, refuse not only getting off but getting *on* anything else: the game then skips the refused getting-off and lists them on both, which is Twilight Forest's bug.[^game] Clamp the hand's place, so that their head is never in a block. And one leaving action for every way out, which `grip` is. With a client half the seat can be set at the hand as it is drawn, and the last tenth goes too.

# 6. What a body says of itself

Beside its tree a creature has a body file. The exporter writes what it can measure; the rest is by hand, and most has a default. This is a whole humanoid:

```json
{ "format": 1, "kind": "walker", "box": [0.6, 1.95],
  "paces": { "walk": 0.11, "run": 0.2 } }
```

From that it walks, wades and drops, takes a block in its stride, turns as fast as its size allows, goes straight up a slope, and spends a common creature's budget. [Four bodies are written out](../../../prototypes/way-finding/BODIES.md):

| | Says more than the humanoid | Where it can go, in a circle of terraces three high[^way] |
|---|---|---|
| **Humanoid** | | a quarter, and another quarter it cannot come back from |
| **A four-legged one** | its length, so it keeps its tail out of corners; a leap with its limits and its clip | the same |
| **The Leshy** | three boxes by pose, slopes it will not sprint, leaps with a run-up, climbs, letting itself down, its limbs for Tendon | all of it |
| **A flyer** | folded and spread; a glide that is wide and slow to turn, a beat that is neither; where it may land or perch | not tried |

**The search asks one question of the land: what can this body do from here, and what does it cost?** Walkers, climbers and swimmers answer from the floors. A flyer answers from empty space: straight where it can see, as most mods' flyers do and do no more, else through large empty cubes; it steers by a ring of directions, and a swoop is a curve tested whole. I would build the question now and the flyer's answer with the first flyer.

**What each kind costs,** as a budget and not a measurement: a boss 0.3 ms of the game's 50 a tick; a common walker 0.03; a flyer in a group less, since most of its time it only steers.

**What a creature that exists already needs:** one of the pack's through EntityJS, the two files, and its script's goals taken out. One of the game's or a mod's that runs on goals, the same two files; its own goals then stand still, but what it does in its own tick goes on, so each has to be looked at. One on the game's Brain, not in the first versions.

# 7. Guardians, and fairness

Your guardians ([mobs](/systems/mobs.md), "Guardians") are a design of their own (B-227). What this gives them:

- **A judgement of a place, with no creature there.** Given a body, a middle and an area: how much of the ground it can reach and come back from, by which ways, how much of it has room to run up, whether there is a wall to throw at, and in words why a place fails. It is the play's own search asked from everywhere at once, so the two cannot disagree: in the trial they gave the same answer on all 100 routes. There it took 24 to 132 ms for the Leshy in a circle of 40 blocks, to be spread over ticks. It uses no chance, so the same land gives the same answer, and it never loads land.
- **It counts the rocks you could cheat from:** places you can come to without building, where it cannot get at you. On made-up hills and terraces there were none for the Leshy, or one in a thousand; for a humanoid on terraces three high, three in four. Such a place is refused, so question 3 should seldom come up.
- **It counts the pits:** places you can fall or be thrown into and, with nobody allowed to dig or build, not leave. On terraces two in a hundred, at worst eight. A few should be refused as well, or your rule about digging needs a way out for them.
- **It never leaves its area, and no file can forget that.** The tree says `"area": { "radius": 48, "under": 15 }`, and the rest is not left to the tree's doors: no route leads out, no leap lands or flies outside, and whoever is outside is nobody to its senses. So a hunt ends at the edge by itself. It keeps its whole body in, arms included, some two blocks from the rim. Pushed out all the same, it is set back where it last stood well.
- **The same line holds for you:** outside, you cannot hurt it, and it does not see you. Step in and you are both in the fight. Players of other games hate it most when only one of the two holds.[^threads] B-227 should show the edge, and answer a refused hit with a sound and a spark as well as words.
- **When nobody is in its area it heals fast:** after five seconds, to full in ten (my numbers). A player hiding inside still counts as there, so it never heals fast while you stand on its ground. Only players count, not their pets. The five seconds also cover being thrown over the edge.
- **The area's shape** is a sphere cut off by the surface, and belongs in one place that the building rules, the messages and the creature all ask.
- **It comes back whole.** Its file says `"comes_back": "fresh"`: no state, memory or cooldown is saved, only its area and where it last stood well. Other creatures come back as they were. A player in its hand is let go first, either way.
- **A map of the sphere, kept.** Nobody builds there while it lives, so what the judgement worked out can stay: a route from it took a quarter of the time of a fresh search or less, and in the game it reads no blocks at all. What can still change the land: trees growing, fluids, fire, ice, explosions, other creatures, the guardian felling trees. Every change in a loaded chunk passes one call (`LevelChunk.setBlockState`); a hook there marks a column whose blocks changed shape, and it is worked out again; the next legs are looked at as it goes in any case.[^game] **The map lives in memory only, made again whenever the guardian's land loads, never saved:** its edge can load without it, and trees grow there unseen. Some 100 to 150 KB a guardian. The same map serves any bounded place visited often, such as a dungeon ([section 12](#12-his-notes-of-2026-12-17), note 1).

**What "the surface" is.** The game keeps a height for every column, but counts tree trunks or water in it, and it changes with what players build. So:

- **Take the bare land as the generator makes it,** which can be asked without loading anything: no trees, water, buildings or carved caves are in it, though a great cave that opens at the surface is.[^game] Asked once, at every fourth block, when the guardian is placed, and kept.
- **Over a place the surface is the lowest of that land within 8 blocks.** Else the face of a cliff, or the ground under an arch, would count as deep under its top, and you could build there. In the trial both come out right, and a mine 16 blocks down is nobody's.[^way]
- **For one that lives below,** the same line, and the top 5 blocks are free, the outer 8 of a cliff's face too.
- **Where it fails:** ground under a roof of land wider than some 16 blocks and more than 15 under its top is outside. The creature does not go there either, so nobody is wronged.
- **In a world with a roof,** such as the Nether, there is no surface, and the sphere is whole.

**What "where it was standing" is.** The last place where it stood well: on the ground, dry, with room to stand upright, inside its area, with a way home, and not in a crossing. Noted once a second. In mid-leap that is where it left the ground; on a ledge it climbed, the ledge.

- **When its land is back,** the place is looked at again: the floor within a block of where it was, room, dry, a way home. If it no longer holds, it stands at home, as you said. If home does not either, at the nearest place to it that does. If there is none it does not appear, and the log says so: never in a wall. **Then its area is open** until it can stand again, and a command frees one for good: a lock must not outlive its guardian, as one boss mod's endless night did.[^threads]
- **The note about a guardian is the truth, not the creature:** the creature itself is never saved with the land, so a crash cannot leave two, or none. Its area holds while it is not there.

**A wall of three blocks no longer stops the Leshy,** and in its area nobody can build one anyway. What still stops it, all of it numbers in its body file: a natural ledge of four, a gap narrower than two blocks, a roof lower than its back, water deeper than it wades. And the edge of its area, which is your way out. When it cannot get at you it says so to its tree, and the tree decides (question 3).

# 8. When things go wrong

- **Closing the world, unloading, an error in a script, `/reload`: one rule.** A state that stays is begun anew; from a move, it begins again where the tree starts, and the next tick it looks about. No move is ever taken up in the middle.
- **What is kept, but for a guardian, of which nothing is:** the state's name, the memory, the cooldowns and the seed, with the creature itself. On loading, box, gravity and grip are first put back to rest.
- **Files loaded anew** are checked first; one with a fault leaves the old tree running and says so.
- **A fault in the mod's or a script's code** is caught, logged with the last twenty changes, and the creature begins again. After three in a minute it stands still and says why.
- **Death** ends every task and everything that holds.
- **The mind's own cost** was 5 to 7 millionths of a second a tick in the trial. The facts cost more: each kind has its own rate, and is read only while a door asks.

# 9. Shown to work

**The Leshy** is written whole, from your words and B-224's list:[^moves] [leshy.tree.json](../../../prototypes/state-tree/leshy.tree.json). Shortened:

- **At any time:** staggered when Cantrip breaks it, but not in the air; falling; out of its depth; calm when told.
- **Calm:** stands, strolls, heals when its area is empty, comes when called. Senses you: 30 blocks; 10 crouching; 5 crouching behind it.
- **Hunt:** notices you and turns, the warning; walk, jog, sprint. Within it the **leap** and the **climb**, as moves.
- **Cannot get at you:** stares for five seconds, looks about once, stares again, then leaves you be for twenty seconds. Shoot it, and it comes at once.
- **Gore:** from the sprint within 5. Then it wheels round, and grabs if you are near, or runs on after you.
- **Grab:** reach, carry to the wall, throw. Step back in time and its fist closes on nothing. Fifteen half hearts from you in its hand and it drops you.
- **Recover:** the opening for you.

**The awkward cases, run:**

| Case | What happens |
|---|---|
| You log out in its hand | The seat lets go in the log-out event, before you are saved. The next tick it recovers, then calm. On the very tick the hand closes: the same |
| The landing is gone | Before the offer is taken: there is no offer, and it runs on. As it rears: the leap is given up, it stands and recovers. In the air: the plan fails, it falls, stands, recovers |
| `/reload` in mid-gore | The gore stops, it begins again calm, and hunts the next tick. The gore still rests |
| Its land unloads in mid-leap | It comes back where it left the ground, calm and whole. If you are near, it hunts |
| You step over its edge | The next tick or the one after you are nobody, and it goes calm. After five seconds it heals. Step in, and it hunts |

**The second creature,** [a wisp](../../../prototypes/state-tree/wisp.tree.json), was chosen to be unlike: it floats, harms nobody, chooses by chance whether to lead you to something good or into the bog, waits for you when you lag, and grows kinder with each traveller it has led well. Ten states. It needed nothing the Leshy had not, but for odds and a glow. The troll and the hound are the models' own.

# 10. Where it lives

| | For | Against |
|---|---|---|
| **The pack's scripts** | No new mod. The trial's engine is plain JavaScript, and B-224's box and leap run as scripts today | A search over thousands of places in the script engine, in the server's tick. A look for one leap takes B-224's script 4 to 8 ms of the 50 a tick has;[^jump] a search weighs hundreds. The same code cannot serve the game and a checker with tests of its own kind. Other mods cannot use it |
| **In Heddle** | Every suite mod could call it | Heddle holds what several mods must reach; nothing needs to reach this. Each change to a creature would touch the library under all the others |
| **In Tendon** | Both serve bodies | Tendon only draws, on the player's computer, and stands alone |
| **In Cantrip** | Its Species have an empty place for behaviours | A wisp is not magic's |
| **A new suite mod on Heddle** (pick) | By your rule of 2026-12-11: "each system that needs Java of its own will be a mod". The build, its checks and its server runs exist | One more mod to keep, and the suite's own demands on it: a watched test on a server for each thing it does to the world |

**Way-finding changes the argument.** For the mind alone and one creature, scripts would do. The way needs Java. So it is one mod with all four parts, and one question, not three. The mind and the way are kept free of any game class, as Tendon's walker is, so the same code runs in the game and in the checker on the command line.

# 11. Build order

Each step is useful alone. A segment is one sitting of a build session with its tests and review, as the suite counts them. Sizes are guesses, and the analyst found my first ones too small.

| Step | What | Segments | In all | He sees |
|---|---|---|---|---|
| **0** | B-224's jump: built, with its choice of landing, its arc and its plan as plain functions. It waits for its reviews and his look | | | The jump, by command |
| **1** | The mind without a game: engine, checker, command line, picture, log, stories | 2 | 2 | Nothing in the game |
| **2** | The mind in the game: facts, tasks, saving, box, clips, `/leshy come` and its kin; the Leshy's calm and hunt on it in place of its script's goals | 3 | 5 | It hunts him, warns first, gives up |
| **3** | Its leap as the first crossing: offers from B-224's landing choice, the plan on both sides | 1 to 2 | 6 to 7 | **It leaps by itself** |
| **4** | The gore, then the grab and throw; Cantrip's two rules | 2 to 3 | 8 to 10 | **The whole fight** |
| **5** | His side in the game: `why`, numbers while he plays, and a command that makes a fact so, to see a rare state | 1 | 9 to 11 | Both |
| **6** | The way without a game: floors, search, straightening, follower, on drawn land | 2 | 11 to 13 | Nothing in the game |
| **7** | The way in the game: the real cost measured first; budget, the leap moved into it, letting itself down | 3 | 14 to 16 | Hills in straight lines |
| **8** | Judging a place, the area and its shape, coming back, the kept map | 2 | 16 to 18 | What guardians need of this mod; placing them and forbidding building is B-227's own work |
| **9** | The climb: its clips, Tendon's hold | 2, and the clips | 18 to 20 | It climbs |
| **10** | A second creature with another body | 1 to 2 | 19 to 22 | Another creature |

**Changed by his notes of 2026-12-17** ([section 12](#12-his-notes-of-2026-12-17)). What they add to the steps above, and the new steps after them:

| Step | Added | Segments added | Note |
|---|---|---|---|
| **2** | Aims: what the head and each hand follow, held in `while`, sent in the look note | 0.5 | 5 |
| **4** | His call (177 A, 178 B, 2026-12-17): the hold rides the Leshy itself (no dearer than the seat); the held body turned past upright and the held player's camera turned | 1 | 6 |
| **4b** (new, after 4) | Felling trees at a sprint: the swipe stride, Dynamic Trees' felling, the Leshy passing leaves | 1, and the swipe stride's clip | 10 |
| **6** | The search reads only a map handed to it, never the world; footing checked as ETH's robots do, in the straight-leg sweep | 0.5 | 2, 8, 9 |
| **7** | The block-change hook; one budget for all creatures and slower thinking far from players; the **fell** leg; footing in the follower | 1.5 | 1, 8, 9, 10 |
| **8** | The kept map made on load, never saved | 0 | 1 |
| **11** (new) | **Speed:** a kept map for a dungeon or other bounded place; a worker thread for searches, only if spark shows them heavy | 2 | 2, 8 |
| **12** (new) | **Packs and swarms:** groups in the file, the summon task, the map of arrows for a ground pack, flocking for flyers, and the flyer's own way for a swarm's leader | 4 to 5 | 3 |
| **13** (new) | **Walls and ceilings:** surfaces, the legs round an edge, the box by face; and Tendon's limbs on a wall, in Tendon's own plan (2 more there) | 3 | 4 |
| **14** (new) | **Bodies in segments:** the trail, parts as the Ender Dragon's are, the trail's width in the search | 2 | 4 |

- **The Leshy's path, steps 0 to 10 with the additions: some 24 to 27 segments** (was 19 to 22). Leaving out step 10 and step 5 as before: some 22 to 24.
- **The new steps 11 to 14: some 11 to 12,** each useful alone, and none needed by the Leshy. Step 12 is what the Leshy's summons need; his order for the new kinds (179, 2026-12-17) is packs and swarms, then walls and ceilings, then segments.
- **What needs what:** 8 and 9 need 7, which needs 6. Steps 4 and 6 may run at the same time.
- **And for the new steps:** 4b needs 4 and 7 (the leg kind); 11, 12, 13 and 14 need 7; 11 needs 8's kept map.
- **Out with no harm to the Leshy:** 10, and 5 (the picture is in step 1, and an agent can turn the numbers). The kept map in 8 only saves time, and can wait until the cost is measured. That leaves 17 to 19 in the table above, and some 22 to 24 with the additions below.
- **Can wait, at a price:** 9. Until it is there, a ledge is leapt or walked round, and the author has asked for it. It also waits for its clips and for the decision on Tendon.
- **A good place to stop and look is after 4:** a whole boss on today's path finding. If step 7's first measurement comes out bad, everything before it stands.

# 12. His notes of 2026-12-17

He read [the explainer](../../../reference/research/2026-12-17-state-tree-survey/explained.md) and sent eleven notes (B-229). Each is answered in full, with his words, costs and what could go wrong, in [the notes file](../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md); the eleventh, on the game's speed, in [the speed survey](../../../reference/research/2026-12-17-speed/README.md). In short:

| His note | Now a requirement | The answer |
|---|---|---|
| **1. A guardian's map, made beforehand** | A guardian works from a map of its area with its floors, leap gaps and climb spots, made once | Right about the gain, half right about "only guardians": trees, fire, ice, fluids and creatures still change a guardian's land. A hook on the one call every block change passes marks the columns whose shape changed, so a map stays true; the same map serves any bounded place, such as a dungeon. Made in the judgement's pass, kept in memory (100 to 150 KB), **made again on load and never saved** |
| **2 and 8. Other processor cores; dense dungeons** | Dense dungeons of such creatures stay playable; heavy work can move to other cores where it helps | Only the way searches gain from a thread, and only reading a copy (the game's chunk store waits for the server thread when asked from another). Deciding is too cheap to move; facts, movement and hits must stay. Cheaper and first: one budget for all, slower thinking far away, shared maps; a worker thread only if spark shows searches heavy |
| **3. Herds and flocks** | Packs and swarms, summoned or not; the Leshy summons hounds and bats | Groups in the creature's file, with a leader and shared facts; a ground pack follows one map of arrows; a swarm steers as a flock, its leader alone searching when stuck. Step 12 |
| **4. Segments; walls and ceilings** | Planned, no longer left out | Parts worked out on both sides as the Ender Dragon's and Alex's Caves' are; the search tests a trail's width. Walls and ceilings: faces as floors, legs round an edge, the box by face, Tendon's limbs on a wall. Steps 13 and 14 |
| **5. Parts following a target of their own** | The head (and a hand) follow a target while the rest does something else | **Aims held by the state** (`look`, `reach_left`, `reach_right` in `while`), placed by Tendon; not Vintage Story's slots or parallel regions, which need priority numbers or rules for who wins |
| **6. Holding without an unseen mount** | Asked, then decided on 2026-12-17 (177 A, 178 B): a cleaner hold, and what forcing the camera and turning the body would take | **The player rides the Leshy itself,** as every mod read does it; the body turned by a hook before a player is drawn, the camera always, with no setting to turn it off, by NeoForge's camera-angle event and one small patch for its place |
| **7. Leaps for ordinary creatures** | Some ordinary creatures leap | Not Parkour: a leap is already a leg kind, written in a body file in one line, looked for only where walking fails |
| **9. Footing as ETH's robots check it** | **Adopted:** a pose is good only if every limb finds ground within its reach; the Leshy uses it | Lookups in the floors already worked out: under a millionth of a second a pose |
| **10. Felling trees at a sprint** | At a sprint the Leshy breaks trees in its way with its hands, without slowing | A swipe stride in place of a sprint stride; Dynamic Trees' own felling (`futureBreak`, which takes any creature and drops wood); the Leshy let through leaves, which are solid walls in this pack today; a **fell** leg priced by the time it loses. A guardian may fell trees in its own area, with the standard breaking, and they are not expected back (his call, 180, 2026-12-17) |

# The pillars

It serves creatures, which no pillar names. What it adds is for the realm: the fae can have rules a player can learn, and tells they can read, which is what separates a creature from a zombie with a skin ([custom mobs](/proposals/custom-mobs.md)). Towards "without the lag": only creatures that are given it use it, each with a budget.

# Questions for the author

**Answered on 2026-12-17** (asked as 174 to 176): **1 A,** one new mod. **2: Instinct.** **3 A,** "I have more plans for what Leshy will do during combat, but for now, A is fine." It is built as B-228.

He also asked whether Tendon should go into it: "Would it be wise for the state tree, pathfinding, and inverse kinematics to all be contained in that mod? Or keep IK separate?" **Kept apart,** his call the same day ("Yes, keep IK separate."), on these grounds: Tendon only draws, on each player's computer, and can serve a creature that has no Instinct file; Instinct decides, on the server. Where they must meet, at the climb, Instinct reaches Tendon's public interface as it would any optional mod's: without Tendon a creature climbs with its clip alone. That is the one exception to the suite's rule that no suite mod names another, to be made when step 9 comes.

**Asked on 2026-12-17 after his notes (B-229), and answered the same day** (his words are under [What I need from you](#what-i-need-from-you)): 177 to 182, written out in [the notes file](../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md#his-questions-from-177) and [the speed survey](../../../reference/research/2026-12-17-speed/README.md#his-questions).

**1. One new mod for how the pack's creatures behave and move?**

- **A. Yes, one mod, with behaviour, way-finding and the rest together** (my pick). Nothing more to decide when the next part comes.
- B. Not yet: the Leshy's fight in scripts now. It comes a little sooner, the way-finding still needs a mod later, and the fight is then moved.
- C. No mod. The Leshy keeps the game's path finding, with the leap added.

**2. Its name?** Short and old, like the others. All are free as addresses on Modrinth, and none is in the pack. CurseForge refuses to be read by a program, so look there before you settle.

- **Instinct** (my pick): what a creature does without being told. "Survival Instinct" and "Ars Instinct" exist.
- **Mettle:** spirit, what something is made of.
- **Wont:** a habit, "as is its wont". Easily misread as "won't".
- **Hackles:** what rises on an angry beast. "Hackles: More Spooky Lands of Wonder" exists.

**3. What does the Leshy do when it cannot get at you,** on a tree or a cliff, say?

- **A. It stares, looks about once, and after some fifteen seconds leaves you be for twenty,** unless you hurt it (my pick, until it has more moves). This is how it is written now.
- B. It stays below and stares until you come down.
- C. It throws something at you. That needs a clip and a design of yours.

# Defaults told, not asked

- Closing the world or `/reload` in the middle of a move drops the move, and whoever it holds.
- Breaking it with Cantrip while it holds you makes it drop you; in the air it lands first.
- It leaps where it can run up and climbs where it cannot.
- Only creatures that are given it use it. Other mods' and the game's stay as they are.
- The log of a creature's changes is always on for the pack's own, kept small; the full log of facts, with a switch.
- Files live with the pack's data, in text, and change with `/reload`.

# For B-224, whatever is decided

- Its plan from the lead to the landing is right as one thing: the tree will take it with one task, `cross`.
- Its box, laid after the creature's tick, is right, and the game's size event is wrong for it.
- Where the tree differs from its list, for it to judge: a player out of reach is stared at and then left be, where the list searches and then calms; the gore's three parts and the grab's reach and lift are one state each, with marks; water has a state of its own. Its leap from standing is the way's to know, as a second, dearer leap with its own clip and a short lead of its own; the tree does not tell them apart. The trial of the way leaves it out.
- Facts and tasks named as here (`crossing`, `stage`, `landed`, `cross`) save renaming later.
- **The hold:** the Leshy itself is the seat (his call, 177 A, 2026-12-17, to be looked at again if it looks wrong), which changes none of the rules here. While held, refuse getting on anything else as well as getting off, or they end up on both. Clamp the hand so that their head is in no block. Show them that hitting it is the way out.
- **The grab:** nothing solid between hand and player when it closes, a reach no longer than the hand looks, and an opening when it misses.
- **The gore:** a plan played on both sides, as the leap is, since in the sprint it is drawn about a block behind. Its hit covers the way the antlers came since the last tick.
- **The ledge, later:** feel for it with the body's box as Left 4 Dead does, one clip for two blocks and one for three, and stretch a clip only while no foot is on the ground.

# What the second pass changed

Gemini 4 Neon searched again over twelve questions ([its report](../../../reference/research/2026-12-17-state-tree-survey/11-second-pass.md)). Its findings are another model's claims, so I opened the sources of those the design would lean on. **Players' own words on Reddit are still unread:** it was refused there as I was, and saw only what a search shows of them.

| What it found | Looked at by me | What came of it |
|---|---|---|
| **Slopes:** five more mods, and not one draws a straight line over a step. It advises a sweep of the footprint that follows the floor | Three of the straight lines in their code: each stops at any change of height | **The pick stands,** for it is the same sweep. Two things are better now: the sweep goes an eighth of a block at a time, since at a half it had let 139 of 3,405 legs cut a corner; and the body leaves a leg early only when it can go straight to the next one's end (AtlasEngineCa/Pathfinding's rule). That more than halves its scraping: from 3.7 to 1.6 a trip on steep hills, from 9.0 to 1.5 on terraces.[^way] With it the body first circled or stood for ever at some corners, until its pace was bound to its turning circle |
| **Holding a player by pulling,** not by riding (Saint's Dragons) | Its code, the game's, two of the faults it lists, and a sum of my own | **The seat stays;** section 5 says why. Riding's faults become rules for it |
| **Guardians:** a visible edge, 3 to 5 seconds before healing, a sound on refused hits, only real players count, no lock that outlives the guardian, pits | Four of the threads and reports | The five seconds were here already. **New:** the area opens if its guardian can stand nowhere; pets do not count; the judgement counts pits you could not climb out of. The edge and the sound go to B-227 |
| **Ledges:** Left 4 Dead feels for a ledge with the body's own box; Hytale warns that jumps in the search cost too much | The slides; Hytale's page | The climb was planned so. **New:** a body looks for leaps only where walking and climbing give no way or a long one. On steep hills the leaps made a search three times as long and were never used. The Leshy's file says always, for leaping is what it is |
| **Stale exits:** a move that ends must not undo what the next has begun | Saint's Dragons' cure | Cannot happen here: what ends is stopped first, and what holds is worked out anew each tick. A test says so now. **New:** an answer of the way's carries the number of the question, and one that comes too late is thrown away |
| **A fast body is drawn behind its place** | The game's code, and a sum | True: about a block at a sprint. Sending its place oftener does not help at a steady pace. Section 5 |
| **For AI authors:** names, not raw numbers; few actions; examples leak | The paper | Paces, boxes and marks are names and the author's numbers have them; there are 12 tasks. Of five files models wrote here, one had taken over the name of a state from the Leshy's |
| **Its corrections of the first pass** | The two that touch the design | Epic's page on choosing by score can be read: the least or the greatest of the scores, not their product. Ours is plain arithmetic, and stays. Its correction about Cataclysm is a mix-up: the survey spoke of the game Cataclysm: Dark Days Ahead, and it read the Minecraft mod |

**Nothing it found moves the three questions, or the build order.** Saint's Dragons, AtlasEngineCa/Pathfinding and CNPC-npcpathfinding carry MIT licences, which I looked at. Only ideas are taken.

# Risks

- **Straight over steps with a wide body:** nobody we found has it. Step 7 proves it on real land before anything rests on it. If it fails, the creature keeps today's: straight where the whole line is clear.
- **The body between two clocks.** The server decides, the client shows it a tick or more later. B-224's plans answer it for leaps; nothing here has been seen in a game.
- **The follower.** In the trial it scrapes corners once on steep hills and six times on terraces, in 70 blocks. It is the least finished piece: each new rule has shown a new way to get stuck, found only by running hundreds of lands.
- **A language of our own.** The condition text is small and will be asked to grow. The rule: what it cannot say becomes a fact.
- **A tree can be right and dull.** No checker sees that. It is what your passes are for.

# Open questions

- What reading real floors costs.
- Whether water, pistons and Create's machines should push a creature as any other. Assumed yes; a plan then fails and it falls. Blocks on a moving machine are not in the world, and no search sees them.
- What asking the generator for some 600 heights costs, and whether every world of the pack answers well.
- In which order KubeJS's scripts and the tree files are read at `/reload`.
- Two creatures that act together: facts about others' labels would do, but no creature needs it yet.
- What players say on Reddit about bosses that grab, leap and guard.
- The trial's times are from one run on a computer doing other work. They compare kinds, no more.

[^survey]: [The survey](../../../reference/research/2026-12-17-state-tree-survey/README.md), its tables and the numbered files; what was read a second time is in `6-recheck.md`.
[^game]: `Mob.serverAiStep`, `Mob.updateControlFlags`, `GoalSelector.tick`, `WrappedGoal.canBeReplacedBy`; `NodeEvaluator.prepare`; `PathNavigationRegion`'s constructor; `ServerLevel.updateNeighborsAt` (NeoForge's neighbour event, for changes that tell their neighbours); `Heightmap.Types` and `NoiseBasedChunkGenerator.getBaseHeight`; `Entity.startRiding` and `removeVehicle` (the event may refuse the second, and the first goes on); `ServerGamePacketListenerImpl.tick` (80 ticks in the air); `LivingEntity.lerpTo`. The reading on riders, log-out and saving is written out in `prototypes/state-tree/README.md`.
[^moves]: `prototypes/leshy-moves/states.md` and `README.md` at `204cda82`, with the corrections of 2026-12-17 in its working copy, not yet committed (2.8 blocks of level ground to land on its hands, 0.4 to land on its feet, the air a leap needs, the short lead from standing); and the note above `leshyBox` in the Leshy's startup script on `task/B-224`.
[^jump]: B-224's measurement on a server with the full pack, 2026-12-17: 4 ms where it refuses, 8 where it finds one. From its session's notes; the review of that work was not yet in.
[^tree]: `node prototypes/state-tree/test.js`, 2026-12-17: all pass.
[^hold]: `node prototypes/state-tree/hold.js`: a sum with the game's own rules, not a game.
[^saints]: LilRicefield/saints-dragons at `fe6f90e1` (its source MIT), `CindervaneSlashGrabAbility`: hold from tick 16 to 26. Its file has neither a check for walls between nor a clamp. The faults: Twilight Forest issue 2091, Ice and Fire issue 5067.
[^threads]: World of Warcraft's forum, 2019-03-04 (an enemy that cannot be hurt and goes on throwing); Conan Exiles' forum, 2020-05-24 (reset by an invisible line); Enshrouded on Steam, where a player asks for just the author's rule; Bosses of Mass Destruction issue 146. Opened 2026-12-17.
[^way]: `node prototypes/way-finding/trial.js 200`, `compare.js 200`, `judge.js 20` and `area.js 10`, 2026-12-17, on the author's computer.
[^cortex]: `CortexRuntime`, `InterruptController`, `CortexDiagnostics`, `IncrementalPathSession`; no file of it reads or writes saved data.
