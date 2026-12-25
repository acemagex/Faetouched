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

## `litho_lean_lookup` (both sides)

- **Targets:** `lithostitched 1.8.1`, the newest version for Minecraft 1.21.1 on 2026-12-25.
- **Problem:** every biome lookup tests the pack's 129 force-placement injectors. For each condition `ParameterMap.matches` makes two small functions, a boxed number, and, for a noise, a hash of its whole definition through fresh arrays. Over new land that is 30% of all memory the game asks for.
- **Fix:** a map keeps its conditions as plain arrays too (`LeanParameters`), built with the map and again when `mapAll` replaces its noise; the three injector kinds test those (`InjectorMatchesMixin`). A noise's value is found by identity in the lookup's notebook (`IdentityMemo`), which makes its arrays with the first value only.
- **Why the land is the same:** the same range tests on the same numbers, joined by AND. Which of the six climate values a condition reads is found by asking Lithostitched's own getter about a test point; a condition that reads anything else leaves its map to Lithostitched. The order comes from `litho_parameter_order` where that is on.
- **Verify mode:** `-Dfaetouched.fixes.litho_lean_lookup.verify=true` runs Lithostitched's method too, lets it decide, and compares every answer and every noise value. It also counts values computed twice because two equal noises are different objects. Unit tests: `LeanParametersTest` (60,000 random injectors against a copy of the original), `IdentityMemoTest`.
- **Proof (2026-12-25, the full pack on a headless server, 2,401 new chunks):** 759 million checks, 0 mismatches. A second server with the fix deciding stored the same biome in all 1,572,864 cells of the centre region (`node prototypes/unium-bench/run.js --variants lean-verify,lean-on --keep-region`, then `biomes.js`). Blocks can't be the test: with or without the fix, ores fall differently at each start.
- **Remove when:** Lithostitched tests injectors without making objects.

## `juxtui_full_ui_check` (client)

- **Targets:** `juxtui_core 1.4.3+1.21.1` and `1.4.6+1.21.1`, the part of juxtui inside Smooth Loading Screen `1.1.3` and `1.1.5`. The class it changes is the same file in both (compared by checksum).
- **Problem:** for every picture of the interface, `WidgetSkin.fullUiLoaded` asks whether juxtui's full version is installed. The answer goes through the whole list of mods by reflection: 170 MB a second over new land, 290 MB (a quarter of everything) while standing still, all on the drawing thread.
- **Fix:** the first answer is remembered (`AskedOnce`). Which mods are installed is settled before anything is drawn. If the question throws, nothing is remembered.
- **Not on `LoaderBridge`,** where the list is read: juxtui's own mixin plugin loads that class before a mixin can reach it.
- **Verify mode:** `-Dfaetouched.fixes.juxtui_full_ui_check.verify=true` asks every time and compares.
- **Remove when:** juxtui remembers the answer itself.

## Sources

- [Fixes.java](../src/main/java/net/faetouched/fixes/core/Fixes.java), the recording's readers in [prototypes/performance](../../prototypes/performance/README.md).
