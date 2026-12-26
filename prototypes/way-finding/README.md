# Way-finding over block land: a throwaway trial (B-225)

For [the proposal](../../knowledge/archive/proposals/state-tree.md), section 3. No part of the pack, and never loaded by the game.

    node prototypes/way-finding/trial.js [lands of each kind, 60]

`way.js` holds a land of made-up heights, a body (the Leshy's half width, paces and turn; its climb and leap numbers are placeholders), the search, the pulling straight, and a follower that turns 4 degrees a tick and aims 4 blocks ahead. `trial.js` runs six kinds of search on five kinds of land.

# What it showed (200 lands of each kind, 2026-12-17)

- **Eight ways, then pulled straight, is as good as any-angle search (Theta*):** the same legs to within a third of one, the same time to arrive to within a fifth of a second. Walking only it took two fifths of the time or less; with leaps a sixth to four fifths, for then the arcs take most of it.
- **Pulling works on slopes** because a leg is tested by sweeping the whole body over floors at most a block apart.
- **It leaps where it can run up, and climbs where it cannot:** 224 leaps, 246 climbs and 43 times let down on 200 terraces. A leap needs six clear blocks behind it and pays for how it lands. Before that was so, it leapt every time from a standstill.
- **Leaps are dear to look for:** on steep hills 9.6 ms with them and 3.1 without, and none was used.
- **No trip of 200 on any land sticks;** `trial.js` says so if one does. The follower first circled for ever round a mark its turning circle could not meet, and stood still where a sharp corner brought its mark beside it.
- **With climbs but no leaps all 200 terraces were crossed,** once it could let itself down three blocks as well as climb them. Without that, 16 of 40.
- **No way costs most:** a gorge it cannot cross has it look at all 4,278 places on its side.

# Three rules, each against the trial without it

    node prototypes/way-finding/compare.js [lands of each kind, 40]

200 lands of each kind, 2026-12-17; other trips than above:

| | Steep hills | Wooded hills | Terraces | Gorge |
|---|---|---|---|---|
| **Leaving a corner late,** when the body can go straight to the next leg's end: scrapes a trip | 3.7 become 1.6 | 0.5, none | 9.0, 1.5 | none |
| **Sweeping by an eighth of a block** and not by a half: legs the half let cut a corner | 40 of 1,226 | 25 of 291 | 74 of 1,281 | 0 of 400 |
| **Looking for leaps only where the rest give no way, or one half as long again:** ms a search | 15.1 become 3.9 | 4.2, 3.3 | 32.5, 34.0 | 6.6, 17.8 |

On open hills none of the three changes anything. The ways found are as quick to within a fifth of a second, and half a second is lost to slower corners on steep hills.

# Judging a place before the creature is there

    node prototypes/way-finding/judge.js [lands of each kind, 40]

The same ways of going, asked from every place in a circle of 40 blocks at once. What can be reached from the middle and come back from is the creature's ground. 20 lands of each kind, 2026-12-17:

| Land | Leshy | Humanoid | Hound |
|---|---|---|---|
| Open hills, steep hills | all of it | all | all |
| Wooded hills | 94% | 94% | 94% |
| Terraces three high | all | 25%, and 27% more it cannot come back from | 27%, and 27% |
| In a gorge seven wide | 17% | 13% | 17% |

- **The judgement and the search agreed on all 100 routes tried,** as they must: they ask the same question.
- **It takes 24 to 132 ms for the Leshy,** so it has to be spread over ticks. Heights only, as everywhere here.
- **The map it makes can be kept:** a route from it took a quarter of the time of a fresh search or less.
- [BODIES.md](BODIES.md) says what a body file would hold, for four bodies, on paper.

# A guardian's area

    node prototypes/way-finding/area.js [lands of each kind, 10]

A sphere cut off by the surface, where the surface over a place is the lowest bare ground within 8 blocks. Eleven places are asked for: level ground, a mine, a cliff's face, under an arch, a cave's owner. All come out as wanted, but that ground under a roof of land 40 wide is outside, which is the rule's limit.

Then the places a player can come to without building, where the guardian cannot get at them (no ground of its own within 3.5 blocks, the player at most 2 higher), of all they can come to. 10 lands of each kind, 2026-12-17:

| Land | Leshy | Humanoid |
|---|---|---|
| Open and steep hills | none | none |
| Wooded hills | 0.1% | 0.1% |
| Terraces three high | none | 75% |
| In a gorge seven wide | 83% | 87% |

The gorge is a bad place for both, as the judgement says too.

Pits, which a player can come into and not leave without digging or building: none, but on terraces 2.0% of the places, at worst 8%.

# Beside Instinct's

    node prototypes/way-finding/lands.js --walks [lands of each kind, 8]

The same trips as the long trial of [Instinct's way-finding](../../suite/instinct/docs/way-finding.md), which is built after this one. The first table above averages only the trips that every kind of search makes, on terraces the 14 easiest of 200, so it can't be set beside a table over all of them. Without `--walks` it prints what Instinct's tests compare themselves with.

# What it does not show

- **The cost in the game.** A floor here is one number in an array. In the game it is several blocks' shapes.
- **Caves, bridges, trees to walk under:** there is one height to a column and no ceiling.
- **The game's own walking.** "Eight ways, walking" uses the game's directions with this follower. It is not the game's path finder, and no time here is the game's.
- **A finished follower.** It scrapes corners: once a trip on steep hills, six times on terraces.
- The times are from one run on a computer doing other work.
