---
title: "Haft and Helm Traits: What a Piece Has About It"
summary: "Trait files: what a dye, how well a blade was forged or how fine a cloth is gives the tool or garment its piece is in, and why a rule there reads only that piece."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/data/Trait.java
depends_on:
  - suite/haftandhelm/docs/making.md
relates_to:
  - suite/haftandhelm/docs/armour.md
---

# Traits

A [piece file](making.md#a-piece-datanamespacehaftandhelmpiecepathjson) says what every such item gives. A trait file says what a piece gives by what is on its own stack: a dye that does the same on any cloth, a treated wood, a blade forged better than others of its kind.

## A trait: `data/<namespace>/haftandhelm/trait/<path>.json`

<!-- schema: haft_trait -->
```json
{
  "format": 1,
  "name": "keeps the heat out",
  "places": ["garment", "lining"],
  "when": { "type": "qualia:quale_is", "quale": "mypack:dye", "has": "madder", "carrier": "item" },
  "attributes": { "minecraft:generic.burning_time": -0.2 },
  "against": {
    "#minecraft:is_fire": { "type": "curve", "input": { "type": "qualia:quale", "quale": "mypack:cloth", "carrier": "item" }, "points": [[1, 0.1], [3, 0.25]] }
  },
  "pricks": 1
}
```

And one for a tool: the better it was forged, the longer its edge lasts.

<!-- schema: haft_trait -->
```json
{
  "format": 1,
  "name": "well forged",
  "places": ["head", "blade"],
  "when": { "type": "qualia:quale_is", "quale": "mypack:forging", "at_least": 50, "carrier": "item" },
  "lasts": {
    "edge": { "type": "curve", "input": { "type": "qualia:quale", "quale": "mypack:forging", "carrier": "item" }, "points": [[50, 1], [100, 1.5]] }
  },
  "mining_speed": 1.1,
  "damage": 1.1
}
```

| Key | What |
|---|---|
| `name` | What a tooltip says of a piece that has it. On the tool it follows the piece's own name: `Moon Silk: keeps the heat out` |
| `places` | The places on a tool at which a piece has it, one or a list. Left out: every place |
| `when` | A Heddle condition about the piece's stack |
| `attributes` | As in a piece file: what it adds to the attributes of whoever holds the tool or wears the garment. Held within -1024 and 1024 |
| `against` | As in a piece file: the share of a kind of damage a garment takes off after armour. Held within 0 and 1 |
| `pricks` | As in a piece file: the damage a garment does to whoever strikes its wearer from close by. Held within 0 and 1024 |
| `lasts` | How many times as long parts of the tool last, by the place each part has on it. With 1.5 everything that wears the part wears it by two thirds. Held within 0.01 and 100 |
| `mining_speed` | As in a piece file: how fast the tool digs, against one without it. Held within 0 and 100 |
| `damage` | How hard the tool hits, against one without it: the whole blow, the hand's own 1 as well. Held within 0 and 100 |

`name`, `when` and at least one of the keys after it are needed. Each amount is a number or a Heddle quantity about the same stack.

Trait files are read after the piece files, and go to the clients with them. They are refused by the [same rules](data-files.md) as every other file, and a place that no piece file has is warned of. `/haftandhelm list` shows them, and `/haftandhelm held` those of the pieces in the held tool.

## What adds up

A piece has every trait whose `when` says yes, on top of what its piece file gives, and every piece of a tool has its own. `attributes` and `pricks` add up; each `against` takes its share of what the others leave; `lasts`, `mining_speed` and `damage` multiply, with each other and with what the pieces' files and the parts' states say. A garment that protects less, or does not work, gives less of a trait's armour, `against` and `pricks`, as it does of a piece's ([what happens to a blow](armour.md#what-happens-to-a-blow)).

An item that no piece file names has no trait, and neither has a tool that was not put together from pieces.

## A rule reads the piece and nothing else

A file whose `when` or amounts ask about anything but the piece's own stack is refused: the holder, the weather, the time, chance, another piece by its `subject`. The game adds what a garment gives as it is put on, and asks a second time what to take off again. A rule that answered otherwise by then would leave its bonus on the wearer for good. The tooltip asks on a client, so a rule that needs the server is refused too.

- **Qualia's rules** read an item only when they say so: write `"carrier": "item"`.
- **A rule type that is not there** (its mod is missing) is refused with the same words, since nothing is known of it.
- **How worn a piece is** can't be asked: `haftandhelm:part_state` is about a tool's parts, and a piece is no tool. A file that asks it is refused.
- **What depends on the world** belongs in a [cause](data-files.md#a-cause-datanamespacehaftandhelmcausepathjson), whose rules may read all of it, the pieces included: a lining that never gets damp, or a fine one that wears slower.

## What it does not do

- **`against` and `pricks` do nothing on a tool,** only in a worn garment, and **`mining_speed` and `damage` do nothing in a garment,** though the tooltip still tells the trait's `name`. Give a trait the `places` that fit it.
- **`lasts` slows no mending.** A cause that takes wear off, such as a lining that dries, and a mend take off as much as from any part. It tells on wear to come, never on wear that is there.
- **No trait changes what a tool can break.** That is the piece file's `too_hard`.
- **It does not change how a piece looks.** A dyed piece is drawn as an undyed one.
- **It gives no part and no build.** Those are the piece file's.
- **It does nothing for a stack that lies loose** but tell what it would give.
