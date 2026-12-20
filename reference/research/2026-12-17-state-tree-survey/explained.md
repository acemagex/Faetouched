# How others make creatures think and move

What we looked at before designing Instinct, the mod that will run the Leshy: who built each thing, why, how it works, how it went for them, and whether we want it.

**How to use this.** The three tables below are the short version. After them come ten parts with 92 items, each part on one question. You can start at any of them.

**What a creature needs.** It has to decide what to do. It has to find a way there. It has to move a body along that way. And you have to be able to see what it is about to do, and why it did what it did. Every item here is about one of those.

**Words used throughout.**

- **State:** what a creature is doing right now, such as strolling, sprinting, or holding you.
- **Door:** a rule that takes it from one state to another. "Within five blocks: gore" is a door.
- **Gore:** the Leshy's blow with its antlers, out of a sprint. **Leap:** its jump over gaps, ledges and drops.
- **Guardian:** one of your bosses that holds a piece of land, as you designed it.
- **Tick:** a twentieth of a second, the game's heartbeat. Everything in the game has to be done within it.
- **The server and your computer:** the server decides; your own computer draws it a moment later, and moves *you*. This holds in single player too.
- **Box:** the invisible box round a creature that bumps into walls and gets hit.
- **Instinct** is the new mod: it thinks, finds the way and moves the body. **Tendon** is the mod you have: it bends the limbs you see, so that feet and hands meet the ground.

**What it looks like with us.** Each creature has one file. A piece of the Leshy's, in plain words: "Sprint: runs on all fours. If you are within 5 blocks and ahead of it: gore. If the way is steep: jog." And a line of its log, the notes it keeps: "from sprint to gore, because the gap was 4.6 and it gores under 5".

**How sure we are.** Under each name stands the verdict, and then one of four marks:

- **Read:** we opened the thing itself, such as its code, its manual, or a talk by its makers.
- **Read and rechecked:** we opened it a second time, because our design leans on it.
- **Gemini read it:** Google's AI, which did a second search for us, opened it. We did not.
- **Only seen:** we saw a search result, or somebody else's retelling.

A single sentence that is less sure than its item carries its own mark: [seen] or [Gemini]. The verdicts are our opinion, always. What players say comes from forums other than Reddit, which refused both searches.

## What we took

Most of these are one good idea out of something larger. The item says what we left.

| Idea | From | What it does for the Leshy |
|---|---|---|
| States inside states | Unreal Engine, statecharts | While it hunts, it can walk, jog or sprint, and the hunt goes on underneath |
| One change a tick, the first that fits | MineColonies | It never flickers between two minds so fast that the game hangs |
| Every change says why, in words | Valve's bots | "Did not gore: the gore rests two more seconds" |
| What a state starts ends with it | Fortnite's language, Uncharted 2, Alex's Caves | It can never forget to let go of you |
| Each step lists what can spoil it | RimWorld | You log out in its hand, and it simply recovers |
| Attacks by chance and distance, each with a rest | Elden Ring | It is not the same fight twice, and no move repeats at once |
| A fight can be played again | Database builders | We can replay your fight without the game and ask what went wrong |
| A checker that refuses a bad file | Stateflow, and Bedrock's bad example | Mistakes are found before you meet them |
| Ways measured in time | Baritone | It walks round when that is quicker, and leaps when that is |
| Never stand and think | Veloren, Creatura | It sets off at once and works out the way as it goes |
| The whole body swept along the line | Mowzie's Mobs, Vintage Story | It goes straight over a hill, and its box fits all along |
| Leave a corner late | AtlasEngineCa's path finder | It does not scrape round rocks |
| Go no faster than you can turn | Robots | On all fours it slows for a bend, and does not slide |
| Feel for a ledge with the body | Left 4 Dead, Foothold | It will find a ledge of two or three blocks, and a place to stand on top |
| You sit on an unseen seat in its hand | Twilight Forest | You hang still in its grip, however slow the connection |
| Bound to its ground, and whole again when it is empty | Your design; warnings from World of Warcraft and Conan Exiles | It never leaves its area, and never heals while you are still in it |

## What we turned down

| Idea | From | Why not |
|---|---|---|
| Planning ahead, step by step | F.E.A.R., Horizon | When it does something odd, no line in any file says why |
| Re-deciding everything each moment | Behaviour trees | Good for guards. Bad for a leap, which must be finished |
| Scoring every choice all the time | Guild Wars 2 | Two close scores make a creature dither. We score only at the moment of choosing |
| Behaviour written as a running script | Many games | It cannot be saved in the middle, and your world is saved in mid-fight |
| A map of the land made beforehand | Most engines | One block placed, and it is wrong. Kept only for a guardian's ground |
| Rounding off the route itself | Horizon Zero Dawn | Its machines left their safe ground, stopped and slid |
| Pulling you to the hand | Saint's Dragons | You would swing, more and more on a slow connection |
| Making a wide body pretend to be narrow | Several mods | It sticks on corners and slopes |
| Building on a ready-made kit | AzureCortex, SmartBrainLib | They are for programmers, and none of them says why |

## What waits

| Idea | From | When |
|---|---|---|
| Steering, cubes of sky, swoops, landing | Ice and Fire, Warframe, Vintage Story, Horizon | With your first creature that flies |
| Searching for ways on a second processor | PathWeaver, Leaf | If you ever want hundreds of clever creatures at once |
| One map of arrows for a whole herd | Many strategy games | If you want a herd |
| Bodies in many pieces, and walking on walls | Alex's Mobs, Nyf's Spiders | If you want a serpent, or a fae on the ceiling |

# Part 1. Deciding what to do

How games have organised a creature's mind. Most answers are twenty years old or more, and the quarrel between them has not ended.

### 1. Unreal's StateTree
*Taken in part · Read and rechecked*

**What it is.** The way Epic, the makers of Unreal Engine and Fortnite, now offer for writing creature behaviour.

**Why it was built.** Their older way, the behaviour tree (item 3), asks itself the whole question again and again: what should I be doing? The new one decides once, and then stays with it until there is a reason to change.

**How it works.** States sit inside states, like boxes in boxes. If the Leshy is in "sprint", it is also in "hunt", because sprint is inside hunt. Everything those two ask for happens together. A change happens only when one of the state's own doors opens. The doors of the innermost state are asked first, then those of the one around it.

![The Leshy is in sprint, which lies inside hunt. Both are active at once.](explained/nested.svg)

**How it went.** Most of the trouble people write about comes from one question: when is a state *finished*? A leap is finished when it has landed. But what if a state does two things, and only one is done? People found their creature thrown back to the very beginning, and all they were told was that a change "could not be triggered". Epic called one such case a bug in June 2026, and people still met it in November.

**Our verdict: taken in part.** States inside states is the backbone of the Leshy's file. Our rule for "finished" is one sentence: a state is done when everything in it that can end has ended. And every change writes down its reason. Those two are what its users lacked.

More: [Epic's overview](https://dev.epicgames.com/documentation/en-us/unreal-engine/overview-of-state-tree-in-unreal-engine), [the "could not trigger" thread](https://forums.unrealengine.com/t/unexpected-could-not-trigger-completion-transition-behavior-in-state-tree/2735142)

### 2. Statecharts
*Taken in part · Read (the standard and XState; Harel's own paper not)*

**What it is.** A way of drawing behaviour from 1987, by the computer scientist David Harel. It later became a web standard (SCXML). The best known tool for it today is XState, used in websites.

**Why it was built.** Plain diagrams of states grow hopeless. The more states, the more arrows, until nobody can follow them. Harel let one arrow on an outer box serve everything inside it.

**How it works.** An arrow from "hunt" to "calm" counts for walk, jog and sprint alike. The standard also settles every quarrel beforehand: if two arrows could both be taken at the same moment, the one on the inner box wins; if both are on the same box, the one written first. XState adds something valuable. Its machines run by themselves: tell one what state it is in and what just happened, and it answers with the next state. Nothing else need be running.

**How it went.** The rules have held for decades. The full standard is heavy, with much that a creature never needs, and people find XState wordy for small jobs [seen].

**Our verdict: taken in part.** We took the rule for who goes first, and the machine that runs by itself. That is why the Leshy can be tried hundreds of times in a few seconds without Minecraft. We left out the rest.

More: [the standard](https://www.w3.org/TR/scxml/), [XState](https://stately.ai/docs/transitions)

### 3. Behaviour trees
*Taken in part · Read*

**What it is.** A way of ordering behaviour that Halo 2 made known; its makers described it in 2005. Unreal has it, and robots use it too.

**Why it was built.** Bungie had about fifty behaviours per creature, and needed an order that people could still read.

**How it works.** A list of wishes in order of importance, asked from the top, over and over. "Is there a grenade at my feet? No. Can I shoot? No. Then follow the squad." The moment a higher wish becomes possible, it takes over.

![A behaviour tree asks from the top each time. A state machine asks only the doors of the state it is in.](explained/tree-or-state.svg)

**How it went.** It suits creatures that should react at once. The trouble is a move that gets cut off in the middle. Somebody must put the creature right again, and where that is forgotten it stays stuck half way. People report just that. One Unreal user gave up, and built the same thing as a state machine in about a day.

**Our verdict: taken in part.** We kept "order is importance": in our files, the door written first wins. We did not take the constant re-asking. A gore or a leap must be finished once begun, and a tree fights you on just that.

More: [Halo 2's talk](https://www.gamedeveloper.com/programming/gdc-2005-proceeding-handling-complexity-in-the-i-halo-2-i-ai), ["I gave up on behavior trees"](https://forums.unrealengine.com/t/i-gave-up-on-behavior-trees/72517)

### 4. Planning with goals and actions
*Not taken · Read*

**What it is.** The method behind the soldiers of F.E.A.R. (2005), by Jeff Orkin. Programmers call it GOAP. Assassin's Creed Odyssey used it as well.

**Why it was built.** In the studio's earlier games every goal had its own little machine inside. Over two years they became, in Orkin's words, "overly complex, bloated, unmanageable".

**How it works.** The creature has a wish ("player dead") and a box of actions, each with what it needs and what it gives. It searches for the cheapest chain. "To shoot I need a loaded gun. To load I need cover. So: run to cover, reload, shoot." Nobody wrote that chain down. It was found.

**How it went.** F.E.A.R. made the method famous. Ubisoft, looking back on its own game, is cooler: random prices made the plans unreliable, and to understand anything they had to write every step of the planning into a log.

**Our verdict: not taken.** For a boss it is the wrong trade. You want to learn its signs and answer them, so it must do the same thing for the same reason. And when the Leshy does something odd, we want to find the line in its file that made it. With a planner there is no such line. The same method is perfect for finding a way over land, and there we do use it (part 4).

More: [Orkin's paper](https://pages.cs.wisc.edu/~dyer/cs540/handouts/gdc2006_orkin_jeff_fear.pdf), [Ubisoft's look back](https://www.gamedeveloper.com/programming/postmortem-AI-action-planning-on-Assassins-Creed-Odyssey-and-Immortals-Fenyx-Rising-)

### 5. Planning with ready-made sequences
*Not taken · Read and rechecked*

**What it is.** A cousin of the last one, called HTN. The machines of Horizon Zero Dawn use it. The clearest account is a chapter by Troy Humphreys, with a troll as its example.

**Why it was built.** To keep the planning, but let designers write the sequences by hand, so that fights have a rhythm.

**How it works.** Big tasks break into smaller ones, with several recipes for each, tried in order. "Attack" may be "slam, then catch your breath", or "whirlwind", if there is power for it.

**How it went.** Horizon was built on it. But Humphreys' own troll shows a trap. Its slam was "slam, then catch your breath", and each slam also gave it a little power. At three it had enough for the whirlwind, which ranked higher, so the planner switched at once, in the middle of the third slam's recipe. "Catch your breath" was thrown away: the pause that is there so you can strike back.

**Our verdict: not taken, but we learnt from the troll.** The opening after a big move must be a state of its own, which nothing cuts short. The Leshy's "recover" is that.

More: [the chapter](https://www.gameaipro.com/GameAIPro/GameAIPro_Chapter12_Exploring_HTN_Planners_through_Example.pdf), [on Horizon](https://www.gamedeveloper.com/design/behind-the-ai-of-horizon-zero-dawn-part-1-)

### 6. Choosing by score
*Taken in part · Gemini read it (Unreal's page we rechecked)*

**What it is.** Every possible action gets a score, and the highest wins. Known as utility AI. Guild Wars 2: Heart of Thorns used a well-known version.

**Why it was built.** Yes-or-no rules are coarse. "Fairly near and rather hurt" is hard to say with them.

**How it works.** Each action has a few curves. "Charge" might get 0.9 for a good distance, and 0.5 for being a little tired: 0.9 times 0.5 is 0.45. "Throw a rock" gets 0.4, so it charges. A nought anywhere rules an action out. Unreal's version does not multiply, but takes the lowest of the marks.

**How it went.** Lively creatures. The known fault is dithering: where two scores are nearly equal, the creature flips between them. The makers of the Guild Wars version say that tuning weights only moves the spot where it happens [Gemini].

**Our verdict: taken in part.** The Leshy may choose by score, but only at the moment it finishes something and must pick what is next. It is never pulled out of a move because a number rose. And the log keeps every score, so one can see why.

More: [the chapter on scores](http://www.gameaipro.com/GameAIPro3/GameAIPro3_Chapter13_Choosing_Effective_Utility-Based_Considerations.pdf)

### 7. How Elden Ring's bosses choose
*Taken in part · Read (a modder's account)*

**What it is.** FromSoftware never published how its bosses work. Modders took the scripts apart, and one wrote it up under the title "The Low-Tech AI of Elden Ring".

**Why it was built.** Not known. The result suggests it: fights you can learn, that are still not the same twice.

**How it works.** Simple tables. Is the player near, middling or far? For each there is a list of moves with odds. A move just used has no odds at all for a while. Whatever the boss sets out to do also has a time limit, in case it gets stuck. And some moves keep an eye on you: drink a potion, and the boss may break off and come.

**How it went.** You will know it from playing. The writer's point is that most of the cleverness you feel sits in the animations.

**Our verdict: taken in part.** Odds, distance and rests are in our files. The time limit is there too, for every state. If the Leshy should come at you when you drink, that is one more door.

More: [the account](https://nega.tv/posts/low-tech-ai-of-elden-ring.html)

### 8. Valve's bots, which give reasons
*Taken · Read and rechecked*

**What it is.** The system Valve calls NextBot. Its code is public.

**Why it was built.** For bots that share a fight with players, get interrupted all the time, and must then go back to what they were doing.

**How it works.** A bot's plans lie in a stack, like plates. Something urgent, such as a shove, is put on top. When it is over it is taken off, and the plan below goes on. And every change can carry a sentence: "changed to attack, because the enemy is in sight".

**How it went.** We found no complaints. The sentences are printed only when a programmer has switched that on.

**Our verdict: taken.** The reason in words is what the Leshy's log is made of. Ours is always on, and also says what did *not* happen and why. The plates we did not need. When the Leshy leaps in the middle of a hunt, the hunt waits underneath and goes on after the landing, because the leap lies inside it.

More: [the code](https://github.com/ValveSoftware/source-sdk-2013/blob/master/src/game/server/NextBot/NextBotBehavior.h)

### 9. Uncharted 2's scripts
*Taken in part · Read (two thirds of the slides)*

**What it is.** Naughty Dog's own little language for what happens in a level, shown in 2009.

**Why it was built.** So that designers, not only programmers, could make things happen.

**How it works.** A script is a set of states. Each has four parts: what to do on entering, while it lasts, on leaving, and when something happens. Moving to another state breaks off whatever the old one was doing.

**How it went.** Its makers say it gave their designers power over the game. The slides with the lessons learnt we could not open.

**Our verdict: taken in part.** One rule of it: when the Leshy moves on to another state, whatever the old one was doing stops. The language itself is for their engine.

More: [the slides](https://www.slideshare.net/slideshow/statebased-scripting-in-uncharted-2-among-thieves/7093984)

### 10. Fortnite's language, and tidy endings
*Taken in part · Read (a book by its users)*

**What it is.** Verse, the language Epic made for people who build things in Fortnite.

**Why it was built.** Games are full of things that happen at once, and of leftovers: a timer that still runs, a light that never goes out.

**How it works.** Whatever you start inside a block of the script dies with that block. "Race these two" means: when one wins, the other is stopped, with all it had begun.

**How it went.** Clean. One catch: a thing is stopped only where it pauses, so a long stretch without a pause cannot be stopped.

**Our verdict: taken in part.** The rule is in our files under the word *while*. "While it carries you, hold you, walk slowly, stand tall." When carrying ends, for whatever reason, all three end.

More: [the chapter](https://verselang.github.io/book/14_concurrency)

### 11. Behaviour as a running script
*Not taken · Only seen (read for one engine)*

**What it is.** Writing behaviour like a story: walk there, wait two seconds, roar. The script pauses and goes on by itself. Programmers say coroutine.

**Why it was built.** Because it reads in the order in which things happen.

**How it works.** The computer remembers which line the script had got to.

**How it went.** Lovely, until the game must be saved. Most systems cannot write "half way down line nine" to disk. Luanti, the free block game, says in its manual that it cannot. The strategy game Widelands could for a time not save while any such script ran [seen].

**Our verdict: not taken.** Minecraft saves whenever it likes, and lets land go when you walk away. A creature must be able to be put down and picked up at any tick. A state's name can be saved. A half-run script cannot.

More: [Luanti's manual](https://docs.luanti.org/for-creators/api/persistence/)

### 12. RimWorld's jobs
*Taken in part · Read (in someone's copy of its code)*

**What it is.** How the colonists of RimWorld do their work.

**Why it was built.** A colonist may be interrupted at any moment by a raid, a fire, or the thing being gone.

**How it works.** A job is a row of small steps: walk to the tree, chop, pick up the wood. Beside each step stands what would spoil it: the tree is gone, somebody else took it. These are checked every tick. When one fires, the job ends, and the log says which. If RimWorld itself makes an error in the middle, the job ends, and the colonist goes on living.

**How it went.** Not without faults: players report colonists who stand idle after an error in such a step [seen].

**Our verdict: taken in part.** We took the spoilers beside the step, and "an error ends the move, not the creature". In a boss fight the target vanishes all the time: it dies, logs out, goes through a portal.

More: [a wiki on jobs](https://github.com/Mehni/ExampleJob/wiki/4%29-JobDriver)

### 13. Hytale's creatures
*Not taken · Read and rechecked (one sentence by Gemini)*

**What it is.** The makers of Hytale described in February 2026 how their creatures work. It is a block game with the same problems as ours.

**Why it was built.** So that designers could make many creatures without programming.

**How it works.** Data files with lists: if this sensor fires, do that. The first that fits runs. There are over a hundred and fifty ready-made sensors and actions to choose from. Creatures with many attacks choose among them by score, as in item 6.

**How it went.** They are honest about it. Writing the files by hand is "painful" [Gemini]. Searching for ways is kept off as much as possible, "otherwise performance is likely to tank". Their raptors do not jump gaps after you, because looking for jumps made every search much dearer.

**Our verdict: not taken as a whole.** It confirms two choices of ours: the log must say why, so nobody reads page upon page; and most creatures should not go looking for leaps.

More: [the article](https://hytale.com/news/2026/2/npc-technical-rundown)

### 14. Minecraft Bedrock's creature files
*Not taken · Read and rechecked (for the fault, the rest read)*

**What it is.** In the Bedrock version of Minecraft, creatures are data files that anyone can write.

**Why it was built.** So that people can make add-ons without programming.

**How it works.** A creature has bundles of abilities. Events switch bundles on and off.

**How it went.** It gave rise to a great many creatures. But if you mistype a name, nothing tells you. The report on it has been open since 2021: "No warnings, the events load successfully but do nothing."

**Our verdict: not taken. We built a loud refusal instead.** A wrong name in our files is refused before the game starts, with the place, and a guess at what was meant. Also, in Bedrock a creature's state is whichever bundles happen to be on. Ours is in one state with one name.

More: [the report](https://mojira.dev/MCPE-151379)

### 15. Cataclysm: Dark Days Ahead
*Not taken · Read and rechecked*

**What it is.** A free zombie survival game, very large, made by many hands. It has nothing to do with the Minecraft mod of that name.

**Why it was built.** It has a great many monsters, made by many people, so monsters are data files.

**How it works.** A monster has special attacks, each with a rest. On its turn it tries them in *alphabetical order* and uses the first that is ready.

**How it went.** Its own manual warns of the result: an attack early in the alphabet with a short rest "starves" all the others.

**Our verdict: a fine warning.** Order must be chosen, never an accident. Our checker also finds a move that can never be reached because an earlier one always wins.

Its grab is worth a look as well: being held is something that happens to *you*, with its own end, not something the monster remembers.

One habit of theirs is good too: a tool puts every file into the same tidy shape, and a change that is not in that shape is refused. So what one sees changed is what really changed.

More: [its manual on attacks](https://github.com/CleverRaven/Cataclysm-DDA/blob/master/doc/JSON/MONSTER_SPECIAL_ATTACKS.md)

### 16. Split Fiction's capabilities
*Not taken · Gemini read it*

**What it is.** How Hazelight built Split Fiction, shown in 2025.

**Why it was built.** Thirteen programmers made thousands of small things to play with. Any two of them might meet.

**How it works.** Every ability is an island. It decides alone when it starts and stops, and knows nothing of the others. If one must keep others quiet, it puts up a sign ("no moving") and takes it down later.

**How it went.** Few clashes, by their account. A sign never taken down freezes that thing for good.

**Our verdict: not taken.** It suits a game of a thousand separate inventions. One boss is the other way round: a single mind, in which you want to see the whole.

More: [the example](https://github.com/YlvaWerner/CapabilityExample)

### 17. Two small ideas from other block games
*Kept for later · Read*

**What it is.** Vintage Story's task slots, and mobkit, a creature kit for Luanti.

**Why it was built.** Vintage Story wanted an animal to look about while it walks. Mobkit wanted an interruption to leave nothing half done.

**How it works.** In Vintage Story eight things can run side by side, each in its slot. A new task must be clearly more important than the running one, not just slightly, so it does not flip. In mobkit, an urgent wish clears all the small steps still waiting.

**How it went.** Vintage Story's players still report animals whose one wish overrides another, such as hares that cannot leave the crops [seen].

**Our verdict: kept for later.** Our states can already do several things at once. Slots would help with a creature whose head follows you while its legs go elsewhere.

More: [Vintage Story's creature code](https://github.com/anegostudios/vsessentialsmod), [mobkit](https://github.com/TheTermos/mobkit)

### 18. Kits for other engines, and for robots
*Not taken · Read (in part, some seen)*

**What it is.** Ready-made kits: LimboAI and State Charts for Godot, several for Bevy, Unity's own Behavior, and the robot world's navigation system.

**Why it was built.** To save every team from building the same thing.

**How it works.** Most are one of the above: trees, states, or scores.

**How it went.** Three lessons. Unity has cut back work on its own kit, and older drawings had to be made anew [seen]. One Bevy kit warns that the more states you have, the easier it is to forget an arrow. The makers of a well-known robot kit chose behaviour trees, partly because plain machines grow to hundreds of arrows, and partly, they say, because people asked for them.

**Our verdict: not taken,** since none of them runs in Minecraft. Unity's lesson we did take to heart: the Leshy's file is plain text, so it outlives any tool.

More: [LimboAI](https://github.com/limbonaut/limboai), [State Charts](https://github.com/derkork/godot-statecharts), [the robots' reasons](https://docs.nav2.org/jazzy/getting_started/navigation_concepts/behavior_trees/)

# Part 2. How Minecraft and its mods do it

What we must live beside, and what people have built on top of it.

### 19. The game's own goals
*Taken in part · Read*

**What it is.** How most creatures in Minecraft decide: zombies, cows, most mobs in most mods.

**Why it was built.** A cheap way to run hundreds of animals.

**How it works.** A creature has a list of goals with ranks: flee, attack, stroll, look at the player. Each needs certain parts of the body: the legs, the eyes, the jump. Two goals that both need the legs cannot run together, and the better rank wins. They are asked only every second tick.

**How it went.** Fine for a cow. A boss has to hide its whole plan inside goals that do not know of each other. Nothing is saved: after a reload the creature starts thinking afresh.

**Our verdict: taken in part.** To the game, Instinct will be one single goal of the best rank. It claims legs, eyes and jump, so no other goal can get at them. All the Leshy's thinking happens inside that one goal.

### 20. The game's newer brain
*Not taken · Read*

**What it is.** A second system, which the game uses for villagers, the warden, the frog and others.

**Why it was built.** Goals cannot remember. A villager must.

**How it works.** The creature has memories that fade after a time, senses that look about now and then, and behaviours that run when the right memories are there.

**How it went.** Richer, but a great deal of work for each creature, and only for programmers.

**Our verdict: not taken.** A creature's file with us can hold memories as well, such as whom it has decided to leave alone, and needs no programmer. A creature that runs on the game's brain is left alone in the first versions.

### 21. SmartBrainLib
*Not taken · Read (in a version for a newer Minecraft)*

**What it is.** A popular library that makes the brain easier to use. Not in your pack.

**Why it was built.** The game's own brain is so laborious.

**How it works.** Ready-made senses and behaviours that a programmer strings together.

**How it went.** Its list of mended faults is long: sequences that stopped twice, a leap attack that was broken.

**Our verdict: not taken.** It is for programmers, and nothing in it says why a creature did something. Its way of walking straight is in part 6.

More: [its page](https://github.com/Tslat/SmartBrainLib)

### 22. MineColonies' citizens
*Taken in part · Read*

**What it is.** The mod with the colony of workers. Each citizen runs on a small state machine.

**Why it was built.** A builder or farmer has a long working day with many steps, and hundreds of them run at once.

**How it works.** In each state there is a list of changes. The first that fits is taken, one a tick at most. Each is looked at only every so often, and different citizens at different ticks, so the work is spread. The last twenty changes are kept, so one can look back when a citizen behaves oddly. If something breaks, the citizen goes back to the beginning, and does not freeze.

**How it went.** It has run for years. Nothing else we read is as close to what we wanted.

**Our verdict: taken in part.** One change a tick, the list of the last changes, and starting over after an error are all ours now. We write files where they write code. Its licence does not let us use its code, and we did not.

More: [its code](https://github.com/ldtteam/minecolonies)

### 23. Mowzie's Mobs
*Taken in part · Read (in the version for 1.20)*

**What it is.** The mod with the Frostmaw, the Ferrous Wroughtnaut and Umvuthi. In your pack.

**Why it was built.** For bosses with real moves that you can read.

**How it works.** Every move has three parts: wind-up, the blow, recovery. The server decides, and tells your computer which move to show.

**How it went.** Its bosses are often named as the fairest in modded Minecraft [seen]. Under the hood there are two weak spots. The moment of the blow is a number in the code, so a changed animation needs changed code. And the server does not tell your computer "the stomp", but "number four on the list". Both have such a list. When the two differed, the game failed, and the creatures could no longer be hurt.

**Our verdict: taken in part.** Wind-up, blow, recovery: yes. But our moments are marks in the animation itself, so moving them in Cascadeur moves the blow. And we send the name of the move.

More: [the fault](https://github.com/BobMowzie/MowziesMobs-Public/issues/55)

### 24. Twilight Forest's yeti and naga
*Taken in part · Read*

**What it is.** Two bosses you may know. The alpha yeti picks you up and throws you. The naga circles, charges, and is dazed when it runs into something. In your pack.

**Why it was built.** Two fights with one clear idea each.

**How it works.** The yeti makes you *ride* it. You cannot get off while it lives, unless it lets go. While you hang there, the game does not let you choke in a wall. The naga has a small machine of five or six states, with a counter that runs down.

**How it went.** Both are classics. A relation of theirs, the pinch beetle, had a telling fault: if you got on another animal while held, the beetle grew confused and you could no longer use your hands.

**Our verdict: taken in part.** The Leshy holds you much like the yeti does. Item 83 tells how, and how we avoid the beetle's fault.

More: [the beetle](https://github.com/TeamTwilight/twilightforest/issues/2091)

### 25. Alex's Caves and Alex's Mobs
*Taken in part · Read*

**What it is.** The dinosaurs, the crocodile that drags you under, and many more. In your pack.

**Why it was built.** For animals with weight and habits.

**How it works.** The tremorsaurus shakes its prey. The hold is worked out anew each tick from the animation. Nothing has to be ended.

**How it went.** That grab cannot leak. If the prey vanishes, the next tick there is simply nobody. The same creatures have real trouble on slopes, which is item 64.

**Our verdict: taken in part.** "Work out again what holds, every tick" is our rule for the box, the pace, the pose and the grip.

### 26. Bosses of Mass Destruction
*Not taken · Read*

**What it is.** A mod with big bosses, among them the Night Lich and the Gauntlet. Not in your pack.

**Why it was built.** For large fights in their own places.

**How it works.** Small building blocks in code: a goal made of actions, a rest, a timetable.

**How it went.** The timetable forgets everything when you leave, and its maker says so in a note. And one player's Lich vanished while its endless night stayed for good.

**Our verdict: not taken.** The endless night gave us a rule for guardians: a lock must never outlive the creature it belongs to.

More: [the endless night](https://github.com/barribob/bosses-of-mass-destruction/issues/146)

### 27. Vitae
*Not taken · Read*

**What it is.** A small mod that lets you write bosses as data files. The same wish as ours.

**Why it was built.** To make bosses without programming.

**How it works.** A boss has phases and abilities. Each ability has a distance, a health range, a chance and a rest. The first one ready is used.

**How it went.** Plain attacks work as data. The grab and the spin did not, and went back into code. Its grab switches off your gravity, and if it is cut short at the wrong time, yours stays off.

**Our verdict: not taken.** It shows just where such systems crack: at the moves that take hold of the player. So those were the first things we tried in ours.

More: [its code](https://github.com/Nightw4re/vitae)

### 28. AzureCortex
*Not taken · Read*

**What it is.** The only kit made for just this, for your version of Minecraft. It is from August 2026 and free to use.

**Why it was built.** Its maker also makes mods full of monsters, and wanted one base for them.

**How it works.** Trees, goals, ranks for interruptions, recovery from errors, and a path finder that spreads its work over many ticks.

**How it went.** Too young to say. Two people had marked it as a favourite when we looked.

**Our verdict: not taken.** It is for programmers, saves nothing, and logs what it does but not why. Everything you asked for would still have to be built on top. Its path finder's habit of spreading the work is one we share.

More: [its page](https://github.com/AzureDoom/AzureCortex)

### 29. Epic Fight, MythicMobs, Cataclysm, and the little maid
*Not taken · Gemini read it (Epic Fight's manual we read)*

**What it is.** Four well-known ways to give creatures fights. Epic Fight (a mod, no relation to the company Epic) and L_Ender's Cataclysm add fights to the game. MythicMobs is a much used tool on servers. Touhou Little Maid is a companion mod.

**Why it was built.** For richer fights, or so that server owners can make bosses themselves.

**How it works.** Epic Fight and MythicMobs use data files with odds and conditions. Cataclysm's bosses are code. The maid lets script writers add jobs.

**How it went.** Server owners say MythicMobs files become unreadable after some months, and that one wrong indent breaks a boss in silence [Gemini]. Cataclysm's bosses heal fast when nobody is fighting them, and players were puzzled, because nothing tells them so [seen].

**Our verdict: not taken,** but two notes made: the Leshy's file already has over three hundred lines, so it must stay readable; and a healing guardian should show that it heals.

More: [Epic Fight's manual](https://epicfight-docs.readthedocs.io/Guides/Entities/page2/)

### 30. Saint's Dragons, and who may steer
*Taken in part · Read and rechecked*

**What it is.** A dragon mod from 2026, carefully made, with its code free to use. It turns up several times below.

**Why it was built.** For its dragons its maker had to solve walking, flying, landing and holding, all for big bodies.

**How it works.** The idea here is about endings. Say "flee" ends and "attack" begins in the same tick. Attack gives the order "walk to the player". Then flee, tidying up a moment late, gives its last order: "stop walking". The creature attacks, and stands still. In this mod every order to move carries the name of who gave it. Tidying up may only cancel your own orders.

**How it went.** It cures a fault that many mods have.

**Our verdict: taken in part.** With us a state always finishes tidying up before the next one begins, so this cannot happen; a test makes sure of it. One thing we did take: an answer about the way that comes too late is thrown away.

More: [its code](https://github.com/LilRicefield/saints-dragons)

### 31. EntityJS and GeckoLib
*Taken · Read*

**What it is.** The two mods the Leshy is made with: one lets scripts add creatures, the other draws and animates them. Both in your pack.

**Why it was built.** So that pack makers can have their own creatures.

**How it works.** A script says what the creature is. GeckoLib plays the animations from Blockbench or Cascadeur.

**How it went.** It carried the Leshy's walk, jog, sprint and jump. But a script's goal cannot claim the legs for itself, so others may walk off with them. And looking for one single leap took a script four to eight thousandths of a second. A whole tick has only fifty, for everything in the world.

**Our verdict: the Leshy stays on both.** The thinking and the way-finding move into Instinct, because of those two limits.

# Part 3. Files that AI can write, and proof that they work

You said it yourself: mostly AI will write these files. So we looked for what makes an AI's file come out right, and how others prove that a machine of states is sound.

### 32. Refusing a bad change at once
*Taken · Read and rechecked*

**What it is.** A study of 2024 on AI models that mend programs.

**Why it was built.** To find out which tools help a model, not which model is best.

**How it works.** The same model with different tools. In one version, a change that breaks the file is refused on the spot, with the reason.

**How it went.** The tasks were hard, and the models of their day solved few. With the refusal it was 18 in 100; without it, 15; with no proper tool for changes, 10. So a fifth more, only from saying no at once.

**Our verdict: taken.** When an AI writes a wrong line into the Leshy's file, our checker refuses the file, and says where the fault is and what to write instead. The study also found how such a refusal should read: what is wrong, and the spot as it stands.

More: [the study](https://arxiv.org/html/2405.15793)

### 33. Handing the errors back
*Taken · Read and rechecked*

**What it is.** Two studies in which a checker's complaints were given back to the model, again and again.

**Why it was built.** Models seldom get an unfamiliar format right the first time.

**How it works.** Write, check, hand back the list, write again.

**How it went.** In one, 83 of 96 faulty files were mended that way. In the other, the gain flattened out at about the fifth round.

**Our verdict: taken.** In our own trial, models needed three to six rounds to write a whole new creature.

More: [the first](https://arxiv.org/html/2408.09766), [the second](https://arxiv.org/html/2411.19043)

### 34. The arrow that is missing
*Taken · Read and rechecked*

**What it is.** Studies of 2026 in which models drew up state machines.

**Why it was built.** To learn what goes wrong, and how it grows.

**How it works.** The same task with five states and with ten.

**How it went.** The commonest fault is leaving something out: a case nobody thought of. With five states it hardly happens. With ten, there are about four missing for every ten machines.

**Our verdict: taken.** The Leshy has 29 states. So the checker asks: can this state be left? What happens if there is no way to the player? What if it has arrived and cannot reach? It does not wait for anyone to remember.

More: [the study](https://arxiv.org/html/2603.29140)

### 35. One example, and what leaks out of it
*Taken in part · Read and rechecked*

**What it is.** Two findings that pull against each other.

**Why it was built.** One team taught models to write robot behaviour. Another ran twenty villagers in a game on a small model.

**How it works.** The first gave the model one finished example. The second watched what models did with examples.

**How it went.** One example helped much: invented actions all but vanished. But in the other, the example was a birthday invitation. Later, in a scene about a jam session, that birthday turned up again, and was noted down as a real appointment. The model had copied the example's details to where they did not belong.

**Our verdict: taken in part.** Our guide comes with two examples that are very unlike each other, the Leshy and a light that leads travellers. We had models write five creatures. One had taken over the name of one of the Leshy's states. And two had made up the same name for something that did not exist, until the checker learnt to catch that.

More: [the robots](https://arxiv.org/html/2602.01870), [the villagers](https://arxiv.org/html/2611.11064v1)

### 36. Names, not numbers, and few choices
*Taken in part · Read and rechecked (for the first half)*

**What it is.** Two more findings from the twenty villagers.

**Why it was built.** The small model judged badly.

**How it works.** Asked for a number, it wrote that a stranger looked like a thief, and then hardly lowered its trust. Asked to choose between "much colder" and "a little colder", it was right. And it did better with three to eight possible actions than with fifty [Gemini].

**How it went.** Its makers kept both changes: words in place of numbers, and a short list of actions.

**Our verdict: taken in part.** The trouble is with numbers a model has to *judge*. So in the Leshy's file it writes "sprint" and "on all fours", and no speeds or sizes. There are twelve things a state can do, not fifty. The numbers *you* gave, such as sensing at 30 blocks, stay numbers, each with a name and a line on what it does.

### 37. Which way of writing suits a model
*Taken in part · Read and rechecked (for one, read for the rest)*

**What it is.** A long argument: do models get worse when they must answer in a strict format?

**Why it was built.** Early tests said yes, loudly.

**How it works.** The same questions, with free and with strict answers.

**How it went.** Critics found the early tests unfair, though some of them sell such formats. In later tests good models lost little, and smaller ones rather more. One thing held up: when a model had to pack a whole program into a data file, the program came out worse, with most models.

**Our verdict: taken in part.** So no programs in the Leshy's file. It is a common data file, and the only thing in it that looks like a program is a condition, one short line each: "gap < 5 and off < 25" (nearer than five blocks, and facing you within 25 degrees). In our first trial the models made 25 faults, and not one was in such a line.

More: [the programs](https://aider.chat/2024/08/14/code-in-json.html), [the early test](https://arxiv.org/html/2408.02442), [the answer to it](https://blog.dottxt.ai/say-what-you-mean.html)

### 38. A language no model has seen
*Taken in part · Read*

**What it is.** Studies on models writing in small languages made for one purpose, as ours is.

**Why it was built.** Models know famous languages by heart, and these not at all.

**How it works.** In the best known study, the model first wrote down which rules of the language it would need, and then the program.

**How it went.** In the hardest case, with words it had never seen, a model went from 63 right in 100 to 91. A too clever and compact new format failed badly with small models.

**Our verdict: taken in part.** We have no such first step; we give all the rules at once. The guide is under two pages and holds all the rules. The format looks like what models already know.

More: [the study](https://arxiv.org/html/2305.19234)

### 39. The engineers' checker
*Taken in part · Read and rechecked*

**What it is.** Stateflow, with which engineers draw the machines inside cars and aircraft.

**Why it was built.** There, a state that cannot be left is not a funny glitch.

**How it works.** While you draw, it marks faults: a state nothing leads to, an arrow hidden behind another that always fires first, an arrow to nowhere, a missing beginning.

**How it went.** Of all the checkers we looked at, it has the longest list.

**Our verdict: taken in part.** All four are in our checker. It has 39 kinds of fault so far, among them one of our own making: two states that send the creature to and fro for ever.

More: [its list of checks](https://www.mathworks.com/help/stateflow/ug/stateflow-edit-time-checks.html)

### 40. Time that you turn by hand
*Taken · Read*

**What it is.** Two kits for testing state machines, itemis CREATE and Sismic.

**Why it was built.** Nobody wants to wait an hour to test what happens after an hour.

**How it works.** The clock is pretend. "Now let an hour pass", and it has. You write what should be true by then. Sismic also lets you write rules that must always hold.

**How it went.** Ordinary good practice, long in use.

**Our verdict: taken.** Our tests are little stories: "at two seconds the player is five blocks off; it should gore". There are 25 for the Leshy and the light.

More: [Sismic](https://github.com/AlexandreDecan/sismic)

### 41. Walking every path
*Taken in part · Read*

**What it is.** A tool of XState that finds its way to every state by itself. Related: test tools such as Hypothesis, which try random steps and then look for the shortest row of steps that still fails.

**Why it was built.** People test what they think of. The fault is elsewhere.

**How it works.** It follows every arrow, or rolls dice.

**How it went.** Good, if you give it a limit, or it goes on for ever.

**Our verdict: taken in part.** We roll dice: we make up what the Leshy knows, by chance, without Minecraft. A million and a half ticks of that take some ten seconds. Pure chance never once made it gore, so part of the time the dice are loaded, so that some door must open. That found three real faults.

More: [XState's paths](https://stately.ai/docs/graph), [Hypothesis](https://hypothesis.readthedocs.io/en/latest/stateful.html)

### 42. Playing a fight again
*Taken · Read (some twice)*

**What it is.** FoundationDB and TigerBeetle, two databases that must never lose a thing. And Antithesis, a firm that sells the method.

**Why it was built.** The worst faults show up very seldom, and then not again when you look.

**How it works.** Everything from outside, such as the time, chance and the network, comes in through one narrow gate. Write down what came through, and you can run the same thing again, exactly, as often as you like.

![Everything the creature knows comes through one gate, and is written down there. The same notes played again give the same fight.](explained/door.svg)

**How it went.** FoundationDB's makers say they could hardly have built it otherwise. It is hard to add later, so it has to be there from the first day.

**Our verdict: taken.** The Leshy's mind never looks at the world. It is told facts, such as "gap: 4.6 blocks" and "steep: no", and each goes into the log. If we feed the same facts to the same file, it makes the same choices. So your fight can be played again without you, stopped at any tick, and asked why. One limit: the log holds what the Leshy knew, not what you saw on the screen.

More: [FoundationDB](https://apple.github.io/foundationdb/testing.html), [Antithesis](https://antithesis.com/docs/resources/deterministic_simulation_testing/)

### 43. Asking "why not?"
*Taken · Only seen*

**What it is.** Whyline, a research tool of 2004.

**Why it was built.** When something fails to happen, there is no line to look at.

**How it works.** You ask: why did it *not* do that? The tool looks back through what was recorded.

**How it went.** In a small study people found faults up to eight times as fast [seen].

**Our verdict: taken.** It works already in our trial without the game, and is planned for the game itself. You ask why it did not gore. The answer: "its gore was shut: the gap was 25, and it gores under 5". Unreal's tools can also force a rare case, so that one can look at it [Gemini]. That is planned for the game too.

### 44. Heavy proof, and AI inside the editor
*Not taken · Only seen (Gemini read some)*

**What it is.** Tools with which Amazon hunts for design faults in its storage. And a plug-in that lets an AI write creature behaviour inside Unreal.

**Why it was built.** The first, because many machines talk at once. The second, for speed.

**How it works.** The first tries every order in which messages could arrive. The second tells the AI which actions exist, and has the engine check the result.

**How it went.** Amazon says it found design faults early [seen]. The plug-in does what we do: show the list, then check.

**Our verdict: not taken.** One creature with one mind has no messages that could cross. If two guardians ever fight as a pair, it is worth another look.

More: [P](https://p-org.github.io/P/whatisP/), [the plug-in](https://mboultoureau.com/projects/behavior-craft/)

# Part 4. Finding a way in Minecraft

You said that working out a way block by block, above all uphill, is just lacking. Here is why it is so, and what people have done about it.

### 45. The game's own way-finding
*Not taken · Read and rechecked*

**What it is.** What every ordinary mob uses.

**Why it was built.** To be cheap. A plain mob looks at no more than 256 places per search, and searches at most once a second.

**How it works.** The land is a chessboard. From each square the mob may step to eight neighbours, so every way is made of straight pieces and turns of 45 degrees. Going up a slope, each block is its own little step. A body is rounded up to whole blocks.

![From above: in eight directions the way is a staircase. Pulled straight, it is one line.](explained/eight-ways.svg)

**How it went.** Somebody reported in 2013 that it "strictly follows the grid". It was closed as "won't fix". Wide mobs fare worst: in 2025 a mod maker described one that "spins, walks backwards and moves diagonally" [seen].

**Our verdict: not taken for the Leshy,** but ordinary mobs keep it. It is good enough for a cow, and it is cheap.

More: [the report of 2013](https://mojira.dev/MC-21109), [the spinning mob](https://forums.minecraftforge.net/topic/159517-bad-pathfinding-for-big-mobs-1211/)

### 46. Baritone
*Taken in part · Read*

**What it is.** The famous bot that plays Minecraft for you: say where, and it walks, digs and jumps its way there.

**Why it was built.** To cross any land as fast as a good player would.

**How it works.** Five ideas, all good:

- Everything is priced in *time*. A block at a run costs 3.6 ticks. So "round the hill or over it?" answers itself.
- Walking, climbing, falling and leaping are different *kinds* of step, each with its own price and its own needs.
- Each step knows whether it may be broken off. In the middle of a leap: no.
- The world changes while it walks. So it keeps checking the next five steps, and thinks anew if somebody has put a block there.
- If two ways are equally good, it stays on the one it has begun. Otherwise it would turn back and forth between them.

**How it went.** The best there is for a player's body. It turns only by 45 degrees, and leaps over gaps are switched off at first, as too risky.

**Our verdict: taken in part.** All five ideas are in our design. The body is not: Baritone knows one size, yours.

More: [what it can do](https://github.com/cabaletta/baritone/blob/1.19.4/FEATURES.md)

### 47. MineColonies' ways, and Citadel's copy
*Taken in part · Read*

**What it is.** The way-finding of the colony mod. Alex's mods use a copy of it, through the library Citadel in your pack.

**Why it was built.** Hundreds of citizens walk long ways every day.

**How it works.** It searches on a second processor, so the game does not wait. It can add a small price to every turn, so ways come out straighter. Falling three blocks costs far more than three times falling one. And a stuck citizen has a ladder of cures: try again, step aside, at last be moved by magic.

**How it went.** It carries big colonies. But it reads the land while the game is changing it, and simply accepts that this can go wrong. And the copy, unless told otherwise, takes a body just under two blocks wide for *one* block wide. That is how we read its code; we did not try it. The Leshy is just under two wide, and would be led into gaps it does not fit.

**Our verdict: taken in part.** The price on turning, the cures but for the magic, and one more rule: after a failure, wait longer before asking again.

More: [its code](https://github.com/ldtteam/minecolonies)

### 48. A bot that tests its short cuts
*Taken in part · Read*

**What it is.** The path finder of Mineflayer, a kit for writing Minecraft bots.

**Why it was built.** So that bots can get about by themselves.

**How it works.** It thinks for a set time each tick and goes on the next. It can also pull a way straight: for each short cut it plays through in its head whether a body could really walk it.

**How it went.** The thinking in slices works well. The short cuts are switched off at first, with the note that they "can cause bugs".

**Our verdict: taken in part.** Both are in our design. The note is why we ran our straight lines over a thousand made-up lands. We found faults of our own that way.

More: [its page](https://github.com/PrismarineJS/mineflayer-pathfinder)

### 49. Searching on a second processor
*Kept for later · Read (Leaf; PathWeaver and Pathetic by Gemini, Pathwright only its shop page)*

**What it is.** PathWeaver, Pathwright, and a change to the server called Leaf. All move the search for ways off the game's main thread. Pathetic does the search itself very fast, though only for a body without size.

**Why it was built.** A thousand zombies asking for ways at once can bring a server to its knees.

**How it works.** The question goes to another processor. The mob carries on, and the answer comes a tick or two later.

**How it went.** PathWeaver's maker reports a tick of about 50 thousandths of a second where it was 90, with a thousand zombies. The total work grew by an eighth: moved, not saved. And before it moves a creature's search elsewhere, it checks whether that is safe. Of 187 kinds from mods, *none* passed [Gemini].

**Our verdict: kept for later.** We shall have a handful of bosses, not a thousand zombies. Ours thinks a little on every tick, within a fixed allowance. Should you ever want herds, this is where we would look.

More: [PathWeaver](https://github.com/zimdin12/PathWeaver), [Pathetic](https://github.com/bsommerfeld/pathetic)

### 50. Creatura: walk while you think
*Taken · Read*

**What it is.** A creature kit for Luanti, the free block game. Free to use.

**Why it was built.** So that no creature holds up the game while it thinks.

**How it works.** Half a thousandth of a second of thinking per call. Until there is a way, the creature simply heads for its goal and steers round what is near.

**How it went.** Its creatures never stand still with a blank look. One slip: a short cut is tested for a point, and not for the width of the body.

**Our verdict: taken.** You will never see the Leshy stop to think.

More: [its code](https://github.com/ElCeejo/creatura)

### 51. Leaps for common mobs
*Kept for later · Gemini read it*

**What it is.** Mobs Attempt Parkour, a small mod anyone may use freely.

**Why it was built.** A small gap keeps you safe from most mobs.

**How it works.** When a mob can find no way, it looks for a place to jump to, works out the jump, and takes it, not always exactly.

**How it went.** It tests the jump with one thin line, so a wide body would bump.

**Our verdict: kept for later,** as a thought: should ordinary mobs of yours leap too, this is the cheap way.

More: [its code](https://github.com/cambrova/mobs-attempt-parkour)

# Part 5. Finding a way elsewhere

### 52. Lines at any angle
*Not taken · Read (tried)*

**What it is.** A well-known method, called Theta*. The paper we read is from 2010.

**Why it was built.** Ways on a chessboard look like ways on a chessboard.

**How it works.** While it searches, it keeps asking: can I see this place from further back? If so, it draws one line.

**How it went.** Good ways without a second step. Its own authors say it gains little where the ground keeps changing its price.

**Our verdict: not taken.** We expected it to win, and tried it against the plainer way on a thousand made-up lands: search in eight directions, then pull the result straight. The plainer way won. Its ways were about as short and as straight. Where it only had to walk it needed two fifths of the time or less; with leaps it was still never slower.

More: [the paper](https://arxiv.org/pdf/1401.3843)

### 53. A map of the land, made beforehand
*Not taken · Read (in part)*

**What it is.** Nearly every big game lays an invisible floor plan over its world, a "navigation mesh". The tool most use is called Recast. Terasology, a free block game, tried the same with blocks.

**Why it was built.** A search over a few large areas is far quicker than over thousands of blocks.

**How it works.** Walkable ground is joined into areas, with doors between them. A creature searches from area to area.

**How it went.** Splendid in a world that stands still. In Terasology, one placed block meant making a whole chunk of the map anew.

**Our verdict: not taken for the open world.** But nobody may build on a guardian's ground. There such a map stays true. It is made when the guardian is placed, and only the squares that change, say when a tree grows, are worked out again. In our trial, finding a way on that map took a quarter of the time of a fresh search, or less.

More: [Recast](https://github.com/recastnavigation/recastnavigation), [Terasology's](https://github.com/Terasology-Archived/Pathfinding)

### 54. Jump points in the big engines
*Taken in part · Read*

**What it is.** In Unreal, Unity and Godot, special links say: here one can jump, here climb.

**Why it was built.** A floor plan knows only floors.

**How it works.** The walking part leads the creature to the link, then hands the body over to whoever plays the jump. Afterwards the body is handed back.

**How it went.** The handing over is the weak spot. Unreal tells you when a link begins, and not when it has ended. People write of events that never come.

**Our verdict: taken in part.** A leap has one owner from the first stride to the landing, and always ends: done, or failed with a reason. For the same cause the mind decides *whether* to leap, and the way-finding plays the leap whole.

More: [a thread on it](https://forums.unrealengine.com/t/navigation-smart-links-troubleshooting-and-documentation-updates/2404970), [Unity](https://docs.unity.com/en-us/engine/current/script-reference/unityengine/ai/navmeshagent/autotraverseoffmeshlink)

### 55. Veloren
*Taken in part · Read*

**What it is.** A free role-playing game made of small blocks, with creatures of every shape, and land that can be dug up.

**Why it was built.** Its land changes as Minecraft's does, so no map lasts.

**How it works.** One helper owns the whole job "go there". Each tick it answers with three things: which way, how fast, and am I stuck? It searches a little first and more only if that was not enough. It walks the best piece it has so far. At a dead end it searches again, with a push away from that spot. And it knows it is stuck by a simple test: it was told to walk, and has hardly moved for a second.

**How it went.** The neatest of all we read. One gap: in the search, a dragon is as wide as a rabbit.

**Our verdict: taken in part.** All of it, the test for being stuck too, with the true width put in. Its licence allows only ideas, and ideas are all we took.

More: [its code](https://github.com/veloren/veloren)

### 56. Vintage Story
*Taken in part · Read*

**What it is.** The survival game with the cold winters and the bears. Its makers show the code, but it is theirs.

**Why it was built.** Its creatures are many sizes, and its blocks are many shapes.

**How it works.** It tests the creature's real box against the real shape of each block: slabs, stairs, fences. A block may also cost one kind of creature more than another, so lava can be a wall to one and merely unpleasant to the next. Going somewhere and fleeing are the same search, turned about.

**How it went.** Its makers left two notes. They once straightened ways, and switched it off: "creatures fall off ledges in some cases". And a rule that let a creature count a player on a pillar as "reached" was taken out again: it stood below, content, and could do nothing.

**Our verdict: taken in part.** The real box, yes. Their first note shaped our straight lines: we check the floor all along. Their second is why the Leshy knows the difference between "I have arrived" and "I can reach you".

More: [its code](https://github.com/anegostudios/vsessentialsmod/tree/master/Entity/Pathfinding)

### 57. Horizon's machines on the ground
*Not taken · Only seen (in a summary of the slides)*

**What it is.** How the robots of Horizon Zero Dawn get about.

**Why it was built.** Machines of very different size, in the open.

**How it works.** Up to six floor plans, one per class of size. The way is then rounded off, so that it looks like a run and not like a chessboard.

**How it went.** The rounded line sometimes left the safe ground. Then machines stopped, turned sharply, and their feet slid.

**Our verdict: not taken.** We leave the way straight, and let the *body* take the bends, as in the next item.

More: [the talk](https://www.guerrilla-games.com/read/beyond-killzone-creating-new-ai-systems-for-horizon-zero-dawn)

### 58. How robots and self-driving cars take a bend
*Taken in part · Read*

**What it is.** Two methods. One plans a way that a car can really drive, from Stanford, 2008. The other simply follows a point ahead.

**Why it was built.** A car cannot turn on the spot.

**How it works.** The follower looks at a point some way ahead on the route and steers for it, as you do on a bicycle. It slows for a tight bend.

![On all fours at full speed the Leshy cannot turn tighter than a circle ten blocks across. It aims at a point ahead, and slows for the bend.](explained/turning.svg)

**How it went.** The planner took 50 to 300 thousandths of a second for one plan, far too long for a game. The follower comes with a kit that many robots use.

**Our verdict: taken in part.** The follower, yes. In our trial the body at first ran in circles round a point it could not turn towards. Anything that runs turns in a circle, and the faster, the wider. The cure: if the point lies inside that circle, slow down until it no longer does.

More: [the planner](https://ai.stanford.edu/~ddolgov/papers/dolgov_gpp_stair08.pdf), [the follower](https://github.com/ros-navigation/navigation2/blob/main/nav2_regulated_pure_pursuit_controller/README.md)

### 59. Monsters that break through
*Not taken · Only seen*

**What it is.** Valheim and 7 Days to Die, where your walls are part of the fight.

**Why it was built.** A fort that nothing can enter is dull.

**How it works.** We could not see inside. From what players and patch notes say: if a monster finds no good way round, it breaks through.

**How it went.** Valheim's players complained that monsters hated walls more than players. A patch in 2021 turned that round.

**Our verdict: not taken.** On a guardian's ground nothing is built or broken. For a raid, one day, it would be the right idea, with Valheim's patch as the starting point.

More: [on the patch](https://www.pcgamer.com/valheim-patch-re-tweaks-monster-ai-so-they-wont-hate-your-fort-more-than-they-hate-you)

### 60. Herds, and other search methods
*Kept for later · Only seen (some read)*

**What it is.** Several methods for cases we do not have yet. Flow fields: one map of arrows that a whole herd follows. Jump point search: skips empty squares. D* Lite: mends an old way instead of finding a new one. Pathcrafter: exact jumps for a player. And a student's work that beat Baritone with finer angles.

**Why it was built.** Each for one special need.

**How it works.** The herd's map holds an arrow for every square, pointing towards the goal, and each animal follows the arrow under its feet. The others each take a short cut that holds only in their own case.

**How it went.** The herd map is quick once made. Pathcrafter warns that in open land it may use up all the memory.

**Our verdict: kept for later.** The herd map is the one to remember, if you ever want fifty of something.

More: [jump point search](https://arxiv.org/abs/2306.15928), [the student's work](https://theses.liacs.nl/pdf/2021-2022-BraamI.pdf)

# Part 6. Big bodies, slopes and ledges

The heart of what you asked for: no right angles uphill, and a body that lifts itself up three blocks.

### 61. The swept box
*Taken in part · Read and rechecked (Mowzie's in its version for 1.20)*

**What it is.** How Mowzie's Mobs lets its bosses walk straight. SmartBrainLib and AzureLib do it in the same way.

**Why it was built.** A wide boss that zigzags looks foolish.

**How it works.** The way is found block by block, as usual. Then the creature looks along it for the farthest point to which its whole box could slide without touching anything, and goes straight there.

**How it went.** On flat ground, very well. At the first change of height it stops, for the box would slide into the step.

**Our verdict: taken in part.** The idea, carried one step further: see the next item. Mowzie's code may not be copied, and was not.

### 62. Straight over a slope
*Taken · Read and rechecked (tried)*

**What it is.** The Leshy runs up a hill in one straight line, at any angle, while the ground beneath it goes up in blocks. No turning, no stopping at each step. That is what you asked for, and among all we could open, nobody does it. Somebody may, in a mod whose code is closed.

**Why it was built.** In every mod we opened, the straight line ends where the ground rises or falls by a block, and the creature goes on step by step. The second search looked at five more mods for this: Saint's Dragons, the path finder by AtlasEngineCa, one for custom NPCs, Cataclysm, and a smaller one. We opened four of them. It is the same in each, and in Cataclysm the test for a clear line is switched off altogether.

**How it works.** In thought we slide the Leshy's box along the line before it runs. At every eighth of a block we ask how high the ground is under the whole box, and set the box on it. If the ground is never more than one block higher or lower than just before, and there is room above, the whole line is good.

![Seen from the side: the box rides up the steps, and the line above it is straight. Tendon puts the feet where they belong.](explained/slope.svg)

**How it went.** So far only in our trial, on made-up hills. Over seventy blocks of steep hills the usual way changes direction or steps anew some seventy times. Ours has five straight stretches. Up a slope of twenty steps, taken slantwise, ours turns by seven degrees in all; the usual way by a hundred and thirty-eight.

**Our verdict: taken. We build it ourselves.** It is also what could go wrong, since nobody has done it before. So it is proved on real land before anything else leans on it.

More: [AtlasEngineCa's](https://github.com/AtlasEngineCa/Pathfinding), [the one for custom NPCs](https://github.com/XiaoBiniaoX/CNPC-npcpathfinding)

### 63. Leaving a corner late
*Taken · Read and rechecked (tried)*

**What it is.** A small rule from AtlasEngineCa's path finder, made for a Minecraft server program. Free to use.

**Why it was built.** Wide bodies got pinned at corners and walked on the spot.

**How it works.** A creature near a corner wants to turn early. This one may turn only if its whole box could now go straight to the next point.

![Turning early, the body catches on the corner. Turning once the next line is clear, it does not.](explained/corner.svg)

**How it went.** In our own trial, scrapes on steep hills fell from 3.7 a trip to 1.6, and on terraces from 9 to 1.5.

**Our verdict: taken.** It costs the Leshy a little speed at corners, and spares it the rubbing along rocks that makes big mobs look stupid.

### 64. The giants of Alex's Caves
*Not taken · Read*

**What it is.** The great dinosaurs of a mod in your pack. The nearest thing to the Leshy's size.

**Why it was built.** For beasts that feel heavy.

**How it works.** They turn on the spot, slowly, and walk only once they face the right way. The speed pulses with the steps. Each foot is set on the ground beneath it, but only in the picture you see; Tendon does the same for the Leshy.

**How it went.** On slopes of single blocks they stick. A report, still open, says one can go up and not come down again. It seems that their high step no longer works in your version of the game; we read that in the code and did not try it.

**Our verdict: a warning, not a model.** Slopes of single blocks, up and down, are the first test for ours.

More: [the report](https://github.com/AlexModGuy/AlexsCaves/issues/1579)

### 65. Where a wide body begins
*Taken · Read*

**What it is.** A small cure in the mod Goety. Not in your pack.

**Why it was built.** For a mob wider than one block, the game starts its search from the block under its middle. That may be inside a wall. So wide mobs spin, or walk backwards at first.

**How it works.** Look at the nine places round its middle, and begin where the body fits.

**How it went.** About thirty lines of code. We read it, and did not try it.

**Our verdict: taken.** The Leshy is nearly two blocks wide, so it would have just this trouble whenever it sets off beside a wall.

More: [its code](https://github.com/Polarice3/Goety-2)

### 66. One map for each size
*Not taken · Read (in part, Monster Hunter by Gemini)*

**What it is.** Ways to know beforehand how big a body fits where. Researchers give each square a number: the largest body that fits. Capcom's Monster Hunter Rise groups its monsters by size, and makes one map for each group.

**Why it was built.** A map for every monster would fill the memory.

**How it works.** A square marked "3" lets through all who are three wide or less.

**How it went.** Capcom says grouping is the sensible middle.

**Our verdict: not taken.** Both need a map made beforehand. We ask the land itself, with the creature's own box, when it wants to go.

More: [Capcom's session](https://www.capcom-games.com/coc/2023/en/session/01/)

### 67. How Left 4 Dead's horde climbs
*Taken · Read and rechecked*

**What it is.** Valve's common infected, the crowd that pours over every fence and car. Shown in 2009.

**Why it was built.** Cars and crates can be pushed about, so nobody could mark beforehand where to climb.

**How it works.** The body feels its way, with its own box:

- Is something in my way?
- How much room is above me?
- From the bottom up: where is the first opening?
- How high is that edge, exactly?
- Where is its front?
- Then pick the climbing animation that fits best, out of dozens.

![Five feelers: something ahead, the room above, the first opening, the height, the front edge.](explained/ledge.svg)

**How it went.** By Valve's account it solved both of their worries: the tangle of the streets, and the things that get pushed about.

**Our verdict: this is how the Leshy will climb.** In a world of blocks it gets simpler: one animation for two blocks high, one for three. The second search found no creature in any Minecraft mod that pulls itself up by its hands. So this too would be new.

More: [the slides](https://steamcdn-a.akamaihd.net/apps/valve/2009/ai_systems_of_l4d_mike_booth.pdf)

### 68. Foothold: room to hang, room to stand
*Taken · Read*

**What it is.** A free piece for Unreal that finds ledges for a player to grab.

**Why it was built.** Every game with climbing builds this again.

**How it works.** Much like the last one, with two questions more: is the ledge deep enough to stand on? Is there room for the body both while hanging *and* on top?

**How it went.** It is new. We found nothing written by people who use it.

**Our verdict: taken for the climb.** The room on top is what one forgets.

More: [its page](https://github.com/gregorik/Foothold-Core)

### 69. Stretching an animation to fit
*Taken · Gemini read it (Unreal's page we read)*

**What it is.** A clip is made for one height, and the world has others. Unreal, Killzone 3 and Horizon each bend the clip a little.

**Why it was built.** Nobody can animate every height.

**How it works.** The body's path is stretched so that it ends in the right place. Horizon stretches only while no foot is on the ground, so that feet never slide. Killzone held the hand to the edge and bent the rest around it [Gemini].

**How it went.** Good for small bends. The more one stretches, the more the feet slide.

**Our verdict: taken for the climb.** Holding the hands to the edge is Tendon's work. Stretching only in the air is the rule we note for the clips.

More: [Unreal's](https://dev.epicgames.com/documentation/en-us/unreal-engine/motion-warping-in-unreal-engine), [Horizon's talk](https://www.guerrilla-games.com/read/player-traversal-mechanics-in-the-vast-world-of-horizon-zero-dawn)

### 70. The game's own leapers
*Taken · Read*

**What it is.** The goat, the frog and the breeze.

**Why it was built.** To give each of them one good jump.

**How it works.** Choose a landing. Work out the curve that leads there. Then the same trick as with the straight line: slide the body along that curve in thought. If it touches nothing, jump, and let gravity do the rest.

**How it went.** They work, within narrow limits: a goat looks no further than five blocks.

**Our verdict: taken.** The Leshy's leap, which you have seen by command, works so. One difference: the server sends your computer the whole plan of the leap beforehand, and both play it, so the paws meet the ground when they should.

### 71. A higher step
*Taken in part · Read*

**What it is.** The game has a setting for how high a creature steps without jumping. Twilight Forest's naga uses it, with two blocks.

**Why it was built.** The simplest way over a ledge there is.

**How it works.** The body is simply set higher, in one tick.

**How it went.** For a snake it looks well enough.

**Our verdict: taken for single blocks, not for ledges.** On a slope the Leshy goes up just so, and Tendon smooths it for the eye. But a body five blocks high that pops up by three would look broken. There it has to climb.

### 72. Robots on four legs
*Taken in part · Read (in part)*

**What it is.** Walking robots from Zurich, ETH's, which won a contest in caves and tunnels.

**Why it was built.** Legs can go where wheels cannot, if somebody works out where to put them.

**How it works.** It plans only where the body goes, and takes a place only if every leg could reach firm ground from there. The feet are worked out on the way.

**How it went.** Four robots, ninety minutes, and the planning never failed once.

**Our verdict: taken in part.** The order of things: first the body, which is Instinct's work, then the feet, which is Tendon's. The question whether every foot *could* find ground we leave out. If you ever want the Leshy to shy away from such places, this is how.

More: [the planner](https://arxiv.org/abs/2303.01420)

### 73. The walking spider
*Not taken · Read*

**What it is.** TheCymaera's walking spider for Minecraft servers.

**Why it was built.** To see whether true walking could be done in Minecraft.

**How it works.** It has no way-finding at all. Each foot has a zone round its resting place. When the foot falls behind, the leg steps. The body hangs on springs above the feet.

**How it went.** It looks alive. It has no licence, so only the idea is free.

**Our verdict: nothing to take.** Tendon does this for the eye already.

More: [its code](https://github.com/TheCymaera/minecraft-spider)

### 74. Snakes and other long bodies
*Kept for later · Read*

**What it is.** The anaconda, the naga, and the necks and tails of the great dinosaurs.

**Why it was built.** One box cannot be a snake.

**How it works.** Only the head decides. The rest follows its trail, piece by piece.

**How it went.** Cheap and good to look at. The pieces pass through walls.

**Our verdict: kept for later,** for the day you want something long.

### 75. Dynamic Trees
*Taken in part · Read (its settings in your pack)*

**What it is.** The trees of your pack, whose branches and roots have true shapes.

**Why it was built.** So that trees grow.

**How it works.** A branch can be as thin as a pencil box or as thick as a block. To the game's way-finding every branch, thick or thin, is a wall.

**How it went.** Big creatures get wedged. Ice and Fire's dragons break ordinary trees but do not know these, and get stuck. When leaves could once be walked through, MineColonies' people climbed into the crowns and fell out, over and over.

**Our verdict: taken into account.** The Leshy goes round trees. It asks for their true shape each time, since they grow. Leaves it may push through, at a price, and it leaves them standing. One thing to know: with your settings, anything that *falls* on a crown tears a hole as wide as itself. A Leshy that leaps onto a tree would do that.

More: [the dragons](https://github.com/DynamicTreesTeam/DynamicTrees/issues/882), [the leaves](https://github.com/DynamicTreesTeam/DynamicTrees/issues/430)

### 76. Create's moving machines
*Not taken · Read (in part)*

**What it is.** Trains, lifts and other moving things made with Create.

**Why it was built.** You know Create.

**How it works.** While a thing moves, its blocks are not really in the world; the game knows only one large moving object. Create pushes creatures about by rules of its own.

**How it went.** The game's way-finding does not see them, nor does any other we read.

**Our verdict: a limit we accept.** The Leshy does not see a moving train as ground or as a wall. It will be pushed, as you are.

# Part 7. Things that fly

The Leshy does not fly. But you asked for a system that flyers can plug into, so we looked.

### 77. Dragons that find no way at all
*Kept for later · Read*

**What it is.** How Ice and Fire's dragons fly, and the birds of Alex's Mobs.

**Why it was built.** In the sky there is mostly nothing in the way.

**How it works.** Pick a point you can see. Turn towards it, a dragon by no more than four degrees a tick. Fly. If you hit something, turn round and pick another.

**How it went.** Cheap, and the slow turn makes a dragon look big. But they bump, circle, and in forests they get stuck. Players say too that they refuse to land [seen].

**Our verdict: kept for the first flyer.** It is the right first half: steer where you can see, and search only where you cannot.

More: [a newer edition of the dragons](https://github.com/IAFEnvoy/IceAndFire-CE)

### 78. The sky in cubes
*Kept for later · Read (the Horizon part by Gemini)*

**What it is.** How Warframe lets its enemies fly through ruins and caves. Horizon Forbidden West does the same for its flying and swimming machines.

**Why it was built.** The sky is huge, and mostly empty. A map of every metre would never fit.

**How it works.** Empty space is one large cube. Only near walls is it cut into smaller ones, and those into smaller ones still. The search hops through large cubes quickly.

![Empty air stays one large square. Only near the rock is it cut small.](explained/cubes.svg)

**How it went.** Fast, and the flyers like open air best. The ways are angular, so Horizon rounds them off. Its makers add that real flyers save strength, and do not take the shortest way [Gemini].

**Our verdict: kept for the first flyer** that must get through a cave or a wood.

More: [Warframe's chapter](https://www.gameaipro.com/GameAIPro3/GameAIPro3_Chapter21_3D_Flight_Navigation_Using_Sparse_Voxel_Octrees.pdf), [Horizon's talk](https://www.guerrilla-games.com/read/building-the-ai-behaviors-for-flying-and-swimming-machines-for-horizon-forbidden-west)

### 79. A ring of wishes and dangers
*Kept for later · Read*

**What it is.** A way of steering described by Andrew Fray, from work on a Formula 1 game.

**Why it was built.** If you add "towards the prey" and "away from the wall", you may get "stand still".

**How it works.** Picture a compass of, say, sixteen directions. Each gets a mark for how much you want it, and one for how dangerous it is. Strike out the dangerous ones. Of the rest take the best.

**How it went.** Simple and cheap. It has no memory, so it can be fooled by a dead end, and needs a way as well.

**Our verdict: kept for the first flyer.** It would also serve a creature that dodges.

More: [the chapter](https://www.gameaipro.com/GameAIPro2/GameAIPro2_Chapter18_Context_Steering_Behavior-Driven_Steering_at_the_Macro_Scale.pdf)

### 80. The swoop
*Kept for later · Read*

**What it is.** The great flying boss of Vintage Story dives at you, strikes, and swings up again. Mowzie's naga, the flying one, has such a dive too.

**Why it was built.** A dive must look like one, and not like a search for a way.

**How it works.** Draw the whole curve at once: down, strike, up. Slide the body along it in the mind. If anything is in the way, do not choose the dive.

![The curve is drawn whole and tested whole before the dive is chosen.](explained/swoop.svg)

**How it went.** You can read it coming, which is the point.

**Our verdict: kept for the first flyer.** To us a swoop is the same kind of thing as the Leshy's leap: one plan, tested whole, played whole.

More: [its code](https://github.com/anegostudios/vssurvivalmod/tree/master/Lore/Devastation)

### 81. Landing, hovering, and what not to do
*Kept for later · Gemini read it (Veloren read by us)*

**What it is.** Lessons from Saint's Dragons, Horizon, Veloren, and a bird mod, Fowl Play.

**Why it was built.** Flying is easy next to landing.

**How it works.** Hovering and gliding are two different ways of moving: a hovering creature may look where it likes, a gliding one looks where it goes. A landing place must be dry, firm, wide enough, and free from above. If the ground is too steeply below, fly a bend first.

**How it went.** Fowl Play's birds looked for a new way on every tick, and that alone slowed servers badly. Veloren wrote a clever search for forests, and left it switched off.

**Our verdict: kept for the first flyer.** In our body files a glide may already have its own width and its own turning circle.

More: [the birds](https://github.com/aqariio/Fowl-Play/issues/196)

### 82. Things that walk on walls
*Kept for later · Read (in part)*

**What it is.** The library behind Nyf's Spiders, whose spiders walk on walls and ceilings.

**Why it was built.** The game's own spider only slides up.

**How it works.** A place on the way is not only "this block", but "this side of this block".

**How it went.** It works, and other mods build on it. It states no licence, and its shop page is said to reserve all rights [seen], so only the idea is free.

**Our verdict: kept for later.** If you want a fae that crawls along ceilings, this is the thought it needs.

# Part 8. Holding a player, and a fair fight

### 83. Riding the hand
*Taken · Read and rechecked*

**What it is.** To hold you, the game can make you *ride*: a horse, a boat, or an invisible seat in the Leshy's hand. Twilight Forest's yeti does it.

**Why it was built.** It is the game's own way to keep two bodies together.

**How it works.** Your own computer sets you on the seat, every tick. You can look round, and you can hit.

**How it went.** Still and smooth. But the list of faults in other mods is long. Holders vanished, and left somebody floating. One dragon's bite crashed the game for everybody near. And there is the pinch beetle of item 24: whoever got on something else while held could no longer use their hands. We found out why in the game's code: the game then counts you as being on both.

**Our verdict: taken.** It is how the Leshy's grab was already planned. Three rules make it safe. While held, you can neither get off nor get *on* anything else. The hand never carries your head into a wall. And however the hold ends, there is one way out, the same for all.

More: [the crash](https://github.com/AlexModGuy/Ice_and_Fire/issues/5067), [the beetle](https://github.com/TeamTwilight/twilightforest/issues/2091)

### 84. Pulling you to the hand
*Not taken · Read and rechecked*

**What it is.** The other way: no riding, but a tug each tick towards the hand. Saint's Dragons does it for a hold of half a second. Alex's tremorsaurus too.

**Why it was built.** To be rid of all the faults above.

**How it works.** The server sends: "you are this far from the claw, move so much". Your computer does it, and reports back where you are.

![A sum, not a game: how far you hang from the hand, tick by tick. Seated you stay; pulled you swing, and the swing grows.](explained/hold.svg)

**How it went.** For half a second, well. But the report comes late. With a little delay, each tug corrects an error that is already past.

**Our verdict: not taken.** The Leshy carries you for up to eight seconds. We worked it out with the game's own rules. Seated, you stay within a tenth of a block. Pulled, you swing by more than half a block even on the best connection, and on a slow one wider and wider. And a server throws out whoever hangs in the air for four seconds without riding, unless it is set to allow that. One thing pulling does better: it can never push you into a wall.

More: [the code](https://github.com/LilRicefield/saints-dragons)

### 85. What players love and hate in a boss
*Taken in part · Only seen (some of it read)*

**What it is.** What people write about the bosses of Mowzie's, Cataclysm, Ice and Fire, Elden Ring and Sekiro. And an article by the designer Mike Stout [Gemini].

**Why we looked.** The Leshy will leap, gore, grab and throw. Those are just the moves people quarrel about.

**How it works,** when it is loved. A clear sign before each blow. A clear moment to strike back after it. A charge that ends in a wall and leaves the boss dazed.

**How it went,** where it is hated. Grabs that reach further than the hand, or through the floor: one player dug in under a cyclops, and was seized through the ground. Ways to break free that nobody tells you about. Being hit again and again without getting up. Bosses that heal from hitting you. Waiting about until a boss can be hurt again.

**Our verdict: taken to heart.** The Leshy's hand is to reach no further than it looks, never through anything solid. When it misses, it stands open. And you should be *shown* that hitting it is the way out. Much of this we saw only in search results, so your own hand in the fight counts for more.

More: [the cyclops](https://github.com/AlexModGuy/Ice_and_Fire/issues/3751), [Stout's article](https://www.gamedeveloper.com/design/enemy-attacks-and-telegraphing), [Sekiro](https://steamcommunity.com/app/814380/discussions/0/3570700856103858960/)

### 86. The body you see, and the body that hits
*Taken · Read and rechecked (worked out)*

**What it is.** A creature on your screen is never quite where the game has it.

**Why it was built.** The server sends places, and your computer glides from one to the next, so that nothing jerks.

**How it works.** The gliding takes about three ticks, so what you see is always about three ticks old. In that time a sprinting Leshy covers one block.

![At a sprint the Leshy is drawn about a block behind the box that hits you.](explained/behind.svg)

**How it went.** So a fast boss seems to hit before it touches. The second search said sending places more often would cure it. We worked it out. Your computer glides for three ticks after *every* message, however many come. So at a steady pace it changes nothing.

**Our verdict: taken.** The leap does not have the fault, since your computer plays the same plan as the server. The gore should be done like that too.

# Part 9. Guardians of a place

### 87. World of Warcraft's leash
*Not taken · Read (in a free rebuilding of the server)*

**What it is.** The rule that sends a creature home when you lead it too far. We read it in AzerothCore, a free rebuilding of the game's server.

**Why it was built.** So that nobody drags a monster into a town.

**How it works.** Too far from home: it gives up, runs back, cannot be hurt on the way, and is whole again. But as long as you keep hurting it, the leash does not pull. For rooms there is a second rule: a drawn boundary.

**How it went.** One thing people hate above all. The boss cannot get at someone standing on a small rock, takes that for "too far", and heals. Another is a creature that cannot be hurt while it runs home, and still throws spears at you.

**Our verdict: not taken.** Your design does better. You said a guardian never leaves its area, so nothing has to pull it back. And outside its ground neither of you can hurt the other.

More: [the spears](https://us.forums.blizzard.com/en/wow/t/enemy-evasion-issues/115128)

### 88. Healing when you are gone
*Taken in part · Read and rechecked*

**What it is.** Threads by players of Conan Exiles, Enshrouded and others, about bosses that heal.

**Why we looked.** It is what your guardians do.

**How it works.** Elsewhere there is often an invisible line, or a timer.

**How it went.** In Conan, someone fought for twenty minutes, got the boss down to a fifth, and then it was whole again, "because it passes some invisible trigger". And in Enshrouded a player asked for exactly your rule: "the player has to completely leave the area for health to reset".

**Our verdict: taken in part.** Your rule stands: it heals when nobody is in its area. We added two things. It waits five seconds, so one throw over the edge does not undo the fight. And only players count, not their pets: elsewhere a companion that ran off could reset a boss [seen]. The edge should be *visible*. That belongs to the work on guardians.

More: [Conan Exiles](https://forums.funcom.com/t/bosses-resetting-to-100/121320), [Enshrouded](https://steamcommunity.com/app/1203620/discussions/0/833872523488714874/)

### 89. A line that lets you back in
*Taken · Read and rechecked*

**What it is.** A tiny rule, again from AtlasEngineCa's path finder.

**Why it was built.** A creature that may not leave its circle, and is knocked out of it, could never get back: every step begins outside.

**How it works.** A step outside is allowed if it leads nearer home.

**How it went.** We read it in the code, and found nothing written about it.

**Our verdict: taken.** If something throws the Leshy over its own edge, it can walk home.

### 90. Is this a good place for it?
*Taken · Read and rechecked (Valheim, Brogue and the dragons by Gemini)*

**What it is.** You asked whether a boss can really move about the land where it is to stand. Nobody seems to ask that for a boss on natural land. Others come near. Valheim tries up to 200,000 places until the ground is flat enough. Brogue, a dungeon game, floods its caves in thought, and keeps the largest one that hangs together. Saint's Dragons test a landing place.

**Why it was built.** To keep fights out of holes and off cliffs.

**How it works.** Ours pours the Leshy over the land in thought, like water that can climb three blocks. Where can it get to? Where can it come back from? Where could *you* stand, so that it never gets at you? And where could you fall in, and not get out, with nobody allowed to dig? A place with too much of that is refused, so that the fight is fair to both.

**How it went.** In our trial it agreed with the real search on all hundred ways we tried, so it can be trusted before the Leshy is there. For the Leshy, hills were good, and a narrow gorge bad. For a plain two-legged creature, three quarters of terraced land was out of reach.

**Our verdict: taken. We build it ourselves.**

More: [how Valheim chooses](https://valheim-modding.github.io/Jotunn/tutorials/zones.html)

### 91. No building until it is dead
*Taken in part · Read and rechecked*

**What it is.** Dungeons and arenas in which you can neither build nor break.

**Why it was built.** Against players who wall themselves in, or dig past the fight.

**How it works.** The game refuses the block.

**How it went.** Three warnings. Tall characters were trapped, since they could not dig their way out. Tools from other mods got round the ban [seen]. And a boss that vanished left its spell on the world.

**Our verdict: taken in part.** You want nobody to build on a guardian's ground until it is defeated. That stands, with three answers to the warnings: the judgement counts pits; the ban has to cover tools and machines of other mods too; and if a guardian can stand nowhere any more, its ground is free.

More: [the trapped characters](https://github.com/muon-rw/Medieval-Origins-Revival/issues/202)

# Part 10. What it costs

### 92. What others have measured
*Taken in part · Gemini read it*

**What it is.** Figures from servers.

**Why we looked.** You want the pack without lag.

**How it works.** A tick has 50 thousandths of a second for everything. One ordinary search took about half of one thousandth, with a thousand zombies asking.

**How it went.** In nearly every report of lag the cause was the same: something looked anew on every tick. New ways, new targets, new surroundings.

**Our verdict: taken in part.** Nothing of ours looks anew every tick without need. A boss is to get at most 0.3 thousandths of a second a tick for its way, and that is an aim, not a measurement. In our trial one whole search took under one thousandth on easy land and about thirty on terraces, so it must be spread over many ticks. Real blocks will cost more. That is the first thing to be measured in the game.

# Looked at, and it gave little

So that nobody need look again:

- **More kits for other engines** (big-brain and bevy_behave for Bevy, a goal planner for Unity): variations on items 3, 4 and 6.
- **Wyrmroost,** an unfinished dragon mod: it goes from walking to flying when its goal is high enough above. A fair rule for a first flyer.
- **Two more libraries for ways** (PerViamInvenire and Proxima): offshoots of what items 47 and 49 describe.
- **EnhancedAI:** makes mobs find you when you crouch over a block's edge. Worth remembering if that trick turns up.
- **How an AI should hand in changes to long programs** (by the tool Aider): whole pieces are better than single lines. Our files are short enough.
- **Veloren's creatures far from any player** go on living in a much simpler way. A guardian far from you is simply not there.
- **Dark Souls' own script files:** no manual exists outside the studio.
- **Better Climbing, Critters and Companions, Creeper Overhaul, Enderman Overhaul, Rotten Creatures:** in your pack, and fine, but no way of moving that a large walker could use.
- **A language for proving programs (Rust's "typestate"):** it works only for machines that never change, and ours are files.
- **Supplementaries:** its licence forbids even rebuilding its ideas with AI, so the notes on it were thrown away and nothing of it was used. That is for your sake: it is your mod that would carry the trouble.
- **Shadow of the Colossus, Dragon's Dogma, Assassin's Creed:** what their makers show is how *players* climb, not how giants walk [Gemini].

# What we could not read

- **Reddit,** by either search. What players say there about grabs, leaps and guardians is still missing.
- **CurseForge,** the RimWorld makers' forum, and the Elder Scrolls forum: they refuse.
- **Talks** behind a paywall, and Epic's own on the StateTree.
- **How Teardown, 7 Days to Die, Factorio, Dwarf Fortress and Caves of Qud** do it inside: nothing public found.

# Where this came from

Two searches on 17 December 2026: ours first, then one by Gemini. The claims our design leans on were opened a second time. Four of ours turned out wrong, and have been put right. Of Gemini's, one was a mix-up of two games, and two went too far. The full notes, with every link, are in the pack's repository; ask any session for them.
