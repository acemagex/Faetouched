---
title: "Knack Commands"
summary: "Reference for /knack subcommands: listing, granting, removing, inspecting runs, ending active runs, and clearing cooldowns."
kind: reference
status: active
updated: 2026-12-24
covers:
  - suite/knack/src/main/java/dev/acemagex/knack/command/**
depends_on:
  - suite/knack/docs/behaviours.md
---
# Commands

`/knack` is for testing and finding faults. Every command returns a number, so a script or `execute store` can read it. Reading your own state needs no permission; reading another player's, and every command that writes, needs permission level 2, except `/knack end`, which ends only your own run (0.3.1).

| Command | Level | Returns | What |
|---|---|---|---|
| `/knack list` | 0 | knacks + tool types | The loaded knacks and tool types (in match order, with their `order`), every refused file with its reason, the warnings (a knack left out of a slot, two tool types with one order), each knack whose cost or `on_activate` names a rule type nobody registered, and the definitions' size to sync, with Knack's warning past 48 KiB |
| `/knack held [<player>]` | 0 (2 with a player) | knacks in effect | The main-hand stack's tool type and its knacks: each slot, kind, source and knack, fixed or not, and stored knacks with why they are inactive |
| `/knack state [<player>]` | 0 (2 with a player) | runs | The player's runs (paused or not, the stated end and the server's held end) and each knack's cooldown and data |
| `/knack grant <player> <knack> [<slot>]` | 2 | 1 if the stack changed | Confers the knack on the main-hand stack, as `knack:grant` with `replace` (the first conferred slot that allows it, when no slot is named) |
| `/knack remove <player> <slot>` | 2 | 1 if the stack changed | Takes the slot's conferred knack off, as `knack:remove` with `force`; ends the player's mode of it (R2) |
| `/knack end <knack>` | 0 | 1 if a run was ended | Ends the caller's own run of that knack (`STOPPED`), as a right-click on a tool carrying it would: a mode whose tool is gone can always be turned off (0.3.1, B-138) |
| `/knack stop <player> <knack>` | 2 | 1 if a run was stopped | Ends the player's run of that knack (`STOPPED`) |
| `/knack cooldown <player> <knack> clear` | 2 | 1 if a cooldown was cleared | Clears the player's cooldown of that knack; refuses a knack that is not loaded |

A rule of a type nobody registered (a typo in a cost's `"type"`) loads as Heddle's stand-in, which answers 0. Heddle logs the type once per load of the rule types, without naming the file, so `/knack list` is the place to look: it names each knack whose cost or `on_activate` holds one, and the type.
