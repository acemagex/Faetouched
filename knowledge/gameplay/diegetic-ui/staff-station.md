---
title: The Staff Workshop, Worked by Hand
summary: "Replaces Cantrip's staff menu with four blocks, one for each job: what is done at each, how they work together, and what code stays."
kind: spec
status: active
date: 2026-12-22
updated: 2027-01-01
depends_on:
  - knowledge/gameplay/diegetic-ui/library.md
relates_to:
  - suite/cantrip/docs/playable-core.md
  - knowledge/gameplay/magic.md
---

# The Staff Workshop, Worked by Hand

Cantrip's first staff station is one LDLib2 screen. This design replaces it with **four blocks**, and all four are built ([as built](../../../suite/cantrip/docs/workshop.md)). The old station [stands beside them](#changing-over) until the author has played them; "today" and "the screen" below mean that one. Every figure and name here is a placeholder. In plain words: [the author's page](plain-words.md).

## Rulings

**The direction, 2026-12-22:** the author chose "A workshop", described to them as "Every job has its own block", over one stand for everything and over a camera that flies to a bench. Gem cutting therefore has its own block. The same day they chose to **recharge at the attuning stone**, and to build the **reading stand last**. On blocks near each other they said: "Workshop blocks near each other should have a way a player can move an output with one click to a near compatible workshop block. That will feel the best and keep player interaction true."

**Settled, 2026-12-30:** asked what the next stretch of building should go into, the author chose the workshop, to be built as written here.

**Replaced:** Q170 = A, "everything on one screen" (2026-12-16).

**Kept:**

| Ruling | Source |
|---|---|
| The gem is the spell; the glyph modifies it; a carved glyph is permanent | Q134 (their words), Q139 = A |
| The player chooses among cuts they know | Q140 = A |
| "We will likely have a specific gemcutting station and stint later." | The author, with the answers to Q149 to Q152 |
| Every gem type a glyph works with is shown, unlearned cuts included | Q148 = A |
| Gems are swapped only at the station; the spellbook is for reading | Q149 = A |
| Tracing has a station of its own, "to keep tracing general" | Q99 = B |

**A guide, not a ruling here:** for the *tracing* station the author chose a staff that turns in the world by quarter turns while the view zooms (Q97, Q98 = A), and said "Zoom and rotate feels good". The stand borrows that.

## The Four Blocks

![The workshop](workshop.svg)

| Block | What is done there | The staff is |
|---|---|---|
| **Staff stand** | Look at a staff, set and take gems, compare | On the block |
| **Cutting block** | Turn raw gems into cut gems | Not needed |
| **Attuning stone** | Make a staff yours, recharge it | In your hand |
| **Reading stand** | Read everything you know, and what you wear | Not needed |

The sketch shows five objects because two of them are staff stands. **To compare two staves, place two stands.**

## How They Work Together

- **You carry things between them by hand.** Take the staff from the stand, use it at the stone, put it back. This always works.
- **One click sends a finished gem** from the cutting block to a stand nearby ([below](#sending-a-cut-gem)). Nothing moves without that click.
- **Blocks near each other also look.** This is a reading of the ruling, not the author's words: sending needs it anyway. The stand and the cutting block can read a staff on another stand within about 4 blocks. Nothing is linked, set up or saved.
- **Which staff is read:** the one in your main hand; else your own, if it is on a stand in reach; else the nearest. Ties always fall the same way.

| You are at | With a staff on a stand nearby |
|---|---|
| A stand | Each number is followed by its difference from the other staff, in brackets |
| The cutting block | The caption says which faces of that staff the cut would work on |

A small mark shows over the stand being read, so nobody has to guess which one it is. If the trial shows this is confusing, only the staff in the hand is compared, and comparing while trying a gem is lost.

## Sending a Cut Gem

The general rules are Helve's ([Send](library.md#sending)). In the workshop:

- **What is sent:** a cut gem, from the cutting block's tray to a socket on a stand. Nothing else is a finished output yet: raw gems aren't, and the attuning stone holds nothing.
- **Which stand comes first:** one with your own staff, else the nearest. Ties always fall the same way.
- **Which face comes first:** an empty one whose glyph works with the gem, then any other empty one. **A face with a gem is never chosen for you.** It comes last when you step through them, and the caption names what it would replace.
- **The gem that is replaced** goes to your inventory, then the ground, as when you set one by hand.

| Refused when | The caption says |
|---|---|
| No stand with a staff is in reach | No arrow is shown |
| The staff already holds that spell | "S1 is already on this staff" |
| Every face is full | "No empty face. Left click to choose one to replace" |
| Somebody's stint has the stand | "Somebody is working there" |
| The stand changed since you looked | "It changed. Look again" |

## The Rule That Removes the Clutter

**A block answers about whatever is in the player's main hand.** At rest it shows no words.

| In the hand | What looking at a staff on a stand tells you |
|---|---|
| Nothing | What this part is and does |
| A cut gem | What this face would be with that gem |
| Another staff | How the two differ, face by face |

## Every Present Action

| The screen today | In the workshop | Fate |
|---|---|---|
| Opening it with your own staff in hand recharges it | **Attuning stone:** click with your own staff in the main hand, or in the off hand with the main hand empty | Kept |
| "Make mine" and "Yours" | **Attuning stone:** its caption says which. Hold click with the staff in hand to make it yours. A **stand's** caption also says "Yours" | Kept |
| Put or take the staff | **Stand:** click with a staff, full or spent; click the shaft, head or grip with an empty hand | Kept |
| Second staff slot | A second **stand** | Kept |
| Trade the two | **Stand:** click an occupied one with a staff in hand and they swap | Kept, no button |
| Set or take a gem | **Stand:** click the socket with a gem or an empty hand. A gem replaced goes to the inventory, then the ground | Kept |
| Point at a face for details | **Stand:** look at it; look closer for everything | Kept |
| All four faces in one view | **Stand:** turn the staff by its ring, or walk round it | **Dropped** |
| Works, sleeps, waits for a gem; plain or elsewhere | **Stand:** one caption line, with a mark as well as a colour | Kept |
| Difference from the other staff | **Stand:** in brackets after each number; full columns on the page | Kept |
| Comparing and trying a gem at the same time | **Two stands,** with the gem in your hand | Kept |
| Frame and wood bonuses, "N of 4 faces", the warning at 0, "Its wood gives nothing" | **Stand:** the head (frame) or shaft (wood) | Kept |
| Enchantment | **Stand:** the grip | Kept |
| Every stat, tag, and frame or wood bonus | **Stand:** the page, while looking closer | Kept |
| Glyph: gem types, "3 of 5 cuts", unnamed cuts not found yet, pair effects | **Stand:** icons with counts in the caption; the full list on the page | Kept |
| Glyph against the staff's own four gems | **Stand:** four small marks on the glyph's page | Kept |
| Raw gem slot, list of cuts, take the cut gem | **Cutting block,** with a tray for the cut gem | Kept |
| "What you wear" | **Reading stand.** The attuning stone's caption warns about a worn item with no partner | Kept |
| Codex | **Reading stand,** and the spellbook anywhere | Kept |
| Inventory, shift-click | The hotbar; the normal inventory key for the rest | **Dropped** |
| Tooltips for cut-off text, scrolling | Not needed | **Dropped** |
| Contents stay, drop when broken, no hoppers | The same, at every block that holds something | Kept |

What a glyph does *before* it is carved is read at the reading stand, and later where glyphs are traced.

## The Staff Stand

- **Turning** is shared: the block stores which side faces front, and everyone sees the same staff. A click names the *face*, so a turn at the wrong moment can't set a gem in the wrong place.
- **Two players at once:** each sees captions for what they themselves look at and hold. A click says which gem the player saw there; if somebody changed it first, the server refuses.
- **Anyone may take a staff left on the stand**, as today.
- **A gem that can't be read is never overwritten**, and a spell already on the staff is refused with a reason in the caption.
- **A click that misses every part does nothing,** but for a staff in hand on an empty stand, which it sets down. The block must use it up on both sides, or the staff in hand casts a spell at the stand.
- **A stint that has claimed the place goes first**, as today.

## The Cutting Block

1. Set raw gems on it. The cuts the player knows for that gem appear above as ghosts, in an arc. With more than seven, the ends page through them. An empty hand on the raw gems takes them back.
2. Look at one to read its name. A last mark reads "3 more not found yet".
3. **The caption also says which faces it would work on,** for the staff in your hand or on a stand nearby. This matters because a cut is final.
4. Hold click on the chosen cut for about a second. **Looking away stops it.** One raw gem is spent and the cut gem lies on the **tray** at the block's side.
5. Click the gem to take it, or the arrow beside it to send it.

**Everything on the block keeps its place** wherever the player stands: the raw gem, the tray and the arrow lie still, and the arc faces the side the block was placed from. Laid out anew from the side nearest the player, all of it jumps as they pass a corner, which the author saw and called a bug (2026-12-23).

Each player sees their own arc, since each knows different cuts. If two players finish on the last raw gem, the second is refused. The tray holds one kind of cut gem; while another lies there, a cut is refused before the hold starts, so nothing is spent.

## The Attuning Stone

- **It holds nothing.** The staff stays in your hand, so nobody can take it and nothing drops when the stone is broken.
- **Click with your own staff:** it recharges, and the caption says so.
- **Hold click with another staff:** a bar fills for about a second and the staff becomes yours. A short click only shows the caption, so it can't happen by accident. It costs nothing, and holding with the old staff undoes it.
- **The main hand decides.** With the main hand empty, your own staff in the off hand recharges.
- **It names your present staff only if you carry it.** Otherwise it says that you have one elsewhere, because the game keeps only the staff's number, not where it is.

## The Reading Stand

The spellbook lies open on it, and its pages are turned by hand: cuts by gem type, glyphs with their pairs, and what you wear. Each player sees their own pages, and reads them by looking closer. Three bookmarks open the chapters, and a gem in the hand opens its own page, so the book needs no fan. **The spellbook keeps its screen,** with a page for what you wear, so it can be read anywhere. That screen lists cuts and their glyphs; the list by glyph is on this stand, and a carved glyph's also on the staff stand's page. [As built](../../../suite/cantrip/docs/workshop.md#the-reading-stand).

## Later Work and Where It Belongs

| Later work | Place |
|---|---|
| Cutting a gem as a stint | **In the workshop:** the cutting block. The stint replaces step 4 |
| Tracing a glyph onto a face, which is how a glyph is carved | **Beside it:** Stint's own [tracing table](../../../suite/stint/docs/tracing-table.md), which serves every mod (Q99 = B). You carry the staff there and set it on |
| Carving a staff's shape from a log | **Outside it:** the work is done on a felled log, which needs room |
| Putting an enchantment on a staff | Not designed, so no place is kept for it |

## Where Words and Numbers Stay

| Place | Holds | Limit |
|---|---|---|
| Caption | Name, one state, one line of numbers, a warning or a refusal | Three lines, one object |
| Page | Every stat and the pair effect for a face; every frame and wood bonus; the full list for a glyph; comparison columns | One part, only while looking closer |
| Spellbook and reading stand | Everything known, and what the player wears | The book is read anywhere |

## What Code Stays

**The rules stay. How a player reaches them changes.**

| Stays | Changes | Goes |
|---|---|---|
| `Cutting`, `Codex`, `Words`, the gem rules in `StaffEdits` | `StationView` and `StationRequest`: named by block position, not menu number | The layout of `StationScreen` |
| `attune`, as it is, and `fill`, whose message moves to the caption. `attune` takes any staff it is given: today the one on the bench, and by command the one in the hand | `StationSession`: lives in the open menu today, and needs a new start and end | `StationSlots` and `screen()` in `Stations`; their limits move to the sockets |
| The stat work behind `StationView` | `StationEntity`: must be sent to players nearby, which it never is today. It becomes two, one for a staff and one for raw gems and the tray | The `COMPARE` slot and the trade request |
| `CodexView`, with `Pen` and `Board`, for the spellbook | `WorkstationBlock`, a public class built on LDLib2's screen type | `StationRows` tests of the layout, replaced by tests of the clicks |

- **The server must learn who is looking.** Without a menu nothing tells it. The client says when it starts and stops looking at a block, and the server also ends it by distance.
- **The menu gave reach and validity checks for free.** Each click now checks distance, the block, the held item, claims and what the player saw. A look, a hold or a page ends when its block is gone, and an unfinished cut spends nothing.
- **The attuning stone stays out of `#cantrip:recharge_sites`.** That tag's own click handler looks at both hands, and would take the click from a player who holds to attune.
- **Reading a neighbour is a small search,** done when a look begins and when a stand nearby changes, not every tick.
- **"What you wear" needs no message.** The client can work it out, as the curio tooltips already do.
- **LDLib2 stays required** while the spellbook uses its screen.

## Changing Over

The four are **new blocks beside the old station**, which stays until the author has played the workshop and says that it may go.

**The change is built and switched off:** `OLD_STATION_GOES` in `minecraft/kubejs/startup_scripts/faetouched_cantrip.js`. Switched on, every old station in a world or a chest is a [staff stand](../../../suite/cantrip/docs/workshop.md#a-workstation-that-is-given-up). Its staff stands there. A second staff and raw gems lie at its foot, go to the first player who clicks them, and drop when it is broken: dropped on their own, a staff could be lost while nobody is near. It can't be taken back, so the world is backed up first. The recipe, the recipe viewer's page and `/cantrip test station` go by themselves. **Still to do that day:** rewrite the test C2 and C3's step, which work the old screen, give the workshop's blocks in `/function faetouched:try/staff`, correct [From a Log to a Cast](../../technical/suite-bridges/cantrip-log-to-cast.md), and look at one changed station in daylight: the light in its place is worked out anew.

The blocks' slots and their single "may I touch this" check follow the [station contract](../suite-roadmap/station-contract.md) proposed for all our stations.

## Placeholders and Art

Each block starts as a plain cube with one flat texture, as the test workstation does. Final art is the author's. For each of `staff_stand`, `cutting_block`, `attuning_stone` and `reading_stand`, under `minecraft/kubejs/assets/faetouched/`:

- `models/block/cantrip_<name>.json`
- `textures/block/cantrip_<name>.png`

## Not Decided Here

- **Left for later:** spell names, art and sound; recipes for the blocks; the gem-cutting stint.
