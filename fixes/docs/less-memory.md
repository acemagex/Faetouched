---
title: "Faetouched Fixes: Less Memory Asked For"
summary: "The two fixes that make mods ask Java for less memory: Lithostitched's biome lookup and juxtui's check for its full version."
kind: reference
status: active
updated: 2026-12-25
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/juxtui/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/juxtui/**
  - fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/LeanLookup.java
  - fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/LeanParameters.java
  - fixes/src/main/java/net/faetouched/fixes/fix/lithostitched/IdentityMemo.java
depends_on:
  - fixes/docs/architecture.md
relates_to:
  - fixes/docs/worldgen-and-c2me.md
---

# Less Memory Asked For

Java stops the whole game to clear memory, and how often depends on how much the mods ask for. Over new land the pack asks for about 2.8 GB a second and is stopped 113 times a minute, for 16 ms each in the middle; those stops are most of the pictures that come late (measured 2026-12-25). Each fix here removes one asker without changing what it answers.

## What the Two Gain

New land comes in 1.7 to 2 times as fast, and the way back over it is late half as often. Two pairs of the same flight at the author's settings (view distance 16, no frame limit), 2026-12-25; "late" is a picture longer than 8 ms and than twice the usual one.

| | Without | With |
|---|---|---|
| New chunks a second, over new land | 45 and 39 | 77 and 79 |
| Memory asked for per new chunk | 64 and 71 MB | 41 and 41 MB |
| Late pictures a minute, over new land | 245 and 257 | 295 and 313 |
| Late pictures a minute, on the way back | 633 and 638 | 299 and 336 |
| Stops a minute, on the way back | 114 and 109 | 67 and 68 |
| Memory asked for while standing still, MB a second | 1,290 and 1,122 | 863 and 891 |
| Late pictures a minute on a full computer, known and new land (one pair) | 363 and 90 | 174 and 59 |
| Java's memory at its largest | 6.7 and 6.8 GB | 7.8 and 7.6 GB |

- **Over new land the pictures are not smoother:** the count a minute rises by a fifth, because nearly twice as much land arrives. For each new chunk there are 30 to 40% fewer late pictures.
- **On the way back** the game is not still making the land it fell behind with, and that is part of the gain there.
- **The price:** Java takes about 1 GB more, and Windows had 1.1 to 1.2 GB less left at the lowest point (4.7 GB free instead of 5.9). More land is loaded in the same time.
- **Not told apart:** pictures over 50 ms (1 to 6 a minute with and without, too few to compare), and standing still (57 and 36 late a minute without, 33 and 41 with).
- **How sure:** the first pair is one jar with both fixes switched off and on; the second is 1.26.0 against 1.27.0 with Java's recorder running. The flight with the fixes was the later one both times.
- **Not explained:** the parked `litho_density_memo` removed the same hashing in December and made a bare server no faster.

## `litho_lean_lookup` (both sides)

- **Targets:** `lithostitched 1.8.1`, the newest version for Minecraft 1.21.1 on 2026-12-25.
- **Problem:** every biome lookup tests the pack's 129 force-placement injectors. For each condition `ParameterMap.matches` makes two small functions, a boxed number, and, for a noise, a hash of its whole definition through fresh arrays. Over new land that is a third of all memory the game asks for, and half of the time of the threads that make land goes through Lithostitched (53%, 29% with the fix), most of it on those hashes.
- **Fix:** a map keeps its conditions as plain arrays too (`LeanParameters`), built with the map and again when `mapAll` replaces its noise; the three injector kinds test those (`InjectorMatchesMixin`). A noise's value is found by identity in the lookup's notebook (`IdentityMemo`), which makes its arrays with the first value only.
- **Why the land is the same:** the same range tests on the same numbers, joined by AND. Which of the six climate values a condition reads is found by asking Lithostitched's own getter about a test point; a condition that reads anything else leaves its map to Lithostitched. The order comes from `litho_parameter_order` where that is on.
- **Verify mode:** `-Dfaetouched.fixes.litho_lean_lookup.verify=true` runs Lithostitched's method too, lets it decide, and compares every answer and every noise value. It also counts values computed twice because two equal noises are different objects. Unit tests: `LeanParametersTest` (60,000 random injectors against a copy of the original), `IdentityMemoTest`.
- **Proof (2026-12-25, the full pack on a headless server, 2,401 new chunks):** 759 million checks, 0 mismatches. A second server with the fix deciding stored the same biome in all 1,572,864 cells of the centre region (`node prototypes/unium-bench/run.js --variants lean-verify,lean-on --keep-region`, then `biomes.js`). Blocks can't be the test: with or without the fix, ores fall differently at each start.
- **Measured:** 970 MB a second over new land without it, 380 with it, while the land comes in twice as fast.
- **Remove when:** Lithostitched tests injectors without making objects.

## `juxtui_full_ui_check` (client)

- **Targets:** `juxtui_core 1.4.3+1.21.1` and `1.4.6+1.21.1`, the part of juxtui inside Smooth Loading Screen `1.1.3` and `1.1.5`. The class it changes is the same file in both (compared by checksum).
- **Problem:** for every picture of the interface, `WidgetSkin.fullUiLoaded` asks whether juxtui's full version is installed. The answer goes through the whole list of mods by reflection: 170 MB a second over new land, 290 MB (a quarter of everything) while standing still, all on the drawing thread.
- **Fix:** the first answer is remembered (`AskedOnce`). Which mods are installed is settled before anything is drawn. If the question throws, nothing is remembered.
- **Not on `LoaderBridge`,** where the list is read: juxtui's own mixin plugin loads that class before a mixin can reach it.
- **Verify mode:** `-Dfaetouched.fixes.juxtui_full_ui_check.verify=true` asks every time and compares.
- **Measured:** 350 MB a second while standing still without it, 44 with it.
- **Remove when:** juxtui remembers the answer itself.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), the recording's readers in [prototypes/performance](../../prototypes/performance/README.md).
