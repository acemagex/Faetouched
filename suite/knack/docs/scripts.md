---
title: "Knack KubeJS Scripting"
summary: "Using Knack read-only helpers and KnackEvents activation/end hooks in KubeJS server scripts."
kind: guide
status: active
updated: 2026-12-24
covers:
  - suite/knack/src/main/java/dev/acemagex/knack/compat/kubejs/**
depends_on:
  - suite/knack/docs/behaviours.md
---
# Knacks in scripts

With KubeJS installed, Knack adds two globals to **server scripts**: the events `KnackEvents` and a read-only `Knack` object. KubeJS is optional: without it Knack loads all the same. Scripts never hook into a behaviour ("a behaviour is never a script"): they read, listen, and change a stack's knacks through Heddle's binding running Knack's outcomes ([rules](rules.md)).

## Events (notices: no cancel)

| Event | Properties |
|---|---|
| `KnackEvents.activated(e => ...)` | An activation acted, with or without a run: `e.player`, `e.knack` (the knack's ID), `e.stack` (the main-hand stack, as it was), `e.slot` |
| `KnackEvents.ended(e => ...)` | A run ended: `e.player`, `e.knack`, `e.reason` (`'ACTIVATED_AGAIN'`, `'RAN_OUT'`, `'DEATH'`, `'RELOAD'`, `'GAME_MODE'`, `'OUTRANKED'`, `'STOPPED'`, `'GONE'`) |

## `Knack`

| Call | Answers |
|---|---|
| `Knack.knacks()` | The loaded knack IDs |
| `Knack.name(id)` | The knack's name (a text component), or `null` |
| `Knack.toolType(stack)` | The stack's tool type ID, or `null` |
| `Knack.slots(stack)` | One object per slot of its tool type, `{ slot, kind, source, knack, active, fixed }` (`knack` `null` for an empty slot; `active` false for a stored, inactive one), then stored knacks whose slot is gone (`{ slot, knack, active: false, fixed }`) |
| `Knack.allowed(stack, slot)` | The knack IDs a conferred slot may hold, in cycling order |
| `Knack.carries(stack, id)` | Whether the stack carries the knack in effect |
| `Knack.running(player)` | `[{ knack, paused, ticksLeft }]` (`ticksLeft` `-1` for a run with no end) |
| `Knack.cooldown(player, id)` | Ticks left, 0 when none |
| `Knack.charge(player, id)` | The knack's behaviour's charge for the player |

## Changing a stack's knacks

Run one of Knack's outcomes through Heddle's binding (`Heddle.outcome` and `Heddle.apply`, `suite/heddle/docs/scripts-rules.md`), with the player as actor and the stack as the output, then write the stack back:

```js
const swap = Heddle.outcome({ type: 'knack:swap', slot: 'active' })
const stack = player.getMainHandItem()
const ctx = Heddle.context(player.level).actor(player).item(stack).build()
const out = Heddle.apply(swap, ctx, Heddle.outputs().item(stack).build())
player.setMainHandItem(out.items().get(0))
```

A swap item made in a startup script consumes its use on both sides (the suite's rule: "a right-click with a meaning is used up on the client too"), so Heddle never reports it as unused and Knack never activates on it.

Typings: [script typings](typings.md).
