---
title: "Nock: Staves, Grades & Pages in EMI"
summary: "How a survival player comes by every bow and arrow part, how a stave is carved to a rough bow, which grade each step shows and keeps, and the EMI pages."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/nock/src/main/java/dev/acemagex/nock/stave/**
  - suite/nock/src/main/java/dev/acemagex/nock/compat/**
  - suite/nock/src/main/java/dev/acemagex/nock/rules/Grade.java
  - suite/nock/src/main/resources/data/nock/recipe/**
depends_on:
  - suite/stint/docs/index.md
---

# Staves, Grades and Pages in EMI

## Where Each Part Comes From

Every material here is a placeholder: the recipes are files, and the author sets progression and sources.

| Thing | From |
|---|---|
| Bow stave | Two logs, one over the other |
| Drawknife | An iron ingot between two sticks |
| Tillering stick | Three planks, one over the other, and a stick beside the top one |
| Bowstring | Three string |
| Rough bow | A stave, carved in the world |
| Tillered bow, longbow | The [tillering stick](architecture.md) |
| Arrow parts | The game's own things, by the tags `nock:arrowheads`, `nock:arrow_woods` and `nock:fletchings` ([arrows.md](arrows.md)) |

## Roughing Out

The use key on a block sets a stave up there as Stint's tall workpiece. With a knife (`#nock:scrapers`) in the hand the first click begins the carving, which is Stint's own: a guide shows the bow in the wood, and all outside it is carved off. Without one nothing is begun, and the stave can be taken back as the stave it was. The click must find nothing else to do: with a shield, food or a block in the other hand the game uses that instead, and nothing is begun or said.

- **`StaveItem`** places the piece through Stint's service, so the game's rules for placing hold, the piece keeps the stave with all that was put on it, and a stave half carved can be taken along.
- **`Staves.used`** answers the first click, before Stint does, and begins `nock:bow_stave` by name. Stint would ask every target file for `stint:workpiece` in turn (by path, then by namespace), and would note a stint before it asks for the knife. From then on every click is Stint's.
- **`nock:stave`** is a target kind with no settings: the two blocks of one workpiece placed from a stave, and no other mod's. Staves that stand side by side are carved each on its own. Its harvest hands on the stave.
- **`nock:rough_out`** is a yield outcome: every stave about to be given becomes a rough bow with the same name and other components. Its one setting is for [better wood](#better-wood).
- **`stint/sequence/rough_bow.json`** holds the knife it needs, what a spoiled stave leaves (two sticks), and what the player reads then: "Failed: the knife went into the bow". The bow in the wood is **`stint/pattern/rough_bow.json`**, 16 by 32 by 16 cells: a guide of boxes ends at one block's height.

A rough bow gets its limbs, with their stiff places, when it is first laid on a tillering stick. How well it was carved does not tell in them.

### Better Wood

`nock:rough_out` takes an optional `evenness`, a Heddle quantity from 0 to 1, asked about the stave: how far every part of the limbs goes towards their mean stiffness (`Limbs.evened`). Above 0 the limbs are made with the rough bow. The shipped file sets none.

A pack uses it for a stave with a grade of its own. With Pollard's `pollard:soundness`, a quale of Qualia's, the `yield` in the pack's `data/nock/stint/sequence/rough_bow.json` reads:

<!-- schema: stint_sequence#/properties/yield -->
```json
[ { "run": { "type": "nock:rough_out",
    "evenness": { "type": "if", "then": 0.3,
      "condition": { "type": "qualia:quale_is", "quale": "pollard:soundness", "at_least": "clear" } } } },
  { "run": { "type": "qualia:set_quale", "quale": "pollard:soundness", "value": "plain" } } ]
```

- **0.3 is a placeholder.** By the rules a careful bowyer then needs about 13 strokes instead of 21, and the bow keeps about an eighth more weight (`BowyersTest`). Up to 0.5 no bow holds a full draw before its first stroke.
- **The second line** takes the grade off the rough bow, since it has done its work: a longbow shows its own grade alone.
- **Without Qualia or Pollard** the rules answer no, and every stave makes a plain bow.
- **Two logs crafted into a stave** hand on nothing. Whether they should is the pack's too, by Qualia's carry rules for recipes.

## Grades

How true a thing is stands in one of three words. The figure behind the word is what a shot goes by; the word adds nothing to it.

| Step | Shows | Keeps |
|---|---|---|
| Roughing out | Nothing: a rough bow is a rough bow | The stave's name and components |
| Tillering | The word, on the item, once the bow holds a full draw. Before that it would tell what the eye is to find | The limbs, in `nock:bow` |
| Stringing | The word, on the longbow, and beside the bow as it is strung. Of one that was bent too far the stick says only that | All components; the limbs become `nock:shot` |
| Stringing again | The word stays on the longbow, without its string too | All components, `nock:shot` among them |
| Fletching | The word, over the table and on the arrow | `crooked` in `nock:made`, a whole number so that sheaves stack |

A bow **bends evenly** from a trueness of 90%, **a little unevenly** from 65%, and unevenly below that (`rules/Grade`). The percentage on a longbow is never rounded up, so it agrees with the word. An arrow flies true, is a little crooked, or is crooked (`rules/Flight`).

## Art File

`suite/nock/src/main/resources/assets/nock/models/item/bow_stave.json` is a stand-in: the game's stick. The stave set up in the world is Stint's workpiece and has Stint's look.

## Pages in EMI

`compat/emi/client/` is loaded by EMI alone. It adds a tab for bow making (carving, tillering, stringing, and stringing again) and one for fletching, whose workstation is the fletching table. A page shows what goes in, the knife and the tillering stick where they are needed (a stave is carved on the ground, so its page has no stick), what comes of it in its three grades one after the other, and in a few words what the hands do. A rough bow and a tillered one are one item, and so are a longbow and one without its string: each leads to its own page.

EMI writes a repair page for each thing that wears, also where the game refuses it. The plugin takes out two of the longbow's: the crafting grid's, since two longbows make nothing there, and the grindstone's, which uses one up and mends nothing. The anvil's stays: it joins two that have their strings and keeps the first one's shot.

Everything that may be a part of an arrow has a page of EMI's own information kind, which says what it does as that part. Parts that do the same share a page, so a pack's hundred kinds of planks have one. The figures are the data maps' own.

The pages hold their own counts, which a test compares with the shipped files. A pack that changes `arrow.json` still reads the shipped counts there.
