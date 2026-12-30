---
title: "A speed limit for flight on wings"
summary: "How fast one flies without a limit and how fast land is made, a slower pace with a limit in each direction, the wings' other limits, and what the author decided."
kind: reference
status: active
updated: 2026-12-30
---

# A Speed Limit for Flight on Wings

**What the author wants** ([issue 50](https://github.com/acemagex/Faetouched/issues/50), 2026-12-18): "a better speed limit on diving and climbing speed", in Faetouched Fixes. Flight should be slow enough to balance against travel on the ground, and to keep the making of new land in check.

**In short:** the whole flight goes at half of the game's own pace, so that wings holding their height are as fast as a good horse, 12.6 blocks a second. On top of that lies a limit of 20 ahead, 30 down and 8 up. Every number stands in a settings file, and operators change the main ones while playing with `/faetouched_flight` ([how it works](../../../fixes/docs/flight-speed.md)). It follows [the author's answers](#what-the-author-decided).

## How Fast One Flies Without It

All speeds are blocks a second. [speeds.js](speeds.js) works them out from the game's own formulas and the push of each mod, tick by tick; its 67.8 for the fastest elytra dive is the known figure.

| | Holding their height | Looking straight ahead | Fastest ahead | Fastest down | Fastest up |
|---|---|---|---|---|---|
| Icarus' wings, forward held | 24.7 | 40.0, sinking 2.7 | 55.3 | 67.6 | 15.6 |
| Elytra, nothing pushing | never | 30.2, sinking 3.0 | 67.8 | 78.4 | never |
| Hang glider | never | 8.5, sinking 1.9 | 10.6 sneaking | | never |
| Reinforced hang glider | never | 11.9, sinking 1.9 | 17.2 sneaking | | never |
| Jetpack | 3 to 4 | 5.7 | | | 7; the diesel one 11 |

Rockets push nobody in this pack (Aileron's setting). Diving and pulling up in turns, wings make 37.6 on average without losing height.

**On the ground:** walking 4.3, sprinting 5.6, sprinting and jumping about 7, a horse 5 to 14 with 9.5 the average, a boat 8, a Create train 28 (40 with fuel). Without a limit wings outrun every horse and boat, keep up with a train without any fuel, and reach places that none of them can.

## How Fast New Land Is Made

At the pack's view of 16 chunks, one who flies straight on needs about 2.3 new chunks for each block a second.

| Speed ahead | Needs, chunks a second | Made here, chunks a second |
|---|---|---|
| 21.6 (sprinting in creative) | about 50 | 45 to 48, later 74 to 77 |
| 33 (an elytra with rockets) | about 76 | 36 to 41 |
| 45 | about 104 | 48 to 53 |

So land keeps up to a little over 20. At 33 and 45 only 96 to 112 blocks ahead were there, of 256. New land costs 200 to 300 late frames a minute on a busy PC against 6 to 55 over land that is already made, and Distant Horizons stops building its far land above 20. Hence the most ahead: **20**.

**At the author's speed, plain gliding already reaches that limit.** Wings looking straight ahead come to 19.9, and no dive is faster ahead; without the limit the fastest would be 27.6. At 20 one needs about 46 new chunks a second. 45 to 48 were made at first, and 74 to 77 since Fixes 1.27.0, so land keeps up, but on a slower PC there is nothing to spare. Distant Horizons' own stop lies at 20 too: gliding ends right beside it, and a dive is over it. How it takes that was not tried. **Who raises the speed further** flies faster at their own height but glides no faster, unless they raise `level` as well, and then land falls behind.

## A Pace, and a Limit for the Rest

**One limit alone would feel wrong.** With 14 ahead and nothing else, every look between level and steep ends at the same 14: there is nothing left to gain by diving or to lose by climbing, and an elytra that is held back sinks 2.8 instead of gliding. So first the whole flight is made slower. Gravity and every push are cut by the same share, and a flight cut so keeps its angles and its swing. Dwindle's tiny players already fly by this rule.

| Pace | Holding their height | Straight ahead | Fastest ahead | Down | Up | Elytra ahead |
|---|---|---|---|---|---|---|
| 0.3 | 7.5, a boat | 12.0 | 16.6 | 20 | 4.7 | 9.1 |
| 0.4 | 10.1, an average horse | 16.0 | 19.9 | 27 | 6.2 | 12.1 |
| **0.5** | **12.6, a good horse** | **19.9** | **20** | **30** | **7.8** | **15.1** |
| 1, limit of 14 alone | 14.0 | 14.0 | 14.0 | 28 | 7 | 13.9 |

**Then a limit in each direction** for whatever goes beyond: 20 ahead, 30 down, 8 up. It lies on an ellipse, so a slanting dive is no faster ahead than level flight.

**Air, not a wall.** From three quarters of the limit on one gains less and less. What is too much goes by a twentieth in a tick, so speed from a dive still carries: out of a steep one, 23 blocks a second become 17 in two seconds. Wings opened in a fall at 78 are down to 23 in a second and a half. From a standstill it is 7 after one second and 11 after two. Real flights in a hidden game, at a pace of 0.4 and at the whole pace under the limit, came to within 0.04 blocks a second of what was worked out. None was flown at 0.5, which follows the same formulas.

**On a server** the player's own game flies, as in Minecraft itself. It gets the server's figures as it joins and whenever they change, and the server weighs every step: who outflies the limit for more than five seconds' worth is set back, and late steps after a hung connection are forgiven.

**Who it holds:** everybody on open wings, elytra included, in every game mode. Not creative flight, which is for building, and not the hang glider or the jetpack: the one makes 17 ahead at the most and always sinks, the other 6 and burns fuel. **A tiny player** flies a quarter as fast again, exactly the same flight. Do a Barrel Roll and Aileron change a flight before our place in the tick, so they are held too; Unium's flight part is for creative and spectator flight only.

## The Other Limits

Icarus' own, all off (its code read in `4.8.1`), and off they stay until the author brings it up again:

| Limit | What it really does | Why it is off |
|---|---|---|
| Stamina | Goes while forward is held, comes back on the ground. Empty, one can only glide, or drops if that is set | Wings never tire (the author) |
| Hunger | Flying costs food; only counts while stamina is off | The same |
| Height | Wears the wings out above it. Ours never wear out | It would do nothing |
| Armour | Weakens the push only: at 20 armour points to a half, at 30 to a third. At 20 points wings would hold their height at 7.5 instead of 12.6 and climb no steep slope; at 30 they would only glide | Not for now (the author) |

Should tiring ever be wanted: a minute of pushing, about 750 blocks at one's own height, for a quarter of a minute's rest is `use_stamina_for_flight` true, `stamina_amount` 0.33, `stamina_regen` 1.33 and `drop_out_of_sky_when_tired` false in `icarus.jsonc`. Tired wings then glide on, about a thousand blocks from 100 up.

## What the Author Decided

On 2026-12-30:

1. **How fast wings fly:** as fast as a good horse, 12.6 at one's own height and 20 gliding ahead, "fine for current default", and to be tuned with a command. An average horse (10) had been proposed; a boat (7.5) was the third choice.
2. **How slower flight feels:** the whole flight slower, as if the air were thicker: dives still speed one up, climbs still cost. Not as quick as today up to one hard figure.
3. **The plain elytra** flies in the same air. It keeps its ratio to the wings, 1.2 times: the 12 proposed beside 10 are **15.1** beside 12.6. It has no number of its own.
4. **Wings never tire.**
5. **Heavy armour** doesn't slow them, not for now.

## Sources

- [speeds.js](speeds.js): `node speeds.js`, with other settings `node speeds.js pace=0.5 level=16`, the choices in one table `--choices`.
- Land: [Java memory measured](../2026-12-25-java-memory-measured.md) (21.6), [Distant Horizons](../2026-12-25-distant-horizons.md) (33 and 45), [the performance profile](../2026-12-23-performance-profile.md) (late frames). No new timed runs were made.
- Icarus 4.8.1, Aileron 1.1.4, Hang Glider 21.1.0, Oil Canister 1.0.0 and the game 1.21.1, read in their code; settings from `minecraft/config/`. Horses, boats and walking: the game's own numbers.
