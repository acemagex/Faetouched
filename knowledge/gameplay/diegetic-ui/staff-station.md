---
title: The Staff Station, Worked by Hand
summary: "Replaces Cantrip's staff menu with a staff on a stand: every present action and its replacement, three directions, and what code stays."
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-22
depends_on:
  - knowledge/gameplay/diegetic-ui/library.md
relates_to:
  - suite/cantrip/docs/playable-core.md
  - knowledge/gameplay/magic.md
---

# The Staff Station, Worked by Hand

The station today is one LDLib2 screen in Cantrip 0.5.0. This design removes it. Every figure here is a placeholder.

## Rulings

**Replaced:** Q170 = A, "everything on one screen", chosen for this station on 2026-12-16. The author's words of 2026-12-22 ask for the whole system to be rebuilt without a menu.

**Kept:**

| Ruling | Source |
|---|---|
| The gem is the spell; the glyph modifies it; a carved glyph is permanent | Q134, Q139 = A |
| The player chooses among cuts they know | Q140 = A |
| "We will likely have a specific gemcutting station and stint later." | The author, with the answers to Q149 to Q152 |
| Every gem type a glyph works with is shown, unlearned cuts included | Q148 = A |
| Gems are swapped only at the station; the spellbook is for reading | Q149 = A |

**A guide, not a ruling here:** for the *tracing* station the author chose a staff that turns in the world by quarter turns while the view zooms, over an orbiting camera or a screen (Q97, Q98 = A), and said "Zoom and rotate feels good". This design borrows that. Tracing itself has its own station (Q99 = B).

## Three Directions

| | A. Hands on the stand | B. Lean in | C. A workshop |
|---|---|---|---|
| Sketch | [A](direction-a-stand.svg) | [B](direction-b-lean-in.svg) | [C](direction-c-workshop.svg) |
| How it works | The crosshair works a staff on a block | The camera flies to a bench; a free cursor works it | One block for each job |
| Clutter | Least: words only for the thing looked at | More: tray, plate, page and hotbar in view | None on any one block, much in the room |
| Aiming | Small sockets, helped by looking closer | Easiest | As A |
| Inventory | Hotbar only | Can be shown | Hotbar only |
| Several players | Yes | One bench each, or a rule for sharing | Best |
| A gem-cutting stint later | Fits | Heddle's picks stop while a screen is open | Fits |
| Cost | Lowest | Highest: camera, cursor and carried items are all new | A, plus linking and more art |

**Recommendation: A, with gem cutting on a block of its own.** That split is taken from C, and the rest of C can follow later without undoing anything.

## The Rule That Removes the Clutter

**The stand answers about whatever is in the player's main hand.** At rest it shows no words.

| In the hand | What looking at the staff tells you |
|---|---|
| Nothing | What this part is and does |
| A cut gem | What this face would be with that gem |
| Another staff | How the two differ, face by face |

## Every Present Action

| The screen today | By hand | Fate |
|---|---|---|
| Opening it with your own staff in hand recharges it | Click the stand with your own staff: if it has spent charges it recharges, and nothing moves | Kept |
| Put or take the staff | Click with a full staff; click the shaft with an empty hand | Kept |
| Second staff slot | Hold the second staff | **Dropped** |
| Trade the two | Click an occupied stand with a full staff: they swap | Kept, no button |
| "Make mine" and "Yours" | The grip's caption says which. Hold on it, with an empty hand, to make it yours | Kept |
| Set or take a gem | Click the socket with a gem or an empty hand. A gem replaced goes to the inventory, then the ground | Kept |
| Point at a face for details | Look at it; look closer for everything | Kept |
| All four faces in one view | Turn the staff by its ring, or walk round it | **Dropped** |
| Works, sleeps, waits for a gem; plain or elsewhere | One caption line, with a mark as well as a colour | Kept |
| Difference from the other staff | Caption line; full columns on the page | Kept |
| Comparing and trying a gem at the same time | One hand holds one thing | **Dropped** |
| Frame and wood bonuses, "N of 4 faces", the warning at 0, "Its wood gives nothing" | Looking at the head (frame) or shaft (wood) | Kept |
| Enchantment | Looking at the grip | Kept |
| Every stat and tag | The page, while looking closer | Kept |
| Glyph: gem types, "3 of 5 cuts", unnamed cuts not found yet, pair effects | Icons with counts in the caption; the full list on the page | Kept |
| Glyph against the staff's own four gems | Four small marks on the glyph's page | Kept |
| Raw gem slot, list of cuts, take the cut gem | The cutting block | **Moved** |
| "What you wear" | A page in the spellbook. A worn item with no partner still warns, on the grip's caption | **Moved** |
| Codex | The spellbook | **Moved** |
| Inventory, shift-click | The hotbar; the normal inventory key for the rest | **Dropped** |
| Tooltips for cut-off text, scrolling | Not needed | **Dropped** |
| Contents stay, drop when broken, no hoppers | The same | Kept |

What a glyph does *before* it is carved belongs in the spellbook, and later at the place where glyphs are carved.

## The Stand

- **Turning** is shared: the block stores which side faces front, and everyone sees the same staff. A click names the *face*, so a turn at the wrong moment can't set a gem in the wrong place.
- **Two players at once:** each sees captions for what they themselves look at and hold. A click says which gem the player saw there; if somebody changed it first, the server refuses.
- **Anyone may take a staff left on the stand**, as today.
- **A gem that can't be read is never overwritten**, and a spell already on the staff is refused with a reason in the caption.
- **A click that misses every part does nothing.** The block must use it up on both sides, or the staff in hand casts a spell at the stand.
- **A stint that has claimed the place goes first**, as today.

## The Cutting Block

1. Set raw gems on it. The cuts the player knows for that gem appear above as ghosts, in an arc. With more than seven, the ends page through them. An empty hand on the raw gems takes them back.
2. Look at one to read its name. A last mark reads "3 more not found yet".
3. **With your staff in hand, the caption also says which faces it would work on.** This matters because a cut is final.
4. Hold click on the chosen cut for about a second. **Looking away stops it.** One raw gem is spent and the cut gem goes to the player.

Each player sees their own arc, since each knows different cuts. The later stint replaces step 4.

## Where Words and Numbers Stay

| Place | Holds | Limit |
|---|---|---|
| Caption | Name, one state, one line of numbers, a warning or a refusal | Three lines, one object |
| Page | Every stat and the pair effect for a face; the full list for a glyph; comparison columns | One part, only while looking closer |
| Spellbook | Everything known, and what the player wears | Read anywhere |

## What Code Stays

**The rules stay. How a player reaches them changes.**

| Stays | Changes | Goes |
|---|---|---|
| `Cutting`, `Codex`, `Words`, the gem rules in `StaffEdits`, `attune` | `fill`: works only on a staff the player carries, so it runs before the staff leaves the hand | The layout of `StationScreen` |
| The stat work behind `StationView` | `StationView` and `StationRequest`: named by block position, not menu number | `StationSlots` and `screen()` in `Stations`; their limits move to the sockets |
| `CodexView`, with `Pen` and `Board`, for the spellbook | `StationSession`: lives in the open menu today, and needs a new start and end | The `COMPARE` slot |
| | `StationEntity`: must be sent to players nearby, which it never is today | `StationRows` tests of the layout, replaced by tests of the clicks |
| | `WorkstationBlock`, a public class built on LDLib2's screen type | |

- **The server must learn who is looking.** Without a menu nothing tells it. The client says when it starts and stops looking at a stand, and the server also ends it by distance.
- **The menu gave reach and validity checks for free.** Each click now checks distance, the block, the held item, claims and what the player saw.
- **"What you wear" needs its own message**, because it travels only with the station's view today and the spellbook asks the server for nothing.
- **LDLib2 stays required** while the spellbook uses its screen. A readable book in the world is a later piece.

## Changing Over

The stand is a **new block beside the old station**, which keeps working until everything it does has a new home. Then the old block becomes a stand. A second staff or raw gems left in it drop the first time it loads.

The stand's slots and its single "may I touch this" check follow the station contract being drafted for all our stations (LIB-8a, not in the repository yet).

## Not Decided Here

Spell names, art and sound; the gem-cutting stint; how glyphs are carved.
