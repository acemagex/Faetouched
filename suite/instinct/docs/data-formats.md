---
title: "Instinct Data Formats"
summary: "The body file, declarations, groups, guardians, stories and the log: what each holds, its JSON Schema, and an example the tests run."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/instinct/schemas/**
---

# Instinct's Files

Six kinds of file, each with a JSON Schema in `suite/instinct/schemas/` (also in the jar, under `META-INF/instinct/schemas/`), and the log. A schema says the shape; `node tools/instinct.js check` says the rest. They lie side by side in one folder, as Instinct's test creatures do (`src/test/resources/creatures/`); in a data pack that folder is `data/<namespace>/instinct/` or one within it, and stories stay out of it.

| File | Schema | What |
|---|---|---|
| `<creature>.tree.json` | `tree.schema.json` | the creature's behaviour: [writing a creature](writing-a-creature.md) |
| `<creature>.body.json` | `body.schema.json` | what its body offers the tree |
| `*.declares.json` | `declarations.schema.json` | names a pack script or another mod adds |
| `<name>.group.json` | `group.schema.json` | creatures that hunt together |
| `<name>.guardian.json` | `guardian.schema.json` | where a kind of creature may guard its area |
| a story | `story.schema.json` | a creature's test in text |

## The body

`steep` (may be left out) says which ground is too steep for the creature to run: a rise or fall of `rise` blocks `within` so many of a straight way. It knows of it `ahead` blocks before, and until fewer than `level` blocks of the climb are left. `front` (may be left out) says where its picture is closed, seen from the front: `[0.25, 0.625]` is one on two legs, each from 0.25 to 0.625 blocks aside of its middle. Whoever it [calls in](groups.md#calling-others-in) comes up behind that; left out, it is as wide as its box. Paces in blocks a tick, boxes as `[width, height]` in blocks, and clips with their length in ticks and their marked moments, in ticks from the clip's start. A clip that moves the body says how many blocks a tick it `carries` it straight ahead. The exporter writes what it can measure; the rest is by hand. The checker refuses a clip with no whole length, a mark outside its clip, a pace that is not a number and a box that is not two sizes.

`way` (may be left out) says that it goes by [Instinct's own way-finding](way-finding-walk.md), and not by the game's. `{}` is enough: its box, its paces and its step are known. What may stand in it: `turn`, the degrees it turns in a tick (left out: by its width and its fastest pace); `length`, its length in blocks where that is more than its width; `drop`, how many blocks it goes down off an edge (3; for one that dives, only as far as the water counts); `jump`, how high a ledge it jumps up, 0 for none (as high as the game lets it if its stride is under a block, else none); `wade`, how deep it goes into water (a little over half its height); `dives`, for one that [goes along the bottom of deeper water](way-finding-water.md#along-the-bottom), how many times as long as wading that counts (0: it keeps out); and `precision` (0.75), `search` (20000) and `eager` (0.5), [what makes it quicker](way-finding-walk.md#what-makes-it-quicker); `leap` and `climb`, [the moves it has on its way](way-finding-moves.md#what-the-body-file-says); `swim` (since 0.41.0), by which it [swims](way-finding-water.md#swimming), and has neither `dives` nor `wade`; and `fly` (since 0.33.0), by which it [flies](way-finding-air.md#what-the-body-file-says) in place of walking: beside it only `turn` and `precision` may stand. It needs a pace above 0.

<!-- schema: instinct_body -->
```json
{
  "paces": { "still": 0, "walk": 0.0453, "jog": 0.1576, "sprint": 0.3502 },
  "boxes": { "upright": [1.9, 4.95], "all_fours": [1.9, 3.3] },
  "front": [0.25, 0.625],
  "clips": {
    "gore": { "ticks": 24, "marks": { "hook": 9, "hook_end": 13 }, "carries": 0.3502 },
    "recover": { "ticks": 24, "marks": {} }
  }
}
```

## Declarations

Names that neither Instinct's shelf nor Heddle has: a mod's rule types (Cantrip's `is_broken`, say), and fact types, task types and aspects a pack script adds, each of the shelf's own shape (`node tools/instinct.js shelf` shows them all). The checker reads every `*.declares.json` beside a tree, and any named with `--declares`. A name is declared once: one already on the shelf, or in another declarations file, is refused.

<!-- schema: instinct_declarations -->
```json
{
  "format": 1,
  "rules": ["examplemod:is_broken"],
  "facts": {
    "moon_light": { "gives": "number", "unit": "light", "range": [0, 15], "nobody": 0, "settings": {}, "says": "how bright the moon is where it stands" }
  },
  "tasks": {
    "howl": { "ends": true, "ticks": 40, "settings": { "loud": "number=1" }, "says": "howls once, for two seconds" }
  }
}
```

A fact's `gives` is `number` (with a `range`, so a random run can vary it, and a `unit`), `yesno`, `one_of` (with its `values`), `creature`, `place`, or `rule` (a Heddle rule, read as `condition` or `quantity`, as the shelf's own `rule`). A task's `ends` says whether it ends by itself, `ticks` how long it takes when that is known, `can_fail` whether a state doing it needs an `otherwise`. A setting is written as the shelf writes them: `number`, `rule`, `state`, `clip`, `mark`, `word`, `range`, `creature`, `place`, `crossing`, or two joined by `|`, as in `creature|place`; `?` may be left out, `=2` has a default. The file's `units` names units of its own for facts to give.

## A group

Who hunts together, and how: `<name>.group.json`, beside the trees of its members. `node tools/instinct.js check` reads it too. A kind of creature belongs to one group file. What each number does is in [the engine's page](engine.md).

<!-- schema: instinct_group -->
```json
{
  "format": 1,
  "says": "A warden and its hounds.",
  "leads": "examplemod:warden",
  "together": 24,
  "members": {
    "examplemod:warden": { "body": "warden.body.json", "attacks": { "gore": { "weight": "all", "clip": "gore", "at": "hook", "points": 4 } } },
    "examplemod:hound": { "body": "hound.body.json", "attacks": { "bite": { "weight": 4, "clip": "bite", "at": "snap", "sound": "minecraft:entity.wolf.growl" } } }
  },
  "room": { "calm": 8, "angry": 12, "angry_below": 0.5 },
  "between": 10,
  "pause": [40, 60],
  "begin_within": 20,
  "openings": { "turned_away": 3, "healing": 3, "swinging": 2, "shield_elsewhere": 2 },
  "places": { "off": 5, "outer": 8 },
  "parts": { "cut_off": { "most": 1, "ahead": 6, "faster": 0.15 }, "drive": { "most": 1 }, "behind": { "most": 2 }, "feint": { "most": 1, "off": 3 } },
  "keep_part": 30,
  "disorder": { "scatter": 100, "off": 12 },
  "calls": { "hunt": "minecraft:entity.wolf.howl", "answer": "minecraft:entity.wolf.howl", "answer_after": [5, 20], "cut_off": "minecraft:entity.wolf.howl", "feint": "minecraft:entity.wolf.ambient", "lost": "minecraft:entity.wolf.whine", "heard": 48 }
}
```

- **`members`:** each kind of creature, with its body file and its attacks. An attack's blow falls at the mark `at` of its `clip`, so the body alone says how long it warns. `weight` is what it takes of the room, or `"all"`. `points` are added to its openings.
- **`together`:** blocks from the leader within which one joins it. It stays until it is twice as far off.
- **`room`:** `calm`, or `angry` while the leader has less than `angry_below` of its health.
- **`openings`:** what each is worth: the prey is `turned_away`, `healing`, `swinging` a weapon, or holds its `shield_elsewhere`.
- **`parts`:** the most at once of `cut_off` (one at most), `drive`, `behind` and `feint`. Whoever is left goes round.
- **`calls`:** a sound for each; one left out is silent. `hunt`, `answer`, `cut_off` and `lost` are given by the group, `feint` by whichever clip has it as its `call`. All of them, and the attacks' sounds, are heard `heard` blocks off, 16 when left out. Below 16 they are only quieter.

The checker refuses a blow whose clip or mark the body has not got, an attack heavier than the calm room, an angry room smaller than the calm one, a pause shorter than `between`, a cut-off as far off as the places, and a leader that is not a member.

## A guardian

Where a kind of creature may be put down to guard its area: `<name>.guardian.json`, beside its tree. `node tools/instinct.js check` reads it too. How a place is chosen and judged is in [its own page](places.md).

<!-- schema: instinct_guardian -->
```json
{
  "format": 1,
  "says": "A warden in the middle of a wood.",
  "creature": "examplemod:warden",
  "appears": false,
  "dimension": "minecraft:overworld",
  "biomes": ["#minecraft:is_forest"],
  "biome_share": 0.8,
  "square": 1024,
  "tries": 16,
  "from_spawn": 1000,
  "lived_in": 6000,
  "not_with": ["#minecraft:village"],
  "reach": 3.5,
  "ground": 0.6,
  "perches": 50,
  "treetops": 10000,
  "holes": 100,
  "pits": 50
}
```

- **`appears`:** whether it appears by itself. If not, only a command puts one down.
- **`wards`:** `true` if [a ward keeps it away](places.md#wards). May be left out, and then none does.
- **`biomes`, `biome_share`:** biomes, and tags of them after a `#`; and the least share of its land that lies in one of those.
- **`square`, `tries`:** at most one in each square of so many blocks to a side, and how many places are thought of in it.
- **`from_spawn`, `lived_in`, `not_with`:** blocks that its land keeps from where the world begins, ticks that players may have been near any part of it, and structures that may not reach into it.
- **`reach`:** blocks over the ground from its middle to a player's at which it hurts them.
- **`ground`:** the least share of its ground that it comes to and back from.
- **`perches`, `treetops`, `holes`, `pits`:** how many blocks at the most there may be where a player is out of its reach: on the land, in trees, or in a hole; and where they find no way out.

All other keys are needed. The game refuses a file whose creature has no tree or no area, and a square too small to hold that area.

## Stories

Facts by tick, with what is expected. Every fact begins as "nobody about" (a number at its value for nobody, else its least; no; a word's first; nobody), and stays as a step last set it. Each step:

| Key | What |
|---|---|
| `at` | the tick |
| `facts` | facts that change at this tick |
| `expect` | the innermost state it must be in after the tick |
| `holds` | what must hold after the tick, as the tree writes it; `null` for nothing |
| `fail`, `done`, `lose` | what the world says its tasks did: `{ "cross": "its landing is gone" }`, `["play"]`, `{ "grip": "they logged out" }` |
| `roll` | what chance gives at its next draw |
| `settle` | a reload or a fault before the tick: a state that stays begins anew, a move goes back to `start` |
| `save_and_load` | its land unloads and loads again before the tick |

And for the whole story: `tree` (from the story's folder), `says`, `seed` (1 when left out), `end`, `most_changes`, `runs_on`, `facts` (facts from the first tick, over "nobody about"). The 25 stories of the Leshy and the wisp in `src/test/resources/creatures/stories/` are examples of every kind of step.

## The log

`play --log <file>` writes it. One line for each change and each refusal, and enough to play the run again: the tree and the seed, then each tick's facts that changed and what the world told.

```text
tree ../leshy.tree.json seed 1
t=1 facts told_calm=no caller=none call_gap=999 prey=none gap=999 ...
t=1 - -> calm.stand because it begins
t=10 facts prey=player gap=25 off=2 going=under_way wall=812,71,-340
t=10 calm.stand -> hunt.walk because has(prey (player)) and not told_calm (no) [calm.go[1]]
t=40 hunt.sprint -> gore because gap (4.6) <= gore_range (5) and rise (0) < 1.5 and off (2) < 25 [hunt.sprint.go[1]]
t=70 hunt.sprint refused gore: gore rests 34 more
t=75 world {"fail":{"reach_for":"nobody in reach"}}
t=200 end
```

(Lines from three of the trial's stories, `hunt-gore-throw`, `reload-mid-gore` and `steps-back-in-time`, shown together.)

- **A change** says from, to, why (the condition, each name with its value), and which door, numbered from 1. A pick gives every score: `best of b 2, c 8`.
- **A refusal** is written once, and again only when what refuses changes, not as its count runs down.
- **Facts** are rounded to two decimals as they are read, so what the log shows is exactly what was decided on. A place's spaces are commas. A creature or a place named `none` is written `'none'`, so it is not read back as nobody.
- **A number turned in the game** ([tuning](tuning.md)) is a line `tuned {...}` with the file, its place in it, both values and who did it. It holds from that tick on, in a replay too. What somebody tries is a line `tried {...}`: `off` with everything that is switched off from then on, or `do` with the state it was sent to.
- **Replay:** `node tools/instinct.js replay <log>` plays the facts again and says whether the same lines come out; `ask <log> <state> <tick>` says why it did or did not go there. A log that holds a load does not replay: a load begins another life.
- **Begun in mid-life:** a log of a creature in the game has a second line, `from` and what the mind held, as it is saved; a replay begins there.
- **Size:** a hunt with every fact logged is some 65 bytes a tick; the changes alone, a line every few seconds.
