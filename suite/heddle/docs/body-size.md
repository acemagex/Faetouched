---
title: "Heddle Body Size"
summary: "BodySize: what a length, a pace or a push is for a body smaller than normal, worked out the same way on both sides."
kind: spec
status: active
updated: 2026-12-28
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/api/BodySize.java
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

**Between the sizes** a factor follows a power of the size: `factor(f, s) = s ^ p`, with `p` so that it is `f` at 1/16. So one number chosen for the smallest body serves every size, without a jump at 1.

Dwindle works a small player's whole movement out this way.
