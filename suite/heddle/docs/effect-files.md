---
title: "Heddle Effect Files: Layers, Moments & Live Editing"
summary: "Making a spell's visuals: layered effect files (format 2), reusable layers, gem and wood colours, the live preview and what an effect costs."
kind: guide
status: active
updated: 2026-12-30
covers:
  - suite/heddle/schemas/layered_effect.schema.json
  - suite/heddle/schemas/layer.schema.json
  - suite/heddle/src/main/java/dev/acemagex/heddle/effect/**
  - suite/heddle/src/main/java/dev/acemagex/heddle/client/effect/**
depends_on:
  - suite/heddle/docs/scenes-picking-and-effects.md
---
# Making effects

An effect is a small text file. Save it while the game runs and the new form plays within a second, with no reload. A spell's effects can also be made in Photon: [spell-files.md](spell-files.md). Where both are there under one name, the spell file plays.

## Start here

1. Copy an example (`suite/heddle/src/main/resources/assets/heddle/heddle_effects/example_bolt.json`) to `kubejs/assets/<namespace>/heddle_effects/<name>.json` in the game folder.
2. In a world, look at an open place and type `/heddle effects preview <namespace>:<name>`. The effect plays six blocks ahead of you, over and over.
3. Change the file and save. The preview starts again with what you wrote. A file that can't be read is explained in chat, and the last good form plays on. No `//` remarks: use `note`. File names have small letters only.
4. `/heddle effects stop` ends it.

The visualizer's **Effect editor** tab does the same with forms: it copies an example, says what is wrong at the field, shows each moment's cost, and with "Save as I edit" writes every good change at once, undo included.

| Command (client, no rights needed) | Does |
|---|---|
| `/heddle effects preview <effect> [<gem> [<wood>]]` | Shows it over and over, in two colours of six hex digits (`9b4dff c98a4b`). `<effect>/<moment>` shows one moment. Saved files are read live from here on |
| `/heddle effects stop` | Ends the preview |
| `/heddle effects cost <effect>` | What each moment costs at its most |
| `/heddle effects list` | The layered effects and spell files there are, with their moments, and the spell files that can't be played, with why |
| `/heddle effects live on\|off` | Reads saved files at once, or only at a resource reload |

`/tick rate 5` shows everything at a quarter of its speed; `/tick rate 20` is the usual. A **new picture** is seen after F3+T; everything else at once.

## The file

<!-- schema: heddle_effect -->
```json
{ "format": 2,
  "moments": {
    "charge":  [ { "rate": [6, 40], "shape": "sphere", "radius": 0.9, "speed": -2, "life": 9, "size": 0.08, "colour": ["wood", "gem"] } ],
    "flight":  [ { "rate": 90, "life": [6, 12], "size": [0.16, 0], "opacity": [0.9, 0] } ],
    "impact":  [ { "from": "heddle:example_sparks", "burst": 24 }, { "from": "heddle:example_ring", "start": 1 } ],
    "fade":    [ { "from": "heddle:example_smoke" } ] } }
```

A file has `moments`, for a spell, or simply `layers`, for anything else. Each is a list of 1 to 16 layers. `note` is a remark, in the file or in any layer.

| Moment | When | Effect ID |
|---|---|---|
| `charge` | while the spell is wound up, at the hand | `x:bolt/charge` |
| `release` | as it leaves the hand | `x:bolt/release` |
| `flight` | while a bolt flies, on the bolt; or along a line | `x:bolt/flight` |
| `impact` | where it lands | `x:bolt/impact` |
| `linger` | while a zone lies there | `x:bolt/linger` |
| `fade` | by itself, once: after the `linger`, or after the impact where the file has no `linger` | (follows) |

Each moment is an effect of its own, so whatever plays effects by ID names a moment directly. A moment the file leaves out plays nothing. A moment of a file that is not there shows the [plain mark](spell-files.md#when-it-cant-be-played) (0.28.0). A file with `layers` plays under its own ID.

A bolt's `flight` and a zone's `linger` are held for as long as the bolt or the zone is there. Give their layers a `rate`, or a `burst` with `every`: a bare `burst` shows once and is gone.

## A layer

<!-- schema: heddle_layer -->
```json
{ "note": "sparks that fly out, slow and fall", "sprite": "minecraft:generic_0",
  "burst": 14, "life": [8, 16], "shape": "ball", "radius": 0.1, "speed": [3, 7], "drag": 0.8, "lift": -9,
  "size": [0.1, 0.03], "stretch": 0.04, "colour": ["#FFFFFF", "gem"], "opacity": [1, 1, 0] }
```

Distances are blocks, times are ticks (20 a second), speeds are blocks a second.

| Key | Means | Usually |
|---|---|---|
| `from` | the layer this one is made from (below) | |
| `sprite` | a picture, `assets/<ns>/textures/particle/<path>.png`, or up to 32 shown in turn over a life | `minecraft:glow` |
| `particle` | a vanilla particle instead, in vanilla's own form | |
| `photon` | a Photon effect instead, `assets/<ns>/fx/<path>.fx` | |
| `start`, `length` | when it begins within its moment, and for how long it lets sprites go | 0, as long as the moment (10 where it does not last) |
| `burst`, `every` | how many at once, and again every so many ticks | 0, once |
| `rate` | how many a second besides | 0 |
| `life` | how long a sprite is there | 10 |
| `shape`, `radius` | where they begin: `point`, `ball`, `sphere`, `disc`, `ring` (the last two across the effect's direction) | `point`, 0.25 |
| `speed` | outwards; below 0 draws them in | 0 |
| `push` | along the effect's direction; below 0 trails behind a bolt | 0 |
| `lift`, `drag`, `swirl` | speed gained upwards a second; share of speed lost a second; degrees a second about the direction | 0 |
| `size`, `vary` | width over a life; how much smaller each may be, as a share | 0.2, 0 |
| `colour` (or `color`) | over a life | `"gem"` |
| `opacity` | over a life, 0 to 1; the game draws nothing below 0.1, so soft edges end there | 1 |
| `spin`, `stretch` | degrees a second; drawn out along the motion by this many seconds of it | 0 |
| `facing` | `camera`, or `flat` across the direction, as a ring on the ground | `camera` |
| `glow` | `true` adds light and shows in the dark; `false` is laid over and lit by the world, as smoke | `true` |
| `follow` | sprites already there move with the effect | `false` |

- **Over a life or a length** (`size`, `opacity`; `rate` over the layer's length): one number; 2 to 16 evenly spaced, `[0, 1, 0]`; or `{ "points": [[0, 0], [0.2, 1], [1, 0]], "ease": "out_cubic" }`.
- **Least and most** (`life`, `speed`, `spin`): `[8, 16]` gives each sprite its own between them.
- **Colours:** `"gem"` and `"wood"` are what the spell is played in, `"#RRGGBB"` is fixed, and `{ "of": "gem", "towards": "#FFFFFF", "by": 0.6 }` is one moved towards another. Up to 8 in a list. With no gem a layer is white; with no wood it takes the gem's. **Grey pictures take colour best.**
- **Vanilla particles** keep their own look: the layer decides how many, where and how fast. A `minecraft:dust` takes the layer's `colour` if it names one. They are not counted by the preview or the cap.
- **Photon effects** begin with the layer and are let go at its end; they take the layer's `colour` only if it names one, and are nothing without Photon or with `photon_colour` off (`heddle-client.toml`). They are not counted either.

## Layers used again

A file at `assets/<ns>/heddle_layers/<path>.json` holds one layer. Another layer takes all of it with `"from": "<ns>:<path>"` and writes only what differs. Change the shared file and every effect made from it changes, also live. A layer may be made from one that is itself made from another, 4 deep. A layer that names another `sprite`, `particle` or `photon` draws only that.

## What it costs

The preview's line above the hotbar: sprites now and at most since the last save, milliseconds a frame and a tick, and all layered effects against the cap. The milliseconds are the processor's, measured; **what the graphics card spends is not in them**, and grows with "square blocks of blending" in `/heddle effects cost`. Few large sprites can cost more than many small ones.

- One layer has at most 512 sprites. All layered effects together have at most `effect_sprites` (4,000; `[effects]` in `heddle-client.toml`).
- Past three quarters of the cap new sprites thin out. Half as many are let go beyond 48 blocks and none beyond 96. The game's Particles setting (Decreased, Minimal) lets go a half or a fifth.

## With shader packs

Layers are drawn in the game's own particle pass with its own shader, which Iris replaces with the pack's. Heddle brings no shader, on purpose: the pack sets Iris's `allowUnknownShaders=false`, and by Iris's code (read, not tried) a mod's own shader then draws nothing in the level while a shader pack is on. How bright a glowing layer looks is then the pack's choice. A Photon layer goes by Photon's own Iris settings.

**Complementary Reimagined (r5.6.1) knows some of the game's particles by their colour alone,** and takes a layer's sprites for them. What counts is the sprite's colour times the layer's, each part from 0 to 1:

| Taken for | When | Then |
|---|---|---|
| Water | blue over 0.75 and well over red and green together, green under 0.425 and a quarter more than red | Grey, with more than half of its dots left out |
| Smoke | any opacity below 1, and a colour that isn't bright (the squares of its parts sum to less than 1) | Half as opaque |

So a turquoise sprite in a violet gem's colour loses that colour: the ring of `heddle:example_zone` in the preview's own violet is a faint grey at night, and can't be made out on grass at noon. White or grey sprites keep a violet, since it holds more red than green. **Look at an effect with the pack on, by night and by day, in more than one gem colour.** Other packs have rules of their own.

## For code

`EffectCall` carries the gem's colour as `argb` and the wood's as `second` (0.26.0, `withSecond`). Play a moment that lasts (`charge`, `flight`, `linger`) as a timed `EffectRun` and stop its handle: what is in the air lives out its life, and a `linger` then fades. Play the others once. A plain effect file under the very ID of a moment (`x/heddle_effects/bolt/impact.json`) goes before the moment. The direction is the anchor's normal, and in `flight` the way it moves.

`live_effects` in `heddle-client.toml` has saved files read live from the start; `live_effect_folders` lists the assets folders looked at (`kubejs/assets`), four times a second on a thread of its own. It is off for players. Heddle reads the folder itself because KubeJS keeps its list of asset files until a resource reload (`KubeFileResourcePack.getGenerated`), so a new file would not be seen through it.
