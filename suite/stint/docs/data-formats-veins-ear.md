---
title: "Stint Data Formats: A Vein by Ear"
summary: "A vein worked by ear: sounding on stint:set_props (hidden flaws), wedge on stint:hammer (grips, rings) and stint:sound (one flaw, one blow)."
kind: reference
status: active
updated: 2026-12-25
covers:
  - suite/stint/schemas/sequence.schema.json
  - suite/stint/src/main/java/dev/acemagex/stint/step/Sounding.java
  - suite/stint/src/main/java/dev/acemagex/stint/step/SoundStep.java
  - suite/stint/src/main/java/dev/acemagex/stint/step/Wedges.java
depends_on:
  - suite/stint/docs/data-formats-veins-core.md
  - suite/stint/docs/data-formats-veins-order.md
---
# Stint Data Formats: A Vein by Ear

Two settings (0.15.0, which comes with Stint 0.16.2: 0.16.0 and 0.16.1 lack them) let the player find a vein's flaws and judge its wedges by sound, and a step of its own (0.18.0) hides one flaw for one blow. Each takes `{}` for its defaults, which are stand-in figures. The pack's design is [vein-by-ear.md](../../../knowledge/gameplay/professions/vein-by-ear.md).

## `sounding` on `stint:set_props`

The step's ideal places become hidden flaws. A left-click on the target's rock is a **tap**: it sets nothing, costs nothing, and answers with how near the nearest flaw without a prop is, measured from the middle of the `grid` cell tapped, where a prop set there would stand. A right-click sets a prop as before. It needs `"score": "accuracy"` and `"take_back": false`.

<!-- schema: stint_sequence#/$defs/sounding -->
```json
{ "bands": [ { "within": 0.2, "sound": "stint:vein.hollow", "pitch": 0.6, "dust": 6, "runs": true, "open": true },
             { "within": 1, "sound": "stint:vein.dull", "pitch": 0.7, "dust": 3 } ],
  "clear": { "sound": "stint:vein.ring", "pitch": 1.4 },
  "every_ticks": 6 }
```

| Setting | Default | Meaning |
|---|---|---|
| `bands` | five: hollow to 0.2 and 0.5 blocks, dull to 1 and 1.75, ringing to 2.5 | 1 to 12 answers, nearest first, each `within` above the last |
| `clear` | a high ring and a spark | The answer beyond every band, and once no flaw is left |
| `every_ticks` | 6 | A player's taps are answered at most this often, 1 to 100 ticks |

An answer is a `sound` at a `pitch` (0.5 to 2, default 1) and `dust`, 0 to 32 puffs of the rock's own dust (0: a spark). `runs` lets dust fall from the face. `open` keeps a band for flaws whose own face is open: one under rock answers the next band out, so its rock sounds dull and never hollow until it is dug free. Everyone near hears and sees an answer.

- **Nothing leaks.** While the step is open no client is sent where a flaw is, how near a prop came or the score so far. The answer's band is all there is to read. The step's score is sent once it has passed.
- **A prop quiets its flaw** when it scores above 0 against it. One set too far from any scores 0 and quiets nothing.
- **The round layout is turned.** With `"layout": "sphere"` the places turn about the vertical by an angle drawn when the step begins. They are saved with the record, so leaving, or a restart, moves none.

## `wedge` on `stint:hammer`

Each prop is a wedge the rock grips differently, so its ring tells how tight it is and counting blows does not. It stands in place of `blows`; naming both is refused.

<!-- schema: stint_sequence#/$defs/wedge -->
```json
{ "grip": [0.7, 1.5], "home": 4, "even": 0.5, "pitch": [0.7, 1.6],
  "ring_sound": "stint:vein.wedge", "strain_sound": "stint:vein.strain" }
```

| Setting | Default | Meaning |
|---|---|---|
| `grip` | 0.7 to 1.5 | What a blow tightens a wedge by, drawn once for each between these |
| `home` | 4 | The tightness at which a wedge is home |
| `even` | 0.5 | How much tighter than the slackest a wedge may be and still take a good blow |
| `pitch` | 0.7 to 1.6 | How its ring climbs from slack to home |
| `ring_sound`, `strain_sound` | `stint:vein.wedge`, `stint:vein.strain` | Heard at a good blow or a tap, and at a bad blow |

- **Left-click drives a wedge, right-click taps it.** A tap rings it, at most every 4 ticks, any hand may do it, and it never ends the step before (a blow may, by `ended_by`).
- **A bad blow strains the rock:** it still drives the wedge, but sounds a crack and leaves one under it for everyone to see.
- **The step's score is the share of good blows.** A wedge sinks by its share of `depth`, so a careful eye can check the ear.
- No grip or tightness is sent as such. How far in a wedge stands is its tightness, which a client can work out as an eye can.

## `stint:sound`

One flaw and one blow (0.18.0), for a target of blocks that takes no props (a target file for a zone or an entity is refused with it). The flaw is one cell of the open faces, each as likely as the next (of all outer faces when every one is covered), drawn when the step begins and saved with the record. A left-click is a tap, answered as `sounding` says. A right-click is the blow: it ends the step, scored 1 at the flaw and falling to 0 at `radius`.

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "sound", "type": "stint:sound", "settings": { "grid": 3, "radius": 1, "sound": "minecraft:item.mace.smash_ground", "sounding": {} } } ],
  "yield": [ { "score": { "sound": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ] }
```

| Setting | Default | Meaning |
|---|---|---|
| `grid` | 3 | Cells along a face's edge, 1 to 4. Taps are judged and the blow falls at a cell's middle; the holder sees the cell aimed at |
| `radius` | 1 | Blocks from the flaw at which a blow scores 0, 0.05 to 8 |
| `sound` | none | Heard at the blow |
| `sounding` | the defaults above | The answers |

- **No blow before a tap.** Until one tap has been answered the blow is refused with a hint, since a double click on marking would otherwise spend it. Whoever takes the target up again taps once first too; the flaw stays where it was.
- **Any hand may do it,** and the step is never optional. Rock laid over the flaw afterwards makes it dull, as above.
- A blow in the wrong place costs score only.

## A Deep Vein by Ear

<!-- schema: stint_sequence -->
```json
{ "format": 1,
  "steps": [
    { "id": "mark", "type": "stint:mark" },
    { "id": "spikes", "type": "stint:set_props",
      "input": { "item": "mypack:spike", "count": 3, "returns": "on_complete" },
      "settings": { "prop": { "item": { "id": "mypack:spike" } }, "grid": 3, "draw": "each", "take_back": false, "min_count": 3,
        "placement": "lenient", "score": "accuracy", "layout": "sphere", "sounding": {} } },
    { "id": "chisel", "type": "stint:chisel", "ended_by": "hammer", "settings": { "path": { "type": "stint:web", "along": "spikes" } } },
    { "id": "hammer", "type": "stint:hammer", "settings": { "props": "spikes", "wedge": {} } } ],
  "yield": [ { "score": { "spikes": 1, "chisel": 1, "hammer": 1 }, "run": { "type": "qualia:set_quale_from_score", "quale": "mypack:cut", "carrier": "item" } } ] }
```

## Sounds

Stint registers `stint:vein.ring`, `vein.dull`, `vein.hollow`, `vein.wedge` and `vein.strain`, each with its own subtitle, and plays the game's own sounds for them. A resource pack's `assets/stint/sounds.json` replaces them, or the data names other events.
