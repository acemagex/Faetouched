---
title: "A speed limit for flight on wings"
summary: "How fast one flies today and how fast land is made, a slower pace with a limit in each direction, the wings' other limits, and what the author decides."
kind: reference
status: active
updated: 2026-12-30
---

# A Speed Limit for Flight on Wings

**What the author wants** ([issue 50](https://github.com/acemagex/Faetouched/issues/50), 2026-12-18): "a better speed limit on diving and climbing speed", in Faetouched Fixes. Flight should be slow enough to balance against travel on the ground, and to keep the making of new land in check.

**The proposal in short:** the whole flight goes at 0.4 of today's pace, so that wings holding their height are as fast as an average horse. On top of that lies a limit of 20 blocks a second ahead, 30 down and 8 up, for dives and falls. Both are built, with every number in a settings file ([how it works](../../../fixes/docs/flight-speed.md)); the numbers wait for the author's answers below.

## How Fast One Flies Today

All speeds are blocks a second. [speeds.js](speeds.js) works them out from the game's own formulas and the push of each mod, tick by tick; its 67.8 for the fastest elytra dive is the known figure.

| | Holding their height | Looking straight ahead | Fastest ahead | Fastest down | Fastest up |
|---|---|---|---|---|---|
| Icarus' wings, forward held | 24.7 | 40.0, sinking 2.7 | 55.3 | 67.6 | 15.6 |
| Elytra, nothing pushing | never | 30.2, sinking 3.0 | 67.8 | 78.4 | never |
| Hang glider | never | 8.5, sinking 1.9 | 10.6 sneaking | | never |
| Reinforced hang glider | never | 11.9, sinking 1.9 | 17.2 sneaking | | never |
| Jetpack | 3 to 4 | 5.7 | | | 7; the diesel one 11 |

Rockets push nobody in this pack (Aileron's setting). Diving and pulling up in turns, wings make 37.6 on average without losing height.

**On the ground:** walking 4.3, sprinting 5.6, sprinting and jumping about 7, a horse 5 to 14 with 9.5 the average, a boat 8, a Create train 28 (40 with fuel). Today's wings outrun every horse and boat, keep up with a train without any fuel, and reach places that none of them can.

## How Fast New Land Is Made

At the pack's view of 16 chunks, one who flies straight on needs about 2.3 new chunks for each block a second.

| Speed ahead | Needs, chunks a second | Made here, chunks a second |
|---|---|---|
| 21.6 (sprinting in creative) | about 50 | 45 to 48, later 74 to 77 |
| 33 (an elytra with rockets) | about 76 | 36 to 41 |
| 45 | about 104 | 48 to 53 |

So land keeps up to a little over 20. At 33 and 45 only 96 to 112 blocks ahead were there, of 256. New land costs 200 to 300 late frames a minute on a busy PC against 6 to 55 over land that is already made, and Distant Horizons stops building its far land above 20. Hence the most ahead: **20**.

## The Proposal: a Pace, and a Limit for the Rest

**One limit alone would feel wrong.** With 14 ahead and nothing else, every look between level and steep ends at the same 14: there is nothing left to gain by diving or to lose by climbing, and an elytra that is held back sinks 2.8 instead of gliding. So first the whole flight is made slower. Gravity and every push are cut by the same share, and a flight cut so keeps its angles and its swing. Dwindle's tiny players already fly by this rule.

| Pace | Holding their height | Straight ahead | Fastest ahead | Down | Up | Elytra ahead |
|---|---|---|---|---|---|---|
| 0.3 | 7.5, a boat | 12.0 | 16.6 | 20 | 4.7 | 9.1 |
| **0.4** | **10.1, an average horse** | **16.0** | **19.9** | **27** | **6.2** | **12.1** |
| 0.5 | 12.6, a good horse | 19.9 | 20 | 30 | 7.8 | 15.1 |
| 1, limit of 14 alone | 14.0 | 14.0 | 14.0 | 28 | 7 | 13.9 |

**Then a limit in each direction** for whatever goes beyond: 20 ahead, 30 down, 8 up. At a pace of 0.4 one meets it only in a long dive, a fall or a dash. It lies on an ellipse, so a slanting dive is no faster ahead than level flight.

**Air, not a wall.** From three quarters of the limit on one gains less and less. What is too much goes by a twentieth in a tick, so speed from a dive still carries: out of a steep one, 22 blocks a second become 15 in two seconds. Wings opened in a fall at 78 are down to 22 in a second and a half. From a standstill it is 5 after one second and 9 after two. Real flights in a hidden game came to within 0.04 blocks a second of all these figures that were tried.

**On a server** the player's own game flies, as in Minecraft itself. It gets the server's figures as it joins, and the server weighs every step: who outflies the limit for more than five seconds' worth is set back, and late steps after a hung connection are forgiven.

**Who it holds:** everybody on open wings, elytra included, in every game mode. Not creative flight, which is for building, and not the hang glider or the jetpack: the one makes 17 ahead at the most and always sinks, the other 6 and burns fuel. **A tiny player** flies a quarter as fast again, exactly the same flight. Do a Barrel Roll and Aileron change a flight before our place in the tick, so they are held too; Unium's flight part is for creative and spectator flight only.

## The Other Limits

Icarus' own, all off until now (its code read in `4.8.1`):

| Limit | What it really does | Proposal |
|---|---|---|
| Stamina | Goes while forward is held, comes back on the ground. Empty, one can only glide, or drops if that is set | **On:** a minute of pushing, a quarter of a minute's rest, and tired wings glide |
| Hunger | Flying costs food; only counts while stamina is off | **Off:** two limits for one thing |
| Height | Wears the wings out above it. Ours never wear out, so it does nothing | **Off** |
| Armour | Weakens the push only: at 20 armour points to a half, at 30 to a third | **Off** at first. At 20 armour points wings would hold their height at 6 instead of 10 and climb no steep slope; at 30 they would only glide. Haft and Helm may want a say in it |

A minute of pushing is about 600 blocks at one's own height. From 100 blocks up, tired wings still glide a thousand. So wings cross a valley or a bay, and a horse or a boat stays the better way for a day's journey. In `icarus.jsonc`: `use_stamina_for_flight` true, `stamina_amount` 0.33, `stamina_regen` 1.33, `drop_out_of_sky_when_tired` false.

## What the Author Decides

Each stands alone; the pick comes first.

1. **How fast should wings fly?** (a) As fast as an average horse at one's own height, 10 blocks a second, and 16 gliding ahead: pace 0.4. (b) A good horse, 12.6 and 20: pace 0.5. (c) A boat, 7.5 and 12: pace 0.3.
2. **How should slower flight feel?** (a) The whole flight slower, as if the air were thicker: dives still speed one up, climbs still cost. (b) As quick as today, up to one hard figure of 14 whichever way one looks.
3. **Does the plain elytra fly in the same air?** (a) Yes, 12 ahead instead of 30: else it is twice as fast as the best wings. (b) No, it stays as in the game, and outruns the making of land.
4. **Do wings tire?** (a) Yes, after a minute of pushing; then they only glide until their wearer has stood on the ground for a quarter of a minute. (b) No. (c) After 20 seconds, as Icarus itself ships.
5. **Does heavy armour slow the wings?** (a) No, not for now. (b) Yes, from more than 10 armour points on: in full diamond one flies at 6 instead of 10, and hardly climbs.

## Sources

- [speeds.js](speeds.js): `node speeds.js`, with other settings `node speeds.js pace=0.5 level=16`, the choices in one table `--choices`.
- Land: [Java memory measured](../2026-12-25-java-memory-measured.md) (21.6), [Distant Horizons](../2026-12-25-distant-horizons.md) (33 and 45), [the performance profile](../2026-12-23-performance-profile.md) (late frames). No new timed runs were made.
- Icarus 4.8.1, Aileron 1.1.4, Hang Glider 21.1.0, Oil Canister 1.0.0 and the game 1.21.1, read in their code; settings from `minecraft/config/`. Horses, boats and walking: the game's own numbers.
