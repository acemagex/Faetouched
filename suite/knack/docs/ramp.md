---
title: "Knack Built-In Behaviour: knack:ramp"
summary: "Schema-validated JSON settings for knack:ramp: active-mining buildup, grace window, block bonus ticks, worn cap, and server HUD bar."
kind: reference
status: active
updated: 2026-12-23
covers:
  - suite/knack/schemas/settings/ramp.schema.json
  - suite/knack/src/main/java/dev/acemagex/knack/behaviour/ramp/**
depends_on:
  - suite/knack/docs/behaviours.md
---
# The ramp (`knack:ramp`)

Speed that builds: a multiplier on break speed that rises in steps with the time the player spends mining a block with a tool that carries the knack, holds while they are not mining, and falls back to 1 after a grace window in which they have not mined with it, whatever the reason (the button released, the aim off any block, the tool out of the hand). It is never activated, so it may sit in an active or a passive slot, and the right-click is left to others. A pack declares it as a knack file ([knack files](knack-files.md)); the pack's own is Momentum.

<!-- schema: knack -->
```json
{
  "format": 1,
  "behaviour": "knack:ramp",
  "settings": { "max_multiplier": 2.5, "ramp_ticks": 600, "grace_ticks": 20, "step": 0.25, "worn_max_multiplier": 2, "block_bonus_ticks": 6 },
  "cost": { "when": "block", "amount": 1 },
  "sounds": { "full": "minecraft:block.note_block.chime" },
  "cues": { "meter": "#55AAFF", "meter_full": "#FFC020" }
}
```

## Settings

| Key | Type | Default | Range | Meaning |
|---|---|---|---|---|
| `max_multiplier` | number | 2.5 | above 1, at most 64 | The top multiplier |
| `ramp_ticks` | whole number | 120 | 1 to 72000 | Ticks spent mining, from 1 to the top (20 ticks are a second). The pack's Momentum names 600, 30 seconds |
| `block_bonus_ticks` | whole number | 0 | 0 to 72000 | Ticks of mining added for each block finished (the block the player was mining, once). The pack's Momentum names 6 |
| `grace_ticks` | whole number | 20 | 7 to 1200 | Ticks without mining with the tool before the speed falls to 1. The game pauses 6 ticks between two blocks without telling the server, so the window must be longer |
| `step` | number | 0.25, or `max_multiplier - 1` when that is less | above 0, at most `max_multiplier - 1` | The size of each rise. The speed goes up by whole steps along the line from 1 to the top, and is exactly the top from `ramp_ticks` on |
| `worn_max_multiplier` | number | 2, or the top when it is lower | 1 to `max_multiplier` | The most the speed reaches while its per-block cost would break the tool (below) |

Any other key is refused, naming the known ones. With the defaults the steps come every 20 ticks of mining: 1.25 at 1 second, 1.5 at 2, up to 2.5 at 6. The pack's Momentum takes five times as long: a step every 100 ticks of mining.

## What it does

- **Mining, as the server sees it:** a press that starts breaking a block that can be broken, with a tool that carries the knack (NeoForge's `LeftClickBlock` START, unless something cancelled it), until that block is finished, or aborted (the button let go, or the aim off the block). Only those ticks count, and only while the player still swings (since 0.4.3): under the pause menu, a menu the server opened or a mod's screen, the client tells the server nothing more, not even that it stopped, so past 5 ticks without a swing it is not mining. A gap in the connection looks the same: one longer than `grace_ticks` and those 5 ends the streak. A block broken at once counts for that tick. Swinging at air, looking away, letting go, opening a screen or holding the button on bedrock builds nothing: the step **holds**, and if nothing is mined for `grace_ticks` it falls to 1 and the streak starts over.
- **The pause between blocks:** the game waits about 6 ticks before the next block with the button still held, and tells the server nothing. The server counts those ticks when the next block starts within 10 ticks of a finished one (a few over the game's pause, for a late packet).
- **The bonus:** finishing the block the player started adds `block_bonus_ticks`. A block broken by something else meanwhile (a script, a tool that breaks several) adds nothing.
- **The speed** reaches the client as an attribute modifier on `minecraft:player.block_break_speed` (`knack:speed/<namespace>/<path>`, multiplying), set by the server while a stack that carries the knack is in the main hand and kept for Knack's margin after the knack leaves it (so a stack the server replaced reaches the client first), so a shovel picked up mid-streak mines as it always does (the author: "a knack only affects the tool that carries it"). It acts on every block the tool mines, dirt under a pickaxe included.
- **A fall never leaves the client faster than the server** (the author, 2026-12-10: "Guard the drop"). A step down is sent to the client at once and reaches the server a margin later (Knack's `fallData`, 10 ticks); meanwhile the client divides its modifier down to the step it holds, and the server lowers the modifier when the margin is over. The same guard divides the modifier out at once on a client whose held stack does not carry the knack, and on a client outside survival. A rise reaches the server first.
- **The step is the knack's data** (`step` in Knack's `knack:state`), so death, a `/reload` and leaving survival clear it, and the streak starts again from 1.
- **Its cost** is the knack file's `"block"` cost (Momentum's is "1 while the speed is above 2", written with `knack:charge`). When that cost would take the tool's last point, Knack takes nothing and tells the player, and the ramp holds the speed at `worn_max_multiplier` until the held tool has more points left than it had then (it was repaired, or a fresher tool carrying the knack is held), through later streaks too (a new streak on the same worn tool would otherwise mine one fast block unpaid); a death, a reload, leaving survival and a logout forget it. Asking the cost again would not do: at the capped speed Momentum's cost reads 0. The block under way when the cost was refused was already mined fast: Knack can only stop from the next block (the core's sketch, section 12).
- **`knack:charge`** answers the server's step (at least 1).
- **Sounds:** `full` plays to the player when the speed reaches the top.

## On the HUD

While the speed is built up or building and the tool is in the hand, Knack's HUD piece (above the crosshair; Heddle's `hud_offset` and `hud_scale`) shows a bar 32 GUI pixels wide filling from 1 to the top in the cue colour `meter`, all in `meter_full` once the step is at the top. The defaults are `#FF55AAFF` (light blue) and `#FFFFC020` (gold).

**The bar and its colour are the server's** (since 0.4.0, B-181). The server writes the bar's filled pixels (0 to 32) into the knack's synced data beside the step, only when the number changes (about once a second while mining, with the pack's numbers), and the client draws it, turning gold with the step that gives the top speed. The client counts nothing of its own, so the bar holds, jumps and empties exactly as the server's streak does, a trip over the network later. Between 0.2.3 and 0.3.3 the client predicted the streak itself; the two counts could not be kept alike.

**The bar fills smoothly** (since 0.3.3, B-174) **and only while mining** (since 0.4.0, B-181; the author, 2026-12-13: "I want it to stall it's progress when the player is not actively mining a block ... Completing a block break should add a little bonus amount to the bar"). The speed rises in steps; the bar's length follows the straight line those steps are cut from, a pixel at a time, with a small jump at each finished block. While the player is not mining it holds; after `grace_ticks` it goes out at once, as the speed does: it does not drain. A change of the bar never gives a falling step back: the two are written together, and only the step decides whether it is a rise or a fall. On a worn tool, where the server holds the step at `worn_max_multiplier`, the bar stops there too.

## Cues and sounds a file may name

| Key | Kind | Default |
|---|---|---|
| `full` | sound | none |
| `meter`, `meter_full` | colour | `#FF55AAFF`, `#FFFFC020` |
