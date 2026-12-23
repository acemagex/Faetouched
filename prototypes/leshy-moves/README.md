# The Leshy's jump, gore, and grab and throw: the sketch (B-224)

The author's design, word for word, is in `knowledge/archive/pilot-v1-world/leshy.md`, "Its jump and its fight". This says how it is built: the states, the clips, what the server plans and what the client is told. Every number is a placeholder and will stand in one table at the top of the server script. A tick is a twentieth of a second; speeds are blocks a tick. The three moves are built one at a time, in this order.

> **Section 2, the jump, is built** (2026-12-17); where this page and the code differ, the code and `knowledge/world/creatures/leshy-design.md` hold. **Of sections 3 and 4 the clips are made, and commands that show them (`/leshy gore`, `grab`, `miss`); what they say of hits, the hold, the stun and the wall is still a sketch, and waits for Instinct** (the plan session's word, 2026-12-17). Their real ticks and reach are in states.md. Every state, with its conditions and ways out: [states.md](states.md). Which state is active is decided by the state tree (B-225); nothing here is wired to it yet. How it finds its way is B-226's: the leap is one way of crossing among several, a plain function.

## 1. One plan, played on both sides

A move is a **plan**: a short list of numbers made on the server the moment the move begins, sent to the client once, and then played by the same function in the startup script on both sides. `leshyPlace(plan, t)` gives the creature's place at tick `t` of the plan.

- **Why not just move it.** The client closes a third of the gap to the server's place each tick. At a steady pace that is only a constant lag. In a brake from 0.35 to 0 in five ticks, or at a landing, the planted feet would skate and the touchdown would be soft. So during a plan the client's `tick` callback, which runs after the game's own, sets the creature to `leshyPlace(plan, t)` itself. `xo` was set at the start of that tick, so it is still drawn smoothly between ticks.
- **In step.** The client's `t` starts behind the server's, by the lag it already has. A move begun at a sprint opens with 10 ticks at the sprint's own speed (the lead); in them the client reads `t` off its own seen place along the plan's line, so nothing jumps. From standing it starts as far behind as a running creature is seen to be. At the end it lets go at the same lag, and the game's smoothing takes over.
- **On the server** a goal sets the creature's velocity each tick, before it moves: the displacement in a tick is exactly the velocity it begins with, and gravity comes after. So nothing about it needs saving. Collisions still count. If it is more than 0.3 blocks off the plan (a block placed in its way, a push), the plan is broken off: the client is told, and it falls as any creature does.
- **Told how:** EntityJS synced data, one string per creature, `<serial> <move> <numbers>`. It goes to every player who sees it, and to one who starts to see it midway. An empty string ends it.

## 2. The jump (slice 1)

**Clips**, made and through both gates; `node tools/mob-export.js leshy` writes them, with each one's way over the ground by tick:

| Clip | Ticks | What |
|---|---|---|
| `jump` | 30, off the ground at 18 | From the sprint: both hind feet strike ahead and brake, it rears to full height with its claws wide, hangs there, coils, drives off its toes into a stretched flight pose, and holds that |
| `jump_stand` | 34, off at 22 | The same from standing, with a dip first |
| `land` | 16.7, down at 6.7 | Hands first, chest dropping deep, hind legs through under it, ending on the first frame of a sprint stride |
| `land_feet` | 32, down at 6.7 | Knees drawn up over the edge, feet first, a deep crouch, up through the legs to standing |

**States.** sprint -> lead (10) -> `jump` -> flight, held for as long as the arc needs -> `land` -> sprint, or `land_feet` -> standing -> judge again -> `jump_stand`, or sprint, jog or walk. A landing 1.5 blocks or more above the take-off is feet first; level or lower is hands first.

**The lead** lets the client bring the stride round to the wind-up, by way of another copy of the sprint whose legs are drawn up, for each sixteenth of the stride; worked out by `mob-paces.js` as the changes of pace are. The blend into a landing is 3 ticks, so the air must last 10 ticks or more.

**The arc** is chosen first. Gravity 0.055 (the game's is 0.08), ahead at 0.30 to 0.62, in the air 12 to 34 ticks. For each candidate: the flattest arc that clears everything, rising at least 1 block over a higher landing.

**Where and when.** It thinks of leaping only in a sprint, or standing after a ledge. Every 10 ticks, when the straight way ahead is cut within 16 blocks (wall, gap, drop, water) or turns steep:

1. Landings 4 to 14 blocks off, in five directions within 24 degrees of its goal, from 6 blocks up to 12 down.
2. A landing needs: floor under its whole box and half a block round it; room for the box; no water, lava, fire, cactus, magma or powder snow under or in it, nor within 1 block; 5 clear blocks beyond it for hands first (2 for feet first); and a way out: from it, a walkable line of 6 blocks in some direction that does not lead back, or the goal itself.
3. The best eight by progress to the goal are swept: its box, 0.1 larger, at every tick of the arc, and the wind-up's 1.2 blocks of ground.
4. It leaps if the path finder finds no way round, or if the leap saves a second against that way at a jog, wind-up included.

**No dithering:** a leap must end 3 blocks nearer its goal, never within 4 blocks of its last three take-offs; 30 ticks between leaps, but for the one after a ledge; after three leaps without getting 6 blocks nearer, none for 10 seconds.

**Commands:** `/leshy jump` sends the nearest one, sprinting, at the spot you look at, and says why if it will not. `/leshy info` adds the plan, and the last reason it did not leap.

**Tendon** (0.3.1) keeps its fit for 0.3 s after a creature leaves the ground, then fades: in a leap that would stretch the hind legs back to the ground for half of a short flight. So its file for the Leshy switches it off during both leaping clips, from the wind-up on, where the ground is level; it fits again from the landing on, over a quarter of a second. In the clips standing feet and palms slide at most a third of a pixel, and the lowest box is a thumb 1.5 px under the floor for a moment of the landing, so on flat ground it has next to nothing to correct. On rough ground at the landing, the first quarter second is the clip's own. No change is asked for.

## 3. The gore (slice 2)

- **When:** a fight is on, it sprints straight at its player and is within 5 blocks, which is 14 ticks at its speed.
- **Clip** `gore`, about 24 ticks: the head goes down and under in 5, the hook up and through at 10 to 13, then back into the stride. It never stops, and it ends on the sprint's first frame.
- **Hit:** not by its box. A box of its own before the skull, 2.2 wide, 1.6 high, from 1.5 to 3.6 blocks ahead, swept through ticks 9 to 13, once for each gore. Damage 8; thrown 1.1 ahead and 0.45 up; stunned for 30 ticks; a shield takes the damage and the stun, not the push.
- **After it** it brakes, turns, and goes on to the grab if the player is within 4 blocks.
- **The stun:** see the question below.

## 4. The grab and throw (slice 3)

- **Clips:** `grab` (reach at 8, closed at 10, lifted at 20; a miss runs on to its end), `carry` (the walk's legs with the right arm held high, eight copies like the walk's) and `throw` (wind-up 10, let go at 13, 24 in all).
- **The hand's place** is measured from the clips by the exporter, for every tick, as the paces are, so the server knows it.
- **The player does not ride the Leshy.** EntityJS hands a ridden creature's movement to its rider's own computer, whatever its settings say. They ride a seat: an empty `minecraft:item_display`, moved to the hand each tick.
- **Held:** they can look round, hit it and use things. Getting off is refused, until 15 damage done to it from the hand makes it drop them.
- **Always let go** when it dies, is removed or unloads; when the player dies, logs out (before they are saved, or the seat is saved with them), changes dimension, or turns creative; when it has carried them 8 seconds; when the seat and the hand come 3 blocks apart. A seat found without a Leshy is removed.
- **The wall:** the nearest within 24 blocks that stands 3 or more high over the ground at its foot and can be reached to within 10 blocks with a clear line; trunks count. None: it throws them as far as it can over open ground, along the way it faces.
- **The throw** is aimed with the player's own flight (0.91 a tick along, 0.08 down and then 0.98), flat and fast. It is followed on the server; stopped by a wall within 40 ticks, they take 6, and 1 more for each tenth of a block a tick over 0.5 they had. A landing takes ordinary fall damage, from where they were let go.

## 5. Who it fights

Any player it senses, in the author's words: within 30 blocks on their feet, 10 crouching, 5 crouching and behind it. Switched on with the gore, since until then it has nothing to attack with. The rest are placeholders of the plan session's: "behind" is the half circle at its back, by its body; walls do not hide a player, but it sets out only after one it can find a way to; crouching does not shake it off; it gives up past 45 blocks, or after 5 seconds without a way. Creative and spectator players are never sensed. `/leshy calm` and `/leshy fight` are for tests.

**Its pace in a hunt** is its own rule: called by a command it jogs from 16 blocks and walks from 8; hunting, it keeps its sprint to the gore.

## 6. Its box

Built: it follows the pose, set by the startup script after each tick (`leshyBox`). Still to come with the gore: two parts that can be hit, head and shoulders, for what reaches out of the box on all fours.

## 7. Tests

- **Without the game:** the real startup script on a copy of GeckoLib's clock and of the client's smoothing: feet slide, the seen place never jumps, the clips come at their ticks, at 13 to 144 frames a second and at 0 to 5 ticks of latency.
- **`M2` in the test world, beside `M1`:** a gap, a ledge up, a terrace down, a wall it can go round, a lava moat, a pit with no way out, a spot with nowhere to go (no more than three leaps), a block put in its way in mid-air, a Leshy removed in mid-air. Each row with a fault that makes it fail.

## 8. For the author, or the plan session

1. **The stun.** Cantrip has no finished stun and nothing a script can call; its root stops walking and jumping but not hitting. **A (pick):** its own session adds a shipped `stun` and one script call. **B:** a small stun in the Leshy's script: no moving, jumping, hitting or using for 1.5 seconds, then 5 seconds free of it. A would keep one kind of stun in the pack. Needed before slice 2's behaviour, not for the jump.
