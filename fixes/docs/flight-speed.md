---
title: "Faetouched Fixes: How Fast One Flies"
summary: "flight_speed_limit: a slower pace for every glide, and the most ahead, down and up. Its settings and command, where it reaches in, and what a server checks."
kind: reference
status: active
updated: 2026-12-30
covers:
  - fixes/src/main/java/net/faetouched/fixes/fix/flight/**
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/GlideMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/GlideCheckMixin.java
  - fixes/src/main/java/net/faetouched/fixes/mixin/minecraft/RocketPullMixin.java
  - fixes/src/faultmod/java/net/faetouched/faults/Guest.java
  - minecraft/config/faetouched_fixes-server.toml
depends_on:
  - fixes/docs/architecture.md
---

# How Fast One Flies

`flight_speed_limit` (both sides) holds every player who glides: on Icarus' wings, on an elytra, on whatever else opens the game's own gliding. It does nothing to walking, creative flight, the hang glider and the jetpack, which are not that kind of flight. Why there is a limit, the figures it rests on and what was weighed: [the design](../../reference/research/2026-12-30-flight-speed/README.md).

## Two Parts

1. **The pace.** Gravity in a glide, the pull of wings and the pull of a rocket are all cut by one share. A glide cut so keeps its shape: the same angles, the same swing out of a dive, only slower. It is the rule by which [small players](small-players.md) fly.
2. **The limit,** for whatever goes beyond that: a long dive, wings opened in a fall, a dash of some mod. It has a figure ahead, one down and one up, and lies on an ellipse between them, so no slant is faster ahead than level flight.

**No wall.** From three quarters of the limit on, one gains less and less speed. What is over the limit goes by a twentieth in each tick. No push lifts anybody over it, but who brings speed along from a fall keeps it for a moment: 78 blocks a second are 23 after a second and a half. (In the pack a fall seldom gets that far: the first press in the air is Wall-Jump's second jump, which ends it.)

**A small player** is held by the same figures, times the gravity that is left to them (`SmallPace.air`): the same flight, a quarter as fast at Dwindle's sizes.

## The Numbers

They stand in `config/faetouched_fixes-server.toml`, made at the first start. Speeds are blocks a second.

| Setting | Ships as | What it is |
|---|---|---|
| `flight.speed` | 12.6 | How fast Icarus' wings hold their height, and with it the pace of every glide; 25.2 is the game's own |
| `flight.level`, `dive`, `climb` | 20, 30, 8 | The most ahead, down and up; 1000 is as good as none |
| `flight.begins` | 0.75 | From which share of the limit the air begins to hold |
| `flight.loses` | 0.05 | Which share of what is too much goes in a tick |
| `server.patience` | 5 | Seconds of flight that may arrive at once, after a connection stood still |
| `server.spare` | 1.1 | How much faster than the limit somebody may be for good |

**`/faetouched_flight`** (operators) lists `speed`, `level`, `dive` and `climb`; `/faetouched_flight speed 10` changes one, and `back` sets the four as they ship. The rest is for the file alone.

**A change holds at once for everybody,** by the command or in the file, and stays after a restart. NeoForge hands a settings file to players only as they join, so the mod sends the numbers itself, then and at each change (`FlightSettings`, `FlightMessage`). A player's game goes by what it was sent and never by its own file. If it was sent nothing, because the server doesn't have the fix, flight there is the game's own.

**The pace is `speed` as a share of 25.2,** which is how fast wings fly at one's own height with the push that `icarus.jsonc` gives them (`wings_speed` 0.0125). With another push, that number in `FlightNumbers` is wrong until it is worked out again.

**With the figures as they ship** (the author's, 2026-12-30), Icarus' wings with forward held: 12.6 a second holding their height, 19.9 looking straight ahead (sinking 1.4), 30 straight down, 7.8 up. An elytra: 15.1, sinking 1.5. So a plain glide already reaches the limit ahead: more `speed` alone makes only level flight faster, and [new land keeps up to a little over 20](../../reference/research/2026-12-30-flight-speed/README.md#how-fast-new-land-is-made).

## Where It Reaches In

| Class | What it does |
|---|---|
| `GlideMixin` (`LivingEntity.travel`) | Cuts the gravity of a glide, and holds the speed right before the step is made. Every mod pushes at some other moment of the tick, so whatever they gave is in it by then |
| `RocketPullMixin` (`FireworkRocketEntity.tick`) | Shortens the look that a rocket pulls along |
| `GlideCheckMixin` (`ServerGamePacketListenerImpl.handleMovePlayer`) | Sets back who outflies the limit |

Icarus, Aileron and Wall-Jump push from code of their own. The fixes that fit them to small players ask `Flight.push`, which is the share by size times the pace, so a new mod with a push of its own needs the same line. A push that nobody has cut still ends at the limit.

## What Holds on a Server

A player's own game decides where they fly; that is so in Minecraft itself, whose only check lets a glider go 17 blocks a tick. Here the server weighs each step against the limit and takes it from an allowance that time fills again. So it judges the average: late steps may arrive together, and a fast fall may be flown out. Whoever has used it up is put back where they were, with a line in the log. The owner of a world opened to others is trusted, as the game does.

## Tested

- `AirBrakeTest` flies the game's own formulas: the figures above, no settled flight over the limit from any look, a fall that is slowed little by little, and 210 swinging flights that the server's allowance never refuses. `FlightAllowanceTest`: who flies twice as fast comes no farther, and a connection that hung is forgiven. `FlightNumbersTest`: the numbers arrive as they were sent, and what isn't allowed is as it ships.
- `node tools/fixes-server.js --only flight` (part of the job `rows-fixes`): on a bare server a guest is sent the numbers as they join, each change by the command and by the file while they are in, and nothing else; after a restart the last ones hold.
- [The hidden game](../../prototypes/truly-tiny/README.md), `--flight`: real wings, elytra and rocket, at full size and tiny, against `speeds.js`; the limit alone; and a cheating player on a server that takes them for a guest. Those flights were at 0.4 of the game's own pace; at the half that ships now none was flown. `--numbers`: the player's own game goes by what the command sets, while they are in and after they come back.

**Remove when:** Icarus gets a speed limit of its own that covers dives, or the pack flies some other way.
