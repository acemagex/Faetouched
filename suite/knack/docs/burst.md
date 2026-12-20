---
title: "Knack Built-In Behaviour: knack:burst"
summary: "Schema-validated JSON settings, activation-only cost rule, cooldowns, and HUD timer for the knack:burst behaviour."
kind: reference
status: active
updated: 2026-12-20
covers:
  - suite/knack/schemas/settings/burst.schema.json
  - suite/knack/src/main/java/dev/acemagex/knack/behaviour/burst/**
depends_on:
  - suite/knack/docs/behaviours.md
---
# The burst (`knack:burst`)

A burst: activation (Knack's right-click, [behaviours](behaviours.md)) starts a flat multiplier on break speed for a duration, then a cooldown. Activating during the cooldown does nothing but show it on the action bar (Knack's own message). A pack declares it as a knack file ([knack files](knack-files.md)); the pack's own is Surge.

<!-- schema: knack -->
```json
{
  "format": 1,
  "behaviour": "knack:burst",
  "settings": { "multiplier": 8, "duration_ticks": 100, "cooldown_ticks": 600 },
  "cost": { "when": "activation", "amount": 10 },
  "sounds": { "start": "minecraft:block.beacon.power_select", "end": "minecraft:block.beacon.deactivate", "ready": "minecraft:block.note_block.bell" },
  "cues": { "timer": "#FF8040", "cooldown": "#80FFFFFF" }
}
```

## Settings

| Key | Type | Default | Range | Meaning |
|---|---|---|---|---|
| `multiplier` | number | 8 | above 1, at most 64 | The multiplier on break speed while the run goes. At 8 an iron pickaxe breaks stone at once |
| `duration_ticks` | whole number | 100 | 1 to 72000 | The run's stated duration (20 ticks are a second) |
| `cooldown_ticks` | whole number | 600 | 0 to 72000 | The cooldown after the stated duration |

Any other key is refused, naming the known ones. It may be costed only `"activation"` (Surge's 10): a per-block cost refused near the tool's end would have to stop a run the player plays to its stated end, so a burst takes none.

## What it does

- **Activation** starts a run of `duration_ticks` (a Knack `knack:run` activity, claiming nothing) and the cooldown, counted from that moment over the duration and the cooldown together, so a death mid-burst keeps it (the author: "Death ends a running knack with cooldowns kept"). A second press during the run is ignored; past the stated end (inside Knack's margin, where the HUD already shows the cooldown) it shows the cooldown on the action bar, as a press during the cooldown does.
- **A limit:** the cooldown starts when the run does, before Knack takes the activation cost. Knack checks the cost first, so with a constant cost (Surge's 10) a refused cost starts nothing; only a cost that reads the burst's own `knack:charge` (0 before the run, 1 once it runs) could pass the check and be refused after, which stops the run but leaves the cooldown. Give a burst a constant activation cost.
- **The run belongs to the player** and goes on while another tool is held, but its speed acts only through a stack that carries the knack (the author: "a knack only affects the tool that carries it"): a shovel picked up mid-burst mines as it always does, and the burst speeds the pickaxe again, with whatever time is left, when it comes back. It acts on every block the tool mines, dirt under a pickaxe included.
- **The speed** reaches the client as an attribute modifier on `minecraft:player.block_break_speed` (`knack:speed/<namespace>/<path>`, multiplying), set by the server while the run speeds and a carrying stack is held.
- **The end never leaves the client faster than the server** (the author, 2026-12-10: "Guard the drop"). The client plays to the stated end by its own clock; the server keeps the speed to the run's own end, Knack's margin (10 ticks) later. At the stated end the client divides its modifier out, and the server takes it off at the run's own end. A run ended any other way (a command, a script, a reload) keeps the server's speed for the margin too; a death ends it at once, and leaving survival too (the client allows no Knack speed outside survival, and learns of the change first). When the knack leaves the hand (the player switches tools, or an outcome, a script or a command replaces the stack), the client divides the modifier out as soon as it holds the other stack, and the server keeps the modifier for the margin before taking it off.
- **`knack:charge`** answers the share of the stated time left, from 1 to 0.
- **Sounds:** `start` on activation; `end` at the stated end (played by the client, whatever is held) or, for an end before it, by the server at once (an end inside the margin plays nothing more); `ready` when the cooldown has run out and the run is gone, so a press would start a burst (played by the client, whatever is held).

## On the HUD

While the tool is in the hand, Knack's HUD piece (above the crosshair; Heddle's `hud_offset` and `hud_scale`) shows, during the run, a bar emptying from full in the cue colour `timer` with the seconds left beside it, and during the cooldown a bar filling in `cooldown` with the seconds until it is ready. The defaults are `#FFFF8040` (orange) and `#80FFFFFF` (pale).

## Cues and sounds a file may name

| Key | Kind | Default |
|---|---|---|
| `start`, `end`, `ready` | sound | none |
| `timer`, `cooldown` | colour | `#FFFF8040`, `#80FFFFFF` |
