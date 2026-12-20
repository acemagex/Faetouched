---
title: "Knack Behaviours & Registration API"
summary: "Architecture of Knack Java behaviours, context objects, client-side break-speed drop guarding, and RegisterKnackBehavioursEvent."
kind: spec
status: active
updated: 2026-12-20
covers:
  - suite/knack/src/main/java/dev/acemagex/knack/api/**
---
# Writing a behaviour

A **behaviour** is what a knack does, written in Java by a mod; a pack's knack files name it with their own numbers ([knack files](knack-files.md)). Knack's own are `knack:ramp` and `knack:burst` (Tempo striking (`knack:timed_strike`) left Knack in 0.4.0 (B-181, the author, 2026-12-13); its code, data, tests and page are kept in [suite/archive/tempo](../../archive/tempo/README.md).). A behaviour implements `KnackBehaviour<S>` (`dev.acemagex.knack.api`), where `S` is its own settings record, and is registered once at startup:

```java
modBus.addListener(RegisterKnackEvent.class, e ->
        e.behaviour(ResourceLocation.fromNamespaceAndPath("mymod", "pulse"), new PulseBehaviour()));
```

The ID is in the registering mod's namespace; a second behaviour under one ID throws; behaviours are fixed after the event. **Every hook takes one record**, so a field can be added later without changing your code, and the interface only ever gains `default` methods.

## The spec, and the settings

`spec()` is read once, at registration:

| `BehaviourSpec` | Meaning |
|---|---|
| `activation` | `NONE` (never activated: the right-click is left to others), `START` (activation starts a run that ends by itself), `TOGGLE` (activation switches a run on, the next one off) |
| `running` | `PLAIN` (Knack's `knack:run` activity: claims nothing, any number side by side) or `MODE` (`knack:mode`: claims Heddle's attack and beat at priority 10, paused by a stint's session); only for `START` and `TOGGLE` |
| `costs` | The `when`s a knack file may cost it at (`ACTIVATION`, `BLOCK`); a file costing it elsewhere is refused |
| `sounds`, `cues` | The keys its knack files' `sounds` and `cues` may hold |
| `passive` | Whether it may sit in a passive slot; by default only a behaviour that is never activated |

`settings(SettingsRead)` reads the knack file's `"settings"` object on **both sides**: the client reads the same JSON the server accepted. It must answer the same on both and act on nothing. Refuse with a message that names the setting; Knack adds the knack's ID.

## The hooks

| Hook | Side | When |
|---|---|---|
| `activated(ActivationRequest)` | server | A real survival player right-clicked with the knack active, and Knack's checks passed (the stack still carries it, the cooldown is over, the activation cost would not break the tool). Start a run through `request.runs()`; answer `Started`, `Stopped`, `Ignored` or `Refused(reason)` |
| `breakSpeed(BreakSpeedQuery)` | both | Mining with a stack that carries the knack. Return the new speed; knacks on one tool are asked in slot order, each given the last one's answer. Multiply; never return 0 |
| `charge(ChargeQuery)` | server | A number for rules and scripts (Knack's quantity `knack:charge`) |
| `ended(KnackEnd)` | server | A run ended, with a reason from the fixed list below |
| `paused`, `resumed(KnackChange)` | server | An outranking activity (a stint's session) paused a run, or gave it back |
| `restored(KnackChange)` | server | At login, a run kept through logout came back with a new handle. Heddle has already restarted a mode's timed input: do not start another |
| `costRefused(KnackCostRefused)` | server | Knack did not take a cost because it would break the tool, and told the player |

### Runs, cooldowns, data

A run is a Heddle activity keyed by the knack's ID, so two tools with the same knack share it. `request.runs().start(OptionalLong.of(ticks))` answers `Started(run)`, `AlreadyRunning(run)` or `Refused(reason, by)` (Heddle's reason, naming what holds the claim). With a duration, the player plays to the **stated end**; Knack's activity ends `KnackRuns.MARGIN_TICKS` (10) later, which is the run's own end. A second `MODE` run ends the player's other unpaused mode first (`STOPPED`); a paused one means something higher holds the claim, and the refusal stands.

`KnackApi.running()` holds the rest, per player and knack, in Knack's `knack:state` (saved, kept through death, sent to that player only):

- a **cooldown**: `startCooldown(player, knack, ticks)`, `cooldownUntil`, `clearCooldown`;
- a small **data** compound: `updateData` for a **rise** (both sides at once), `fallData` for a **fall** the server decides (the client at once, the server a margin later). Knack clears every knack's data at death, at a `/reload` and on leaving survival; keep in it only what should not outlive those. Cooldowns are kept through all three.

`view(player, knack)` gives a `KnackView` on either side: the run, `cooldownLeft()`, `timeLeft()` (to the stated end) and `speeding()`.

### End reasons (a fixed list)

`ACTIVATED_AGAIN` (a toggle switched off), `RAN_OUT`, `DEATH`, `RELOAD`, `GAME_MODE` (the player left survival), `OUTRANKED`, `STOPPED` (by code, a command, a script, another mode replacing it, an outcome taking its knack off the tool, or an activation cost that could not be taken after it began), `GONE` (at login, its knack's file is gone or its behaviour no longer runs it this way: its behaviour is not told). The list changes only with a major version, so a switch over it needs no default.

## The client is never the faster side

The server accepts a client's "block broken" at 0.7 of its own progress, so a speed only the client has, above about 1.4 times, makes blocks pop back. So **a speed rises on the server first and falls on the client first**:

- Read a run through `query.view().speeding()`. On the server a run's speed lasts until the run's own end (the stated end plus the margin), and for the margin after any other end or pause; on a client it stops at the stated end by the client's clock. So the player gets the stated duration and the client always stops first.
- Read a level of speed (a ramp's step) through `query.view().data()`, raised with `updateData` and lowered with `fallData`.
- Never let the client's own clock start or raise a speed.
- A `MODE` behaviour sets no speed (0.1.0 and 0.2.0; a stint pauses a mode on the server first).

A behaviour that changes speed with a server-set attribute modifier instead (as the spike showed the game follows, and as Knack's own ramp and burst do) has the client follow the synced attribute, so every fall would reach the client one network delay after the server. The author's call (2026-12-10: "Guard the drop"): the fall is guarded, never accepted as a window. Knack's ramp and burst show how ([the ramp](ramp.md), [the burst](burst.md)):

- the server sets the modifier from **its** view, so a fall reaches it a margin late (Knack holds the server's data and `speeding()` for `MARGIN_TICKS`), and keeps a modifier for the margin after its knack leaves the held stack (the server may have replaced the stack before the client knows);
- the client divides each such modifier down to what **its** view allows, whatever is held (1 for a knack the held stack does not carry, and outside survival), in a `PlayerEvent.BreakSpeed` listener of its own, multiplying by 1 or less: Knack's composition asks only the held stack's knacks, so it cannot see a modifier left on the player.

A behaviour of another mod that uses an attribute modifier guards its fall the same way.

## The client half: an element in the HUD

A behaviour may draw one element in Knack's HUD piece (`knack:held`, one of Heddle's HUD pieces, so its place and scale are Heddle's `hud_offset` and `hud_scale`). Its client half implements `KnackClientBehaviour<S>` (`dev.acemagex.knack.api.client`, client code only) and is registered on the physical client, under the same ID and with the same settings type as its server half:

```java
modBus.addListener(RegisterKnackClientEvent.class, e ->
        e.behaviour(ResourceLocation.fromNamespaceAndPath("mymod", "pulse"), new PulseClient()));
```

Each frame, for each knack the held stack carries (active first), Knack asks `hudVisible(KnackHudQuery)` and, when visible, `hudWidth` and `hudHeight`; it lays the visible elements out left to right, 4 GUI pixels apart, and calls `renderHud(KnackHudFrame)` with the element's top-left corner. The query holds the local player, the knack's context and its `KnackView` as the client holds it. Nothing is drawn outside survival. Keep the four calls cheap. A client half that throws is logged once and left out of the HUD until the game restarts.

## The lifecycle, in short

| Moment | Runs | Cooldowns | Data |
|---|---|---|---|
| Logout, login | kept; restored at login with new handles (a mode's beat restarted by Heddle) | kept | kept |
| Death | ended (`DEATH`) | kept | cleared |
| A portal, the End's exit | kept | kept | kept |
| Leaving survival | ended (`GAME_MODE`) | kept | cleared |
| `/reload` | ended for players online (`RELOAD`); a run whose file was removed still ends through its behaviour | kept | cleared as a fall |
| The tool leaves the hand, goes in a chest, breaks | keeps running (a run is the player's) | kept | kept |
| A second tool with the same knack | shares the run | shares | shares |

See the public Java API in `dev.acemagex.knack.api` for exact method signatures.
