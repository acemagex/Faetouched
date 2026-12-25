# What each mod costs in a frame and in a tick (measured, 2026-12-25)

What the mods take while nothing is wrong. The [performance profile](2026-12-23-performance-profile.md) is about the pictures that come late; the [audit of 2026-12-24](2026-12-24-tick-and-frame-audit.md) read the mods' code, and two of its proposals waited for this table.

## In short

1. **No mod's steady work makes the pack choppy.** In five of seven places the drawing thread works 0.7 to 1.6 ms a picture, among many creatures 1.9 ms, and a 60 Hz screen allows 16.7 ms. The server thread works 4 to 12 ms a tick, of 50 ms allowed.
2. **One mod is worth mending: juxtui, inside Smooth Loading Screen.** With the inventory open it takes 2.0 of 5.4 ms, more than the game itself. In the gas hall, on open land and over new land no other mod takes more either. Three quarters and more of that is one question whose answer it never remembers.
3. **AStages' large row is not AStages' work.** It takes the place of Minecraft's own reading of blocks. Without its hooks the same time stands under Minecraft, and no tick got shorter.
4. **The other mends the audit proposed for frames and ticks don't pay.** Its two faults are still worth mending.
5. **This table can't show the dearest thing a mod does:** ask for memory. Java stops the game to clear it, and those stops are most of the late pictures.

## How it was measured

Snag's own table (`/snag costs`, [how it counts](../../suite/snag/docs/how-it-judges.md#what-each-mod-costs)), 25 to 60 seconds in each of seven places, in two flights (`costs1` on 2026-12-24 at 08:19, `costs2` at 23:48). Hidden window of 1920x1080, creative flight, no frame limit, view distance 8, no shaders, a quiet computer, spark's profiler on as it then was. Each figure is the middle of the two flights. Whole ticks differ by 4 to 9% between them, whole pictures by 7 to 30%, so small differences between rows mean nothing. `costs.js costs1 costs2` prints every mod with both values and the place in its code.

**Milliseconds of work on the drawing thread for each picture**

| | Forest | Inventory with EMI | Create base | Many creatures | Gases | Open land | New land |
|---|---|---|---|---|---|---|---|
| **All** | **1.54** | **5.37** | **1.63** | **1.89** | **0.70** | **0.71** | **1.17** |
| juxtui | 0.19 | 2.04 | 0.14 | 0.14 | 0.15 | 0.15 | 0.21 |
| Minecraft itself | 0.43 | 0.95 | 0.25 | 0.39 | 0.14 | 0.14 | 0.26 |
| Sodium | 0.19 | 0.41 | 0.23 | 0.23 | 0.05 | 0.06 | 0.12 |
| Iris (shaders off) | 0.09 | 0.29 | 0.13 | 0.19 | 0.05 | 0.05 | 0.08 |
| ImmediatelyFast | 0.13 | 0.17 | 0.09 | 0.17 | 0.07 | 0.07 | 0.10 |
| KubeJS | 0.09 | 0.13 | 0.08 | 0.08 | 0.07 | 0.07 | 0.09 |
| JourneyMap | 0.07 | 0.24 | 0.05 | 0.10 | 0.04 | 0.04 | 0.07 |
| Immersive Portals | 0.07 | 0.12 | 0.06 | 0.05 | 0.04 | 0.04 | 0.06 |
| FancyMenu | 0.02 | 0.12 | 0.07 | 0.11 | 0.01 | 0.01 | 0.01 |
| Flywheel | 0.01 | 0.02 | 0.16 | 0.02 | 0.01 | 0.01 | 0.03 |
| EMI | - | 0.21 | - | - | - | - | - |

**Milliseconds of work on the server thread for each tick**

| | Forest | Inventory with EMI | Create base | Many creatures | Gases | Open land | New land |
|---|---|---|---|---|---|---|---|
| **All** | **9.71** | **10.68** | **11.12** | **7.69** | **5.22** | **4.29** | **11.62** |
| Minecraft itself | 2.44 | 2.33 | 3.38 | 2.54 | 1.77 | 1.71 | 4.55 |
| AStages (see below) | 1.35 | 1.43 | 1.32 | 1.23 | 0.65 | 0.59 | 0.60 |
| Unium | 0.55 | 0.66 | 0.68 | 0.64 | 0.78 | 0.46 | 1.01 |
| Lithium | 0.41 | 0.40 | 1.13 | 0.40 | 0.04 | 0.12 | 0.82 |
| Just Enough Structures | 0.66 | 1.52 | 0.13 | 0.16 | 0.24 | 0.12 | 0.24 |
| Immersive Portals | 0.49 | 0.37 | 0.83 | 0.25 | 0.07 | 0.10 | 0.26 |
| Our KubeJS scripts | 0.33 | 0.19 | 0.32 | 0.26 | 0.42 | 0.22 | 0.30 |
| C2ME | 0.23 | 0.18 | 0.12 | 0.10 | 0.10 | 0.09 | 0.78 |
| Alex's Caves | 0.18 | 0.19 | 0.31 | 0.13 | 0.01 | 0.01 | 0.36 |
| Create | 0.12 | 0.09 | 0.59 | 0.11 | 0.01 | 0.03 | 0.09 |

- **Unium and Lithium replace work of the game's own.** Their rows are what is left of it, not what they add.
- **Just Enough Structures comes and goes:** 0 to 1.6 ms, while it reads what the structures' chests may hold.
- **Our scripts take a quarter to half a millisecond,** the most in the gas hall.

**Threads beside the game:** KubeJS's web server keeps 0.97 to 0.99 of one of the 16 processors busy in every place. Over new land C2ME's workers use 3.1, JourneyMap 0.5 and Streams Reflowing's sampler 0.2.

## AStages

92 to 100% of the looks at AStages found it in `LevelChunkSection.getBlockState`, the call by which nearly everything in the game reads a block. AStages wraps that call, for blocks that a stage locks. So the whole reading is booked to it, the game's own part included.

Two more flights had AStages without its two hooks on blocks (a copy of its jar, in the test folder only). Milliseconds a tick, the middle of two flights each:

| | Forest | Create base | Many creatures | Open land | New land |
|---|---|---|---|---|---|
| Minecraft and AStages together, with the hooks | 3.79 | 4.70 | 3.77 | 2.30 | 5.15 |
| The same without them | 4.20 | 4.91 | 4.07 | 2.27 | 5.55 |

Nothing was won. Whole ticks were 6 to 21% longer in the flights without the hooks, and one of the two started on a busier computer. So a gain of some tenths of a millisecond could hide here, which is a hundredth of the 50 ms a tick may take. **Leave AStages as it is.**

**The same holds for any mod that hooks one of the game's busiest calls:** its row shows the call, not what the hook adds. Only a flight without the hook tells them apart.

## What this means for the audit's proposals

| Audit | Verdict |
|---|---|
| Row 2, juxtui (Smooth Loading Screen) | **Mend.** It also asks for 170 to 290 MB of memory a second. The mend is `juxtui_full_ui_check` in Faetouched Fixes 1.27.0 ([what it gains](../../fixes/docs/less-memory.md)). |
| Row 3, FancyMenu | Not worth it: 0.01 to 0.12 ms a picture. |
| Row 8, Fairy Lights | Not worth it: 0.01 ms at most in these places. |
| Rows 5, 6, 9 and 15: Alex's Caves, Zombie Awareness, BCLib, Citadel | Not worth it for smoothness: 0.36, 0.24, 0.00 and 0.13 ms a tick at most. A large farm or a big factory could change that. |
| Rows 10, 11 and 12, the batch for new land | Open: that work runs mostly on C2ME's workers, which this table doesn't split by mod. |
| The two faults (Oil Canister, AttributeSetter) | Worth mending as faults, not for speed. |

## Proposals

| # | Do this | Gain | Risk | Effort |
|---|---|---|---|---|
| 1 | juxtui's mend, with Faetouched Fixes 1.27.0 | Up to 1.6 ms a picture with the inventory open, 0.1 to 0.2 elsewhere, and less memory asked for | Low: one answer is remembered that can't change while the game runs | Built and flown: the memory it asks for while standing still falls from 350 to 44 MB a second |
| 2 | Switch KubeJS's web server off (`enabled` in its settings, by the author: that file holds a login) | One processor free, and 43 to 55 MB of memory a second not asked for | Tools that read the running game over that server stop working; which the author uses isn't known here | A minute |

## Not checked

- The author's settings of today: view distance 16, simulation distance 12, shaders. All of it was at view distance 8.
- The graphics card's work, which no row holds.
- A big base, a large farm, a village at night, several players.
- What a mod makes the game do later. That stands under Minecraft.
