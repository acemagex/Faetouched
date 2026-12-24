---
title: "Nock: Staves, Grades & Pages in EMI"
summary: "How a survival player comes by every bow and arrow part, how a stave is carved to a rough bow, which grade each step shows and keeps, and the EMI pages."
kind: spec
status: active
updated: 2026-12-24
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
| Tillering stick | Four planks and a stick |
| Bowstring | Three string |
| Rough bow | A stave, carved in the world |
| Tillered bow, longbow | The [tillering stick](architecture.md) |
| Arrow parts | The game's own things, by the tags `nock:arrowheads`, `nock:arrow_woods` and `nock:fletchings` ([arrows.md](arrows.md)) |

## Roughing Out

The use key on a block sets a stave up there as Stint's tall workpiece. With a knife (`#nock:scrapers`) in the hand the first click begins the carving, which is Stint's own: a guide shows the bow in the wood, and all outside it is carved off.

- **`StaveItem`** places the piece through Stint's service, so the game's rules for placing hold, the piece keeps the stave with all that was put on it, and a stave half carved can be taken along.
- **`nock:stave`** is a target kind with no settings: a workpiece placed from a stave, and no other mod's. Its harvest hands on the stave.
- **`nock:rough_out`** is a yield outcome with no settings: every stave about to be given becomes a rough bow with the same name and other components.
- **`stint/sequence/rough_bow.json`** holds the guide's boxes, the knife it needs, and what a spoiled stave leaves: two sticks.

**Known limits.** Two staves side by side are one target too large, so neither can be begun. Stint asks target files in the order of their IDs: another mod's file for `stint:workpiece` whose ID comes before `nock:` would take a stave for its own.

A rough bow gets its limbs, with their stiff places, when it is first laid on a tillering stick. How well it was carved does not tell in them.

## Grades

How true a thing is stands in one of three words. The figure behind the word is what a shot goes by; the word adds nothing to it.

| Step | Shows | Keeps |
|---|---|---|
| Roughing out | Nothing: a rough bow is a rough bow | The stave's name and components |
| Tillering | The word, on the item, once the bow holds a full draw. Before that it would tell what the eye is to find | The limbs, in `nock:bow` |
| Stringing | The word, beside the bow and on the longbow | All components; the limbs become `nock:shot` |
| Fletching | The word, over the table and on the arrow | `crooked` in `nock:made`, a whole number so that sheaves stack |

A bow **bends evenly** from a trueness of 90%, **a little unevenly** from 65%, and unevenly below that (`rules/Grade`). An arrow flies true, is a little crooked, or is crooked (`rules/Flight`).

## Art File

`suite/nock/src/main/resources/assets/nock/models/item/bow_stave.json` is a stand-in: the game's stick. The stave set up in the world is Stint's workpiece and has Stint's look.

## Pages in EMI

`compat/emi/client/` is loaded by EMI alone. It adds a tab for bow making (carving, tillering, stringing) and one for fletching, each with its workstation. A page shows what goes in, the knife where one is needed, what comes of it in its three grades one after the other, and in a few words what the hands do. A rough bow and a tillered one are one item, and each leads to its own page.

The pages hold their own counts, which a test compares with the shipped files. A pack that changes `arrow.json` still reads the shipped counts there.
