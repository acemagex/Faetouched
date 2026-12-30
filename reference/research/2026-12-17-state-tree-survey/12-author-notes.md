# His notes on the explained survey, answered (B-229)

The author read [the explainer](explained.md) on 2026-12-17 and sent eleven notes, word for word at the end of `reference/research/2026-12-12-author-answers.md` (search for "B-229"). Ten are about Instinct and are answered here; the eleventh, about the game's speed, has [its own folder](../2026-12-17-speed/README.md). What changed in the design is in [the proposal](../../../knowledge/proposals/state-tree.md), section 12.

Each note gives his words, what is now a requirement, the answer in plain words, what it costs and what could go wrong. Claims are marked as the survey marks them: **READ** (the code or page was read), **SAW** (only a search result or a summary), **MINE** (my own reasoning or sum, no source).

## 1. A guardian's map, made beforehand

> "A map of the land made beforehand could be useful for performance, no? Couldn't we have a guardian parse it's environment, save the map, build out things like jumpable gap paths and climbable spots, and use that to mitigate performance problems? This could only work for guardians because their environment cannot be changed while they live."

**Requirement:** a guardian works from a map of its area, made once, holding its floors, its leap gaps and its climb spots; a search on it reads no blocks.

**Is he right?** Yes about the gain, half right about "only guardians".

- **The gain is real.** In the trial a route on the kept map took a quarter of the time of a fresh search, or less, and in the game it would read no blocks at all, which is where the real cost is expected to be (the proposal's first open question). MINE, from the trial's figures.
- **A guardian's land still changes without any player.** What can change blocks in a guarded sphere, with nobody building:

| What | Changes the floors? | How often |
|---|---|---|
| Trees growing: saplings, and Dynamic Trees, whose branches thicken and spread for as long as the tree lives | Yes, branches and leaves are floors and walls | Often, slowly |
| The guardian itself felling trees (note 10) | Yes | In every fight with trees about |
| Fire: lightning, lava next to wood, and fire spreading through leaves | Yes, it removes leaves and logs | Rare, but whole trees at once |
| Fluids: a source next to a block that is broken, rain filling nothing (rain makes no water in this version) | Yes where water spreads into a hole | Rare, unless something breaks |
| Ice forming and melting on water in cold places, snow layers piling up in snowfall | Yes: ice is a floor; snow raises a floor by an eighth | With weather and seasons |
| Falling sand and gravel | Only once their support goes | Rare |
| Leaves decaying | Only after logs go | After a felling |
| Other creatures: endermen carrying blocks, creepers and other explosions, ravagers, a wither | Yes | Rare, but large |
| Crops, grass spreading, flowers, sheep eating grass, farmland trampled | No floor change worth a rebuild (the shape a body stands on stays) | Often |
| The pack's gas clouds (`faetouched:` gas blocks, which rise, sink and pool) | No, a body walks through them, but every move of a cloud is a block change | Often, wherever there is gas |

  Most of the frequent changes do not change anything a body stands on or bumps into. So the rule is not "keep out changes" but "notice the ones that matter".

- **Cheap notices can keep a map true.** Every change of a block in a loaded chunk goes through one place in the game's code (`LevelChunk.setBlockState`), whatever made it and whatever flags it was sent with; the neighbour notice NeoForge offers as an event misses changes made without telling neighbours, such as a crop growing (READ, NeoForge 21.1.265: `Level.setBlock` calls `LevelChunk.setBlockState`, which is entered only when the block really changes; `BlockEvent.NeighborNotifyEvent` fires from `updateNeighborsAt`, only for changes sent with the neighbour flag). Dynamic Trees' own growth goes through the same call: new leaves and changes of their look are set without telling neighbours, so only the hook sees them (READ, its source at 1.7.2). The hook does not see a chunk being made or loaded: a map catches up then by working out the whole chunk, as it does when it is first made. A small hook there marks the column changed, **only if the block's collision shape or its danger changed** (a gas cloud moving, a crop growing, grass spreading: no mark). A marked column is worked out again in the background budget, and any kept route through it is looked at again. MINE, built on what the researcher read.
- **So it is not only for guardians.** The same map, kept true by the same notices, works for any bounded place that is loaded and visited again and again: a dungeon, a lair, a village a creature patrols. What makes a guardian the first and easiest case is not that its land never changes, but three other things: its area is **bounded and known** (a sphere of 48), it is **judged anyway** before it is placed (proposal step 8 walks the whole area to decide whether it is fit), and **nobody builds there**, so changes are few. Open, unbounded land stays as designed: floors worked out where the search looks and kept a few seconds.

**Where it lives, how big, when it is made:**

- **Size (MINE, a sum):** a sphere of radius 48 cut by the surface is some 7,200 columns. With two to three standable heights a column on average (caves and trees add some), about 15,000 to 20,000 floors at 4 bytes each (height, room above, kind), plus a byte each for how wide a body fits there, plus the crossings: a few thousand leap and climb links at about 12 bytes. **Some 100 to 150 KB a guardian** in memory. Twenty guardians loaded at once is 3 MB.
- **When it is made:** in the same pass as the judgement of the place (proposal step 8), which already works out every floor and every crossing to decide whether the guardian may go there. The judgement then keeps what it found instead of throwing it away. In the trial the judgement took 24 to 132 ms for a circle of 40, spread over ticks; real blocks will cost more (unmeasured).
- **Where it lives: in memory only, made again whenever the guardian's land loads.** Saving it to disk looks cheaper but is the trap: the sphere is six chunks across, and its edge may be loaded by a passing player while the guardian's own chunk is not. Trees grow and fires burn there with no guardian loaded to notice. A saved map would then be wrong in places nobody can find. Made again on load, spread over a second or so of ticks while the guardian stands calm, it is always true. What is saved is only what the proposal already saves: the judgement's verdict, its home, where it last stood well.
- **Until the map is ready** the guardian is as any other creature: floors worked out where it looks. So the map only ever saves time; it is never needed to be right.

**What it does to the build order:** nothing is moved. The kept map was already in step 8 and marked as "can wait until the cost is measured". One piece is added to step 7, which brings the way into the game: the notice hook on `LevelChunk.setBlockState` (shared by every kept map, half a segment). And step 8 keeps its map by the rule that it is made on load and never saved, which costs nothing more. A **map for a dungeon** is the same code given another bounded area, and belongs with the speed work below (note 8), not before.

**What could go wrong:** a mod that writes blocks straight into a chunk's sections, past `LevelChunk.setBlockState` (some world editors and structure placers do; Create's contraptions put blocks back through the ordinary call, SAW), would not be noticed: the next legs are looked at again as the creature goes in any case, so the creature finds out late, not never. A map made on load costs a hitch if made in one tick: it must be spread.

## 2 and 8. Searching on other processor cores, and dense dungeons

> "regarding 'searching for ways on a second processor' would that just be a multi-threading thing, allowing us to utilize multiple cores, which capitalizes on the single-threaded problem of Minecraft itself?"

> "I do expect there to be performance issues when we get dungeons with denser clusters of complicated mobs using these systems. How reasonably multi-threadable can we implement the systems? Again, do we think that actually helps on Java Minecraft?"

**Requirement:** dense dungeons of complicated creatures must stay playable; Instinct is built so that its heavy work can be spread over cores where that helps.

**Yes, it is multi-threading,** and it helps with one part of the work and not the rest.

**What may be read away from the server's own thread (READ, the game's code):**

- **Nothing of the live world.** Asked for a chunk from another thread, the game's chunk store hands the question to the server thread and waits for the answer (`ServerChunkCache.getChunk`: if the thread is not the main one, `supplyAsync(..., mainThreadProcessor).join()`). So a search on another core that reads blocks as it goes either waits on the server every time, which is slower than doing it there, or, read past that guard, sees a chunk half-changed. Block storage also has a check that throws when two threads touch it at once (`PalettedContainer`'s threading detector, SAW in name only).
- **A copy may be read anywhere.** A chunk section can be copied whole (`PalettedContainer.copy()`), on the server thread, in a few microseconds each. Leaf, a server built on Paper, does just this for its async path finding: the creature's state is copied on the main thread, the search runs on a pool, and the answer is a placeholder the creature waits on only if it needs the route at once (survey file 10, 2.3, READ). Saint's Dragons copies the blocks it needs into its own snapshot before searching on another thread (file 11, READ). Vintage Story runs every creature's path finding on one thread of its own, every 5 ms, with its own block reader (file 10, 1.4, READ).
- **Results come back by a queue** that the creature's own tick empties on the server thread. Each answer carries the number of its question, and an answer to an old question is thrown away (the proposal has that rule already, from the second pass).
- **What the game already does on other threads:** making new chunks, the light engine, saving and loading chunks, and networking; the client draws chunks on worker threads (Sodium). Creatures' thinking, their path finding, their movement and collisions, block ticks, and every mod's per-tick code run on the one server thread (READ in part: the chunk, light and chunk-saving workers have their own queues in the game's classes, `ChunkMap`, `ThreadedLevelLightEngine`, `IOWorker`; the rest from the game's well-known shape, not read line by line). The one mod that ticks creatures on several cores, Async, makes path finding *safe* to run on its workers but does not move it off the tick ([the speed survey](../2026-12-17-speed/1-server.md)).

**The three kinds of work, separately:**

| Work | Off the server thread? | Gain | Cost and risk |
|---|---|---|---|
| **Way searches** | Yes, if they read only a copy: the kept map (note 1) is the copy, already made, and needs nothing else. For open land the floors must be copied from the sections first, on the server thread | The largest single cost in the design moves off the tick. The trial's searches took 1 to 32 ms on made-up land; on a busy tick they are what would cause a hitch | A copy per search for open land; an answer a tick or two late, which the creature already handles by steering meanwhile (Creatura's rule, taken) |
| **Each creature's deciding** (the mind) | Possible, since it touches no world: facts in, tasks out | None worth having: 5 to 7 millionths of a second a tick in the trial | Facts must be read on the server thread anyway, and tasks applied there: two hand-overs a tick for nothing |
| **Facts** (how far, can it see you, is it hurt) | No | | They read the live world |
| **Moving the body, collisions, hits, the hold** | No | | The game's own movement code, and other mods' hooks into it, assume the server thread |
| **IK and clips on each player's computer** | Partly: Tendon's sums for each creature are plain arithmetic on numbers copied from the model, and could run side by side for many creatures | Only where many creatures with IK are on screen at once | Drawing itself stays on the render thread; GeckoLib's bones are worked out there too |

**An honest estimate for twenty complicated creatures in a dungeon (MINE, sums from the proposal's budgets, not a measurement):**

- The proposal gives a boss 0.3 ms of the game's 50 a tick and a common walker 0.03, searches included, spread by a budget. Twenty boss-like creatures would be **some 6 ms a tick** on average, of which most is searching when they move about. A dungeon of twenty ordinary walkers on Instinct is under 1 ms.
- Moving every search off the thread takes most of that 6 ms off the tick, **on the ticks where many search at once**, which is when a hitch is felt. It does not touch the rest of what twenty creatures cost: the game's own movement and collision of twenty large boxes, sending their places to players, their clips. Those are not Instinct's and nothing here can thread them.
- **The cheaper things come first and do more:**
  1. **A budget per tick, for all creatures together**, not only each: when it is spent, searches wait a tick. Already in the design for each creature; it needs to be shared.
  2. **Slower thinking far from players.** A creature 40 blocks from the nearest player decides every 4th tick and searches with a tenth of the budget; one nobody can see decides once a second. Players see no difference. This alone divides a dungeon's cost by the share of creatures not near anyone.
  3. **Shared maps.** One kept map for the dungeon, made once and kept true by notices (note 1), instead of every creature working out floors on its own. And one map of arrows for a pack (note 3), instead of a search per hound.
  4. **Only then, searches on a worker thread,** reading the shared map. Because the kept map is already a copy, this step costs little once 1 to 3 are done: a pool of one or two threads, a queue in, a queue out.
- **Measure with spark first** (it is in the pack): if a dungeon's tick shows Instinct's searches under a couple of milliseconds, the thread is not worth its risk.

**What it does to the build order:** step 6 (the way without a game) writes the search so that it reads only a map handed to it, never the world: then threading is a switch later, not a rewrite. Step 7 measures, adds the shared budget and slower thinking far away. A new step after 8, **the speed step**, adds the shared dungeon map and, if spark says so, the worker thread: 2 segments. See [the speed survey](../2026-12-17-speed/README.md) for what the rest of the pack can do.

## 3. Herds and flocks

> "Herd and flock behavior will be useful. I expect to have enemies that summon or accompanied by herds and flocks, and regardless, implementing the 'one map of arrows for a whole herd' would work for a mob that isn't related to a guardian anyways. The Leshy will be able to summon a pack of hounds and a swarm of bats."

**Requirement:** creatures that come in packs and swarms, summoned or not, guardian or not; the one map of arrows for a herd is in scope. The Leshy summons a pack of hounds and a swarm of bats.

**How a summoned group is written.** In the summoner's tree a task, and in the group's own tree a few facts. MINE, a sketch in the format of `prototypes/state-tree/FORMAT.md`:

```json
"summon.hounds": {
  "says": "Rears and howls; three to five hounds come out of the trees behind it.",
  "commits": true,
  "do": [ { "task": "summon", "group": "hounds", "at": "howl" } ],
  "then": "hunt"
}
```

and beside it, in the Leshy's file, what the group is:

```json
"groups": {
  "hounds": { "kind": "<the hound's entity ID>", "tree": "moor_hound", "count": [3, 5],
              "way": "shared", "stays_near": 24, "ends_with": "summoner" },
  "bats":   { "kind": "<the bat's entity ID>", "tree": "leshy_bat", "count": [8, 12],
              "way": "swarm", "stays_near": 16, "ends_with": "summoner" }
}
```

- **The group is a thing of its own,** with a leader (the summoner, or the first of them when nobody summoned them), a shared target and a shared way. Each member's tree reads facts about the group: `leader_gap` (how far it is from the leader), `pack_target` (whom the pack hunts), `pack_size` (how many are left), `pack_called` (ticks since the leader called). So "hold back until three of us are near, then go in" is one door, and a lone hound that lost its pack can flee.
- **`ends_with: summoner`:** when the Leshy dies or its fight ends, the summoned go with it (fade, or run off into the trees). Within a guardian's area a summoned group keeps to the area as the guardian does, by the same rule (no route out). Not summoned, a herd ends with nothing.
- **Entity IDs** of the hounds and bats are not named here: neither creature exists yet, and no ID is written until it is confirmed.

**Ground packs and flying swarms differ:**

| | A ground pack (hounds) | A flying swarm (bats) |
|---|---|---|
| **The way** | **One map of arrows** over the floors toward the shared target: worked out once from the target outward (a single search that fills the area, not one search per hound), each hound follows the arrow under its feet. Made again when the target has moved more than a few blocks, at most twice a second. Inside a guardian's area it is built on the kept map (note 1) and reads no blocks | **No search.** Each bat steers: keep apart from its neighbours, match their heading, stay near the middle of the swarm (the classic three rules of a flock), plus a pull toward the target and a push away from blocks felt by a few short rays. Only when the swarm's middle is stuck (a wall between it and the target) does the leader alone ask for a route, through large empty cubes, as the proposal's flyer would |
| **Spacing** | A little push apart so they do not stand in one block; flanking by giving each hound a slot round the target (left, right, behind) | The three rules give it for nothing |
| **Cost** | One fill of the area per pack and target, under the same budget as one creature's search; followers cost nothing but a lookup | A few rays a bat a tick; a swarm of 12 bats is some 50 rays a tick. Bats far from players steer every 4th tick |
| **What goes wrong** | A pack all on one arrow looks like a conga line: the slots and the push apart are what stop it. Arrows lead to the target's block, so close in each hound needs its own last few blocks | Swarms that steer only can be trapped behind a thin wall; the leader's route is the cure. Bats squeezing through leaves: they may, as leaves let light through and bats are small |

The survey's source for the map of arrows is file 10, 3.2 (flow field tiles, SAW): the area in sectors, the arrows for one goal kept, a sector and its neighbours worked again when it changes. For one pack in a guardian's sphere the whole sphere is one sector; sectors only matter for wide open land.

**Where it sits in the build order:** after the way is in the game (step 7), since the map of arrows is built from the same floors. A new step, **packs and swarms**: groups in the file, the summon task, the map of arrows, flocking for flyers: **2 to 3 segments**. The swarm's leader route needs the flyer's way, which the proposal already left for "the first flyer": bats are that first flyer, so the flyer's answer (**2 segments**) comes in the same step or just before it.

## 4. Bodies in segments, and walking on walls and ceilings

> "I definitely want to account for segmented bodies and wall/ceiling traversal. We will be authoring mobs that utilize that."

**Requirement:** moved from "left out" to **planned**. Instinct is to carry creatures with bodies in segments (a worm, a centipede, a serpent) and creatures that walk on walls and ceilings.

**How existing creatures do it** (READ, the 1.21.1 clones in `reference/source/` and the game's code, 2026-12-17):

| Creature | Segments | How they follow | Hits | Sync |
|---|---|---|---|---|
| The Ender Dragon | Parts (`EnderDragonPart`), never sent over the network | From a ring of the dragon's past heights and headings | A hit on a part is passed to the dragon, the body's at full, the rest less | None needed: both sides work the parts out from the same history |
| Alex's Caves: Hullbreaker, Tremorzilla's tail, Gossamer Worm, the sauropods | Parts (`PartEntity`), on a base class of its own | Each part turned from the one before by a buffer of 128 past headings, on both sides at the top of the tick | The part passes a player's blow to the server by a message of its own, and the server strikes the whole; blows from mobs and arrows need a path of their own | Worked out on both sides, nothing sent |
| Twilight Forest: Naga, Hydra | Parts (`PartEntity`) | Each segment pulled toward the one before, a little straightened, lifted when it is in a wall | Passed to the whole, a segment's at two thirds; segments hurt what they touch | A packet of its own and changes to the game's code (ASM): heavy |
| Alex's Mobs: Anaconda, Centipede, Void Worm, Bone Serpent | **Whole creatures** linked by IDs, each spawned by the head | Each placed behind the one before, its heading from the two ends, its tilt limited 10 degrees a tick, its height following the ground | Passed to the head | Ordinary entity sync; a part without its head after a second removes itself |
| Vanilla spider | | Climbs a wall it bumps, like a ladder; no real walking on a wall | | One flag |
| Alex's Mobs' leafcutter ant | | **Walks on walls and ceilings:** keeps the face it clings to (down, up, a side), turns gravity off on a ceiling, switches to an upside-down path finder, and the drawing turns the model by that face, blended over a few ticks | | The face is synced |

The lessons: parts worked out on both sides from the same rule (the dragon, Alex's Caves) need no messages and no changes to the game; whole creatures as segments (Alex's Mobs) cost more to track and save, and leave orphans to clean. In every case the boxes stay upright; only the drawing turns.

**What they need from each part:**

| | Segments | Walls and ceilings |
|---|---|---|
| **The way** | Only the head plans; each segment follows the head's trail at a fixed distance (the one technique the survey found agreed on, file 10, 3.4, SAW). The search must test the **width of the trail**, not just the head, and treat the body's own cells behind the head as passable. A long body also turns in a circle set by its length: the follower already binds pace to the turning circle | The floors become **surfaces**: every face of a block a body can cling to, with its direction (up, down, the four sides). The search walks from face to face, and round an edge (over the lip of a wall onto its top, or under an overhang onto the ceiling) is a kind of leg with its own cost, like a climb. Leaves and glass may be marked as faces it cannot cling to. A body file says which faces it may use and whether it may hang from ceilings |
| **The hit box** | One box per segment. The game's own way is a parent entity with parts (NeoForge's `PartEntity`, as the Ender Dragon has), so a hit on any part counts against the one creature with one health. As Alex's Caves does: parts placed by the same rule on both sides, never sent; blows from mobs and arrows passed to the whole as well as players', which Alex's Caves forgot | The game's boxes cannot turn: a box is always upright. A body on a wall is given the box of its pose on that face (a flat, long box turned is another upright box with its sizes swapped), the same mechanism as the Leshy's box by pose. On a ceiling it hangs below the ceiling block, its box under it. Gravity off while it clings |
| **Tendon** | Each segment's legs (a centipede's) or none (a worm). The segments themselves are placed by the server's trail and smoothed on the client; Tendon bends the joint between two segments | The feet's targets lie on the wall or ceiling face, and "up" for the whole limb chain is the face's direction, not the sky. Tendon's walker today assumes the sky is up; this is a change to its solver, in Tendon (B-214's plan, its stage 3 or a stage after) |
| **The show** | Each segment drawn where the trail puts it, between two ticks | The model turned by the face's direction, smoothly round an edge over a few ticks |

**Where it sits in the build order:** both need the way in the game (step 7). **Walls and ceilings: 3 segments** in Instinct (surfaces, the edge legs, the box by face), and its part in Tendon (2 segments, in Tendon's own plan). **Segments: 2 segments** (the trail, the parts, the trail clearance in the search). Neither is needed by the Leshy, so they come after it, in the order the first such creature is wanted.

## 5. Parts that follow a target of their own

> "I want the ability for parts (heads, namely) to follow a given target independently. Maybe the leshy can look at you while walking slowly backwards, reach out it's hand to a tree, and grab it as a weapon (for example). If Vintage Story's system is right and general enough for that, we can use that, but if there are better solutions that fit with the rest of the system then we don't need to do the task slot system in particular."

**Requirement:** a part of the body (above all the head) follows a target of its own while the rest does something else; the Leshy can look at you while it walks slowly backwards, reach a hand to a tree and take it up as a weapon.

**Three ways compared:**

| | Vintage Story's task slots | Parallel regions (statecharts) | **Aims, held by the state** (pick) |
|---|---|---|---|
| **What it is** | Eight slots; each task names its slot; a task starts if its slot is free or its priority beats the running one's cancel priority (file 10, 1.4 item 9, READ) | Several state machines side by side in one creature, each with its own states: one for the legs, one for the head | Each state says, in `while`, what each part aims at: `look`, `reach_left`, `reach_right`. The innermost state that says it wins, as for pace and box today |
| **Fits our file?** | No: priorities by number are what the design turned down, and two numbers per task, for every task, is what models get wrong | Badly: two regions that both want the body need rules for who wins, which is why the design left them out | Yes: it is one more kind of thing a state holds, and it ends when the state ends, by the same rule that makes a hold impossible to forget |
| **"Looks at you while backing off to a tree"** | Look task in the head slot, walk task in the body slot, reach task in a hand slot; three priorities to set | A head region in "watch", a body region in "back off", a hand region in "reach" | One state: `"while": { "pace": "back_walk", "look": "target", "reach_right": "nearest_tree" }`, and `do` the task `take_up` at the clip's mark |
| **Checking** | Hard: which task holds a slot depends on numbers at run time | Hard: every pair of regions | Easy: the checker sees which state sets which part |

**The pick: aims held by the state.** A part's aim is a target (`target`, a named fact such as `nearest_tree`, a place, or `none`). The server sends each part's aim to the players' computers with the creature's short look note, only when it changes; **Tendon turns the head and places the hand there**, as it places feet today. A clip that needs the hand (the grab) claims it: while the clip plays, the clip's hand wins over the aim, which the exporter marks per clip. Nothing in the mind changes but one more `while` key and a check that two states nested in one another do not set the same part in contradictory ways.

**Taking up a tree as a weapon** is a move with a task, `take_up`, which fells the tree (note 10) and puts a held-item model in the hand. The club is then a thing the creature holds: a label in `while` (`"holds": "trunk"`) that other doors can ask about ("swing if it holds a trunk"). It needs a clip and a model, and its design is the author's.

**Cost:** half a segment in step 2 for the aims in the file and the look note; Tendon's side (a head that turns to a target, a hand reaching) is in Tendon's own plan. **What could go wrong:** a head turned past its neck's limit looks broken: the body file gives each part its limits, and past them the body turns (the Leshy's slow backing off then turns its whole body a little).

## 6. Holding a player without an unseen mount

> "If riding an invisible object is buggy, why do that? Is there not a cleaner solution? What if we wanted to be able to also adjust the player's camera by force, or rotate their model beyond the standard standing axis (like being held horizontally above the Leshy for example)?"

**Asked, not decided:** whether there is a cleaner hold than an unseen mount, and what it would take to **force the held player's camera** and **turn their body beyond upright** (held flat above the Leshy). His choice was questions 177 and 178, answered on 2026-12-17: A (he rides the Leshy; "if it looks wrong we can go fromt here") and B (the camera always turned, no setting).

**He is right to doubt the unseen mount: nobody else uses one.** The mods that grab players make the player ride **the creature itself** (all READ, 2026-12-17): Twilight Forest's yeti (`Yeti`, and `ThrowRiderGoal`, which takes the victim off whatever it rode first and seats it on the yeti), Alex's Mobs' tarantula hawk (`EntityTarantulaHawk`, which places its rider on a circle each tick), Alex's Caves' underzealots carrying a sacrifice, and Carry On, which seats one player on another. The invisible stand in B-224 was only for its show, where an armour stand stood in for a player.

**The options, laid out** (the researcher's reading; READ unless marked):

| | How | Second player watching | First person, Iris, Do a Barrel Roll | Kicked? | Log-out, unload, death |
|---|---|---|---|---|---|
| A. An unseen seat | A hidden entity the player rides, moved to the hand | The game's own riding sync | Fine; the seat needs an empty renderer | No: a rider's own movement is not checked | An extra entity that can be left behind, or a player on two mounts |
| **B. Ride the Leshy itself** (pick) | The Leshy is the vehicle; the place of its rider is worked out from the hold tables each tick, on both sides (`getPassengerAttachmentPoint`, the 1.21 form of placing a rider) | The game's own riding sync | Fine; Iris and Do a Barrel Roll do not touch riding | No: while a player rides, the server takes only their turning from them, not their place, and never kicks them for floating | The game unseats a rider on death and unload by itself; log-out needs care (below) |
| C. Pulled each tick (Saint's Dragons) | The player's motion set toward the hand each tick, no link | Moves as any player | Their own walking and gravity fight the pull: it jitters and can be resisted | Yes: checked as any walking player, kicked after 80 ticks in the air unless flight is allowed | Nothing to clean up |
| D. Moved by the server each tick | The server teleports them each tick | | The view snaps back each tick, and their moves are dropped while a teleport waits: poor | Vanilla's own correction | Nothing to clean up |
| E. Placed by our own client code | Our client code puts its own player at the hand each frame; the server accepts it | Needs its own message so others see it | Full control | The server checks them as a walking player unless told otherwise, which needs a patch to the server's movement check | All our own |

**My pick, and his call of 2026-12-17: row B of the table above, which is answer A to question 177: the player rides the Leshy, with three hooks on the players' computers for the look.** It is the cleanest of all: no extra entity, nothing to leave behind, the game's own riding sync for everyone watching, and the server never kicks a rider. The proposal's three rules for the seat carry over unchanged: refuse getting on anything else while held (the event that refuses a dismount does not stop a mount, so the player could ride two things; Twilight Forest strips any other mount first), clamp the hand so the head is in no block, and one leaving action for every way out. The place of the rider comes from the same hold tables the server and the client both read, so the client draws the held player where the hand is drawn, which B-224's notes ask for.

**One trap is sharper with B: logging out while held.** When a riding player logs out, the game saves the thing they ride *into the player's file* and removes it from the world, if they are its only player rider (`PlayerList.remove`, as the proposal's reading found for the seat). With an unseen seat that loses a seat; with B it would carry the Leshy off in the player's save. The hold must let go in the log-out event, before that, and a test on a server must prove it. The proposal already has that rule; it becomes a test that blocks the step.

**Turning the held player's body beyond upright** (READ):
- The game draws a player flat when swimming or gliding (`PlayerRenderer.setupRotations`), and NeoForge lets code force a pose (`Player.setForcedPose`). But those are fixed poses, sent to nobody by themselves.
- **For any angle,** a hook on the players' computers that runs before a player is drawn (`RenderPlayerEvent.Pre`, and `Post` to undo it) turns the drawing by any rotation. Alex's Mobs turns clinging creatures, players included, upside down this way; Citadel, already in the pack, offers a cleaner hook for the same (`EventLivingRenderer.SetupRotations`), which Alex's Caves uses to stand creatures on walls. The Leshy's hold tables gain one column, the held body's turn, which every client reads for the held player, so all watchers see the same: held flat above its head, turned head down before the throw.

**Forcing the held player's camera** (READ):
- NeoForge's event for the camera's angles (`ViewportEvent.ComputeCameraAngles`) sets turn, tilt and **roll** freely; Mowzie's camera shake uses it. That gives the held player's view the tilt of their body.
- Moving the camera itself (to the eyes of a player held flat, which are not where an upright rider's would be) cannot be done in that event: the camera is placed after it, and an offset there is overwritten. Alex's Caves moved its own shake into a small patch at the end of the camera's set-up for that reason. One small patch of our own (a mixin) there.
- Where the held player *looks* can also be turned: a rider sends only their turning to the server, so our client code may set it for the moments the camera is forced, and give it back after.
- **Do a Barrel Roll** adds its own roll in the same place and leaves it at nothing unless the player is flying with it, so the two should add, not fight (READ its code; not tried). **Iris** was not read; it draws what the game hands it and should not mind a turned player, but that is unproven.

**What could go wrong:** the forced camera is the part most likely to make a player sick or angry; a few frames of ease in and out, and a setting to turn it off, are cheap. A turned body may be drawn through the Leshy's own arm: the hold tables must keep it clear. Every hook lives on the client part of Instinct; a player without the pack's client mods cannot join anyway.

**Cost:** riding the Leshy is no dearer than the seat it replaces (step 4). The turn of the body and the forced camera: **1 segment**, in step 4, with the hold. The camera's patch is a mixin into the game's camera, one of the few places Instinct would need one.

## 7. Leaps for ordinary creatures

> "Some ordinary mobs will definitely have leaping behaviour, but I'm notsure adding Parkour is necessarily that helpful to solve that."

**Requirement:** some ordinary creatures leap.

**He is right: Parkour is not the way for our creatures.** Mobs Attempt Parkour (file 11, 5.3, READ; CC0) is a goal that any vanilla mob runs when the game's path finder fails: it looks within two blocks of the edge for a landing, solves the jump from the game's gravity, tests the headroom with one thin ray, and jumps. That suits a mod that adds leaping to every zombie in the game, which nobody asked for. For a creature with an Instinct file it would be a second way-finder beside ours.

**The cheap version is already in the design:** a leap is a kind of leg. A body file that says
```json
"leap": { "gap": 3, "up": 1, "down": 4, "run_up": 0, "clip": "leap" }
```
lets that creature leap gaps of up to three blocks, up one, down four, from standing. Its cost in ticks is the clip's length; the search weighs it against walking round. The arc is swept with the body's own box (the game's goat and frog do the arc the same way; B-224's plan plays it). For a small body that box is small, so a leap's test is cheap. And a body looks for leaps only where walking gives no way or a much longer one, the rule from the second pass, so an ordinary creature pays almost nothing for being able to.

**What the Leshy's crossing adds** (and an ordinary creature need not have): the run-up of six blocks, landing on hands or on feet, the offer to the tree as a committed move with a tell. An ordinary creature takes the plain leg and its tree may say nothing about it at all: the way plays it whole. **Cost:** nothing beyond step 3 and step 7; a second creature's leap is its body file.

## 9. Footing checked the way ETH's walking robots check it

> "The 'robots on four legs' from Zurich, ETH is a wise concept to adopt. And yes, we can have the Leshy use it to ensure it is traversing with valid footing."

**Requirement (adopted):** a pose of the body is good only if its torso's box is clear **and every limb has a place it can stand on within that limb's reach** (ArtPlanner's test, ETH, survey file 7, section 8, READ in abstract and introduction). The Leshy uses it, on all fours (four limbs) and upright (two).

**How it is done here (MINE):** the body file gives each limb a hip or shoulder point and a reach. For a pose, each limb looks among the floors under its reach (a circle of the reach's radius round the point under the shoulder) for a floor whose top lies between the limb's shortest and longest stretch. The floors are already worked out for the search, so this is lookups, not block reads.

**What it costs per step:** with a reach of about one and a half blocks, a limb looks at up to 9 columns, each with one to three floors: some 20 lookups a limb, **80 for the Leshy on all fours**, each a few billionths of a second: **under a millionth of a second per pose**. Where it is asked:
- **In the straight-leg sweep** (every eighth of a block along a leg it wants to join): 8 checks a block, so a 10-block leg asks 80 poses: some 6,400 lookups, still a small share of the search. The sweep already checks the floor under the box; this is a finer version of the same test.
- **In the follower,** once a stride per limb, to place the foot target Tendon will use, so feet land on real floor and not over a gap the box could straddle.
- **Not in the search's every step,** which keeps to the box: a cell where the box fits but no foot finds ground is refused only when a leg through it is joined. MINE: the cheap order.

**What it changes:** a leg that would carry the Leshy over a gap its box bridges but its feet cannot (a crack two wide between two ledges) is refused; today it would be allowed. Its legs never reach into air for a step. Tendon gets its foot targets from the server's choice, not only its own guess, for the Leshy; for creatures without it, Tendon keeps its own.

**Build order:** in step 6 (the way without a game, where the sweep is written) and step 7 (the follower in the game): **half a segment** more.

## 10. Breaking trees with its hands at a sprint

> "We'll want to account for the logistics of the following behaviour: When sprinting, the Leshy can use it's hands to break down trees in it's way without interrupting sprinting"

**Requirement:** at a sprint the Leshy breaks trees in its way with its hands, without slowing or leaving the sprint.

**First, what Dynamic Trees does to it today** (READ, its source at 1.7.2 in `reference/source/dynamictrees`, which matches the installed jar, and the pack's `minecraft/config/dynamictrees-server.toml`):

- **Leaves are walls.** In this pack Dynamic Trees' leaves are full solid blocks (`vanillaLeavesCollision = true` in `dynamictrees-server.toml`, so `DynamicLeavesBlock.getCollisionShape` gives a whole block), unless a creature's kind is in the entity tag `dynamictrees:can_pass_through_leaves` (which holds only the bee), for which their shape is empty. With that setting off, leaves would instead slow a creature inside them to a quarter and stop its sprint (`entityInside`). So today the Leshy could not sprint through a low canopy at all, felled trunk or not.
- **Landing on a canopy tears it** (`enableCanopyCrash = true`): a creature falling more than three blocks onto leaves breaks the leaves under its box, layer by layer, and lands softer (`DynamicLeavesBlock.fallOn`). That is the hole the design session noticed.
- **Felling properly.** A player's axe does not break a branch at once: the tree is felled a tick later by `BranchBlock.futureBreak(state, level, cutPos, entity)`, which takes **any living creature**, not only a player. It finds the side the creature struck from, cuts the tree above the cut (the stump stays), works out the wood it drops, and hands the whole to a falling tree (`FallingTreeEntity.dropTree`, which tips the trunk over and drops its load where it lands; falling trees here do harm to what they land on). It would also wear the creature's axe, and does nothing when the hand is empty. The side a tree falls toward follows the side it was struck from; which way exactly is **not tried**.
- **Breaking a branch as any block** (`level.destroyBlock`) also makes the tree fall, but always straight down and, with this pack's `sloppyBreakDrops = false`, **with no wood at all**. So the swipe calls the felling itself, as an axe does, and the Leshy's swipe drops wood.
- **Knowing a tree when it sees one:** the block tags `dynamictrees:branches` and `dynamictrees:leaves` (READ in the jar) cover Dynamic Trees' own trees, and the add-ons' trees (dtbop, dtterralith and the others in the pack) should join them through the same tags: **not checked**. Dynamic Trees' own helper (`TreeHelper.isBranch`, `getBranch`) answers for any of them.

**The logistics, piece by piece (MINE):**

| Piece | How |
|---|---|
| **The Leshy may pass leaves** | Its kind goes into the entity tag `dynamictrees:can_pass_through_leaves` by a tag file of the pack's (its entity ID to be confirmed when written). Then leaves are no wall to it, at any pace. Its body file says which paces may push through leaves, and the way-finding prices leaves as a little dearer, so it does not prefer them at a walk. A tag for the Leshy alone changes nothing for any other creature |
| **The way prices a breakable tree** | A trunk in the way is a kind of leg: **fell**. Its price in ticks is the time lost to the swipe, which for a swipe that does not slow the sprint is nothing but a small price for the choice, so it still goes round a tree when going round costs the same. The body file says what it may fell: a trunk up to a thickness (Dynamic Trees gives every branch a radius; the limit is a number in the file), only at a sprint or a jog, and never more than one in so many strides, or a dense wood becomes a lawn. A trunk it may not fell is a wall, as now |
| **The swipe over the sprint** | On all fours its hands are its front feet, so a swipe is a **stride of its own**: the leading hand, instead of coming down, swings across and comes down a stride late. The follower sees the trunk a few strides ahead (it already looks some blocks ahead for turns), and asks for the swipe stride so that the hand reaches the trunk as the clip's `strike` mark passes. GeckoLib changes clips on whole ticks, so the swipe stride is one copy of the sprint stride with one arm changed, played in its place: the legs never miss a beat. Tendon keeps the other three limbs on the ground, as it does in the gore. At a jog, upright, the swipe is an arm clip laid over the legs |
| **The felling** | At the `strike` mark, the server calls Dynamic Trees' `futureBreak` on the trunk at hand height (a tick later, as for an axe), with the Leshy as the creature. The tree falls away from the side it was struck, the stump stays. A hit that finds no trunk (it moved, a player felled it first) is a swing at the air, and the sprint goes on |
| **The falling trunk** | Dynamic Trees lets a falling trunk hurt what it lands on. The Leshy must not fell a tree onto itself: it strikes from the side so the tree falls ahead and away, which is the side it strikes from anyway. On a player it is a hazard of the fight: fair, and loud |
| **What a guardian may break in its area** | Players may not build or break there while it lives (B-227). **His call (180, 2026-12-17):** the guardian may fell trees in its own area, "causing standard breaking behavior", and whatever its other moves break if the author designs them so. Never the ground. Felled trees are not put back, and nothing counts on them growing again: "They don't grow back. Nothing natively replants them. That is fine." |
| **The map** | A felled tree is a few hundred block changes in a few ticks: trunk, branches, leaves. The notice hook (note 1) marks those columns; they are worked out again in the background, and the route through them is looked at again, as for any change. The felled trunk itself is an entity for a few seconds, not blocks, and lands as drops: it adds nothing to the floors |

**Cost:** the leg kind and its price, in step 7: half a segment. The swipe stride, the felling call and the tag: **1 segment**, after the gore (step 4), since it is a move of the same sort. Plus the swipe stride's clip, which is the author's in Cascadeur. **What could go wrong:** a tree too thick to fell in one swipe (the body file's limit refuses it in the search, not at the trunk); a tree of a mod that is not Dynamic Trees (an ordinary log block): broken as a block, with drops, by the same move; and a forest where every tree is fellable turning into stumps after one chase, which the stride limit is for.

## His questions, from 177

Numbered after 176, the last answered. My pick is first each time. Two more on the speed work, 181 and 182, are in [the speed survey](../2026-12-17-speed/README.md#his-questions). **The next free number is 183.**

**Answered by him on 2026-12-17,** word for word:

> 177 - we can do A and if it looks wrong we can go fromt here
> 178 - B
> 179 - A, then B, then C
> 180 - A guardian may feel trees in its own area, causing standard breaking behavior. They don't grow back. Nothing natively replants them. That is fine.

**177 was asked again on 2026-12-25,** once the hold was built on an unseen seat: the seat stays, and the camera turn is added to it (178, B, as before). [The Leshy's page](../../../knowledge/world/creatures/leshy-design.md#the-hunt-built--by-itself) has the reason.

**177. How does the Leshy hold you?**
- **A. You ride the Leshy itself,** placed at its hand each tick (my pick): no unseen seat, nothing left behind, what Twilight Forest, Alex's Mobs and Carry On do.
- B. An unseen seat, as B-224's show has with its stand.
- C. Pulled toward the hand each tick, as Saint's Dragons does: you can struggle and it jitters, and a server kicks you after four seconds in the air unless flight is allowed.

**178. While it holds you, may it turn your camera?**
- **A. Yes, eased in and out over a few frames, with a setting to turn it off** (my pick).
- B. Yes, always, with no setting.
- C. No: only your body is turned, as others see it; your view stays yours.

**179. After the Leshy, which new kind of creature first?**
- **A. Packs and swarms** (my pick): the Leshy's own hounds and bats need it, and it brings the first flyer.
- B. Walls and ceilings.
- C. Bodies in segments.

**180. May a guardian fell trees in its own area?**
- **A. Yes, by its swipe; the trees grow back on their own over time** (my pick).
- B. No: nothing in its area breaks, so it goes round trees there.
- C. Yes, and every felled tree is put back when it heals or is defeated (that needs a record of each tree, and Dynamic Trees' trees are grown, not placed).
