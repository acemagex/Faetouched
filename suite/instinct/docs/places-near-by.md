---
title: "Instinct: Places Near By, and Leading There"
summary: "How a creature finds a place by a rule or something the world hid, leads somebody there, and how its glow reaches what draws it."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/instinct/src/main/java/dev/acemagex/instinct/world/Spots.java
relates_to:
  - suite/instinct/docs/in-the-game.md
  - suite/instinct/docs/way-finding-air.md
  - suite/instinct/docs/writing-a-creature.md
---

# Places Near By, and Leading There

Since 0.34.0. Two facts give a place to go to, one task leads somebody there, and one aspect says how bright a creature glows.

## The facts `spot` and `find`

<!-- schema: none: two facts out of a tree -->
```json
"mud": { "type": "spot", "where": { "type": "predicate", "predicate": "mypack:deep_mud" }, "within": 48, "near": 16 },
"treasure": { "type": "find", "within": 48, "near": 16, "deep": 3, "structures": "mypack:worth_showing" }
```

| Setting | Of | What |
|---|---|---|
| `within`, `near` | both | no farther from the creature than this, and no nearer (0) |
| `where` | `spot` | a Heddle condition, asked about the lowest free block over ground or water, with the creature as its entity. The ground itself is one below: `"offsetY": -1` in a vanilla `location_check` |
| `deep` | `find` | blocks under the ground at which it still counts (3) |
| `structures` | `find` | the name of a structure tag, without a `#`. Left out, only chests count |

- **`spot`** looks at every second block of the ground. A patch only one block wide can be missed, and may be found the next time.
- **`find`** gives the ground over a chest or a barrel whose loot nobody has rolled yet, so one that the world made and nobody has opened: never a player's. Or it gives the near side of a building of the tag.
- **A building is known only by a chunk that is loaded** and in which it begins. The game's own search for the nearest one is never used: it can load or make land.
- **The place is always inside the [area](area.md)** of a creature that has one.
- **Which one it finds is chance,** and it keeps that one. It is dropped once the rule no longer holds there, the chest was opened, its land is unloaded, or it is too near or too far. So a tree that goes there keeps the place in its memory: `"set": { "goal": "treasure" }`.
- **In a world with a ceiling, such as the Nether, there is none.** Both go by the surface.

**What it costs.** It begins to look only when a door asks for the fact, so ask it last: `has(player) and has(treasure)`. It stands in the line of those who [look for a way](way-finding.md), out of the same sum of time, with one turn of 30 microseconds in a tick. So the answer takes a while, and until then there is no place: on a server with the whole pack that had just started, 6 to 18 seconds for a patch of mud of 5 by 5 blocks within 48. **A creature that needs the place the moment somebody comes asks before they come,** as the [Sheerie](../../../knowledge/world/creatures/sheerie.md) does. After a look in vain it rests for 200 ticks. What it has found is looked at again every 20 ticks.

Measured on 2026-12-30 (row `spot-cost`, by `testing/fly-cost.json`): a place takes 0.23 microseconds, those outside the area counted in, which no rule is asked about. Twenty creatures that look for what is nowhere take 3.4 microseconds of a tick together. A look over 48 blocks sees 2,401 places. Right after a server starts all is slower: some 30 microseconds a place, and the very first question took 5 milliseconds, once.

## The task `float_ahead`

`{ "type": "float_ahead", "of": "player", "toward": "goal", "by": 6 }`: goes before somebody to a place, for a creature that [flies](way-finding-air.md). The game refuses it for another.

- It is never more than `by` blocks ahead of them over the ground. Over the last 2 of those it slows, so before one who walks on it goes as fast as they do, up to its pace.
- Where they stand, it waits in the air. It never comes back for them: that is another state's business.
- If they are nearer to the place than it is, it comes up at its full pace.
- `going` and its doors are as with `go_to`: `arrived` over the place, `no_way` where it can come no nearer.

## The aspect `glow`

`"glow": 12`, or a text such as `"8 + min(gap, 4)"`: 0 to 15, rounded. Everyone who sees the creature is told, beside its clip, whenever the whole number changes. A state that says nothing of it glows 0.

**Instinct draws nothing.** What draws the creature asks `InstinctApi.glow(entity)`, on the server or on a player's computer.

## Tested

The rows `spot` (with `glow`), `find` and `leads` in `testing/rows.json`. Mud that is too near or outside the area, a chest that lies deep and one filled by hand are there too, and are never taken. All numbers are placeholders.
