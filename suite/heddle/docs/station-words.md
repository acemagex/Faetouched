---
title: "Heddle: When a Station Speaks"
summary: "Accessed: words at a station show from a click or a closer look until 3 seconds after the player looks away. One rule for every mod."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/client/Accessed.java
depends_on:
  - suite/heddle/docs/client-cues-and-hud.md
---
# When a Station Speaks (0.37.0)

Words that stand at every station somebody looks past clutter the world. So a station is silent until it is **accessed**: the player clicked it, or looks closer at it. Once they have looked elsewhere for 3 seconds its words go, and it is silent again. Looking back sooner needs no new click.

`Accessed<K>` (`api.client`) holds that rule and its time (`LINGER`, 60 ticks), so that no mod goes by a time of its own. `K` names a station, such as a `GlobalPos`. A mod keeps one for its own stations:

```java
private final Accessed<GlobalPos> accessed = new Accessed<>();

accessed.touch(station);                    // at a click, and while a closer look is on
accessed.tick(Optional.of(lookedAt));       // once each client tick
if (accessed.at(station)) draw(words);
accessed.clear();                           // the player left the world
```

- **What was last said stands on for those 3 seconds,** beside its part, on that part's side of the crosshair, and goes with it off the screen. Words of a part that is gone go at once.
- **It decides about words alone.** Outlines, ghosts of what would fit, marks and arrows are no text, and show at a look.
- **Either button counts as a click,** on the station's block or on a part of it. `InputEvent.InteractionKeyMappingTriggered` tells of both; Heddle cancels it where a pick volume takes the click, so a mod whose stations have such volumes listens for cancelled events too.
- **The player's own work is no exception.** Work goes on by clicks, so its words stand while it does.
- **Several stations can be in use at once:** whoever works at two by turns reads both.
- **An act's own answer** is not held back: a line over the hotbar after a click, or the name of the chip they have just chosen.

[Helve](../../helve/docs/surfaces.md#what-the-player-is-shown) and [Stint](../../stint/docs/words-beside-the-work.md) use it. Helve's page says how a surface speaks without being clicked.
