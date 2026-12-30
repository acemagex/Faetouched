---
title: "Knack Data Formats: Knacks & Tool Types"
summary: "Schema-validated JSON formats for data/<ns>/knack/knack/ and data/<ns>/knack/tool_type/ files, slots, and activation costs."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/knack/schemas/knack.schema.json
  - suite/knack/schemas/tool_type.schema.json
depends_on:
  - suite/knack/docs/behaviours.md
---
# Knack files and tool types

A pack declares its knacks and tool types as data, in its own namespace (`mypack` below). Knack reads both on every data load (`/reload` included): knack files first, then tool types. A file that fails is refused whole, with one log line naming it and the reason; the rest load. Every file carries `"format": 1`, and **any key a file does not know is refused**, so a typo is caught when the file loads. The namespaces `minecraft` (the game's) and `knack` (Knack's own) are refused: write your pack's.

JSON Schemas for editors: `suite/knack/schemas/knack.schema.json` and `tool_type.schema.json`.

## A knack: `data/<namespace>/knack/knack/<path>.json`

It declares the knack `<namespace>:<path>`: one behaviour (Java, from a mod) with its settings, a name, its costs, sounds and cue colours.

<!-- schema: knack -->
```json
{
  "format": 1,
  "behaviour": "knack:burst",
  "settings": { "multiplier": 8, "duration_ticks": 100, "cooldown_ticks": 600 },
  "cost": { "when": "activation", "amount": 10 },
  "sounds": { "start": "minecraft:block.beacon.power_select", "end": "minecraft:block.beacon.deactivate" },
  "cues": { "timer": "#FF40C0FF", "cooldown": "#80FFFFFF" }
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `behaviour` | yes | A registered behaviour's ID (Knack's own: `knack:ramp`, `knack:burst`; or another mod's). `behavior` is read as it (since 0.4.1); a file that gives both is refused |
| `name` | no | A translation key or a text component (`{ "text": "Surge" }`). Left out: the key `knack.<namespace>.<path>` (`knack.mypack.surge`), each `/` in the path turned into `.` |
| `settings` | no | The behaviour's own settings, an object; left out: `{}`. What it may hold is on the behaviour's page |
| `cost` | no | One cost, `{ "when": "activation" \| "block", "amount": <a number or a Heddle quantity> }`, or a list of at least one cost, with different `when`s. Taken from the tool's durability; a knack never breaks its own tool |
| `sounds` | no | Named sounds under the keys the behaviour names: a sound event ID, or `{ "sound": <id>, "volume": <0 to 4>, "pitch": <0.5 to 2> }`. Played to the player alone |
| `cues` | no | Named colours under the keys the behaviour names: `"#RRGGBB"` (opaque) or `"#AARRGGBB"` |
| `on_activate` | no | A Heddle outcome run on the server when an activation acts, with the player as actor and the tool as item and as the one output; only for a behaviour that is activated |

**A cost's amount** is evaluated on the server with the player as actor and the tool as item, rounded to the nearest whole number, never below 0. Inside a knack file, Knack's `knack:charge` and `knack:running` without a `"knack"` mean this file's knack, so a cost can say "only while this knack is running" without naming itself (both rule types come with Knack's rules). A knack costed on activation and per block while it runs:

<!-- schema: knack -->
```json
{
  "format": 1,
  "behaviour": "mymod:pulse",
  "cost": [
    { "when": "activation", "amount": 2 },
    { "when": "block", "amount": { "type": "if", "condition": { "type": "knack:running" }, "then": 1 } }
  ]
}
```

**A tag in a rule's own vanilla predicate** (`"items": "#mypack:picks"` in a `match_tool`) is known from a server's first start (since 0.4.4). A misspelled tag is not refused: it counts as an empty one, and the game names it in its log.

**Refused when it loads** (the log line names the knack): text that is not JSON; an empty `name` or an empty `cost` list; no `behaviour`, or one nobody registered (the line lists the registered ones); an unknown key; `settings` that are not an object or that the behaviour refuses; a `cost.when` the behaviour does not take, or two costs with one `when`; a `cost.amount` that does not read; a sound or cue key the behaviour does not name, a sound event that does not exist, a colour that does not read; `on_activate` on a behaviour that is never activated; the namespaces `minecraft` and `knack`.

**Not refused:** a rule of a type nobody registered (a typo in `"type"`) is no read error in Heddle: it loads as a stand-in that answers 0 (or no), with one line in the log. So a misspelt type in a cost's amount costs nothing: Heddle logs the type once, and `/knack list` names each knack that holds one.

## A tool type: `data/<namespace>/knack/tool_type/<path>.json`

Which stacks are of this tool type, and its slots. A stack belongs to **one** tool type: the first whose `stacks` holds, lowest `order` first, then by ID.

<!-- schema: tool_type -->
```json
{
  "format": 1,
  "stacks": { "type": "heddle:tool_can", "ability": "pickaxe_dig" },
  "order": 100,
  "slots": [
    { "id": "active", "kind": "active", "source": "conferred",
      "knacks": ["mypack:momentum", "mypack:surge"] }
  ]
}
```

| Key | Required | Meaning |
|---|---|---|
| `format` | yes | `1` |
| `stacks` | yes | A Heddle condition, tested with the stack as the context's item. **It must answer on a client** (the client decides activation and draws the tooltip), and **it is asked of the stack alone**: never the world, the player, the time or the light, since a condition that reads the world can answer differently on the two sides. **Knack does not refuse one that does:** it loads, and its first answer is kept for that stack until a reload. `heddle:tool_can` can be relied on from Heddle 0.26.1: before it, NeoForge's own abilities could be missing on a server until some mod had used them |
| `order` | no | A whole number, default 0; lowest first. Two tool types with the same order are logged, naming both |
| `slots` | yes | At least one slot, in the order the tooltip shows them; **at most one active** |
| `slots[].id` | yes | 1 to 32 of `a-z`, `0-9`, `_`; unique in the file. A conferred knack is stored under it |
| `slots[].kind` | yes | `"active"` (switched on by the right-click) or `"passive"` |
| `slots[].source` | yes | `"conferred"` (written on the stack by an outcome, as Knack's `knack:grant`), `"innate"` (declared for the item) or `"derived"` (computed from the tool) |
| `slots[].knacks` | conferred only | The knacks the slot may hold, in the order a swap cycles through them |
| `slots[].pick` | innate and derived only | `[ { "when": <condition>, "knack": <id> } ]`: the first whose condition holds on the stack is the knack, else none. Each condition must answer on a client and is asked of the stack alone |

Innate and derived knacks are picked from the stack each time and never stored; only conferred knacks are stored on the stack. A conferred knack whose slot is gone, no longer allows it, or whose file is not loaded stays on the stack, shown greyed in the tooltip, and does nothing: a reload never deletes anything from a stack.

A tool type with each source, as the shape of what Knack reads:

<!-- schema: tool_type -->
```json
{
  "format": 1,
  "stacks": { "type": "heddle:tool_can", "ability": "shovel_dig" },
  "order": 100,
  "slots": [
    { "id": "temper", "kind": "passive", "source": "derived",
      "pick": [ { "when": { "type": "qualia:quale_is", "quale": "mypack:temper", "at_least": "hard" }, "knack": "mypack:steady" } ] },
    { "id": "active", "kind": "active", "source": "conferred", "knacks": ["mypack:surge"] }
  ]
}
```

**Refused when it loads:** text that is not JSON; two active slots (a tool never has more than one active knack); `knack:has` anywhere in `stacks` or a pick's `when` (it asks a stack's knacks, which the tool type decides; the schema does not catch this, the game does); a slot with two sources (`knacks` with `pick`); a duplicate or malformed slot ID; a `stacks` or pick condition that does not answer on a client (a type nobody registered is named as such); a condition that does not read; no slots, an unknown key, the namespaces `minecraft` and `knack`.

**Kept, with a log line:** a slot naming a knack with no file (knack files may arrive in a later pack), and a passive slot naming a knack that is activated: each is left out of the slot.
