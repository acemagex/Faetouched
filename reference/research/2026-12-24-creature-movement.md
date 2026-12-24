# Creature movement: ledges, leaps, weight, packs and warnings (2026-12-24)

How the best games and mods make creatures move believably, against what [Instinct](../../suite/instinct/docs/index.md) and [Tendon](../../suite/tendon/docs/index.md) do today. The measure is the author's own creatures: the Leshy first, wolves and fae folk later.

It extends the [state-tree survey of 2026-12-17](2026-12-17-state-tree-survey/README.md) and [the approved plan](../../knowledge/archive/proposals/state-tree.md), and repeats neither. "Step 7" and the like mean the build order in that plan's section 11.

**Marks.** *Code*: read in source code. *Read*: the source's own words. *Summary*: the page was read through a tool that condenses it, so check a number before building on it. *Search*: seen only in a search result. *Reckoned*: worked out here, not measured. Nothing was built or run for this page.

# What matters

1. **The biggest gap is the warning, not the way-finding.** The Leshy's gore, as built in [pull request 135](https://github.com/acemagex/Faetouched/pull/135), gives at most 6 to 10 ticks between the head going down and the blow. A player straight in front needs at least 18 to run clear (reckoned below).
2. **Its "I have seen you" is skipped when it already faces you.** The hunt begins with the turn that serves as warning only when the player is 45 degrees or more off its heading.
3. **Our approved plan for packs has places round the target but no turns.** Every good melee game found limits who may strike, not who may move.
4. **Wolves need no leader to surround.** Two rules do it, for a few dozen sums per pack.
5. **Weight is mostly drawn, not simulated.** Footfalls, leaning and the head leading the body cost next to nothing, and only on the player's computer. The Leshy's strides already fit its size.
6. **Searching for a way is the only thing here that costs much.** Everything else is small beside it.

# How a creature shows what it will do next

**What the sources say**

| Finding | Source |
|---|---|
| People press a button about 265 ms after one clear sign. A fighting-game move of 16 frames (267 ms) can be answered fairly reliably | [Killer Instinct guide](https://ki.infil.net/reaction.html), read. A players' guide, not a study |
| For Honor plans for a 400 ms attack to show 300 ms of warning. Reactions under 200 ms are "exceedingly rare" | [Ubisoft](https://www.ubisoft.com/en-us/game/for-honor/news-updates/9OPowoU28h2YRO8zSvw5z/testing-grounds-how-attacks-are-changing), read |
| The network eats the warning: at 100 ms of travel the defender misses the first 100 ms | The same, read |
| Dark Souls 3 attacks take at least about 340 ms from sign to hit, with a few below that. An end pose meant as bait is held at least 240 ms | [A blogger's frame count](https://www.gamedeveloper.com/game-platforms/anatomy-of-an-enemy-attack-in-dark-souls-3), summary |
| Stronger attacks get plainer warnings. Enemies hardly ever strike from off the screen | [Survey of melee games](https://www.gamedeveloper.com/design/enemy-design-and-enemy-ai-for-melee-combat-systems), summary |
| Players dislike a release that doesn't match its wind-up | [Automaton on Elden Ring](https://automaton-media.com/en/news/20220316-10577/), search |
| The game's own leap at a target (wolves, spiders) has no wind-up at all | `LeapAtTargetGoal`, code |
| The breeze breathes in for 10 ticks first, with a pose of its own | `breeze/LongJump`, code |

**What a warning must hold (reckoned).** The time to see it, plus the network both ways, plus a tick, plus the time to get clear. For the gore, which reaches 2.8 blocks to either side:

| Part | Ticks |
|---|---|
| Reaction, 265 ms | 5.3 |
| Network both ways, 100 ms (next to nothing alone) | 2 |
| The server's tick | 1 |
| 2.8 blocks sideways at a player's sprint, 5.6 blocks a second | 10 |
| **All** | **about 18**, or 16 alone |

This is the best case: one sign that the player expects, and full speed at once. Somebody already running across needs less, and a shield is quicker than a sidestep. So about 12 ticks is a floor for a small attack, and 18 for a wide one.

**Today:** the wind-up of a leap is 18 to 22 ticks, which is good. The gore's is 6 to 10 on the server, and less on the screen: the clip waits for the next eighth of a stride, and when a player runs at the Leshy just as it goes down on all fours, the hook can be drawn after the blow (known limits of pull request 135). There are no sounds or particles in the Leshy's scripts yet; sounds are the author's to make. No rule in Instinct's checker looks at how long a warning lasts.

**The mend:** a state before the gore in which the antlers go down while it still runs. At a sprint of 0.35 blocks a tick, a warning 8 to 12 ticks longer begins 3 to 4 blocks sooner, so 8 to 9 blocks away, with the blow where it is now. Two things move with it: the sprint, which today begins only beyond 8 blocks, must begin sooner, and the author's design has the head go down within five blocks, so this is theirs to choose (question 1). The checker can compare each attack's first striking mark with a least warning written in the file.

# Packs that surround, drive and take turns

**Who may strike**

- **Kingdoms of Amalur** gives each target two budgets: one for how many creatures may close in, one for how many attacks may be under way. Each creature and each attack has a weight. In its example the room is 12, a soldier weighs 4 and a troll 8. Whoever has no place must leave the ring, so the player can tell who is a threat. One manager hands out the eight places and may swap them, except in mid-attack. Difficulty changes only the two budgets. ([Game AI Pro, chapter 28](http://www.gameaipro.com/GameAIPro/GameAIPro_Chapter28_Beyond_the_Kung-Fu_Circle_A_Flexible_System_for_Managing_NPC_Attacks.pdf), read)
- **Doom (2016)** uses tokens for each kind of attack, and a better placed demon can take another's. ([Game Developer](https://www.gamedeveloper.com/design/cyber-demons-the-ai-of-doom-2016-), summary)
- **Rhythm:** in most melee games studied an attack arrives every 2 to 3 seconds, and enemies hold off while the player staggers. ([The same survey](https://www.gamedeveloper.com/design/enemy-design-and-enemy-ai-for-melee-combat-systems), summary)
- **The trap:** visibly polite turns look silly. ([Tuts+](https://code.tutsplus.com/battle-circle-ai-let-your-player-feel-like-theyre-fighting-lots-of-enemies--gamedev-13535t), search) Those who wait must look as if they hunt.

**Surrounding.** Two rules make simulated wolves encircle with no leader and no messages: come to a safe distance, then move away from the others who are there. ([Muro and others, 2011](https://pubmed.ncbi.nlm.nih.gov/21963347/), summary of the abstract) In [the follow-up](https://arxiv.org/pdf/1508.00684) (read) the safe distance grows with how dangerous the prey is, and a pack that is too large splits into an inner and an outer ring. Whether real wolves think so is disputed.

**Driving.** A sheepdog model needs two moves: if the flock is loose, go behind the straggler; if it is tight, go behind its middle, opposite to where it should go. ([Strömbom and others, 2014](https://cronfa.swansea.ac.uk/Record/cronfa18314/Download/0018314-08072015111026.pdf), read) For one player it comes down to this: one hound stands on the far side, and a gap is left where the pack wants you to run, such as towards the Leshy (reckoned).

**The cheapest version** is in the mod [SmartMobs](https://github.com/ZBVirus/SmartMobs/pull/36) (code, no licence found, so for the idea only): one hunter alone is sent to cut off the prey, a few blocks beyond it, planned once a second. The rest just chase.

**Saying it.** F.E.A.R.'s squads had no complex group behaviour. Its makers say that the look of it came from simple rules, the level and soldiers talking to each other. ([Orkin, 2006](https://pages.cs.wisc.edu/~dyer/cs540/handouts/gdc2006_orkin_jeff_fear.pdf), read) For us that is a howl and an answer.

**Today:** creatures know nothing of each other in Instinct. The plan's step 12 has groups, a leader, places round the target and spacing. It lacks turns, driving, and a budget that the Leshy and its hounds share.

# Ledges, trees and water

**Ledges and walls.** The survey and steps 7, 9 and 13 cover them. Two things to add, both for climbing over an edge:
- [Spiders 2.0](https://github.com/TheCyberBrick/Spiders-2.0) (LGPL, code) turns a climber over a lip across 5 ticks. The box stays upright and only the drawing turns.
- Rain World's lizards go to the nearest place they can really reach, and don't drop where they couldn't get back. ([Developer's log](https://candlesign.github.io/Rain-World-Devlog/Pages/032), search in the text) Instinct already goes to the nearest place it can get to. It does not yet ask whether it could get back from a drop.

**Trees.** Nothing better than the plan's: go round, push through leaves, or fell them at a sprint. One cost to know: every block that changes shape makes the game ask every loaded creature whether its way is touched (`ServerLevel.sendBlockUpdated`, code; those without a way say no at once). So a felled tree should change few blocks, or spread them over some ticks.

**Water is the real hole.** What the game does (all code, NeoForge 21.1.265):
- Creatures bob up once the water is 0.4 blocks deep, whatever their size, the very smallest aside (`Entity.getFluidJumpThreshold`). A five-block Leshy would float in half a block of water. Our creatures don't bob, since Instinct holds back the game's own goals, so it would walk on the bed (reckoned).
- A floating body takes no step up (`Entity.collide`), and the game's hop onto a bank lifts it 0.6 blocks and needs no water there (`LivingEntity.travel`). A body whose feet are more than about half a block under never gets it. That is ours, since it walks on the bed.
- Alex's Mobs solves the bank by pushing: 0.2 blocks forward and 0.1 up each tick while the creature touches a wall in water. Its large animals keep 0.98 of their speed a tick in water, where the game keeps 0.8.

**Today:** Instinct's straight line refuses any water, and the game's way-finding, which takes over, avoids it at a price. The plan has wading as a way of going, and its trial tree has a state that makes for dry ground. Of that only the fact `depth` is in the game: `dry_ground` is declared and not built, and no state of the Leshy gets it out of water that it is pushed into. The climb over the bank is planned nowhere.

# Choosing a leap, and landing it

| | How it chooses | Mark |
|---|---|---|
| **Goats and frogs** (the game) | Try spots at random, far ones favoured, at 65 to 80 degrees. They leap only where they cannot walk. They stand ready for 40 ticks | Code |
| **Breeze** | A spot 4 to 8 blocks behind the player's view, after 10 ticks of breathing in | Code |
| **Antlion** (Half-Life 2) | Aims where the enemy will be in 1.25 to 2.5 seconds and a little beyond. After a try that would be blocked it waits 1 to 2 seconds, and doesn't ask again until that spot has moved | [Code](https://github.com/ValveSoftware/source-sdk-2013/blob/master/src/game/server/hl2/npc_antlion.cpp) |
| **Valve's jumps in general** | Pick the height of the arc, not its angle, so gaps, ledges and drops share one sum | [Code](https://github.com/ValveSoftware/source-sdk-2013/blob/master/src/game/server/ai_moveprobe.cpp) |

None of these steers in the air. The spot is settled before the feet leave the ground, which is what makes a leap fair to dodge.

**Today** ([pull request 134](https://github.com/acemagex/Faetouched/pull/134)): the Leshy leaps only where walking leads nowhere or half as far again, checks its whole arc and its landing, and never steers in the air. That is as careful as anything found here. It also stops asking after six looks in vain, until it or its goal has moved three blocks. It lacks two things:
- **Leading:** it goes for where the player is, never for where they are heading, in a leap or a run.
- **Remembering for longer:** what it learned is lost when its task ends, and an ordinary search for a way that isn't there is made again every 20 ticks.

A leap *at* a player, as a hound would do, exists nowhere yet. It would need its spot fixed at the start of the wind-up.

# Weight, turning and feet

**The Leshy's timing already fits its size.** Animals of different sizes move alike when speed squared over gravity times leg length is equal. A formula drawn from living mammals ([paper](https://www.app.pan.pl/archive/published/app46/app46-235.pdf), read; one term restored from memory) gives a stride for each speed. With the gravity of its own leaps (0.055 blocks a tick squared) and hips 2.4 blocks up (reckoned):

| Pace | Stride, ours | Stride, predicted |
|---|---|---|
| Walk | 2.2 | 1.6 |
| Jog | 3.4 | 3.3 |
| Sprint | 5.6 | 5.4 |

The jog and sprint match, and the walk is long rather than short. So there is no case for new timing. The same sum can give first strides for a wolf or a small fae before anybody animates one.

**What other games add on top**

| What | How | Here today | Cost |
|---|---|---|---|
| **Footfalls** | Alex's Caves' Tremorsaurus stamps and shakes the view, less with distance and by the player's own setting (code) | None. Tendon knows when each foot lands, but tells nobody | A few particles per step |
| **Leaning** into turns, starts and stops | A share of the angle that balances the turn, on a spring | Slopes only | Almost nothing |
| **Head first** | The game turns a standing creature's head up to 75 degrees before the body follows (`BodyRotationControl`, code) | `face` turns yaw, body and head together. Aims are step 2 of the plan, not built | Almost nothing |
| **Trailing parts**: antlers, moss, tails | Spore moves only parts that the animation leaves alone, and never feeds back into it ([paper](https://www.cse.chalmers.se/edu/year/2011/course/TDA361/Advanced%20Computer%20Graphics/027-hecker%20copy.pdf), read) | Only what the sprint's clip holds | About 1 µs a creature (reckoned) |
| **Softer changes of clip** | Show the new clip at once and let the old one's offset die away. In Gears of War 4 this cost 60% less than its 30 µs blend ([Bollo](https://history.siggraph.org/wp-content/uploads/2022/09/2017-Talks-Bollo_High-Performance-Animation-in-Gears-of-War-4.pdf), read) | Matched copies of each gait do much of this | Small |
| **Landing** | The body sinks by how hard it fell | A landing clip, the same for every height | Almost nothing |

**Feet.** Tendon already plants them, drops the body and leans with the slope, which is more than Mowzie's Mobs or Citadel do (code). On the spot the Leshy plays its walk while it turns, so it steps. How far its feet slip there is not measured.

**Too dear:** motion matching, which picks each frame from hours of recorded movement. We have three gaits made by hand.

# What many creatures cost

| What | Cost | Mark |
|---|---|---|
| 40 hunting husks in Instinct | 1.2 ms a tick together. **18 ms in the worst tick, when all look for a way at once** | Measured here |
| The Leshy's look for a leap | 1 to 2 ms on average. The longest of a run is mostly 24 to 29 ms, once 65, and 384 on a server that was seconds behind | Measured here, in the test runs of pull request 134 |
| Places and turns for one pack | Some dozens of comparisons, every few ticks | Reckoned |
| The wolves' two rules | About 100 distances for ten hounds | Reckoned |
| A way of its own for each hound's place | As many searches as hounds: the one to avoid | Reckoned |
| One map of arrows for a pack | Pays from very roughly 4 to 8 hounds with one target. No published figure was found | Reckoned from our own trial |
| Tendon, on the player's computer | 3 to 6 µs a creature each frame in a benchmark; about 11 µs in the game with ten of them, 28 at worst | [Measured here](../../suite/tendon/docs/architecture.md) |

**The worst tick is the one to mend.** Each creature looks on its own clock, so nothing stops forty from choosing the same tick.

**One switch to measure:** Lithium's faster way-finding (`mixin.ai.pathing`) is [off by default](https://github.com/CaffeineMC/lithium/blob/mc1.21.1-0.15.4/lithium-neoforge-mixin-config.md) and off in this pack. Whether it helps, or is safe beside the pack's other mods, is unknown. This is no advice to turn it on.

# Five steps for Instinct, in order

They fit the approved order: the way first, then packs. "New" is what this page adds to the plan.

| | Step | Gain | Risk | Effort |
|---|---|---|---|---|
| **1** | **A fair warning before every attack.** A short notice whenever it first senses somebody, not after each fall or search. The antlers go down sooner before the gore. The checker refuses an attack whose warning is shorter than its file allows. *New* | The largest for the player: each blow can be answered | Low. The gore gets easier to dodge, and the sprint must begin sooner | Small. The longer antler drop may need a clip from the author |
| **2** | **One budget for looking, and looking ahead.** Creatures share so many searches a tick (step 7). *New:* they aim a little ahead of a runner, up to a limit, and remember past the end of a task what led nowhere | Removes the 18 ms tick. Hunts cut corners. Packs need it first | Low to middle. Leading too well feels unfair, hence the limit | Small to middle |
| **3** | **The head leads.** Aims (step 2 of the plan): the look note says whom it watches, and Tendon turns the head there before the body. *New:* Tendon tells when a foot lands, and leans into turns | It looks alive and heavy at once, and the gaze becomes a warning in itself | Low. Drawn only | Middle, half of it in Tendon. Sounds are the author's |
| **4** | **Into water and out again.** Wade by depth as a share of its height, make for the nearest bank, and climb out as a crossing with a plan, as a leap is. The same crossing then serves the climb (step 9). *New:* the climb out, and depth by height; the rest is planned | Closes the one place where a guardian can be stuck for good | Middle. The game helps nobody out who stands on the bed | Middle. The climb out needs a clip in time |
| **5** | **Packs with places *and turns*** (step 12). *New:* two budgets for each player, shared by the Leshy and its hounds. Those who wait circle by the wolves' two rules. One hound cuts off the way out. Warnings are staggered, not only blows, and a hound behind you gives a sound or comes into view first | Hounds that feel like hunters, not a queue or a heap | Middle. The numbers need play | Large: the plan's 4 to 5 sessions |

**For the author, when it suits**

1. **The gore's warning.** A: about 18 ticks, so somebody straight in front can sidestep it (recommended). B: about 12, so only somebody already moving can. C: as it is, 6 to 10 at most. A and B lower the head sooner than the five blocks in your design, and the blow stays where it is.
2. **How many may strike one player at once, the Leshy included.** A: two, and only one while the Leshy strikes (recommended). B: one. C: no limit.

# Not checked

- The talks on Doom and God of War themselves, and any count of their tokens. Nothing solid was found on Halo, Assassin's Creed, Monster Hunter, The Last of Us or Rain World's packs.
- The full paper behind the wolves' two rules; only its abstract and its follow-up.
- Studies of a stare, a colour or a sound as a warning.
- Wolf mods: none was read in code. Wolfpack claims to encircle and feint, but is all rights reserved.
- The statements about water come from code. No creature was put in a pond.
- Every reckoned number above.
