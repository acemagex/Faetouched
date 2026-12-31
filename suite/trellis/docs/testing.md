---
title: "Trellis Testing & Verification"
summary: "Plain JUnit tests, rule mutants, architecture boundary check, Rule 8 world faults, schema validation, and -Dtrellis.test=true."
kind: guide
status: active
updated: 2026-12-30
covers:
  - suite/trellis/src/test/java/**
  - suite/trellis/testing/**
  - tools/trellis-mutants.js
  - suite/trellis/src/main/java/dev/acemagex/trellis/wiring/client/RingRow.java
depends_on:
  - suite/trellis/docs/architecture.md
---

# Trellis Testing & Verification

Trellis isolates its pure rules from Minecraft and Stint so gameplay logic, Stint wiring, and world pest behaviour are each verified independently.

## 1. Plain JUnit Suite (`src/test/java`)

Run with `./suite/gradlew -p suite :trellis:test` or `node tools/suite.js check`. The test classes verify:

- **Pure rules (`core.rules`):** `GeneratorTest`, `BeginTest`, `ActsTest`, `TickTest`, `CheckpointTest`, `SeedMarksTest` (which seeds may be marked, and when four begin a garden), `RingsTest` (what the two rings offer, in which order, and that a grey choice is one the garden refuses), `ScriptedTest` (full multi-round garden simulations, watering/wilting, crossbreeding, pests/weeds, by one player who does not walk).
- **A pack's own garden data (`PackDataTest`):** the pack folder that `build.gradle` names: every file in a folder the garden reads, and read with no refusal and no warning; for every tier a crossbreed no lower tier can make, by trying every four seeds through the tier's rounds; and a prompt scripted player winning each tier on 20 boards, with one of those crossbreeds in its plan, 18 or more in time and the median within 60% of the timer. Without that folder it is skipped, and the build says so and where the folder belongs; the mod needs none of it to build or run. A game started with `-Dtrellis.test=true` loads the test data's tiers and settings over the pack's: look at the pack's own numbers without it.
- **Data & world rules:** `ReadersTest` (all 6 data kinds), `WorldRulesTest` (staking verdicts and fist-only pest damage filter).
- **What a player is told (`core.world`):** `SeedTest` (the seed book over the wire, a seed's lines, a species' name).
- **What a player sees (`client`):** `LooksTest` (which model each plant and weed is drawn with; every block state has a model file whose textures exist; every placeholder is a model the game reads, its parents and textures with it; no two of 32 fully grown species, nor two of eight weeds, look alike). How `TileModels` bakes, colours and redraws them has no automatic test. `HudRowTest` says what the row shows for a given view, `PressTest` what a press of the button turns out to be, `RepeatsTest` that a button held down is one press, and `TileEffectTest` in `core.world` which change of a tile makes which burst.
- **Recorded cases (`PreviewGardensTest`, `PreviewReadersTest`, `PreviewLooksTest`):** whole gardens, loads and looks with what the mod makes of them, in `src/test/resources/preview/`. The pack's plant editor plays the same cases in a browser, so a changed rule shows on both sides. After a change that is meant, `-PtrellisRecord` writes the new answers; a case with `since` waits for that version. `PreviewReadersTest` also loads files which that editor saved (`editor.json`).
- **Stint wiring & boundary:** `WiringTest` (what a client may send, the view under 4 KiB, what Stint keeps of a garden, the host bound to one call, the unlocks' saved form; the party and a win's unlocks are checked only by the server rows `garden-party` and `garden-win`) and `ArchitectureTest` (bytecode check enforcing that only `dev.acemagex.trellis.wiring` references Stint or Helve).

## 2. Rule Mutants, Schemas & Rule 8 World Faults

- `node tools/trellis-mutants.js` runs every rule mutant listed in it and asserts the JUnit suite catches each; `--only <name prefix>` runs some.
- `node tools/suite.js check` verifies bytecode isolation, the dependency ranges on Heddle, Stint and Helve, server safety, embedded `META-INF/trellis/schemas/`, and Rule 8 marks.
- `node tools/suite-schemas.js` validates all 6 schemas (`species`, `pairs`, `pest`, `weed`, `tier`, `settings`) against doc examples in [data-formats.md](data-formats.md) and negative fixtures.
- `node tools/suite.js world-faults --mod trellis` runs `suite/trellis/testing/` (`behaviours.json`, `garden-rows.json`, `host-commands.json`, `world-faults.json`) on a bare server, watching pest movement (`swarm`, `flee`, `flying`, `burrowing`, `speed`), `settings.party`, tier `timer`, and live-session behaviours over ticks and verifying every injected fault is caught.
- **`garden-restart` is no server restart:** it remakes Stint from its save inside one running server. A real stop and start with a garden in play has no test; `--then` of `tools/headless-test.js` (a second start on the same world) is the way to write one.
- **The order of the rows counts:** a run stops at the first row that fails, and a fault proves only the row that catches it. `garden-pace` therefore stands before every row that needs a pest to arrive in time, and counts the ways a pest sets out on, not its reports.
- **A block changed with neighbour updates ends the garden inside `setBlock`:** Heddle's watch hears of it before the game updates the shapes beside the block, so a plant above falls by its own rule. What the garden's end itself clears away shows only when the change goes unheard, as in the second garden of `garden-changed` (flag `2`, while the garden isn't read).

## 3. Bare Dedicated Server & Test Switch

- `node tools/suite.js server --bare` boots NeoForge with the suite's mods alone.
- Passing `-Dtrellis.test=true` loads the built-in placeholder datasets (`data/trellis_test/` and fast-growth `data/trellis_test_quick/`) and enables `/trellis test begin|tick|end|restart` on the standalone `WorldHost`.
- **The rings on a server:** Helve opens nothing for a stand-in player, so the rows `garden-ring` and `garden-mana` put a stand-in for Helve in its place (`GardenRings.fans`). They prove what the garden offers and does with a choice; that a ring is drawn and picked from is seen only in a client.

## 4. The Rings in a Client

`node tools/suite.js gradle :trellis:runRing` (it finds the Java 21 that `gradlew` alone may not) starts a client of NeoForge, Trellis and the three mods it needs, with its window hidden (`src/ring`, a folder only this run loads and no jar holds) and its sound off, and closes it again. `RingRow` makes a flat world, begins a garden of the quick species in it and plays the rings through the game's own mouse handler: each choice looked at and picked, a pick through a wall, two quick clicks up close and at three walking speeds with the eye still or on the tile, two quick clicks with nothing in the middle, letting go of the purchases, the garden's row by the crosshair before, during and after a ring, four seeds that look different, the tool held down in the air and in the other hand, and the wheel while sneaking and while standing. `RingStage` lays the ground and says what the garden's rules hold afterwards, so a case is right only when that kind grows on that tile and nothing else was planted, opened or tilled.

- The log has a line for each case (`[trellis-test] client-ring case ...`), then `client-ring ok` or `FAIL`; the task fails unless it says `ok`.
- `suite/trellis/build/ring/screenshots/trellis-ring-*.png` are for somebody to look at: by day, a choice looked at, through a wall, at night, what mana buys, and that with no mana. No case judges how a ring looks.
- With other mods or shaders: `-Dtrellis.test=true` and `/trellisc ring` in a single player's world run the same script high above the player. It empties their inventory, so use a world made for it. Until it says `ok` or `FAIL`, leave the mouse alone, since the script turns the player's eyes itself; "use" stays on the right mouse button, and "toggle sneak" and "toggle sprint" are off.

## 5. What No Test Shows

The server rows play with stand-ins, and the client run above looks at the rings alone. After a change to one of these, look in a real game:

- a punch on a held tile does nothing;
- the brush's and the trowel's two clicks;
- a pest is hit by the fist and not by a sword, walks round rocks to a plant, and comes up out of the ground beside it;
- a second player joins a plot, and both see the same garden;
- an old garden's plants grow, and drop their seeds.
