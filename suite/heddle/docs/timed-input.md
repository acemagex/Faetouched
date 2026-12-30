---
title: "Heddle Timed Input"
summary: "Beat-based timed input sessions with real-time client frame judging, server rate bounds, and mining suppression."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/timed/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# Timed input

A **timed input** is a beat with an owner, a start and an end (Heddle 0.7.0; the design is [the 0.7 sketch](../../../knowledge/archive/suite-api-sketches/heddle/api-sketch-0.7.md), section 7). The client judges every fresh press of the attack button at a block the owner says it applies to, from the press's own time; the server bounds the hits, keeps every beat's result and hands them to the owner; while engaged, ordinary mining is suppressed on the blocks it applies to. Stint's beat (`stint:beat`) is built on it, as Knack's timed strike was until Knack 0.4.0 archived it.

## The pieces

| Side | Type | What it is |
|---|---|---|
| both | `Beat(periodTicks, windowTicks)` | one beat every period, a window either side (period at least 2, window below half the period) |
| server | `TimedInputSpec.of(beat)` | how it starts: `.beats(n)` ends it by itself after n beats; `.suppressMining()`; `.data(tag)`, the owner's small settings, sent to its client half |
| server | `TimedInputHandler` | the owner's server half: `engaged`, `applies`, `hit`, `results`, `ended` |
| server | `TimedInputs` (`HeddleApi.timedInputs()`) | `start(player, kind, owner, spec)`, `running(player)`, `all(player)` |
| server | `TimedInput` | the running input: `kind`, `owner`, `spec`, `startedAt`, `running`, `stop()` |
| server | `BeatResult(beat, kind, offsetTicks)` | `HIT`, `MISTIMED` or `NOT_PLAYED`; the offset (negative: early) is empty when not played |
| client | `TimedInputClientHandler` | the owner's client half: `engaged`, `applies`, `started`, `stopped`, `paused`, `resumed`, `tick`, `beat`, `judged` |
| client | `ClientTimedInput` (`HeddleClientApi.timedInput()`) | what the client knows: `kind`, `ownerKey`, `beat`, `data`, `paused`, `phase(partialTick)` |
| client | `new BeatCue(input, colours)` | a cue colour keeping time with the running input ([client](client-cues-and-hud.md)) |

Whatever else lights up on each beat (a scene, a HUD piece) takes its time from `phase(partialTick)`, never from the game time: the player's `cue_lead_ms` moves it, so a calibrated player sees the other out of step.

Both halves register under one ID, in the registering mod's namespace:

```java
@SubscribeEvent
static void register(RegisterHeddleEvent e) {
    e.timedInput(id("strike"), new StrikeHandler());
}

@SubscribeEvent                       // in a class under a client package, on the physical client only
static void registerClient(RegisterHeddleClientEvent e) {
    e.timedInput(id("strike"), new StrikeClient());
}
```

## Starting one

The owner is a running activity of that player ([activities](activities.md)) whose kind claims `heddle:beat` (`Claims.BEAT`), and `heddle:attack` too when the spec suppresses mining. It may hold one timed input; `start` answers empty otherwise, for a kind with no handler, and (with a warning in the log) when the owner's key is over 256 characters or the data over 60,000 bytes, which `heddle:timed_start` could not carry.

```java
Optional<TimedInput> in = HeddleApi.timedInputs().start(player, id("strike"), knackActivity,
        TimedInputSpec.of(new Beat(10, 2.5)).beats(8).suppressMining().data(colours));
```

Heddle keeps the spec with the activity (in its entry of `heddle:activities`), so it follows the activity:

- **Pausing** the activity (an outranking one began) pauses the input; the beats that fell go to `results`, and resuming starts a new run.
- **Ending** the activity ends the input with `OWNER_ENDED`.
- **A respawn or a change of dimension** restarts the beat on both sides under the same `TimedInput` (no `ended`): the old run's unresolved beats go to `results` as `NOT_PLAYED`, the new run counts the beats it had left and its numbers continue.
- **Logout** ends the input with `LOGOUT`; if the activity is kept through logout, the beats left are saved with it and a new run starts at login (a new `TimedInput`).
- `stop()` ends it with `STOPPED`; a counted input ends by itself with `COUNTED_OUT`, also at once when a resume or a restart finds every beat already fallen (no run of 0 beats is started).
- A new `heddle:timed_start` replaces, on the client, every run of the same kind and owner key (a running one hears `stopped` first), so a resume and a restart in the same moment (travel that ends an outranking activity) leave one run.

On every end, each beat not yet resolved goes to `results` as `NOT_PLAYED` before `ended`. A hit taken just before its beat falls counts as played: a pause, a restart or an end reports it as `HIT`, and the next run starts with the beat after it.

## How it runs

- **A run's first beat falls one period after its start,** on both sides, so a counted input of n beats has n beats to play (a press nearer the start than the first beat is not a strike), and the server ends it at the start + n periods + the window + the grace.
- **The beat lives on the client.** The client starts counting when `heddle:timed_start` arrives, on a clock of real time that stands still while the game is paused. The press time comes from the attack key's own input event (`InputEvent.MouseButton.Pre` or `InputEvent.Key`, with `System.nanoTime()`), not from the tick, which would blur it by 50 ms.
- **Judging:** the first attack the game makes after a fresh press (`InputEvent.InteractionKeyMappingTriggered` from `Minecraft.startAttack`), at a block for which `applies` holds, while `engaged`. The beat aimed at is the nearest; inside its window and not spent is a hit, sent at once (`heddle:timed_hit`); outside is mistimed, batched every 5 ticks (`heddle:timed_mistimed`). Every judged press spends its beat. A press at air, an entity or a block it does not apply to is not a strike and spends nothing.
- **The server's bound:** a hit is taken when the input runs unpaused, `engaged` and `applies` hold on the server, the block is in reach, its beat is above the last taken one and at most one ahead of the server's own count (since 0.9.0 counted on the player's clock or on real time from the run's start, whichever is further: on a server slower than 20 ticks a second the clock falls behind the client's beat, and before 0.9.0 a perfect player lost most hits of a long run, the test world's H21), and the input's bucket has a hit. The bucket holds `timed_input.burst` hits (default 3) and refills one per period × 50 ms × (1 − `timed_input.slack`) of real time (default 0.5), so a lagging server still takes honest bunched hits.
- **The server keeps the score:** `HIT` only for a hit it took, `MISTIMED` from the client's batches for a beat not hit and at most one ahead of the server's own count (as for a hit), `NOT_PLAYED` for every other beat once its window and `timed_input.result_grace_ticks` (default 20) have passed on the player's clock. `results` gets them in beat order, at most 20 a call. The client never writes the score; its `judged` is for feedback only (a miss colour, a sound).
- **Suppressing mining:** while engaged, at a block it applies to, the client cancels the attack key's interaction (no swing, no mining packet), first stopping a mine already under way; the server cancels `PlayerInteractEvent.LeftClickBlock` for `START` only, so an abort always reaches the server and the crack clears. Only the player object that holds the input is suppressed: a machine's stand-in answering the same UUID (Create's deployer answers its placer's) mines as always. Dirt under a pickaxe, any block with another item held (when `engaged` says no) and entities mine and fight as always. Holding another item stops the suppression and the cue but not the beat; its beats count as `NOT_PLAYED`.

## Config

`config/heddle-server.toml` (the instance's `config` folder; a copy in a world's `serverconfig` folder overrides it for that world; the 0.7.0 pages said `serverconfig/`), `[timed_input]`: `burst` (1 to 20, default 3), `slack` (0 to 1, default 0.5; 1 turns the bound off), `result_grace_ticks` (0 to 200, default 20).

## The payloads

| ID | Way | Carries |
|---|---|---|
| `heddle:timed_start` | server to client | wire number, kind, owner key, first beat's number, period, window, beats left (-1 for none), suppress, the owner's data, whether it resumes |
| `heddle:timed_stop` | server to client | wire number, paused or ended |
| `heddle:timed_hit` | client to server | wire number, beat, offset (the server refuses one that is not a number or outside the window), block, face |
| `heddle:timed_mistimed` | client to server | wire number, up to 64 beats and offsets |

Each run has its own wire number, so a message still arriving for an old run (before a restart or a pause) is dropped and a beat can never get two results.

## Testing

The server's half is the test world's H16 ([testing](testing.md)); the client's half shows only in a real game ([what to look at](testing.md#5-what-no-test-shows)), with `/heddle test timed` (registered only with the test switch on: `-Dheddle.test=true`, or `/heddle test on` and a restart).
