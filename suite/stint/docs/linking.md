---
title: "Stint: Linking a Sheet"
summary: "stint:link and the link board: rings linked in a set order by looking along a lit path, half-done sheets, settings and limits."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/stint/src/main/java/dev/acemagex/stint/link/**
  - suite/stint/src/main/java/dev/acemagex/stint/client/LinkClient.java
  - suite/stint/src/main/java/dev/acemagex/stint/api/block/LinkBoard*.java
depends_on:
  - suite/stint/docs/architecture.md
  - suite/heddle/docs/scenes-weaves.md
---
# Linking a sheet (0.29.0)

Rings lie in staggered rows on a board, and a player links them to a sheet: the use button held, the look drawn along a lit path. The path runs along the gap between the first two rows, back along the next gap, and so on. The next link is bright, the few after it dim. A straight drag takes a whole row.

## What a player does

| Gesture | What it does |
|---|---|
| Use with loose rings in the hand, on an empty board | Lays one down. A finished sheet can be laid down too |
| Hold use on the sheet and look along the path | Closes every link the look passes, in order, at any speed |
| Leave the path, or let go | Nothing, and nothing is lost |
| Sneak and use | Lifts off what lies there, as far linked as it is |
| Break the board | What lay on it falls, as far linked as it is |

The last link turns the rings into the sheet. No bar and no number shows how far it has come: the rings do, each drawn closed once it holds the row above. Rings linked in part say so in their tooltip.

Work is done in survival, as every stint. In creative the path is not lit; laying down and lifting off work.

## How far the sheet has come

It is one number, the links closed so far, and **the rings hold it**, not the stint: the component `stint:links` (`done`, `total`). So it stays through lifting, storing, leaving and a restart, and anyone may go on. One visit is one stint, which ends with the last link or when the player leaves. Rings with no link carry nothing, and stack with fresh ones. If a pack changes the size of the sheet, half-done rings keep their share of it.

`columns` rings in `rows` rows have `(2 × columns - 1) × (rows - 1)` links: 253 for 12 by 12, in 11 drags.

## Which links a look takes

`LinkPath.sweep` works out, each frame, which links lie on the straight way from the last look to this one. So a flick takes as much as a slow drag. Lengths are in rings:

- **Along the path** a look takes a link from 0.25 short of it to 1.2 past it. So a drag need not begin exactly on the bright link.
- **Across it** the look may be `band / 2` off. A turn of the head alone draws a bow over a sheet that lies flat, about 1.5 rows deep in the row nearest to a player who stands close; `band` 2 holds it.
- **A new row** begins only once the look is at least half a row down from the last one. So no drag runs on into the next row, and a drag back along the same line links nothing.

The look is met with the plane of the lit path, 0.03 blocks over the board, so what is lit is what counts.

## A board

A pack registers `dev.acemagex.stint.api.block.LinkBoardBlock(properties, target)` under its own ID, with its item, model and drop. `target` names the target file whose sequence has the `stint:link` step; the block takes its settings from there. It is two pixels thick, with two block states: `facing`, and `upright` when it was put against the side of a block. Flat, the first row lies farthest from the player who put it down. No hopper or pipe reaches what lies on it.

A target file and a sequence, both format 1:

<!-- schema: stint_target -->
```json
{ "format": 1, "kind": "heddle:block", "blocks": "mypack:link_board", "floor": "none", "sequence": "mypack:mail" }
```

<!-- schema: stint_sequence -->
```json
{
  "format": 1,
  "harvest": false,
  "steps": [
    {
      "id": "link",
      "type": "stint:link",
      "settings": {
        "rings": "mypack:loose_rings",
        "sheet": "mypack:mail_sheet",
        "open_model": "mypack:heddle_prop/ring_open",
        "closed_model": "mypack:heddle_prop/ring_closed"
      }
    }
  ]
}
```

## Settings of `stint:link`

| Key | Default | What it is |
|---|---|---|
| `rings`, `sheet` | needed | What is laid down, and what it becomes. Two different items |
| `columns`, `rows` | 12, 12 | 2 to 32 each |
| `width` | 0.8 | The longer side, in blocks (0.1 to 1) |
| `band` | 2.0 | How wide the strip is in which a look counts, in rows (0.25 to 4) |
| `ahead` | 6 | How many links are lit, the next one included (1 to 32) |
| `open_model`, `closed_model` | needed | A ring not yet held by the row above, and one that is: files of `models/heddle_prop/` |
| `path_colour`, `next_colour` | `0x90FF8C10`, `0xFFFFB820` | The dim path and the bright link (ARGB, as a number). Take strong colours: a shader pack bleaches bright rings nearly white, and a pale path with them |
| `link_sound`, `done_sound` | none | A sound for the links, heard by those near, and one for the finished sheet |

The step is always required (`optional` is refused), and carries no score and no quality: rings are stock. Its sequence has `"harvest": false` and neither `yield` nor `results`, which are refused: every visit completes the stint, so each would pay.

## Between client and server

- The client works out the links and shows them at once. It tells the server the new number once a tick; the server writes it on the rings and tells everybody in sight (`stint:linked`: dimension, place and number). What the server has not confirmed after 1.5 seconds opens again.
- **The server trusts the number within limits:** never backwards, never more than three gaps in one act (a client that is further ahead says so in steps), and only from the player whose stint it is. A changed client could link a sheet faster than a hand can. It gains time, nothing else.
- A client gets the settings with the board itself. After `/reload` with other settings, a board shows the old ones until its chunk is sent again.
- A sheet in another dimension, seen through a portal of Immersive Portals, is not drawn; it is there once the player is. A board on a Create contraption shows no rings.
- **What it costs:** a sheet is one [weave](../../heddle/docs/scenes-weaves.md). Boards never tick. Thirty half-linked sheets in sight add about 0.05 ms to a frame of 0.54 ms, and 0.17 ms to one of 2.40 ms with the pack's shader; linking one of them costs too little to be told apart ([the trial](../../../prototypes/mail-look/README.md), 2026-12-31).
