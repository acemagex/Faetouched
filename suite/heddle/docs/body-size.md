---
title: "Heddle Body Size"
summary: "BodySize: what a length, a pace or a push is for a smaller body. SmallBodies: who notices and harms whom between the tiny and the large."
kind: spec
status: active
updated: 2026-12-29
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/BodySize.java
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/SmallBodies.java
depends_on:
  - suite/heddle/docs/architecture.md
---

# Body Size

Since 0.30.0. Java only; scripts have no part in it.

The game's attribute `minecraft:generic.scale` changes a body's box, its eyes and its model. Everything a mod adds in blocks of its own stays full size: a spell that starts half a block before the eyes starts eight body widths away from a player of a sixteenth. `BodySize` is the one place that says what such a number becomes. It holds no state, and a body of normal size or larger keeps every number.

| Method | For | At 1/16 | At 1 and above |
|---|---|---|---|
| `of(entity)` | The size now, whatever set it; 1 for what isn't alive | 0.0625 | the size |
| `length(size)` | Offsets on or beside a body: where something starts, how far it hangs from the hand | 0.0625 | 1 |
| `factor(atSixteenth, size)` | Paces, pushes and reach, where true proportion isn't wanted | `atSixteenth` | 1 |

```java
final double size = BodySize.of(player);
final Vec3 start = player.getEyePosition().add(player.getLookAngle().scale(0.5 * BodySize.length(size)));
final double push = 0.4 * BodySize.factor(0.125, size); // an eighth at 1/16, evenly more up to 1
```

**Between the sizes** a factor follows a power of the size: `factor(f, s) = s ^ p`, with `p` so that it is `f` at 1/16. So one number chosen for a small body serves every size, without a jump at 1. Below a sixteenth the power goes on; whoever wants a pace to stop there asks for `Math.max(size, BodySize.SIXTEENTH)`, as Dwindle does.

Dwindle works a small player's whole movement out this way.

## Between the Tiny and the Large

Since 0.31.0, `SmallBodies`. A body is **tiny** at a quarter or less, whatever made it so. A mod that picks out a player, or strikes in a player's name by something other than the game's own damage, asks here, so that every mod gives the same answer.

| Method | What it says |
|---|---|
| `tiny(body)` | Whether a living body is tiny now |
| `overlooks(looker, them)` | Whether a creature passes a player over: a tiny player, before one that is larger and isn't in the entity type tag `heddle:notices_tiny`. The tag is empty; a pack adds its hunters |
| `harmless(from, to)` | Whether nothing that comes from one can harm the other: a tiny player and a living body that isn't tiny. A part of a creature counts as the creature |
| `brush(from, to, at)` | What such a hit is felt as. A player: the sound of a hit, a small push, no damage. A creature: nothing, and those near hear a blow without effect. At most once in ten ticks for each who is hit |
| `look(from, to, fluid, who)` | The ray for pointing at a block, which passes by a plant without a body that a tiny player's eyes are in. For everybody else the game's own |

**Why `brush` is not a hit of 0:** `Player.hurt` ends at an amount of 0, before its sound and its push, so the game's own snowball does nothing to a player.

The rules act only where somebody asks. Dwindle asks for the game's creatures and blows, Instinct for its senses, Cantrip for its spells, Pollard for its logs, and Heddle's picking for what the crosshair is on.
