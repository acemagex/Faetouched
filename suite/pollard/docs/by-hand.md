---
title: "Pollard: Felling by Hand"
summary: "The notch, the back cut and the wedges as steps of one Stint sequence: what each does, its settings and figures, what players see, the two items, the files to replace."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/pollard/src/main/java/dev/acemagex/pollard/fell/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/item/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/client/**
  - suite/pollard/src/main/resources/**
depends_on:
  - suite/pollard/docs/tree-and-fall.md
  - suite/stint/docs/data-formats-targets-and-sequences.md
relates_to:
  - knowledge/gameplay/professions/felling-by-the-lean.md
---

# Felling by Hand

A tree is felled through a [Stint](../../stint/docs/index.md) record. Stint keeps the work, says who holds it, and lets anybody go on with it once the last one has left. Pollard adds what is a tree's own: a path to trace and two steps.

**To begin:** sneak and right-click the foot of a trunk with an axe. A click without both begins nothing, so the axe, the saw and every other tool do what they always did; on a tree that is being worked on, any click nothing else takes joins in. A guard that refuses the felling refuses it here, before the work, and is asked again each time the saw is set to the trunk (whoever took the work up from another was not asked yet) and at the end. **A claim that hears only the game's break event** is asked at the end alone, since that event says the block breaks now. Where it refuses, the tree stands with all the work on it, and the next click fells it once it may be felled.

**Chopping it after all:** whoever works on the tree may chop it the ordinary way, at any height and through its bark, and so may anybody once nobody is at it. Nobody else may until then (`tree/Chopped`). However it goes, by fire and by command too, the work on it is over.

## The Files

| File | Says |
|---|---|
| `data/pollard/stint/target/tree.json` | Which trees, with what in the hand, and how long the work is held (3 minutes idle, 12 blocks away) |
| `data/pollard/stint/sequence/fell.json` | The steps below, the step's settings, and the fall at the end |

A data pack may replace either. A step of the sequence:

| Step | Type | Does |
|---|---|---|
| `mark` | `stint:mark` | The click itself |
| `notch` | `stint:trace` with the path `pollard:notch` | Two strokes: a level cut, and a sloping one down to meet it |
| `back_cut` | `pollard:saw` | A hold on the other side, until the trunk creaks |
| `set_wedges` | `pollard:wedges` | As many wedges as the lean asks for, often none |
| `drive` | `stint:hammer` | Drives them home; passes by itself when there are none |

Then `pollard:fell` with `"toward": "aimed"` and `"log": true` fells the tree and leaves [its log](felled-log.md).

## The Notch: Path `pollard:notch`

No settings. The two lines lie on the side of the trunk the player stands before, right across the bark, 0.375 blocks above the foot and from 0.75 down to there. Until something of it is cut, whoever takes the work up from another side moves the notch to that side.

How **true** the notch is, is the share of the strokes that kept to the lines (the `accuracy` the step tells, not its score). Going over a line again and again does not make up for strokes that went astray: no more of the good ones count than one pass brings. What strays more than 0.2 blocks past the cuts is no stroke and counts neither way, and a new press before anything is cut begins the notch anew. A notch holds a lean to the side of 2 degrees when it is rough and of 6 when it is true, evenly between.

## The Back Cut: `pollard:saw`

| Setting | Default | Meaning |
|---|---|---|
| `tool` | any hand | An item, or a tag with `#`, that the sawing hand must hold |

Hold the use button on the back of the trunk. **Everything follows from the time held** (`rules/Saw`): the server works at the press, at the creak, when the hinge is gone and when the button is let go, and does nothing in between.

| Let go | What happens |
|---|---|
| Before the creak | The tree stands; what is sawn stays sawn |
| While it creaks (24 ticks, for every trunk) | The step passes with a score of 1 and a hinge |
| Not at all | The step passes with a score of 0 and no hinge: the tree falls as it leans |

- **Time:** 7 ticks for each pixel of the trunk's radius, 48 at least. A trunk one block thick takes 56.
- **Looking away** lets go. **Anything else that ends the hold**, as walking off, a menu, leaving the game or another tool in the hand, leaves the cut where it is, and no further than where the creak begins: whoever goes on has all of the creak to let go in.
- **Wear:** the cut costs the tool half the trunk's radius, as chopping costs an axe.
- **Numbers:** `hinge`, the share that is left; `fortune`, once the cut is made, the level of Fortune on the tool that made it. The tree's wood goes by that level, as chopping goes by the axe before its wear, whatever is in the hand when it falls.

## The Wedges: `pollard:wedges`

No settings. Its `input` is the wedge, drawn one to a click (with none the wedges cost nothing), so a step after it can drive what it set (`"props": "set_wedges"`).

| The tree leans away from its notch by | Wedges |
|---|---|
| 1 degree or less | None: the step passes at once |
| Up to 4, up to 5.5, more | 2, 3, 4 |

With no hinge left it takes none. The wedges come back when the tree falls (`"returns": "on_complete"`). How evenly they were driven is scored by `stint:hammer`, and nothing uses that score.

## Which Way It Falls

`rules/Worked` reads the notch, its trueness and the hinge from the record, and `rules/Aim` decides with the lean. The table is in the [design](../../../knowledge/gameplay/professions/felling-by-the-lean.md#which-way-it-falls). Nothing else counts, so the way the tree is drawn changes nothing.

## What Players See

Everybody near by sees the work; only its holder has things to click.

- **A strip on the ground** on the notch's side, as long as the tree is tall, crown and all. A fainter one lies where the lean would pull the tree round to, and fades as the notch gets better.
- **The notch** dark on the bark once it is cut, and the back cut growing round the trunk while somebody saws.
- **Ghosts** of the wedges still to be set.
- **A plumb line** (`pollard:plumb_line`), hung on a trunk with a right-click: a string beside the trunk on the side it leans to, as far out as it leans. Only the player who hung it sees it. It is taken in when the item is put away, after a minute, or 10 blocks away.

The notch, the cut and the string are drawn on square trunks as wide as the tree's radius, the notch and the cut on the bark as [it leans](leaning.md).

**Cost:** the server listens to no tick; at each break of tree wood it looks down the trunk for a tree that is worked on. A client looks at two empty holders each tick while nobody fells a tree near by, and draws nothing.

## Placeholders

Every figure on this page, both items' looks, all sounds, and that an axe is what saws. No recipe makes the items. To replace, under `src/main/resources/assets/pollard/`:

| File | Is |
|---|---|
| `models/item/plumb_line.json`, `models/item/felling_wedge.json` | The items |
| `models/heddle_prop/wedge.json`, `models/heddle_prop/bob.json` | The wedge in the cut, the weight on the string |
| `sounds.json`: `chop`, `saw`, `creak`, `wedge` | The game's own sounds, until there are `sounds/<name>.ogg` files |
