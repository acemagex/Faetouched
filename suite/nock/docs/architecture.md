---
title: "Nock Architecture: Bend, Pull & Tillering Stick"
summary: "How Nock works out a bow's bend and its limit, why a pull needs no messages, what the tillering stick keeps, and which files the author replaces."
kind: spec
status: active
updated: 2026-12-23
covers:
  - suite/nock/src/main/java/dev/acemagex/nock/**
  - suite/nock/src/main/resources/**
depends_on:
  - suite/heddle/docs/architecture.md
---

# Nock Architecture

## Packages

| Package | Holds |
|---|---|
| `rules` | The limbs, the bow, the pull, and the shape and faces of a bent bow, in plain Java with no game class |
| `item` | The rough bow, the drawknife, and how the bow is stored on its item |
| `stick` | The tillering stick: its block, what it keeps, its picks, where the bow lies, its words and sounds |
| `client` | Drawing the bow and the words, and handing Heddle what can be picked |
| `command`, `test` | `/nock`, `/nockc` and the server rows |

Every number of the bend and the pull is in `rules/Figures`. How long a silent hand is kept, how far a puller may step back and how often a bow creaks are in `stick/StickEntity`; how long the things last is in `item/NockItems`.

## The Bend Rule

A bow has eight parts, four a limb, each with a **stiffness**: 1 is right for its place. One string pulls both limbs, so every part feels the same force and bends by its share (`Limbs.bend`): a stiff part stays flat, a weak one kinks.

- **A stroke** takes a fixed bit of stiffness from one part, down to a least. Nothing puts wood back.
- **The limit** (`Limbs.limit`) is how deep the limbs can be drawn. The part farthest from the mean sets it. A kink counts in full, a flat place by less.
- **Weight** is the force at a full draw, **trueness** how alike the parts bend. Both are for the finished bow.
- **Tillered** means that the limbs bear a full draw. The item is then named Tillered Bow.

The tooltip tells how often a bow was scraped and never where it is stiff: the bend shows that.

## A Pull

`Pull` is a start tick, a start depth and a limit. Depth, creak, crack and full draw all follow from the time passed, so server and client work out the same and **nothing is sent while somebody draws**: the client is told the start tick, and later the notch.

- **A creak always means that this pull, held on, breaks the bow**, and leaves at least the ticks it takes to draw through the warning. Limbs that bear a full draw never creak.
- **Let go**, the string falls back into the last notch it passed and stays there, so the bend can be looked at while it is scraped.
- **A stroke that leaves the limbs too uneven for that notch** lets the string slip back to one they bear. It never breaks the bow.
- **Cracked**, the bow is gone and the loot table `nock:gameplay/cracked_bow` says what is left: two sticks.

## The Tillering Stick

`nock:tillering_stick` is two blocks tall and keeps the bow in its lower half.

| Hand | Does |
|---|---|
| Use key with a rough bow in either hand | Lays it on, its string slack |
| Use key **held** on the bow or the post | Draws; letting go lets the string go |
| Attack key on a part, with a knife (`#nock:scrapers`) in the main hand | One stroke, one wear |
| Sneaking with an empty main hand, use key | Lifts the bow off, slack |

- **The bow holds everything done to it** (component `nock:bow`: `limbs`, `notch`, `strokes`), so it can be left at any moment and gone on with by anyone.
- **One bowyer draws at a time.** The others are told so. Whoever walks off, dies or logs out lets go. So does a hand not heard from for half a second: a release lost on the way never breaks a bow.
- **It never ticks.** While somebody draws, the block asks for its next tick each time. A pull is not saved: after a restart the string is in its last notch.
- **Each hand on it is asked for first** (`StickBlock.may`): the game's own rules, so nobody works a bow in adventure mode, under spawn protection or past the border, then any guard registered with Heddle.
- **A pick is taken only from a player who reaches the stick** (`StickPicks`). Heddle checks where the hand was, not which target a changed client names.
- A knife that misses the bow does not break the stick. A stick that is removed drops its bow once.

**Tillering is not a Stint.** A Stint keeps the steps and the score of a visit. Here the bow keeps them, there is one act, and what is judged is the wood. A Stint would hold the same facts twice.

## Seeing and Picking

- `client/StickRenderer` draws the bow from `rules/BowMesh`. The faces are worked out anew only while something moves. The four parts of a limb alternate between two shades, so a place can be named.
- `client/StickScenes` gives Heddle two held picks for the string (the post, and the whole bow) and eight clicked ones for the parts, within 8 blocks of the player and only when the bow changed. Far from any bow nothing is done.
- **Words** stand beside the part or the string they are about. `client/StickWords` draws them on the screen, over the place seen there: in the world an outline runs across the letters and a shader pack draws them in patches. A word goes when its place leaves the screen to the side. `rules/WordPlace` keeps them on the screen and off the crosshair. Farther than 10 blocks off none is told. The server sends one as a block event, so everyone near sees it. A creak, a crack, a slip and a full draw have a sound with a subtitle too; the words that only explain why nothing happened have none.

## Commands

| Command | Does |
|---|---|
| `/nock setup` | A stick two blocks ahead with a rough bow on it, a drawknife and a second rough bow in your pack |
| `/nock bow` | A rough bow |
| `/nock look` | What the **server** makes of the nearest stick, or of the bow in your hand |
| `/nockc look` | The same line, worked out by the **client**, with how many bows can be picked and how often a bend was worked out |

## Art and Sound Files

The author's own files replace these stand-ins. Paths are under `suite/nock/src/main/resources/assets/nock/`.

| File | Stands in now |
|---|---|
| `models/block/tillering_stick.json`, `models/block/tillering_stick_top.json` | A plain post of the game's spruce with five pegs. The pegs stand where the string is at each notch: 17.2, 14.4, 11.6, 8.8 and 6 pixels over the floor |
| `textures/block/bow_limb.png` (new) | The game's stripped oak log, on the bow itself |
| `models/item/rough_bow.json` | The game's bow |
| `models/item/drawknife.json` | The game's shears |

Sounds: add the file under `sounds/`, then name it in `sounds.json` in place of the game's own sound.

| File | Heard when | Stands in now |
|---|---|---|
| `sounds/creak.ogg` | The wood nears its limit, or the string slips back | `minecraft:item.crossbow.loading_middle` |
| `sounds/crack.ogg` | The bow breaks | `minecraft:entity.item.break` |
| `sounds/scrape.ogg` | A stroke of the knife | `minecraft:item.axe.strip` |
| `sounds/notch.ogg` | The string passes a notch | `minecraft:block.tripwire.click_on` |
| `sounds/full_draw.ogg` | The limbs hold a full draw | `minecraft:block.note_block.bell` |
| `sounds/laid.ogg` | The bow is laid on | `minecraft:block.wood.place` |
