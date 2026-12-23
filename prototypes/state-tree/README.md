# A creature's behaviour as a file: a throwaway trial (B-225)

For [the proposal](../../knowledge/archive/proposals/state-tree.md). No part of the pack, and never loaded by the game: a program to find out whether the format holds. Whatever is built is written anew, in Java.

| File | What |
|---|---|
| [FORMAT.md](FORMAT.md) | The format, on one page: what an agent is given |
| `shelf.json` | Every kind of fact, task and aspect. Stands in for what the mod would print. None of it exists |
| `leshy.tree.json`, `wisp.tree.json` | Two creatures, whole; their `.body.json` files stand in for what the exporter would write |
| `expr.js`, `check.js`, `engine.js` | Conditions; the checker; the engine, which knows nothing of any game |
| `tree.js` | The command line: `check`, `picture`, `play`, `wild`, `replay`, `ask`. Its first lines say how |
| `stories.js`, `stories/` | 25 stories in facts, with what is expected, and what writes them |
| `test.js` | `node prototypes/state-tree/test.js`: 88 pass (2026-12-17) |
| `hold.js` | A sum: how still a held player is, seated or pulled, and how far a fast body is drawn behind its place |
| `trial/` | What the models wrote and what the checker told them. The trolls were written for the format of that hour and no longer pass |

None of these exist: `cantrip:is_broken`, `cantrip:stun`, `faetouched:wisp_gift`, the predicates `faetouched:wisp_treasure` and `faetouched:wisp_bog`, and the creature `faetouched:wisp`; nor, in `trial/`, the creatures `faetouched:troll` and `faetouched:moor_hound` and the outcome `faetouched:toll_paid`. Numbers not marked "(the author)" are placeholders, most of them [B-224's](../leshy-moves/states.md) (on `task/B-224` until it is merged).

# What it showed

- **The seam holds.** With only named facts going in, the Leshy runs without a game, at random and in stories, and a log of facts plays again to the same line. A log with one fact changed does not (the control).
- **A value must be cleaned where it is read.** A place written `812 71 -340` came back from the log as `812`, and the replay caught it.
- **Chance alone does not test a tree.** 300,000 ticks of random facts never once gored. So half the time the run picks a door and bends the facts to open it; with that, every state and door is reached, but for a few that stories cover.
- **"Settle along `otherwise`" was wrong:** a move that cannot fail has none. Begin again at the start is simpler, and is the rule now.
- **The checker's own mistakes** came out the same way: it refused a door inside a state one is already in, and said `time_here >= 1200` can never hold.

- **"A state with no doors is a move" was wrong too:** a door of a state around it broke it off. A move says `commits` now, and what lies around it waits (an analyst's finding).
- **The random run found three real flickers** in the Leshy: falling and floundering in water; called while told to be calm; called from where it could not come. Each is a check or a rule now.

# The first trial on models: a troll (2026-12-17)

Haiku, Sonnet and Opus, as subagents, each in a folder of its own with the guide, the type list, a body file and the two examples. The brief: a designer's paragraph about a bridge troll, then a fight's log with a planted fault. They were told not to read the code, and each run of the checker was kept.

- **Checks until good:** 6, 3 and 4. Of the 25 faults found on the way (some counted again in the next check), most were ways out, limits and answers to way-finding left out; none was in how a condition was written; no task or state was invented. Two invented the same rule name, `light_level`, and the checker of that hour let it pass. It does not now, and light is a fact of its own.
- **The trees:** all three do what the paragraph says in the main. Three blows were three swings, landed or not, since nothing told a landed blow. It can be told now (`since_struck`).
- **The fight:** the planted fault was a speed the gore asked for and the Leshy never reaches. All three found another before it, which the made-up fight held by accident: it never faced the player within 10 degrees, so it never sprinted. Two saw the planted one as well.
- **What they asked for, and got:** a home place; a pose that holds; `about` whom a rule is asked; whether two creatures are the same; the pages to say what `most` counts from, that a planned time is a door, and that doors are numbered from 1.

# The second: a moor hound, with the guide rewritten (2026-12-17)

Haiku and Sonnet, each with the guide, the list, the hound's body file, the two examples and a paragraph. They could use `wild` as well.

- **Checks until good:** Haiku 4, one of them lost to a broken edit of its own, and two more after the random run showed it going back and forth; Sonnet 3, one lost the same way. What was refused: no answer to `arrived` or `no_way` (7 of the 9 faults), to a leap, and a hold that can fail with no way out.
- **Neither could say two things the designer asked:** how far the player is from the cairn, and a rest after a miss only. Both wrote down what they did instead. `distance` has a `from` now, and `since_state` counts from a state of its own.
- **What passed and is wrong:** Haiku's eight seconds count from when it starts to run, not from when it stops getting nearer. Both give up by the hound's distance and not the player's, for want of the fact.
- **Also mended after it:** `behind` may be left out; `wander` may go round a place; the fault says which state's `go_to` it means; the page says what `rest` counts from, and that facts at random know nothing of each other.

Five runs of two briefs. It shows that the format can be learnt from a page, and not how often it fails.

# Read in the game's own code

From `suite/heddle/build/moddev/artifacts/neoforge-21.1.265-sources.jar`, 2026-12-17. The design rests on these; nothing was run.

- **A creature that carries one player as a passenger leaves the world with them.** `PlayerList.remove`: the log-out event is posted, then the player is saved, then, if they are the only player on the vehicle, it and all its passengers are removed as `UNLOADED_WITH_PLAYER`. `Entity.shouldBeSaved` keeps it out of its chunk's save. On the next log-in `RootVehicle` is loaded and the player put back on it. The event comes before the save, so a handler that lets go there avoids it.
- **A stopping server** saves players first, with whatever they ride, and then disconnects each: `disconnect` runs `handleDisconnection` on the spot, which comes to `PlayerList.remove`, its event and a second save.
- **A player gets off by sneaking** (`Player.rideTick`). `Entity.removeVehicle` asks NeoForge's `EntityMountEvent`, which can refuse.
- **Order in a creature's tick** (`Mob.serverAiStep`): sensing, target goals, goals, navigation, `customServerAiStep`, then the move, look and jump controls. Goals are chosen every second tick; a running one is ticked every tick only if `requiresUpdateEveryTick`. None of it runs once the creature is dying (`isImmobile`), so letting go at death needs its own hook.
- **`Mob.goalSelector` is public** under NeoForge. `EntityJoinLevelEvent` comes for every creature that joins and says whether it was loaded from disk; it warns against touching the world inside it.
- **`EntityEvent.Size`** is posted by `refreshDimensions`, on whichever side calls it, and from the entity's constructor, when the entity is not whole. After a growth, `refreshDimensions` moves a creature out of walls only if the new box is at most 4 wide and 4 high.
- **NeoForge's attachments** on an entity save with a codec and can be sent to clients (`AttachmentType.Builder.sync`).
- **`PathNavigationRegion`** holds the live chunks (`getChunkNow`), not a copy.
