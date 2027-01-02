---
title: "Helve Surfaces: Parts and Presses"
summary: "How a mod puts parts in the world, when a click is out of date, how presses and holds run on the server, and what is checked first."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/helve/src/main/java/dev/acemagex/helve/api/**
  - suite/helve/src/main/java/dev/acemagex/helve/surface/**
depends_on:
  - suite/heddle/docs/scenes-picking-and-effects.md
---

# Helve Surfaces: Parts and Presses

A **surface** is one thing to work: a bench, a plot's edge, a point in the air. It has up to 48 **parts**, each with a box to look at. Its **owner** is your code.

```java
SurfaceId id = new SurfaceId(ResourceLocation.fromNamespaceAndPath("mymod", "bench"), pos);
SurfaceHandle bench = HelveApi.surfaces().put(level, id, Vec3.atBottomCenterOf(pos), List.of(Part.at("tool", new Vec3(0, 1.1, 0), 0.6, 0.2)), owner);
bench.changed(bench_part.showing(new PropModel.Item(stack)));   // something was laid down
bench.remove();
```

The owner is a `SurfaceOwner`. Only `look` and `used` must be written:

```java
SurfaceOwner owner = new SurfaceOwner() {
    public Look look(ServerPlayer player, String part) { return Look.words(Component.literal("Hold to work")); }
    public Answer mayUse(Use use) {   // default: Answer.YES
        return use.player().getMainHandItem().isEmpty() ? Answer.YES : Answer.no(Component.literal("Empty your hand first"));
    }
    public Hold hold(Use use) { return Hold.of(20); }   // ticks; default: Hold.NONE
    public void used(Use use) { if (use.phase() == Use.Phase.HELD) work(use.part()); }
};
```

- **Surfaces are kept in memory only.** A block entity puts its own as it loads and removes it when it is removed or unloaded. A surface without a block is put and removed whenever your code likes.
- **One surface for each kind and place.** Putting a second there replaces the first and ends the presses on it.
- **A surface for one player:** `put(player, id, …)` instead of `put(level, id, …)`. Nobody else is told of it, sees it or can work it, and an arrow sends nothing to it for them. Helve removes it when that player leaves the level or the server; `live()` then says no. It shares the IDs of all other surfaces, so two players need two places.
- **Boxes and poses are measured from the origin,** along the world's axes, and reach at most 16 blocks from it. The origin is at most 8 blocks from the ID's position. Anything farther is refused as you put it.
- **You may draw a part yourself:** leave its model empty (`Part.bare`). Helve then gives the box, the outline and the words.
- **With a mod that shows two dimensions at once** (Immersive Portals), a surface is drawn in its own level only, and can be seen through the portal. It is worked only by a player who is in that level.
- Players who have the surface's chunk are told of changes at the end of the tick, all of one surface's changes at once.

## When a Click Is Out of Date

Each part has a revision, and a press carries the one the player saw. If they differ, the press is refused with "It changed. Look again".

| Call | Use it for | Clicks on what was seen |
|---|---|---|
| `draw(part)` | the same contents looking different: warmth, a turn, a colour | still count |
| `changed(part)` | other contents: laid, lifted, finished, lost | refused |
| `drop(key)` | the part is gone; put back, it counts as changed | refused |

**Only you say what counts as a change.** Helve doesn't compare items, since data on an item may change with every blow. A change to one part leaves clicks on the others alone, and new words are no change.

An owner whose record is elsewhere (in a player's save, say) can put its surface right in `beforeUse`, which comes before the revisions are compared.

## A Press From Start to End

1. `beforeUse`, then the revision, then `mayUse`. A no shows its reason above the hotbar, or nothing if the owner has spoken already (`Answer.NO`).
2. `hold`: how long this press must last. It is asked before anything happens, so the press that lays a thing down doesn't also work it. If the part changed during these calls, the press is refused as out of date.
3. `used` with `PRESS`.
4. `used` with `HELD` when the time is full, after `mayUse` is asked again. `Hold.every(n)` counts again every `n` ticks while the button stays down.
5. `used` with `END`, exactly once for each `PRESS`.

**The server counts the ticks.** The client only says when the player let go or looked away, so it can't shorten a hold.

- **The press ends** when the player lets go, looks away, moves out of reach, dies, leaves or changes level, or when the part goes.
- **Only the hold stops** (the press goes on to its end) when either hand holds another thing (another item, or one of the same kind that isn't exactly alike), when somebody else changed the part, or when `mayUse` says no as the time is full. What the press itself changed, in the part or in the hands, doesn't stop it.
- **If your code throws,** Helve logs it once for each kind and call and goes on: `beforeUse` and `mayUse` count as a no, `hold` as none, `look` as nothing to show.

`Use.player()` is the live player: read both hands there, and take from them what the work costs.

## What Helve Checks First

| Check | Otherwise |
|---|---|
| A real player, alive, not a spectator | nothing happens |
| The surface and the part are there, and its chunk is loaded | nothing happens |
| The eye is within the player's block range of the part's box, plus 1 block | nothing happens |
| At most 40 messages a second from one player (letting go always counts) | the rest are dropped |

**Protected land is checked too:** before every `mayUse`, Helve asks the game whether the player may touch the surface's position at all (the spawn's protection, the world's border). If not, the player reads "This place is protected", and your code isn't asked. The game itself asks so only at a click on a block, and a click on a part is none.

**Claims are not checked:** ask in `mayUse`, where you can give the reason.

## What the Player Is Shown

`look` answers with at most three lines ([a page](looking-closer.md) holds more), and a ghost if something in the player's hand would fit. It is asked again about four times a second while the player looks, so it may depend on their hands or on the time.

- **Outline:** the part under the crosshair gets Heddle's outline. Only the right button is taken: the left one still reaches the world, except on an [arrow](sending.md).
- **Ghost:** a pale copy of the held thing, at the part's own pose.
- **Words, once the station is accessed** (0.8.0): from the player's click on it, or from [looking closer](looking-closer.md) at it, until they have looked away for 3 seconds ([Heddle's rule](../../heddle/docs/station-words.md)). Whoever only looks past reads nothing. All surfaces that stand in one block are one station, and a click on that block beside its parts counts too. `speaksAtOnce()` lets a surface speak at a look: for what the player has called up themself and nobody else sees, such as Trellis' sockets. Your `look` is asked either way, since the ghost comes from it.
- **Where they stand:** beside the part, wherever it is seen, or beside the crosshair. The player chooses in Helve's settings (`words` in `helve-client.toml`); beside the part is the default. Either way they are drawn over everything in the world, so no ghost or glass covers them. A line too long for the screen wraps, so write each as one line and don't break it yourself.
- **Hold bar:** under the crosshair while a hold counts. It only shows the time; the server does the counting.

Letting go of the button, looking away or opening a screen ends the press.

**A part whose model fails to draw** (Heddle 0.24.1 or later) isn't drawn until it shows another model, but it can still be pressed. The other parts are drawn as before ([Heddle's rules](../../heddle/docs/scenes-props-and-drawings.md)).
