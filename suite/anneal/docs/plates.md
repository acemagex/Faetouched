---
title: "Anneal: Plates"
summary: "A work that is a sheet of metal (0.2.0): struck mark by mark over a stake on the anvil, turned by hand, bending as it is hit; its keys, art and sounds."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/anneal/src/main/java/dev/acemagex/anneal/data/Plate.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/client/Plates.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/station/TurnPlate.java
  - suite/anneal/src/main/java/dev/acemagex/anneal/strike/PlatePicks.java
---

# Plates (0.2.0)

A bar takes its blows anywhere. A work with a [`plate`](#the-plate-key) is a sheet, and each blow must land on the mark whose turn it is. It lies on a stake on the smith's anvil. The rules of the marks are Stint's ([Marks on a Sheet](../../stint/docs/marks-on-a-sheet.md)); heat, cracks and burning are the same as a bar's.

## At the Anvil

| The smith | Then |
|---|---|
| Lays the sheet on | It lies square. A line tells how to turn it |
| Holds the use key on it and looks to a side | It turns, 2.5 degrees for one of the look. The view stands still meanwhile, and nothing can be struck |
| Presses the use key for less than half a second | They lift it off, with its marks |
| Strikes the bright rings | A good blow: the sheet bends and one ring goes. The dim rings are the next mark. The rings alone show how far it is: no line counts the blows |
| Strikes another mark | Nothing is shaped, but the blow takes its heat |
| Strikes beside all marks | A dent. It wants a blow of its own once the marks are done; a line says so then |
| Strikes when it is too cold or too hot | A crack, as with a bar. No rings are shown then |
| Strikes the anvil beside it | Nothing. A line says to aim at the ring |

The last mark, or the last dent after it, finishes the work. A bare hand or another tool never harms it. Creative players can turn a plate but not strike it, as with a bar.

**The turn belongs to the anvil.** It is saved and everyone sees it, and it starts at zero when a piece is laid down. The client sends it about ten times a second while turning (`anneal:turn_plate`), and once more as the key is let go. A blow is judged by the turn the server knows, and only from a smith whose own click could reach the anvil.

One that somebody else works at can't be turned or lifted ([a visit](architecture.md#a-visit-to-the-anvil)).

## The `plate` Key

In a work file, whose other keys are those of [every work](data-formats.md#a-work):

<!-- schema: anneal_work -->
```json
{
  "format": 1,
  "metal": "mypack:sheet_iron",
  "blank": "mypack:flat_plate",
  "look": "mypack:flat_plate",
  "result": { "item": "mypack:bent_plate" },
  "blows": 5,
  "chill": 3,
  "burn": { "limit": 100, "warn": 40 },
  "crack": { "limit": 4, "warn": 3 },
  "forging": { "heats": 1, "per_heat": 0.1, "per_crack": 0.15, "burnt": 0.4 },
  "plate": {
    "form": { "width": 0.5, "length": 0.56, "round": 1, "bow": [0.12, 0.14] },
    "marks": [ { "at": [0, 0], "hits": 3 }, { "at": [0, 0.17], "hits": 2 } ],
    "reach": 0.07,
    "dents": { "most": 4, "hits": 1, "depth": 0.02 },
    "stake": { "height": 0.1875, "model": "mypack:heddle_prop/ball_stake" },
    "textures": { "metal": "mypack:block/sheet", "ring": "mypack:block/ring", "dent": "mypack:block/dent", "arrow": "mypack:block/arrow" }
  }
}
```

| Key | Meaning | Allowed |
|---|---|---|
| `form.width`, `form.length` | The flat sheet, in blocks | 0.1 to 1; required |
| `form.round` | 0 for square corners, 1 for a disc or an oval | Default 0 |
| `form.thick` | How thick it is drawn | 0.001 to 0.1; default 0.02 |
| `form.bow` | How far the finished edges lie under the middle: left and right, then front and back | Up to 0.6 of the width and of the length; required |
| `marks` | In the order they are struck. `at`: across and along from the middle, on the flat sheet. `hits`: the good blows it needs (default 1) | 1 to 32, each on the sheet; required |
| `reach` | How far from a mark's middle a blow still counts, to its sides as the smith sees it. Along their line of sight it is up to twice as far, since a ring looks flat from an anvil's side | 0.01 to 0.5; required |
| `dents` | `most` at once, the `hits` that raise one, and its `depth` for the eye | 0 to 16, 1 to 100, 0 to 0.1; defaults as above |
| `stake.height` | How high the stake's head stands over the anvil's face | 0 to 0.8; required |
| `stake.model` | A block model in `models/heddle_prop/`, standing on the anvil's face. Its head may reach 0.16 blocks from the middle, corners and all: as the metal over it comes down, it is drawn deeper in the anvil, so that it never sticks out | Optional |
| `textures` | Four pictures from `textures/block/`. `metal` in pale grey, since heat colours it; `ring` in white; `arrow` pointing to the right | Required |

`blows` must be the sum of all `hits`. A plate takes no `quench`.

**Give sheet metal a metal file of its own.** A thin sheet is turned and aimed at, so it takes longer than a bar. The pack's `faetouched:sheet_iron` cools five times as slowly as `anneal:iron`: one heat, from bright yellow, lasts about 40 seconds.

## Sounds

In `assets/anneal/sounds.json`; the game's own sounds stand in for now.

| Event | File to make, in `assets/anneal/sounds/` | Heard when |
|---|---|---|
| `sheet_hit` | `sheet_hit.ogg` | A good blow; higher when hotter |
| `sheet_dent` | `sheet_dent.ogg` | A blow beside its mark |
| `mark_done` | `mark_done.ogg` | A mark has all its blows |
| `plate_done` | `plate_done.ogg` | The plate is finished |

The mod ships no plate of its own. The pack's knee plate is `minecraft/kubejs/data/faetouched/anneal/work/armour_knee.json`; the server rows play one made of the game's own things, in the jar's folder `anneal_test/`.
