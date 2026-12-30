---
title: "Heddle Activities & Player Clock"
summary: "Player activity arbitration, claim exclusivity, priority bands (0-9, 10-19, 20-29), lifecycle rules, and logout-paused player clock."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/activity/**
depends_on:
  - suite/heddle/docs/architecture.md
---
# One arbiter of what a player is doing (0.7.0)

For mod authors. `HeddleApi.activities()` keeps, for each player, the set of things they are doing that could exclude each other or must end at moments in their life: a running knack, a knack's strike mode, a stint's session. A mod registers **kinds** of activity with their rules, **begins** activities, and is **told** what the arbiter pauses, resumes and ends. The arbiter also keeps **the player's own clock**. The design record is `api-sketch-0.7.md`, section 5.

## What the arbiter owns, and what stays yours

| The arbiter owns | Your mod keeps |
|---|---|
| Which activities run: kind, key, paused or not, when begun, when it ends, an anchor | What each one means: charges, cooldowns, scores, a target's lock |
| Conflicts: claims, priorities, refusal, pause and resume | Deciding to begin, and to end early |
| What death, logout, travel, leaving survival, a reload and the end time do | Saving your own state (your own `PlayerData`) |
| A session's idle and distance time-outs | Saying it is still active (`touch()`) |
| Real players, and a mod's own [`Worker`](#workers): never a machine's stand-in player | Whether your feature runs at all for that player |
| The player's own clock | Writing your times on that clock |

## Registering a kind

```java
modBus.addListener(RegisterHeddleEvent.class, e -> e.activityKind(STRIKE_MODE,
        ActivityRules.builder()
                .claims(Set.of(Claims.ATTACK, Claims.BEAT)).priority(10).whenOutranked(WhenOutranked.PAUSE)
                .onLogout(Keep.KEEP).onChangeDimension(Keep.KEEP).onDeath(Keep.END).onReload(Keep.END)
                .survivalOnly().oneAtATime()
                .build(),
        new StrikeListener()));
```

| Rule | Default | Meaning |
|---|---|---|
| `priority(n)` | 0 | Higher outranks lower on a shared claim (bands below) |
| `claims(names)` | none | What it claims; two running activities with a name in common conflict. `Claims.ATTACK` (ordinary mining on the blocks it applies to), `Claims.BEAT` (the player's one beat), or names of your own |
| `whenOutranked(PAUSE or END)` | `PAUSE` | What it does when a higher one claims what it claims |
| `onDeath`, `onLogout`, `onChangeDimension` | `END` | `KEEP` keeps it (a kept activity is saved, and comes back at login with `restored`) |
| `onReload` | `KEEP` | What a `/reload` of the server's data does |
| `survivalOnly()` | off | Refused unless the game mode is exactly survival (not adventure); ended on leaving it |
| `idleTicks(n)` | none | Ended when not touched for this many ticks of the player's clock |
| `maxDistance(blocks)` | none | Ended when the player is farther than this from the anchor, or in another dimension |
| `oneAtATime()` | off | Only one activity of this kind per player, whatever its key |

`idleTicks` and `maxDistance` are the kind's usual limits: one activity may have its own (below).

A kind's ID is in your namespace; a second kind under one ID throws. Kinds are fixed after `RegisterHeddleEvent`.

### Priority bands: a rule for every suite mod

| Band | For |
|---|---|
| 0 to 9 | Activities that claim nothing |
| 10 to 19 | A knack's mode (`knack:mode` is 10); a held spell (`cantrip:channel`) |
| 20 to 29 | A stint's session (20) |

A mod outside these bands says why on its own page. The same bands rank [input claims](claims.md) (0.11.0).

**The use button, held (0.11.0):** `Claims.USE` (`heddle:use`) is the claim a stint's session and a spell's channel both make, so a stint begun mid-channel ends the channel (lower band, ends when outranked), never the other way. The arbiter ends a lower activity only when the two share a claim.

## Beginning and ending

```java
switch (HeddleApi.activities().begin(player, BeginRequest.of(BURST, knackId).endsAt(now + duration))) {
    case Begun.Started s -> { /* s.activity(); s.paused() and s.ended(): what it outranked */ }
    case Begun.AlreadyRunning a -> { /* that kind and key already runs */ }
    case Begun.Refused r -> player.displayClientMessage(r.reason(), true);
}
```

`begin` is refused for a machine's stand-in player (a `FakePlayer` that is no [`Worker`](#workers)), an unregistered kind, a survival-only kind outside survival, a one-at-a-time kind with another key running, and when a running activity of **equal or higher** priority claims a name it claims. Lower ones on a shared claim are paused or ended by their own `whenOutranked`. Activities that claim nothing never conflict, so any number run together.

- **An end time:** `BeginRequest.endsAt(clock)` ends it by itself, with `EndReason.EXPIRED`, when the player's clock reaches that time: no polling. A paused activity's end time still comes.
- **An anchor:** `BeginRequest.anchor(new ActivityAnchor(dimension, pos))`, for a session about a place (with `maxDistance`). Since 0.9.0 an anchor may instead follow an entity, `ActivityAnchor.following(entity)` (the distance is to the entity wherever it is in the player's level; an entity not there is as far as another dimension, so the activity ends `TOO_FAR`), or cover an area, `ActivityAnchor.around(dimension, box)` (the distance is to the box, 0 inside, so a long vein or a wide plot keeps its session wherever it is worked).
- **Its own limits (0.21.0):** `BeginRequest.idleTicks(ticks)` and `BeginRequest.maxDistance(blocks)` stand in for the kind's, for this activity alone (a big tree, a slow craft). They are saved with it.
- **Ending it yourself:** `activity.end()` (`EndReason.OWNER`). `activity.end("activated_again")` (0.21.0) hands your own word for why to your listener, in `ActivityChange.note()`; Heddle never reads or saves it. `HeddleApi.activities().get(player, kind, key)` finds a running one.
- **Touching it:** `activity.touch()` resets its idle time-out.
- **Resuming:** when an activity ends, paused ones resume, highest priority first and then in the order paused, as soon as nothing running claims a name they claim and no higher one that stays paused does. A paused activity of equal or higher priority still holds its claims, so a lower newcomer cannot slip in ahead of it. The time spent paused does not count against an idle time-out.

A handle stays valid until its activity ends or the player logs out, across a respawn; then `running()` is false and `touch()` and `end()` do nothing. An activity kept through logout comes back at login with a new handle, handed to `restored`. Server thread only. A machine's stand-in player has no activities: `get` answers empty for one, and `begin` refuses, even when it carries a real player's UUID (Create's deployer carries its placer's).

## Being told

```java
final class StrikeListener implements ActivityListener {
    @Override public void ended(ActivityChange c) { /* c.reason(): why; c.note(): your own word, if you ended it with one */ }
    @Override public void paused(ActivityChange c) { /* c.by(): what outranked it */ }
    @Override public void restored(ActivityChange c) { /* at login, a kind kept through logout */ }
}
```

Every method has an empty default. At login an owner is told, in order: the ends of what does not come back, then `restored` for each kept activity, then any `resumed`. `ActivityChange` carries the player now (a respawn makes a new player object), the activity, what outranked it, why it ended and the owner's note. A listener that throws is logged and the arbiter goes on. A listener may begin or end activities itself: what that changes is told at once, and a pause or resume still to be told that it has overtaken is left out, so the last word an owner hears is how its activity stands.

| `EndReason` | When |
|---|---|
| `OWNER` | You ended it |
| `EXPIRED` | Its end time came |
| `OUTRANKED` | A higher one claimed what it claims, and its kind ends rather than pauses |
| `DEATH`, `LOGOUT`, `CHANGE_DIMENSION` | Its kind ends at that moment |
| `GAME_MODE` | The player is not in survival, for a survival-only kind: on a change of game mode, at login (the game can set the mode with no event), and at the once-a-second check |
| `RELOAD` | A `/reload`, for a kind that ends on one |
| `IDLE`, `TOO_FAR` | A session's time-outs |
| `KIND_GONE` | Its kind is no longer registered (logged; no listener to tell) |

The list is fixed: a new reason comes only with a new major version.

**After a crash** no logout was seen, so the save may hold activities whose kind ends on logout: at the next login they end first, with `LOGOUT`, before the kept ones are restored. Leaving the End through the credits counts as a change of dimension.

## The player's own clock

```java
long now = HeddleApi.activities().clock(player);   // ticks spent in the world
```

The clock runs only while the player is in the world: it stands still from logout to login, and it is kept through death and travel. So a cooldown written as "ends at clock 13,100" counts down only while the player plays, and nothing has to be written every tick. It is kept as an offset over the game's time, and saved with the player at every save, so after a crash it resumes from the last autosave.

**On a client it is for display only** (a HUD timer, counted from the times your `PlayerData` holds). Nothing both sides must agree on, such as a break speed, may be worked out from it there: the client's game time is corrected only once a second.

## Seeing the running set

`HeddleApi.activities().list(player)` gives `ActivityView`s, on either side: the server's set, or on a client the copy the server last sent. The set is sent to its player only, whenever it changes.

## The saved forms

| Attachment | Form |
|---|---|
| `heddle:activities` | `{ format: 1, value: { entries: [ { kind, key, paused, begun, ends?, anchor? { dimension, pos, entity? (since 0.9.0, a UUID), area? (since 0.9.0, { min, max }) }, timed?, idle?, reach? (both since 0.21.0) } ] } }`, a `PlayerData` kept through death |
| `heddle:player_clock` | `{ format: 1, saved: <ticks> }`, the clock's value at the moment of the save, kept through death |

## Workers

A being that works as it was taught, such as a golem, needs hands that may hold an activity. **`Worker` (0.32.0) is the one stand-in player the arbiter takes.** It is a `FakePlayer` in survival, so every other mod sees a machine's stand-in, and any other `FakePlayer` is refused as before.

- Make one for each being, with a UUID of its own that is no real player's: the arbiter keeps activities by UUID.
- It is in no player list, has no client and is never ticked, so none of its activities ends by idling, by distance or by a change of game mode. Its mod sees to that.
- Call `dismiss()` when the being unloads or dies: its activities end as at a logout.
- Timed inputs and the unused right-click still refuse it: they judge a client, and it has none.
- It is not for machines. A machine that plays a player's part is what the arbiter keeps out.

## The test switch

`config/heddle-server.toml` (the instance's `config` folder; a copy in a world's `serverconfig` folder overrides it for that world; the 0.7.0 pages said `serverconfig/`), `[debug] allow_fake_players` (default `false`): lets a `FakePlayer` begin activities, for the test world's headless rows. Leave it off in play. The JVM property `-Dheddle.test=true` (the headless tool's `--jvm-prop heddle.test=true`) does the same whatever the file says, and also registers four test kinds: `heddle:test_low` (priority 10, claims `heddle:attack`, survival only, kept through logout) and `heddle:test_high` (priority 20, the same claim, ends when outranked), for the test world's H14 (`docs/testing.md`), `heddle:test_timed` and `heddle:test_session`; a server started without it has none. Since 0.14.0 the switch set in the game (`/heddle test on`, `local/heddle-test.json`, read at launch) registers the test kinds too, but never lets fake players begin activities: only the property and `allow_fake_players` do that.
