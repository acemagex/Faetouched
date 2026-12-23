# Real land: the author's test of the Leshy's leap

27 goals the author gave with `/leshy jump` on 2026-12-17 (15:01 to 15:13, Minecraft world "New World (78)"), and the land round them, for a way-finder to be tried on. His verdict on that test: the animations are good; what decides whether it jumps "is a little jank".

- `land.txt`: 121 x 106 columns, y 45 to 100, as runs of six kinds of block. `land.js` reads it and answers the four questions `leshyLeap` asks of a world; its head explains the letters.
- `cases.json`: each goal, how soon he gave the next command, and what the script he ran says of it.
- `make.js` made both, `read-region.js` reads region files. They were run once, on copies of his log and of two region files, saved as he left the world; the copies are not kept.

## What is known and what is not

- **Known:** the goals, their order and times, the land as it was when he left.
- **Known of one outcome only:** the last Leshy was saved at -545.1 67 555.2 with "there", for the last goal (-546 67 558).
- **Not in the log:** where the Leshy stood at each command, and what became of it. He did not ask `/leshy info`. `from` is a guess: the goal before, if it could stand there.
- **The guess is weak.** For the last goal the script refuses every leap from that place, and the Leshy got there. It was somewhere else, or tried again from another spot on its way, as it does every five ticks. So take `from` as a start to try, not as what happened.
- Leaves are taken as solid, thin posts (bamboo, branches) as stopping a box. Neither was checked in the game for these mods' blocks.

## What it did badly, as far as this tells

1. **It knows one line.** It walks straight at the goal and leaps; nothing goes round. In 18 of the 23 cases with a start the straight way is cut, in 10 of them within four blocks: 13 times by a drop of two blocks or more (or water lower down), 5 times by solid ground. *A way-finder must go round, and choose the leap as one way among others.*
2. **The goal is a block he looked at, not a place to stand.** In 8 of 27 the creature does not fit there. It tries, and gives up with a reason about landings. *Take the nearest place it can stand, and say so.*
3. **Level ground is rare.** A leap wants 1.2 to 5.3 blocks of level run-up, and a landing three blocks wide and level with 2.8 more behind it. "No level run-up" and "hurt, too narrow, or no room" are 15 of the 23 refusals that looked at any land. *Look for take-offs and landings near by, and walk to them, not only along the one line.*
4. **It leaps on open ground.** Where nothing is in the way it leaps once all the same, onto the spot: a rule made to show the move (15:01:38, 15:12:56). *A leap must cost more than a run.*
5. **It asks too near.** It looks for a leap only from where it is, every five ticks, so the one good take-off two blocks to the side is never seen.

The figures above are counted by `count.js`; what cuts the way is read off the land at the place the line stops.

## How the Leshy does there by itself

Measured on a server on 2026-12-23: this land is built in the test world, and in each of the 23 cases with a start a Leshy is called to the goal from there. "There" is within 5 blocks on the level and 2 in height; it has 900 ticks. It is a measurement and not a test: nothing in it can fail, and its script is not kept.

- **21 of 23 get there.** Three of them (8, 9, 11) start within reach, so of the real trips it is 18 of 20.
- **It leaps in 6** (13, 17, 18, 19, 25, 27), each time once and from standing, and none is hurt. In the other 12 it walks round, or straight there.
- **Case 5 stops 6.0 blocks off.** The creature does not fit at that goal.
- **Case 10 goes 4 blocks and no further.** The goal is 63 blocks away: further than the Leshy's area (48) and than it follows prey (45), so no hunt asks it. The cause is not traced.
- 250 looks for a leap take 378 ms together, the longest 24 ms.
