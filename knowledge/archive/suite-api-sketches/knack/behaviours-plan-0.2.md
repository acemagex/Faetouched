# Knack 0.2.0: the plan for the three behaviours (segments 3 and 4, B-125 and B-126)

> **Since 0.4.0 (B-181):** Tempo striking (`knack:timed_strike`) left Knack in 0.4.0 (B-181, the author, 2026-12-13); its code, data, tests and page are kept in [suite/archive/tempo](../../archive/tempo/README.md). What this page says about the strike is history.

Written before the code, on `task/B-125`, by the nested session that builds both segments (the author, 2026-12-10: "Start one session on Xhigh for the timed strike and momentum/surge implementation"). It rests on the contract (`knowledge/apis/suite-knack.md`: "Speed that builds", "A burst", "A strike on the beat", "From the core's sketch"), the core's sketch (`api-sketch-0.1.md`, examples 3 to 5 and sections 10 and 14), Knack 0.1.0 as built, and Heddle 0.7.1 as built. Nothing here changes Knack's `api` package, Heddle or Qualia.

**What the plan found:** nothing the contract cannot carry. Three things are built in a way the sketch did not draw, each said below: the guard on the fall needs a client listener of its own beside Knack's composition (section 2); the behaviours' mutants need a small runner of their own, since `tools/suite.js mutants` applies every breach to one copy and a failing test fails the whole build (section 6); and the built-ins need "a player Knack acts for" (a real player in survival, a stand-in only under `-Dknack.test=true`), which Knack's `api` does not offer, so they ask it themselves (`behaviour/shared/Players`: the same test as Knack's own, reading the same switch) rather than name Knack's internal `Knack` and `act.Activation` (the sketch's rule that the built-ins name only the `api` packages, so each proves what a third mod would have). A call for it is a want for Knack's next `api` change (`KnackApi.acts(player)`). The behaviours' own packages (`behaviour/ramp`, `burst`, `strike`, and the two they share, `behaviour/speed` and `behaviour/shared`, with their client twins) are theirs, as section 10 of the sketch lets each segment add files inside its own packages: they stand for what a third mod would write inside its own jar, so naming one another is not naming Knack's core.

## 1. The names this plan chooses (a data format from here on)

Every knack file name and number below is a starting value in reloadable data, for the author to tune in play. The column "Whose" says where the name comes from: **contract** (fixed there), **sketch** (the core's sketch named it, which the author did not see as a name), or **new** (chosen here). The author has seen none of the names marked sketch or new.

| Behaviour | Key | Kind | Type | Default | Range | Whose |
|---|---|---|---|---|---|---|
| `knack:ramp` | `max_multiplier` | setting | number | 2.5 | above 1, at most 64 | sketch (the contract's "up to 2.5 times") |
| | `ramp_ticks` | setting | whole number | 120 | 1 to 72000 | sketch (the contract's "over 6 seconds") |
| | `grace_ticks` | setting | whole number | 20 | 7 to 1200 (above the game's own 6-tick pause) | sketch (the contract's 20) |
| | `step` | setting | number | 0.25, or `max_multiplier - 1` when less | above 0, at most `max_multiplier - 1` | sketch |
| | `worn_max_multiplier` | setting | number | 2.0, or `max_multiplier` when less | 1 to `max_multiplier` | **new** (the plan's ruling "hold the step at 2 or below while its cost would break the tool", as data) |
| | `full` | sound key | sound | none | | sketch |
| | `meter`, `meter_full` | cue keys | colour | `#FF55AAFF`, `#FFFFC020` | | sketch (keys); **new** (colours) |
| `knack:burst` | `multiplier` | setting | number | 8 | above 1, at most 64 | the core's `knack-files.md` example (the contract's 8 times) |
| | `duration_ticks` | setting | whole number | 100 | 1 to 72000 | same (5 seconds) |
| | `cooldown_ticks` | setting | whole number | 600 | 0 to 72000 | same (30 seconds) |
| | `start`, `end`, `ready` | sound keys | sound | none | | `start`, `end`: the core's example; `ready`: sketch |
| | `timer`, `cooldown` | cue keys | colour | `#FFFF8040` (orange), `#80FFFFFF` | | the core's example (keys, and the `cooldown` colour); **new** (the `timer` colour: the example's `#FF40C0FF` is close to the ramp's meter) |
| `knack:timed_strike` | `period_ticks` | setting | number | 8 | 2 to 200 | **new** (the contract's "a beat every 8 ticks") |
| | `window_ticks` | setting | number | 2, or a quarter of `period_ticks` when less | 0 to below half of `period_ticks` (Heddle's `Beat` refuses more) | **new** (the contract's "2 ticks either side") |
| | `max_hardness` | setting | number | 5 | 0 to 1000 | **new** (the contract's hardness limit, the author: "as data is fine") |
| | `miss_flash_ticks` | setting | number | 4 | 0 to 40 | **new** (how long a miss shows red; the contract names no length) |
| | `beat`, `on`, `off` | sound keys | sound | none | | sketch |
| | `fade_to`, `window`, `miss` | cue keys | colour | `#FF2050FF` (blue), `#FFFFC000` (gold), `#FFFF2020` (red) | | sketch (keys); **new** (colours, from the contract's "opaque blue, then gold", "flash red") |

The costs are not settings: a knack file's `cost` (the core's format). The contract's numbers become segment 5's files: Momentum `{ "when": "block", "amount": <1 while knack:charge is above 2> }`, Surge `{ "when": "activation", "amount": 10 }`, Tempo striking `{ "when": "strike", "amount": 1 }`. Each behaviour takes only these `when`s: the ramp `block`, the burst `activation`, the strike `strike`. The burst takes no `block` cost (the review of this plan): a per-block cost refused near the tool's end would have to stop a run the player plays to its stated end, and nothing could stop it without the client being the faster side. A default that would break its own range follows the setting it depends on (the table). A colour left out of the file takes the default above; a sound left out plays nothing.

**Other names chosen here:** the attribute modifiers are `knack:speed/<namespace>/<path>`, one per knack (section 2); the timed input is registered as `knack:timed_strike`, the behaviour's own ID; the strike's break cause (Heddle's `BreakRequest` cause and touch asker) is `knack:timed_strike`; the language keys `knack.burst.seconds` ("%ss", the timer's and the cooldown's text) and none for the ramp or the strike (the strike passes Heddle's and the core's refusal texts through).

## 2. The ramp and the burst: speed by an attribute modifier, the fall guarded

### Server and client

| Piece | Side | What it does |
|---|---|---|
| `behaviour/speed/SpeedModifiers` (shared by both) | server | Each `PlayerTickEvent.Post` of a real survival player: for each knack the held stack carries whose behaviour is a speed source (the ramp, the burst), the target multiplier from the server's view; for each Knack modifier on the player's `minecraft:player.block_break_speed` whose knack is no longer held, kept unchanged for Knack's margin (10 ticks) after its knack left the held stack, then removed. Sets `knack:speed/<knack>` (`ADD_MULTIPLIED_TOTAL`, amount `target - 1`, transient) when it differs, removes it at 1. Outside survival, or for a stand-in without the test switch, every Knack modifier is removed at once |
| `behaviour/speed/SpeedGuard` (shared) | either (plain arithmetic) | The factor a client applies: for each Knack modifier the client's attribute holds, `min(1, allowed / applied)`, multiplied together; never above 1 |
| `client/behaviour/speed/SpeedGuardClient` (shared) | client | A `PlayerEvent.BreakSpeed` listener for the local player, whatever is held: multiplies the speed by `SpeedGuard`'s factor, with `allowed` from the client's own view (the ramp's step in the client's data; the burst's multiplier while the client's `speeding()`), and 1 for a knack the held stack does not carry or the client's set lacks, and for every knack while the local player is not in survival |
| `behaviour/ramp/Ramp` | both | The behaviour (`NONE`, costs `block`, sounds `full`, cues `meter`, `meter_full`, passive allowed). `breakSpeed` left at its default: the modifier carries the speed. `charge`: the server's step, at least 1. `costRefused`: caps the streak at `worn_max_multiplier` (a fall), noting the tool's points left; the cap lifts only when the held tool has more points left than then (a repair, a fresher tool), and outlives a streak's lapse (a new streak on the same worn tool would otherwise mine one fast block unpaid), going only with the bookkeeping (death, a reload, leaving survival, logout). Asking the cost again cannot lift it: at the capped step Momentum's cost reads 0 |
| `behaviour/ramp/RampMining` | server | Mining as the server sees it, per player and knack, in a map keyed by the player's UUID (cleared at logout, death and server stop): `LeftClickBlock` START with a stack carrying the ramp starts mining, STOP and ABORT stop it, a `BreakEvent` counts as mined and also stops it (a block broken at once sends START and no STOP or ABORT); a step in the knack's data with no streak behind it (after a relog, a reload, a server restart) falls to 1 at the first tick the ramp is held, and a reload forgets every streak (NeoForge's `OnDatapackSyncEvent` for all players), so a rise inside the reload's margin cannot write an old streak back; both listeners at `EventPriority.LOWEST` and not receiving cancelled events, so Heddle's suppression (which cancels START at normal priority) and any other mod's cancel come first; each tick the streak's start, the last mined tick and the cap. The step: `1 + step * floor(elapsed / ramp_ticks * (max - 1) / step)` before `ramp_ticks`, and exactly `max` from `ramp_ticks` on (so the top, `full` and a full meter are reached even when `max - 1` is not a whole number of steps), and while capped at most `worn_max_multiplier`. A rise goes through `updateData` (both sides at once), a fall through `fallData` (the client at once, the server a margin later). After `grace_ticks` without mining with its tool the streak ends: a fall to 1. Plays `full` when the step reaches the top |
| `behaviour/burst/Burst` | both | The behaviour (`START`, `PLAIN`, costs `activation`, sounds `start`, `end`, `ready`, cues `timer`, `cooldown`). `activated` starts a run of `duration_ticks` and the cooldown of `duration_ticks + cooldown_ticks` from now (so a death keeps it), plays `start`. `ended` plays `end` for an end before the stated end, never for `RAN_OUT` and never inside the margin after the stated end (the client played it at the stated end). `charge`: the share of the stated time left. `breakSpeed` left at its default |
| `client/behaviour/ramp/RampClient`, `client/behaviour/burst/BurstClient` | client | The HUD elements (below); the burst's own `ClientTickEvent.Post` listener plays `end` at the stated end and `ready` when the cooldown runs out (the sketch's example 4) |

### Why a listener of its own for the guard

Knack's composition (`Activation.compose`) asks only the knacks the held stack carries, so it cannot see a burst's modifier still on the player while a shovel is held. When the player changes hands the client sees it first, and would keep the modifier until the server's change arrives, faster than the server (the author's "Guard the drop" covers this fall too: the burst only affects its own tool). So the guard is one client listener over every Knack modifier, held or not, and the behaviours' `breakSpeed` stays the default. P9's rule holds: it only multiplies the speed it is handed, and only by 1 or less.

### The order of events at a fall (the margin is `KnackRuns.MARGIN_TICKS`, 10 ticks)

**The ramp's step down** (the streak ends after `grace_ticks`, or the cap after a refused cost), server tick T:

1. Server, T: `fallData` writes the lower step. Knack sends the client's copy now; the server's own reads keep the old step until T+10.
2. Server, T to T+10: `SpeedModifiers` reads the server's view, the old step: the modifier stays.
3. Client, on arrival (always before anything sent at T+10, one connection keeps order): its data holds the lower step, so `SpeedGuardClient` divides the old modifier down to the new step at once. The client is now the slower side.
4. Server, T+10: the held value expires; `SpeedModifiers` lowers (or removes) the modifier; the attribute's change is sent.
5. Client, on arrival: the attribute is the new step; the guard's factor returns to 1.

**The burst's end by time** (stated end E on the player's clock; the run's own end E+10):

1. Client, at E by its own clock: `speeding()` turns false, so the guard divides the modifier out. `BurstClient` plays `end`.
2. Server, to E+10: `speeding()` is true until the run's own end; the modifier stays.
3. Server, E+10: the run ends (`RAN_OUT`); the next tick `SpeedModifiers` removes the modifier.
4. Client, on arrival: the modifier is gone; the guard's factor returns to 1.

**Any other end of a burst** (`ACTIVATED_AGAIN` cannot happen to a `START` run; `STOPPED`, `RELOAD`, `OUTRANKED`): Knack holds the server's `speeding()` for the margin after the end (the core's `holds`), so the order is the one above with the end at T. **Death and leaving survival** drop the speed on the server at once (the core's choice): a dead player mines nothing. Leaving survival is guarded on the client too: the game-mode change reaches the client before the attribute change, on the same connection, and the guard allows 1 for every Knack modifier while the local player is not in survival (so adventure mode with a `can_break` tool is never faster on the client).

**The tool leaves the hand,** two ways:
- **The player changes hands:** the client sees it first: the guard's `allowed` is 1 for a knack the held stack does not carry, so the client divides the modifier out at once.
- **The server changes the held stack** (an outcome such as the swap item's, a script, a command): the server sees it first, and the client holds the old stack and its modifier for one network window. So `SpeedModifiers` keeps a modifier whose knack left the held stack, unchanged, for Knack's margin, and takes it off only then; by then the new stack has reached the client, whose guard divides the modifier out.

Either way the server is the faster side until the margin is over, which is safe (it only ever accepts a break the client reports). **The tool comes back:** the server adds the modifier first (a rise); the client's guard allows the step (or the burst's multiplier) but the client's attribute still lacks it, so the client is slower until the attribute arrives.

**A rise** (the ramp's step up, a burst's start): the server sets the modifier and writes the data; the client takes the smaller of the two as they arrive, in either order, so it is never ahead.

### The HUD (Knack's `knack:held` piece, above the crosshair by Heddle's `hud_offset`)

- **Ramp:** visible while the client's step is above 1: a bar 32 by 4 GUI pixels with a one-pixel dark frame, filled `(step - 1) / (max_multiplier - 1)` in `meter`, all of it in `meter_full` at the top.
- **Burst:** visible during a run and during the cooldown: the same bar, then the seconds left as text beside it (`knack.burst.seconds`). During the run the bar empties from full in `timer` (time to the stated end over `duration_ticks`); during the cooldown it fills in `cooldown` (`cooldown_ticks` minus the cooldown left, over `cooldown_ticks`). Its width is fixed for the knack (32 + 3 + the width of its longest number of seconds, from `duration_ticks` plus `cooldown_ticks`, the most the cooldown shows after an early end), so the layout does not jump and the text never overflows.
- Both only while the held stack carries the knack (the core's piece asks only then), as the contract says the HUD shows the held tool's.

## 3. The timed strike

| Piece | Side | What it does |
|---|---|---|
| `behaviour/strike/TimedStrike` | both | The behaviour (`TOGGLE`, `MODE`, costs `strike`, sounds `beat`, `on`, `off`, cues `fade_to`, `window`, `miss`). `activated`: a running mode is stopped (`ACTIVATED_AGAIN`, plays `off`); otherwise `runs().start(empty)` (R1 is the core's), then `HeddleApi.timedInputs().start(player, knack:timed_strike, run.activity(), TimedInputSpec.of(new Beat(period_ticks, window_ticks)).suppressMining().data(...))` with the colours, `max_hardness` and `miss_flash_ticks` in the data, plays `on`; a refusal passes Heddle's reason through. If the input will not start, the run is stopped and the player told (`knack.timed_strike.no_beat`; no test reaches it: Heddle refuses a start only for an owner already holding an input, a kind with no handler, an over-long key or data, none of which the strike can make). `restored` starts nothing (Heddle restarts the beat). `charge`: 1 while the mode runs, else 0. Sets no break speed |
| `behaviour/strike/StrikeHandler` | server | Heddle's `TimedInputHandler`: `engaged` while the held stack carries the input's knack (the owner's key is the knack's ID); `applies` when the held stack is the right tool (`HeddleApi.tools().correctFor`) and the block's hardness is from 0 to `max_hardness`; `hit` breaks through `KnackApi.costs().strike(knack, pos, BreakRequest.of(knack:timed_strike).maxHardness(max_hardness))` and shows a refusal's reason on the action bar |
| `client/behaviour/strike/TimedStrikeClient` | client | Heddle's `TimedInputClientHandler`: `engaged` and `applies` the same tests on the client's set (the hardness limit read from the client's knack set, as the server reads its own; the beat's data only when the client's set lacks the knack, so a beat restored at login after the file changed judges by the file as it is now); `started` makes a `BeatCue` from the input with the data's colours; `tick` keeps one cue (`CueFaces.LookedAt`) on the block the crosshair hits while engaged and the block applies, moves it as the aim moves, and takes it away otherwise; `judged` MISTIMED calls the cue's `miss()`; `beat` plays `beat` on every beat whatever is held (the author's R3; Heddle 0.7.1 calls `beat` for every beat of an unpaused run); `stopped` takes the cue away |

What Heddle already does and the strike leans on: judging from the press's own time; a miss spends its beat and sends nothing that costs; suppression of ordinary mining only while engaged and only where `applies` holds (dirt under a pickaxe mines as always); the server's bound on hits (Heddle's `timed_input.burst` and `slack`, a pack-wide setting, loose by default); restarting the beat at login, respawn and travel; pausing it with the mode. The strike adds no timing of its own.

**Not drawn:** the strike has no HUD element in 0.2.0 (the contract names a meter and a timer only); the cue and the beat's sound are its feedback.

## 4. The core's and Heddle's services each uses

| Service | Ramp | Burst | Strike |
|---|---|---|---|
| `KnackApi.knacks().held(player, behaviour)` (typed) | yes | yes | yes |
| `KnackApi.running()`: `updateData`, `fallData`, `view`, `data` | yes | `view`, `startCooldown` | `view` |
| `ActivationRequest.runs()`: `start`, `stop` | | `start` | `start`, `stop` |
| `KnackApi.costs()` | the core's per-block cost; `costRefused` | the core's activation cost | `strike` |
| `Knacks.playSound` | `full` | `start`, `end`, `ready` | `beat`, `on`, `off` |
| Heddle: `activities().clock` | yes | | |
| Heddle: `timedInputs()`, `TimedInputHandler`, `TimedInputClientHandler`, `BeatCue`, `cues()` | | | yes |
| Heddle: `tools().correctFor`, `PlayerActions.breakBlock` (through `strike`) | | | yes |
| Heddle: the HUD piece (Knack's `knack:held`) | yes | yes | |

## 5. Tests

**Plain tests** (`src/test/java/dev/acemagex/knack/behaviour/{ramp,burst,strike,speed}/`):

- `RampTest`: the settings (defaults, every range edge, an unknown key refused naming the keys, `step` above `max - 1`, `worn_max_multiplier` above `max`, `grace_ticks` of 6, the defaults that follow a low top); the step by elapsed ticks (quantised, monotone, the top at `ramp_ticks`, also when `max - 1` is not a whole number of steps); a streak that lapses after exactly `grace_ticks` and not before; a fresh streak starting from 1; the cap, and its lifting by a tool with more points left (not by the same tool); the meter's share; a knack file naming the ramp.
- `SpeedGuardTest`: the factor is never above 1; a fall divides exactly to the allowed value; two modifiers multiply; a rise (allowed above applied) gives 1; what a client allows (1 outside survival and for a knack not held); the server's margin for a modifier whose knack left the held stack; the modifier IDs.
- `BurstTest`: the settings; the multiplier by the side's speed window; the timer's and the cooldown's shares and seconds; the sound watcher plays `end` only when a run reaches its stated end with the run still there, `ready` once when the cooldown runs out, nothing at the first look (a login); the server plays `end` only for an end before the stated end; no `block` or `strike` cost.
- `TimedStrikeTest`: the settings (the window's default following a short period, a window of half the period refused); the spec; the data written for the client (the file's colours or the defaults, hardness, miss length); `applies` as a function of the right tool and hardness (0 and the limit included, below 0, that is unbreakable, refused).

**The test world** (module K, headless, both switches; each test on its own stand-in, cleaned and waited past the margin at its start, as K3 learned; the test files generated under `faetouched:` only with `-Dknack.test=true`):

- **K4, the ramp and the burst** (`k4_knack_ramp_burst.js`; stand-ins `k4r_player` and `k4b_player`; knacks `faetouched:k_ramp` with short numbers (max 2, `ramp_ticks` 20, `step` 0.5, `grace_ticks` 30, `worn_max_multiplier` 1.5, a block cost of 1), `faetouched:k_burst` (4 times for 30 ticks, cooldown 40, activation cost 2); tool type `faetouched:k_pick` over `pickaxe_dig` at order -999, beside K1's shovel at -1000): **ramp skips a cancelled press** (a START cancelled before the ramp hears it starts no streak); **ramp rises** (mining posted as `LeftClickBlock` START and ticks: the step reaches 2 within `ramp_ticks`, and the server's dig speed on stone is twice the base); **ramp off the hand** (another item held: the modifier kept for the margin and then gone, the step kept); **ramp falls guarded** (mining stopped: after `grace_ticks` the client's copy is 1 at once while the server's step and the modifier hold for the margin, then both fall); **ramp worn** (with the tool's last point at stake the per-block cost is refused and the step is held at `worn_max_multiplier`); **burst starts** (a press starts the run, the cooldown is duration plus cooldown, the activation cost is taken, the dig speed is 4 times); **burst on its tool only** (the stack replaced by the server with one that does not carry it: the modifier kept for the margin, then gone; the pickaxe back: 4 times); **outside survival** (a change to creative: every Knack modifier off at the next tick); **burst margin** (between the stated end and the run's own end still 4 times; after it, `RAN_OUT` and base speed).
- **K5, the timed strike** (`k5_knack_timed_strike.js`; stand-in `k5_player`; knack `faetouched:k_strike` (period 8, window 2, `max_hardness` 5, strike cost 1), on `faetouched:k_pick`): **on** (a press starts the mode and a running timed input `knack:timed_strike` that suppresses mining, beat 8 and 2, data with the colours); **applies** (with an iron pickaxe stone yes, dirt no for the tool, bedrock no; with a diamond pickaxe, the right tool for obsidian, obsidian no for the hardness limit alone and stone yes); **engaged** (another item held: no); **suppressed** (`LeftClickBlock` START cancelled on stone, not on dirt); **hit breaks** (a hit handed to Heddle's server checks at stone on the beat breaks it and wears the pick by 2, the strike's 1 and the game's 1); **would break** (one point left: the stone stays and nothing is taken); **off** (a second press ends the mode `ACTIVATED_AGAIN` and the input).
- **A run without the switches** stays clean: K4 and K5 say skipped, no file is generated, nothing is logged by Knack beyond its one line.

**Only the author can see** (testing.md, section 4, filled at the end): how the ramp feels; the burst's timer and cooldown on the HUD; no block flickering back at a burst's end or a ramp's fall, nor when switching tools mid-burst; the beat's sound, also with another item held; the cue on the looked-at face, fading blue, gold in the window, red on a miss; a strike breaking at once, a miss doing nothing else; dirt mined plainly with the strike on.

## 6. Mutants for the behaviours

`tools/suite.js mutants` puts every breach into one copy and expects the jar check to name each; a breach that a test catches fails the build itself, so behaviours cannot join that list (and section 10 of the sketch keeps segments out of `suite.js`). So a small runner of its own, `tools/knack-mutants.js`: for each mutant it copies `suite/`, applies one replacement (which must occur exactly once), runs Knack's tests alone, and requires a failing test whose name it states. The planned breaches: the guard allowing a rise (the `min` dropped); a client outside survival allowed its speed; the server's margin after a knack leaves the hand dropped; the ramp's grace off by one; the cap ignored, and the cap lifted by the same tool; the burst's watcher playing `end` for a stop; the server playing `end` inside the margin; the strike's `applies` ignoring the hardness limit. (The server reading its modifier from the server's view rather than the client's copy is Knack's own `KnackView`, which the core's `StateTest` pins; K4's "ramp falls" row sees it on the server.) Run with the final checks; about 20 s each.

## 7. Order of commits

1. This plan (both items).
2. B-125: the speed pieces (`SpeedModifiers`, `SpeedGuard`, `SpeedGuardClient`), the ramp and its client half, with tests, its settings schema and its page.
3. B-125: the burst and its client half, with tests, schema and page.
4. B-125: K4, with its IDs on main first (a bookkeeping commit of `reference/dumps/extra-ids.txt`, merged in).
5. B-126: the strike, its handler and its client half, with tests, schema and page.
6. B-126: K5 (its IDs on main first).
7. Both: the behaviour mutants' runner, testing.md's sections, typings checked (the script side gains nothing: no new script object), and any page still naming the stubs (`docs/behaviours.md`'s section "The client is never the faster side" was rewritten for "Guard the drop" with the review fixes).
8. Both: Knack 0.2.0 (`gradle.properties`, the README's change list, the pages and tests that name the version). The sketch's section 10 kept segments off the version and the change list (P10: done after both merge); this session's brief from the plan's session orders it instead ("when both segments are in, raise Knack to 0.2.0 in one commit"), since one session builds both.

Bundled review fixes go between, as the queue returns them.
