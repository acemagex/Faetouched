---
title: "Heddle KubeJS Scripts: Medium Engine & Player Helpers"
summary: "Answering Heddle medium cells from KubeJS scripts and calling PlayerActions/activity helpers via the Heddle global."
kind: guide
status: active
updated: 2026-12-24
covers:
  - suite/heddle/src/main/java/dev/acemagex/heddle/compat/kubejs/**
  - suite/heddle/typings/heddle.d.ts
depends_on:
  - suite/heddle/docs/scripts-rules.md
---
# Heddle KubeJS Scripts: Medium Engine & Player Helpers

## Answering the medium interface

One script engine may answer [the medium interface](medium.md), so a gas engine written in scripts takes and holds what suite mods emit, until a Java engine replaces it:

```js
HeddleEvents.medium(event => {
  event.engine('mypack:gases')
    // offered a fluid stack at a cell: return how much you took, a whole number from 0 to stack.amount
    .emit((level, pos, stack, simulate) => simulate ? roomFor(level, pos, stack) : place(level, pos, stack))
    // what is at the cell: a FluidStack, a list of them, or null
    .read((level, pos) => contentsOf(level, pos))
    // is the medium here being stepped now? true or false
    .simulating((level, pos) => level.shouldTickBlocksAt(pos))
})
```

- **One engine at a time.** A second `engine(...)` in the same load is refused with a warning. A Java engine (a mod's) always answers instead of a script engine. A load of the scripts with no engine empties the slot.
- With `simulate` true, change nothing: say what you would take.
- **Each function is optional:** with no `emit` nothing is taken; with no `read` nothing is read; with no `simulating` the answer is false.
- `emit`'s whole answer is taken as stored (none vented); a reading from a script engine is always reported as holding default data, since a script engine stores none.
- A wrong answer (2.5, more than offered, a negative number, a string where a stack belongs, a non-boolean) or a throw counts as the engine failing: the caller gets "nothing taken" (so nothing is lost), an empty reading, or "not simulating", and the log one line per function until the scripts load again.
- The engine's ID follows the namespace rule above.

## Acting as a player, and reading what a player does (0.7.0)

Three members of the `Heddle` binding, in server scripts. A behaviour that draws or keeps time is Java only, so nothing here draws, times or begins anything (the design: `api-sketch-0.7.md`, section 11).

```js
// may this player break here, by every guard? (kinds: 'break', 'extract', 'insert', 'interact', 'place')
var may = Heddle.actions.mayTouch(player, [10, 64, 3], 'break', 'mypack:quarry')
if (!may.passed()) console.log(may.reason().map(function (c) { return c.getString() }).orElse(''))

// break it as the player, with the tool in the main hand: refused for what the player could not break
var result = Heddle.actions.breakBlock(player, [10, 64, 3], 'mypack:quarry', { collectDrops: true, maxHardness: 5 })
if (String(result).indexOf('Broken[') == 0) {
  // the typings cannot tell the case from the text: cast once you know it
  /** @type {HeddleBroken} */ (result).drops().forEach(function (stack) { player.give(stack) })
}

// take a cost from the tool, refusing one that would break it (true: only ask)
var cost = Heddle.actions.charge(player, 'main_hand', 2, [10, 64, 3], true)   // Taken[...], WouldBreak[...] or Free[]
var left = String(cost).indexOf('WouldBreak[') == 0 ? /** @type {HeddleChargeWouldBreak} */ (cost).remaining() : -1

// the arbiter, read only: what runs, and the player's own clock (ticks counted while they are in the world)
Heddle.activities.list(player).forEach(function (a) { console.log(a.kind() + ' ' + a.key() + (a.paused() ? ' (paused)' : '')) })
var now = Heddle.activities.clock(player)

// a mod's PlayerData by its ID, as plain values through its saved form
var charges = Heddle.playerData(player, 'mypack:charges')
```

- **`Heddle.actions`** does what Java's `HeddleApi.actions()` does, with the same checks and the same events: `breakBlock`'s options are `anyTool`, `anyDistance`, `collectDrops` (each `true` to turn on, `false` or left out for off; any other value throws) and `maxHardness` (a number); any other key throws. Tell the results apart by their text: `Broken[`, `Refused[`, and `Taken[`, `WouldBreak[`, `Free[`; with the [typings](typings.md), cast to the case once you know it (`/** @type {HeddleBroken} */ (result)`), since the type checker cannot read the text. The cause or asker is the ID your pack answers to in a mod's `TouchGuard`.
- **`Heddle.activities`** reads only: kinds of activity are startup Java with a listener, so a script cannot begin, pause or end one.
- **`Heddle.playerData(player, id)`** reads only, and throws for an ID no mod registered a PlayerData under. Writing would skip the owning mod's own rules, so it has no setter.
- `UnusedUseEvent` (a fresh right-click the game did nothing with, [acting as a player](actions-and-guards.md)) is a NeoForge event: listen with `NativeEvents.onEvent('dev.acemagex.heddle.api.UnusedUseEvent', e => ...)`, read it, and call `e.setHandled()` once your script used it. A mod's note, `e.note(id)`, is an `OptionalLong` since 0.9.0 (it was a tag): compare it with a value your script also gets from Java, since a script number is a double and a long past 2^53 loses its low bits in one.
- Timed input, HUD pieces, cues and touch guards are not reachable from scripts.

## Without KubeJS

Heddle loads and works the same; `HeddleEvents` and `Heddle` do not exist. A script meant to run in packs with and without Heddle guards with `if (typeof HeddleEvents !== 'undefined') { ... }`.
