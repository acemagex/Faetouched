---
title: "Nock Architecture: Bend, Pull & Tillering Stick"
summary: "How Nock works out a bow's bend and its limit, why a pull needs no messages, how a bow is strung and shoots, and which files the author replaces."
kind: spec
status: active
updated: 2027-01-01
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
| `rules` | The limbs, the bow, the pull, the stringing, the shot, and the shape and faces of a bent bow, in plain Java with no game class |
| `stave` | The stave set up as a workpiece and what its carving gives ([staves.md](staves.md)) |
| `item` | The rough bow, the bowstring, the longbow and the drawknife, and how a bow and a shot are stored on an item |
| `stick` | The tillering stick: its block, what it keeps, its picks, where the bow lies, its words and sounds |
| `arrow` | The arrows ([arrows.md](arrows.md)): the item, what flies, what a part does, the stint's step and outcome |
| `client` | Drawing the bow and the words, and handing Heddle what can be picked |
| `compat/emi/client` | The pages in EMI ([staves.md](staves.md)) |
| `command`, `test` | `/nock`, `/nockc` and the server rows |

Every number of the bend, the pull and the stringing is in `rules/Figures`, what a longbow's shot does is in `rules/Shot`, and the words for it are in `rules/Grade`. How long a silent hand is kept, how far a puller may step back and how often a bow creaks are in `stick/StickEntity`; how long the things last is in `item/NockItems`.

## The Bend Rule

A bow has eight parts, four a limb, each with a **stiffness**: 1 is right for its place. One string pulls both limbs, so every part feels the same force and bends by its share (`Limbs.bend`): a stiff part stays flat, a weak one kinks.

- **A stroke** takes a fixed bit of stiffness from one part, down to a least. Nothing puts wood back.
- **The limit** (`Limbs.limit`) is how deep the limbs can be drawn. The part farthest from the mean sets it. A kink counts in full, a flat place by less.
- **Weight** is the force at a full draw, **trueness** how alike the parts bend. Both are for the finished bow.
- **Tillered** means that the limbs bear a full draw. The item is then named Tillered Bow.

The tooltip tells how often a bow was scraped and, once it holds a full draw, how evenly it bends. It never tells where it is stiff: the bend shows that.

## A Pull

`Pull` is a start tick, a start depth and a limit. Depth, creak, crack and full draw all follow from the time passed, so server and client work out the same and **nothing is sent while somebody draws**: the client is told the start tick, and later the notch.

- **A creak always means that this pull, held on, breaks the bow**, and leaves at least the ticks it takes to draw through the warning. Limbs that bear a full draw never creak.
- **Let go**, the string falls back into the last notch it passed and stays there, so the bend can be looked at while it is scraped.
- **A stroke that leaves the limbs too uneven for that notch** lets the string slip back to one they bear. It never breaks the bow.
- **Cracked**, the bow is gone and the loot table `nock:gameplay/cracked_bow` says what is left: two sticks.

## Stringing

A tillered bow lies on the stick. Holding the use key **with a bowstring** (`#nock:bowstrings`) in the main hand bends it against the stick: the string is fast to one tip, its loop hangs still, and the other tip comes down to it at an even pace (`Stringing`, a function of time like a pull).

| Let go | Then |
|---|---|
| Before the tip is at the loop | It slips off. Nothing is used up |
| While it is there, a quarter of a second either way | Strung: one bowstring is used up (none in creative mode). The longbow has all that was put on the bow, and goes into the hand, or with strings left in it into the pack, or to the feet if that is full |
| Well past it | Strung, less true by 1% a tick, 15% at most. The weight stays |

- **A hand that is lost strings nothing**: a key release that never comes, a string swapped for another item, a player who dies or leaves. The loop slips off.
- **A screen that opens lets the loop slip off**, wherever the tip is. The game lifts every key then, but Heddle (since 0.26.1) cancels the held pick before that, and only a release strings the bow.
- **The player's delay is taken off** (at most the quarter second), since what they saw was that old.
- A bow that bears no full draw takes no string, and says so.

## The Longbow

`nock:longbow` is the game's bow in a player's hands, but for three things, which its component `nock:shot` (`weight`, `trueness`) sets when it is strung:

| Property | Sets | From | To |
|---|---|---|---|
| Weight | The arrow's speed beside the game's bow | 80% | 110% |
| Weight | Ticks to a full draw (the game's: 20) | 16 | 26 |
| Trueness | How far the arrow strays beside the game's bow | double | a quarter |

`LongbowItem` tells the game how long its own bow would have been drawn, so an arrow's power and what other mods hear of the shot are as for that bow. One without the component shoots as the game's. It takes the game's bow enchantments. Two worn ones cannot be put together in a crafting grid, which would forget what they were. A grindstone refuses them too, for it asks the same of an item. An anvil joins them, and keeps the first one's shot.

**Seen from behind it,** a heavy bow comes back slowly and a light one fast: the picture, the closing view and the hand (`client/LongbowHand`) all go by the bow's own draw, and the other hand is out of sight meanwhile. The game does these for its own bow, which it knows by its ID, or over 20 ticks whatever the bow.

**Worn out, it loses its string** (component `nock:unstrung`) and stays the item it was, with its shot, name and enchantments, whatever wore it out:

- **`LongbowItem.damageItem`** deals with all wear and hands none on, since the game would take the stack away. NeoForge asks it before the enchantments are asked, so it asks them itself: Unbreaking spares the last of a string as it spares the rest, and an enchantment that adds wear takes no bow. The wear was the string's and goes with it, so there is nothing for Mending to mend.
- **Nobody draws it:** its use duration is below 0, which NeoForge takes for a use that was called off. The use key says why, above the hotbar. A skeleton that carries one keeps its distance and neither shoots nor strikes.
- **On the tillering stick** (`StickEntity.finished`) it takes only a string, and has it on as a tillered bow does, but without strain. Its limbs are not kept in a finished bow: they are drawn bending alike everywhere, as thick as its weight has them.
- **An anvil** joins it with no other longbow (`LongbowItem.joined`): it would count as an unworn one and give the other a string it does not have. A name or a book is put on it as on any bow.

**A skeleton** shoots with it at the skeleton's own speed and spread, as it does with any bow.

**Beside Better Combat** none of Nock's things is a weapon: that mod's presets go by an item's name (`knife` and `stave` are among them) but only to items with attack damage, and these have none.

**Traps found here (2026-12-24),** for any item that carries a component of its own:

- `Inventory.add` says yes and drops nothing when a creative player's inventory is full, so the item is lost. `ItemHandlerHelper.giveItemToPlayer` lays it at their feet.
- The game's repair recipe makes a new stack of two worn ones and forgets every component but the enchantments that are curses. `Item.Properties.setNoRepair()` keeps them out of it and out of the grindstone.
- An item copied by hand into another (name, then enchantments, then lore) always forgets one. `ItemStack.transmuteCopy` takes all, and the few that must go are removed after it.

## The Tillering Stick

`nock:tillering_stick` is two blocks tall and keeps the bow in its lower half.

| Hand | Does |
|---|---|
| Use key with a rough bow, or a longbow without its string, in either hand | Lays it on, its string slack |
| Use key **held** on the bow or the post | Draws; letting go lets the string go |
| Use key **held** with a bowstring in the main hand | Bends a tillered bow, or a longbow without its string, for it |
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
- **Words** stand beside the part or the string they are about. `client/StickWords` draws them on the screen, over the place seen there: in the world an outline runs across the letters and a shader pack draws them in patches. A word goes when its place leaves the screen to the side. `rules/WordPlace` keeps them on the screen and off the crosshair. Farther than 10 blocks off none is told. **Only the player whose hand it answers is sent one** (0.7.3, `StickEntity.say`), as a block event to them alone: others near see and hear the work and read nothing. A creak, a crack, a slip and a full draw have a sound with a subtitle too; the words that only explain why nothing happened have none.

## Commands

| Command | Does |
|---|---|
| `/nock setup` | A stick two blocks ahead with a rough bow on it, a drawknife and a second rough bow in your pack |
| `/nock setup tillered` | A stick two blocks ahead with a tillered bow on it, three bowstrings and a second tillered bow in your pack |
| `/nock setup unstrung` | A stick two blocks ahead with an unstrung longbow on it; three bowstrings, arrows and a longbow with one shot left in your pack. A string gives way in survival mode only |
| `/nock bow` | A rough bow |
| `/nock longbow <weight> <trueness>` | A longbow with that shot, such as `1.15 0.9` |
| `/nock look` | What the **server** makes of the nearest stick, or of the bow or longbow in your hand |
| `/nockc look` | The same line, worked out by the **client**, with how many bows can be picked and how often a bend was worked out |

## Art and Sound Files

The author's own files replace these stand-ins. Paths are under `suite/nock/src/main/resources/assets/nock/`.

| File | Stands in now |
|---|---|
| `models/block/tillering_stick.json`, `models/block/tillering_stick_top.json` | A plain post of the game's spruce with five pegs. The pegs stand where the string is at each notch: 17.2, 14.4, 11.6, 8.8 and 6 pixels over the floor |
| `textures/block/bow_limb.png` (new) | The game's stripped oak log, on the bow itself |
| `textures/item/rough_bow.png`, `textures/item/rough_bow_tillered.png` | Two bows without a string, drawn by `tools/nock-bow-art.js`: thick and nearly straight, and slender and bent. The script never writes over another picture |
| `textures/item/longbow_unstrung.png` | By the same script: a dark bow with the ends of its torn string at its tips. The model is `models/item/longbow_unstrung.json` |
| `models/item/drawknife.json` | The game's shears |
| `models/item/bowstring.json` | The game's string |
| `models/item/longbow.json`, `models/item/longbow_pulling_0.json` to `longbow_pulling_2.json` | The game's bow, at rest and at three stages of a draw |

Sounds: add the file under `sounds/`, then name it in `sounds.json` in place of the game's own sound.

| File | Heard when | Stands in now |
|---|---|---|
| `sounds/creak.ogg` | The wood nears its limit, or the string slips back | `minecraft:item.crossbow.loading_middle` |
| `sounds/crack.ogg` | The bow breaks | `minecraft:entity.item.break` |
| `sounds/scrape.ogg` | A stroke of the knife | `minecraft:item.axe.strip` |
| `sounds/notch.ogg` | The string passes a notch | `minecraft:block.tripwire.click_on` |
| `sounds/full_draw.ogg` | The limbs hold a full draw | `minecraft:block.note_block.bell` |
| `sounds/laid.ogg` | The bow is laid on | `minecraft:block.wood.place` |
| `sounds/string_on.ogg` | The loop goes into the notch | `minecraft:block.tripwire.attach` |
| `sounds/string_off.ogg` | The loop slips off | `minecraft:block.tripwire.detach` |
| `sounds/string_gives.ogg` | A longbow's string gives way at its last shot | `minecraft:entity.leash_knot.break` |
