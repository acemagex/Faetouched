---
title: "Knack Heddle Rule Types"
summary: "Schema-validated Heddle conditions, quantities, and outcomes registered by Knack (has, running, charge, grant, remove, swap)."
kind: reference
status: active
updated: 2026-12-30
covers:
  - suite/knack/schemas/rules.schema.json
depends_on:
  - suite/knack/docs/behaviours.md
---
# Rules over knacks

Knack gives Heddle six rule types, so a pack's data, a stint's step, a loot table or a script can ask about knacks and change them **without naming Knack**. They read and write like any Heddle rule (`suite/heddle/docs/rules.md`): a rule's `subject` and `reason` work as Heddle's. Schema: `suite/knack/schemas/rules.schema.json` (Heddle's rule schema, widened by these six).

| Type | Kind | Settings | Answers | On a client |
|---|---|---|---|---|
| `knack:has` | condition | `knack` (required), `slot`, `source` (`innate`, `conferred`, `derived`) | Whether the context's item (or, with no item, the actor's main hand) carries that knack **in effect**. A stored, inactive knack answers no. No: "Needs the knack %s" | Yes |
| `knack:running` | condition | `knack` | Whether the actor has an unpaused run of that knack | No |
| `knack:charge` | quantity | `knack` | The knack's behaviour's charge for the actor (the ramp's multiplier, the burst's share of time left); 0 with no actor or no such knack | No |
| `knack:grant` | outcome | `knack` (required), `slot`, `fixed` (default false), `replace` (default false) | Each item output, as a copy with the knack conferred in that slot (left out: the first conferred slot that allows it) | No |
| `knack:remove` | outcome | `slot` or `knack`, `force` (default false) | Each item output, as a copy without the slot's conferred knack, or without that knack in any conferred slot (a fixed one only with `force`) | No |
| `knack:swap` | outcome | `slot` (required), `to`: `"next"` (default), `"previous"` or a knack ID | Each item output, as a copy with the slot's knack moved along the slot's list, cycling; an empty slot takes the first | No |

**Where a knack is left out:** in `knack:running` and `knack:charge`, inside a knack file it means that file's knack (Knack fills it in when the file loads); elsewhere, the knack in the active slot of the context's item, or, with no item but an actor, of the actor's main hand.

**Not in a tool type's own conditions:** `knack:has` asks what a stack carries, which a tool type's `stacks` and picks decide, so a tool type that names it is refused when it loads.

<!-- schema: knack-rule -->
```json
{ "type": "knack:has", "knack": "mypack:surge", "source": "conferred" }
```

**What the outcomes leave as it was:** a stack with no tool type; a slot that is not conferred, or does not allow the knack; a slot holding a knack, for `knack:grant` without `replace`; a fixed knack, for `knack:swap` and for `knack:remove` without `force`. Each writes a whole new value on a copy of the stack in its output's place; the caller writes the stack back. **A write on a held stack resets the block being mined**, so an outcome is a deliberate act, never something done while mining.

**An outcome ends the mode of the knack it takes off** (choice A10, R2): when `knack:grant` with `replace`, `knack:remove` or `knack:swap` takes a knack off a stack and the context's actor is a player with that knack's mode running, the mode ends (`STOPPED`), unless another slot of the changed stack still carries that knack in effect. A burst is left: it ends by itself. A mode whose stack is destroyed or given away is not ended this way (no outcome runs): it keeps going, and its beat keeps sounding, until the player's next mode, death, a reload, leaving survival, `/knack end` or `/knack stop`. So a behaviour that runs as a mode should end itself about 10 seconds after nothing the player has carries it any more (the author, 2026-12-12); neither of Knack's own is a mode.

The swap item a pack makes (Knack's own pages write `mypack:`):

<!-- schema: knack-rule -->
```json
{ "type": "knack:swap", "slot": "active", "to": "next" }
```

A cost that applies only while its knack runs, inside a knack file:

<!-- schema: knack-rule -->
```json
{ "type": "if", "condition": { "type": "knack:running" }, "then": 2 }
```
