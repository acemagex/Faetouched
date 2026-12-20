# Testing Knack

Three layers, as Heddle's (`suite/heddle/docs/testing.md`): plain JUnit tests with no game, the test world's module K on a headless server, and what only the author can see in the game.

## Plain tests (`suite/knack/src/test/java`)

Run by every build (`node tools/suite.js check`). They use Minecraft's classes without starting the game, so nothing that reaches its registries (`suite/README.md`, "Building", on plain tests).

| Test | What it covers |
|---|---|
| `KnackReaderTest` | Knack files: a whole file, costs as an object or a list, the costed knack's own ID filled at read time, every refusal of the table, the namespaces, a client reading without amounts, colours |
| `ToolTypeReaderTest` | Tool types: each source, one active slot, slot refusals, client-safe conditions, unknown types named, knacks left out with a warning, match order by order then the ID as text |
| `SyncAndSlotsTest` | The component's saved and network forms and their limits; the definitions channel's stripping and size warning |
| `ResolutionTest`, `CacheAndSidesTest` | A stack's tool type and knacks (in effect, stored, picked); the resolution cache; each side's set; the channel's exact size and format |
| `StateTest` | `knack:state`'s saved form, the margin's rules, the speed window on each side, the end reasons |
| `RulesTest`, `OutcomesTest` | The rule types' settings, the swap's cycle, the outcomes' decisions and what each takes off (R2); knack:has refused in a tool type |
| `CostAndSpeedTest` | Who is charged (real survival players, per-block costs only), the cost's rounding, speeds composed in slot order |

## The test world: module K

Rows K1 to K3, the core's, in `minecraft/kubejs/server_scripts/test_world/tests/k1_knack_files.js`, `k2_knack_slots.js` and `k3_knack_running.js`. They need `-Dknack.test=true` (Knack's test behaviours, and K1's script generating the test knacks and tool types as the pack's data under `faetouched:`) and K3 also `-Dheddle.test=true` (Heddle lets a stand-in player use the unused right-click and begin activities); without them the rows say skipped, but for K1's channel row. In the author's ordinary game the switch is off, so no test file exists and nothing is logged.

| Row | What |
|---|---|
| K1 | the test files load and k_broken is refused; an iron shovel resolves to k_shovel; the definitions channel sends no cost amount |
| K2 | knack:grant, knack:swap (the allowed order), knack:remove, a fixed knack and force, stored knacks read inactive, the component's saved form |
| K3 | activation through Heddle's unused right-click with Knack's note (built by `Activation.noteFor`, B-129; one long since 0.3.0, checked to come through the script unchanged), the activation cost, a second press ignored, 4 times the dig speed, the stated end and the margin, 4 times still inside the margin, running out, the cooldown, would-break, a note naming another knack, a press in creative not handled (a running mode stays on), the per-block cost while running and after, k_flat_both's two costs, a mode toggling, one mode per player (R1), a mode paused by heddle:test_high refusing another and resuming, a PLAIN run beside a mode, R2 through knack:swap, a death ending a run and a mode, keeping the cooldown and clearing the data, a change to creative clearing the data, and (B-167) a press on a loaded block starting the plain run k_flat_both, as a real player's would. On a stand-in of its own (H14 ends every activity of the shared one), with its own events only, counted from the run's start (or a row's own mark), and a cleanup that ends its runs and activities and clears its cooldowns, so it runs beside module H and can start again in the same server |

Run: `node tools/headless-test.js run --flat --tier test --test-world K1,K2,K3 --jvm-prop knack.test=true --jvm-prop heddle.test=true --collect-dir <scratch>`, with Knack installed from this build; before it is installed, from the task folder add `--pack <task folder> --mods <main folder>/minecraft/mods`, `--drop-mod` for heddle, qualia and knack, and an `--extra-mod` for each built jar and `--working-tree` to test edited scripts (as B-124's runs on 2026-12-10: K1 to K3, 29 rows, all passing beside H14 to H17). The test knacks and tool types are on `tools/headless-test.json`'s `ignoreIds`, since no game registry holds Knack's files.

**Presses on unloaded ground, beside Stint (B-167, fixed by B-168).** With Stint 0.3.0 loaded, ten of K3's rows from activates to per block failed: activates, cost, second press, break speed, margin speed, ran out, cooldown, not survival and per block failed, and margin errored (11 pass, 9 fail, 1 error on 2026-12-13); K6's surge row failed too. Heddle 0.11.1 and Stint 0.3.1 fix it, and K3 and K6 pass beside Stint with the presses where they are.
- **The cause:** K3's and K6's stand-ins load no chunks, so their presses land on a block in an unloaded chunk. In K3 that holds up to per block's press: its first `breakDirt` sets a block there and loads the chunk, so the presses after it are on a loaded block and pass. Would break and other knack press unloaded too, but they expect nothing to start, so they pass. Only the ten rows named above test an unloaded press. Stint's mark listens to Heddle's unused right-click at HIGH, ahead of Knack. Under Stint 0.3.0 it asked the pack's tin vein targets (`heddle:block_blob`), whose fill reads the touched block first: an unloaded block was refused "part of it is not loaded" instead of "not this", and Stint handled any refusal, so Knack never saw the press.
- **The evidence (under Stint 0.3.0):** K3 passed 20 of 20 with `--drop-mod stint` and still failed with `--drop-mod unium`. With `-Dstint.test=true` every such press logs "mark refused: Move closer: part of it is not loaded", in K3 and in K6's surge row alike.
- **A real player** presses a block within reach, in loaded ground, so the vein answers "not this". K3's **loaded press** row pins that case and passes with Stint present.
- **The fix is B-168:** Heddle 0.11.1's blob kind answers "not this" for a touched block the server has not loaded; Stint 0.3.1 ignores an air click and counts a refusal only on what its target files start from. Its test is K3 and K6 passing with the presses left where they are, so the presses stay unmoved.

## The behaviours' plain tests and mutants (segments 3 and 4)

| Test | What it covers |
|---|---|
| `RampTest` | The ramp's settings (defaults, ranges, defaults that follow a low top), its step by elapsed ticks and its top, a streak's grace window, only ticks spent mining counting, a finished block's bonus (once, and only for the block begun), the pause between blocks, a STOP or ABORT with no block under way keeping no grace alive, the cap and its lifting, the bar's pixels as the HUD draws them (one change a pixel at most, held at a worn tool's step), a bar change never handing back a falling step, data left with no streak (a step or a bar), a knack file naming it |
| `SpeedGuardTest` | The guarded fall's arithmetic (never above 1, a fall divided exactly, two modifiers), what a client allows (1 outside survival and for a knack not held), the server's margin after a knack leaves the hand, the modifier IDs |
| `BurstTest` | The burst's settings, its multiplier by the side's speed window, the HUD's shares and seconds, the client's `end` and `ready` sounds, the server's `end` only before the stated end, the costs it refuses |
| `ActivationNoteTest` | The activation note (B-129, 0.2.1; one long since 0.3.0, on Heddle 0.9.0): the slot's hash in the high half and the knack's in the low half, a knack hash with its sign bit set leaving the slot's half alone, the server's check that the client agreed on the slot and the knack (one bit off in either half refused), and three knacks giving three notes |
| `ModeToEndTest` | B-157, 0.3.2: the client finds a running mode before a burst running beside it (the control: 0.3.1's naming rule picks the burst), and which running mode a right-click from another tool ends: from a fresh tool, or one on a knack never activated; never from a tool on an activated knack (the control), with nothing running, for a note naming another knack or slot, for a slot that cannot carry the mode, or from the tool carrying it (its own activation does that) |
| `RunningElsewhereTest` | B-138, 0.3.1: which knack a right-click that activated nothing names on the action bar (since 0.3.2 only a running burst: a running mode is ended instead, `ModeToEndTest`): a running knack the held tool's active slot may carry while the tool carries nothing or another knack; never the tool's own knack, a knack not running, or one the slot cannot carry. The game side: K3's rows `mode fresh tool ends` and `mode end command` |

`node tools/knack-mutants.js` proves these tests catch each rule that could break silently: each mutant copies `suite/`, makes one change and runs its own mod's tests alone (Knack's, or Heddle's for the five B-136 note mutants marked `mod: 'heddle'`, which replaced B-130's three with Heddle 0.9.0's notes of one long), which must fail in the test class it names (`--only <name prefix>` for one). The clean copy runs first and must pass. `tools/suite.js mutants` cannot carry them: it puts every breach into one copy for the jar check, and a breach a test catches fails the build itself.

## The activation note and the client (B-129)

No row here has a real client: K3 to K6 hand the server a report directly. Up to 0.2.0 they built the note by hand, so they never met the check that Heddle's client makes before it sends a report, and 0.2.0's note (two strings under the keys `slot` and `knack`, over Heddle's 256 by `sizeInBytes` even when both are empty) was left out of every real right-click while every row passed. Since 0.2.1 the rows build the note with Knack's own `Activation.noteFor`. Since 0.3.0 (Heddle 0.9.0) a note is one long, so there is no size limit for Heddle's client to apply; the rows check instead that the note comes back from its trip through the script unchanged (a long held as a JavaScript number, a double, would lose its low bits), and `ActivationNoteTest` holds the note's two halves and the server's check. What still only a real client shows: the client's own decision to attach a note (survival, a held stack with an activated knack), and the press reaching the server.

## K4: the ramp and the burst (segment 3)

`k4_knack_ramp_burst.js`, on two stand-ins of its own (`k4r_player`, `k4b_player`), each started clean by a posted death (its runs, data and streaks gone; a death keeps cooldowns, so they are cleared by hand) and an empty-handed tick (its modifiers taken off), after Knack's margin. Its knacks `faetouched:k_ramp` (max 2 over 20 ticks in steps of 0.5, grace 30, worn 1.5, a bonus of 8 ticks a block, a block cost of 1) and `faetouched:k_burst` (4 times for 30 ticks, cooldown 40, activation cost 2) and the tool type `faetouched:k_pick` (pickaxes, order -999, slot `active`: k_ramp, k_burst) are generated only under `-Dknack.test=true`. Mining is posted as `LeftClickBlock`, the stand-in's ticks as `PlayerTickEvent.Post`; the client's copy of the knack's data is read from Knack's `knack:state` entry, what Knack sent.

| Row | What |
|---|---|
| ramp stalls | 6 ticks mined, 18 not: no step; 8 more mined: the step comes (B-181) |
| ramp block bonus | a few ticks mined and the block finished: the bonus brings the first step |
| ramp skips a cancelled press | a START another listener cancelled starts no streak |
| ramp rises | the step reaches 2 within ramp_ticks, on both copies, and the dig speed on stone is twice the base |
| ramp off hand | the server replaces the held stack: the modifier still on at once and near the margin's end, then off, the step kept; the pickaxe back: on again |
| ramp falls | after the grace window the client's copy falls to 1 while the server's step and the modifier hold, and both are gone a margin later |
| ramp worn | the block cost with the game's point would take the last of the tool: refused (the game's point only), the step held at 1.5 |
| outside survival | a change to creative takes the modifier off at the next tick, with no margin |
| ramp leftover bar | a bar saved with no streak behind it is cleared at the next tick |
| burst starts | a press starts the run, the cooldown is 70 ticks, the activation cost wears 2, the dig speed is 4 times |
| burst its tool | the stack replaced by one that does not carry it: the modifier still on at once and near the margin's end, then off, the run going on; the pickaxe back: 4 times |
| burst margin | between the stated end and the run's own end still 4 times; after it the run has ended (`RAN_OUT`) and the speed is the base |

## K5 (the timed strike, gone)

K5 tested the timed strike and is no longer in the test world's run list since 0.4.0. Tempo striking (`knack:timed_strike`) left Knack in 0.4.0 (B-181, the author, 2026-12-13); its code, data, tests and page are kept in [suite/archive/tempo](../../archive/tempo/README.md).

Run all of module K: `--test-world K1,K2,K3,K4`, with both switches, as above. On 2026-12-10 (B-125 and B-126, Knack 0.2.0 from the task folder's built jars, `--working-tree`) H14 to H17 and K1 to K5 all passed (K4 9 of 9 rows, K5 7 of 7), and a run without the switches left K2 to K5 skipped, K1's channel row passing, and Knack's one line "0 knack(s) and 0 tool type(s) loaded, 0 file(s) refused". K4's test IDs are on `tools/headless-test.json`'s ignore list, as K1's are.

## Only the author can see, in the game

No machine checks these; segment 5's play stop (B-127) gives them knacks to hold. With `-Dknack.test=true` the test pickaxe tool type `faetouched:k_pick` and its two test knacks load in a single-player test world (`/knack grant @s faetouched:k_ramp`, `k_burst`, holding an iron pickaxe).

1. **The ramp:** the meter above the crosshair filling while a block is mined and holding while it is not, and turning gold at the top; the `full` sound.
2. **The burst:** the timer emptying and the cooldown filling, with their seconds, above the crosshair; the `end` sound at the stated end, and `ready` when it is ready again, also with another item held; a press during the cooldown (and in the half-second after the end) naming the time left.
3. **The guarded fall:** no block flickering back at a burst's end, at a ramp's fall, when switching tools mid-burst, or after a swap of the knack (the swap item, segment 5); best seen once on the joinable server, where a real connection adds its delay.
4. **The core's own** (from 0.1.0): the tooltip lines; activation from a real right-click (at a chest it opens the chest; with a torch in the offhand facing a wall the torch is placed); a run kept across a logout and a portal; `/reload` ending it with the cooldown kept.
