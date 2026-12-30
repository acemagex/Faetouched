---
title: "Dwindle (Faetouched Pack Integration)"
summary: "What the pack adds to Dwindle: the items refused while tiny, what a tiny player can climb, and which other mods' pushes Faetouched Fixes cuts to size."
kind: reference
status: active
updated: 2026-12-30
covers:
  - minecraft/kubejs/data/dwindle/**
  - minecraft/kubejs/server_scripts/faetouched_dwindle.js
depends_on:
  - suite/dwindle/docs/index.md
relates_to:
  - fixes/docs/small-players.md
---

# Dwindle (Pack Integration)

Dwindle (`dwindle`) makes a player truly small. How it works is in [suite/dwindle/docs/index.md](../../../suite/dwindle/docs/index.md); this page holds only what the pack adds. The research and the author's answers are in [Truly tiny](../../../reference/research/2026-12-27-truly-tiny/README.md).

## The Pack's Own Tags

| Tag | Where | What stands in it |
|---|---|---|
| `dwindle:not_while_tiny` (items) | `data/dwindle/tags/item/not_while_tiny.json` | Boats, Create's building tools and contraptions, launchers, staffs and thrown things of Alex's Caves and the Twilight Forest: what Dwindle can't tell by the item's kind |
| `dwindle:rough` (blocks) | `data/dwindle/tags/block/rough.json` | Cloth and rope of the pack's mods: curtains, blinds, awnings, flags, sails, banners on ceilings, hammocks. It takes out logs without bark that sit in the tag for logs |
| `dwindle:rough` (blocks) | `server_scripts/faetouched_dwindle.js` | Stone, brickwork and earth of eleven mods, found by their names, and the ground that Dynamic Trees puts under a trunk. Names that say polished, smooth or cut stay out |
| `dwindle:crossed` (blocks) | `data/dwindle/tags/block/crossed.json` | Eight bushes, webs and vines of four mods that hold whoever is inside and are drawn as two crossed planes |

Together with Dwindle's own list about 1,770 blocks can be climbed. A new mod's stone joins them by its namespace in the script, its cloth by a line in the file.

**Hang gliders** are in no tag of refusal: they carry a tiny player.

## Other Mods' Pushes

Wall jumps, Icarus' wings, Aileron's dash, the hang glider and the jetpack push a player by fixed speeds. [Faetouched Fixes](../../../fixes/docs/small-players.md#pushes-by-their-own-measure) cuts each to the share that is left of the player's own jump or gravity, so Dwindle's numbers set their pace too:

| Number of Dwindle's | What follows it |
|---|---|
| `jump` | The leap off a wall, the second jump in the air |
| `glide` | Elytra, a rocket's pull, Icarus' wings, Aileron's dash and boost |
| `gravity` | The hang glider, the jetpack, sliding down a wall one clings to |
| `fly` | Flying in creative, and moving about while a jetpack hovers |
| `climb` | Ladders and rough walls, Better Climbing's speeds included |

**Not cut to size:** Travellers Gear of the Twilight Forest and the Darkness Incarnate of Alex's Caves, which push a flying player too.

**Solid all the same:** 200 fences and gates that are drawn in another way than the game's own (2026-12-30), nearly all of them Macaw's, and those of rope, wicker, mesh and wrought iron. For a tiny player they are walls without gaps ([which blocks](../../../fixes/docs/small-players.md#fence_gaps_small_players-both-sides)).
