---
title: "Cantrip Data Formats: Enemies & Displays"
summary: "Schema-validated JSON formats for Cantrip enemy Kinds, Types, Species, break displays, and resistance displays."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/cantrip/schemas/kind.schema.json
  - suite/cantrip/schemas/type.schema.json
  - suite/cantrip/schemas/species.schema.json
  - suite/cantrip/schemas/*_display.schema.json
depends_on:
  - suite/cantrip/docs/enemies-and-break.md
---
# Cantrip Data Formats: Enemies & Displays

## A Kind: `data/<namespace>/cantrip/kind/<path>.json`

What a creature is immune to. A creature has one Kind, or none if no file names it. Needs a tag of kind `creature_kind` under the same ID.

<!-- schema: cantrip_kind -->
```json
{ "format": 1, "entities": ["minecraft:silverfish", "#minecraft:skeletons"], "priority": 0, "immunities": { "cantrip:poison": 100 }, "triggers": [] }
```

- `entities`: entity type IDs, checked against the game, or entity type tags with a leading `#`, not checked. They count for a creature no Species names.
- `priority`: which Kind an entity type has when two files name it: the higher, then the lower ID (default 0).
- `immunities`: an element ID to a whole percentage that **stands in place of the creature's whole resistance** to it, its Types' and its statuses' included. 100 is immunity, past 100 heals, less than 100 fixes it there. Only a break gets past one: 100 counts as 50 while the creature is broken.
- `triggers`: what every creature of the Kind does in answer to an event. There is no spell behind them, so a damage piece names its `element` and `amount`, and a heal its `amount`. A creature's reactions have a budget of their own (`creature_tick_budget`) and never spend a player's.

**A creature's Physical is held at 99** (the settings `physical_ceiling` and `physical_elements`), so a weapon always gets through.

## A Type: `data/<namespace>/cantrip/type/<path>.json`

Weaknesses, resistances and reactions. A creature may have any number, and their resistances add. Needs a tag of kind `creature_type` under the same ID.

<!-- schema: cantrip_type -->
```json
{ "format": 1, "entities": ["minecraft:ravager"], "resistances": { "cantrip:lightning": -50 }, "statuses": [], "triggers": [] }
```

- `entities`: as a Kind's.
- `resistances`: an element ID to a whole percentage, -1000 to 1000, or to a Heddle quantity read for the creature.
- `statuses`: statuses a creature is given when it first joins the world, each for as long as its own file says.
- `triggers`: as a Kind's.

## A Species: `data/<namespace>/cantrip/species/<path>.json`

The whole answer for its entity types: a Kind's or a Type's own `entities` are not asked about them. Needs a tag of kind `species` under the same ID.

<!-- schema: cantrip_species -->
```json
{
  "format": 1,
  "entities": ["minecraft:iron_golem"],
  "kind": "cantrip_test:k2", "types": ["cantrip_test:y1"],
  "resistances": { "cantrip:holy": 10 },
  "break": { "share": 10, "window": 100, "lockout": 100 },
  "clarity": { "cantrip:immobilize": 200 }
}
```

- `entities`: entity type IDs, checked (required, at least one), never a tag. One Species for each entity type.
- `kind`: its Kind (required). `types`: its Types.
- `resistances`: its own, added to its Types'.
- `break`: its meter's `share` of its maximum health in percent, the `window` it stays broken and the `lockout` after it in ticks, each in place of the server's setting (`break_share` 25, `break_window` 100, `break_lockout` 100).
- `clarity`: a control group to the ticks it stays clear of that group after a hold, in place of the clarity's own.
- `statuses`, `triggers`: as a Type's. A permanent status with `blocks` makes it immune to a group of holds.
- `behaviours`: how it acts, each `{ "behaviour": id, ...its settings }`. Read and kept; nothing acts on them yet.

## A break display: `data/<namespace>/cantrip/break_display/<path>.json`

How a break meter shows on its creature. One for the pack; the slice has none.

<!-- schema: cantrip_break_display -->
```json
{ "format": 1, "steps": 4, "on_fill": [], "on_break": [], "on_end": [] }
```

- `steps`: how many equal steps it shows in (default 4).
- `on_fill`: a Heddle outcome run on the creature when its fill crosses a step, with the number `cantrip:break_step`, never at each hit.
- `on_break`, `on_end`: outcomes run when it is broken and when that ends.

## A resistance display: `data/<namespace>/cantrip/resistance_display/<path>.json`

How a creature's resistance to an element is shown to the player. The slice has none; the first playable staff uses them.

<!-- schema: cantrip_resistance_display -->
```json
{ "format": 1, "element": "cantrip:fire", "show": [] }
```

- `element`: the element file.
- `show`: a Heddle outcome run to show the resistance (here an empty sequence; a pack writes its own).
