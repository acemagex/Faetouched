---
title: "Cantrip Data Formats: Enemies & Displays"
summary: "Schema-validated JSON formats for Cantrip enemy Kinds, Types, Species, break and resistance displays, and what Jade shows of a creature."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/cantrip/schemas/kind.schema.json
  - suite/cantrip/schemas/type.schema.json
  - suite/cantrip/schemas/species.schema.json
  - suite/cantrip/schemas/*_display.schema.json
  - suite/cantrip/schemas/rules.schema.json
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
  "clarity": { "cantrip:immobilize": 200 },
  "behaviours": [
    { "behaviour": "cantrip:turn_aside", "chance": 50, "elements": ["cantrip:fire"], "arc": 120 },
    { "behaviour": "cantrip:blink_away", "cooldown": 100, "range": 8 }
  ]
}
```

- `entities`: entity type IDs, checked (required, at least one), never a tag. One Species for each entity type.
- `kind`: its Kind (required). `types`: its Types.
- `resistances`: its own, added to its Types'.
- `break`: its meter's `share` of its maximum health in percent, the `window` it stays broken and the `lockout` after it in ticks, each in place of the server's setting (`break_share` 25, `break_window` 100, `break_lockout` 100).
- `clarity`: a control group to the ticks it stays clear of that group after a hold, in place of the clarity's own.
- `statuses`, `triggers`: as a Type's. A permanent status with `blocks` makes it immune to a group of holds.
- `behaviours`: how it answers spells and blows (since `0.11.0`), below.

### Behaviours

They are asked in the file's order, and the first that does something is the answer. Each has:

- `behaviour`: its ID (required). One that no mod registered is refused with its file.
- `chance`: in percent, rolled each time it might answer (1 to 100; 100).
- `cooldown`: ticks it rests after an answer (0). One that found no way to answer does not rest. Rests are not saved.
- `elements`: it answers a spell of any of these, those its pair adds among them (all). A blow that is no spell's is of `cantrip:physical`.
- `when`: a Heddle condition of the creature, such as not `cantrip:broken`.
- `show`: a Heddle outcome, run on the creature as it answers: a sound, an effect.
- `include_periodic`: whether the pulses of a status, a zone and a pool count as blows (`false`).

Its other keys are its own settings:

| ID | Answers | What it does | Settings |
|---|---|---|---|
| `cantrip:turn_aside` | A spell's bolt, before it strikes | The bolt goes on another way, to the left or the right, still its caster's. It can strike others, and never this creature again. Lines, bursts, zones and pools are not turned | `arc`: how wide the side is that turns bolts, in degrees about the way its body faces (1 to 360; 360). `angle`: how far a bolt is turned (1 to 180; 90; 180 sends it back) |
| `cantrip:blink_away` | A blow by anyone that hurt it and did not kill it, at the end of that tick; all of one tick are one blow | It stands at once at a free, dry place on the ground, to the far side of who struck (a summon, not its owner, for the summon's own blow). With none in 16 tries it stays | `range`: how far at most, in blocks (2 to 32; 8). `least`: how far at least (1 to `range`; half of it). `tells`, `tells_for`: see the border below |

A player's summon has no Species, so it answers nothing.

**The border with Instinct.** A behaviour answers what Cantrip sees done to a creature, at once, and is over within the tick. Where a creature walks, whom it hunts and what it does next are its goals' or its Instinct tree's.

No behaviour moves a creature that an Instinct tree drives. `blink_away` tells the tree a word instead: `tells` (small letters, digits and underscores), for `tells_for` ticks (20 to 1200; 40), and then takes it back, over a save too: from one that no tree drives at that moment, once a tree does. The creature does not blink: the tree reads the word in a `told` fact and does what it has for it, such as another state, a run or a clip. The fact holds for the whole of that time, so a tree should leave such a state by a time or a cooldown of its own. With no `tells` nothing happens, and the next behaviour in the list is asked. Without Instinct no creature is driven, and it blinks.

A Java mod adds its own in `RegisterCantripEvent.behaviour(id, …)` ([architecture](architecture.md)).

## A break display: `data/<namespace>/cantrip/break_display/<path>.json`

How a break meter shows on its creature. One for the pack; the slice has none.

<!-- schema: cantrip_break_display -->
```json
{ "format": 1, "steps": 4, "on_fill": [], "on_break": [], "on_end": [] }
```

- `steps`: how many equal steps it shows in (default 4).
- `on_fill`: a Heddle outcome run on the creature when its fill crosses a step, with the number `cantrip:break_step`, never at each hit.
- `on_break`, `on_end`: outcomes run when it is broken and when that ends. The meter empties at the end without crossing a step, so `on_fill` does not run: a display that shows `cantrip:break_step` must set its number back to 0 in `on_end`.

## Rules for the break and for statuses

Cantrip gives Heddle these words, so any mod's or pack's rules can use them (0.6.0). Both ask about the context's creature or player.

<!-- schema: cantrip-rule -->
```json
{ "type": "if", "condition": { "type": "cantrip:broken" }, "then": { "type": "cantrip:give_status", "status": "my_pack:dazed" } }
```

- `cantrip:broken` (a condition, no settings): whether it is broken now. False for a player, who has no meter, and for a creature Cantrip never met.
- `cantrip:give_status` (an outcome): gives it the `status` (required), for the status's own time. The rules are a spell's: a hold takes on nobody who is held, clear of its group, or spared (creative, invulnerable, `#cantrip:spared`). **A stun is a status that holds:** `"controls": ["root", "silence"]` in both groups. It holds a player as it does a creature, so its `duration` is how long they lose control. `root` stops walking, flying and jumping, not blows: what else a creature may do is for its own behaviour to ask.
- A status given by an outcome that Cantrip runs (a trigger's `cantrip:outcome`, a status's `show`, a break display's `on_fill` and `on_break`) is one step deeper in that chain, so one that gives itself ends at `max_depth`. One given as a break ends begins a chain of its own.
- A status given by any other rule is the rule's `actor`'s, when that is another player than its bearer; else its bearer's own. A pulse that deals damage hurts nobody through their own status, so with no actor it needs `"hits_caster": true`.
- A hold that ends is clear before its `on_end` runs: nothing its end gives can hold them again at once.

## A resistance display: `data/<namespace>/cantrip/resistance_display/<path>.json`

How a creature's or a player's own resistance to an element is shown: Cantrip runs the pack's outcome with the number, and the pack writes it where players see it. One file for each element at most.

<!-- schema: cantrip_resistance_display -->
```json
{ "format": 1, "element": "cantrip:fire",
  "show": { "type": "qualia:set_quale_from_number", "quale": "my_pack:fire_resistance", "carrier": "entity", "number": { "type": "cantrip:resistance" } } }
```

- `element`: the element file.
- `show`: a Heddle outcome, run on the creature. Inside it the quantity `cantrip:resistance` (no settings) is the resistance; anywhere else it is 0.

**The number is the creature's own:** the element's default, its Types' and Species' values, its Kind's immunity, and what a player's staff gives, held at the player ceiling. Its statuses are left out, since each shows itself and ends, and a break changes nothing.

**When it runs:**
- As a creature comes into a level: for each resistance that is not 0, and at 0 for one last shown as something else. Most creatures resist nothing and cost nothing.
- As a player comes into a level: for every element with a file.
- When another staff, or another frame or wood, makes a player's resistance another number: for that element.
- After a reload: for every creature in a loaded level, as when it came.

What was last shown is kept with the creature (`shown` in its `cantrip:statuses`), so a file that takes a resistance away also clears it on creatures saved before.

## What Jade shows

With Jade installed (optional, 0.8.0), looking at a creature shows its Kind, what it resists and is weak to **at this moment**, its statuses and a break counted, and its break meter in percent or the seconds it is still broken. The server works it out each time Jade asks. It is one switch in Jade's plugin settings (`cantrip:creature`). A pack that also shows resistances through displays says the same thing twice for a creature nothing has touched: leave one of the two out. Of a spell's zone or pool, or a caster's wind-up, Jade says nothing: it names what stands behind it.

A name is the translation of `cantrip.kind.<namespace>.<path>` or `cantrip.tag.<namespace>.<path>`, else the ID.
