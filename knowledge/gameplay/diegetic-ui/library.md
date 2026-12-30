---
title: "Helve: The Diegetic UI Library"
summary: Seven small parts for in-world interfaces, their home in a mod over Heddle, who needs which, build pieces with sizes, and trials to run first.
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-30
depends_on:
  - suite/heddle/docs/scenes-picking-and-effects.md
relates_to:
  - knowledge/gameplay/diegetic-ui/staff-station.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - suite/trellis/docs/gameplay.md
---

# Helve: The Diegetic UI Library

The smallest set of parts that lets a system be worked by hand. The mod is **Helve** (`helve`), after the handle of an axe or hammer (the author's choice of name, 2026-12-22).

## The Seven Parts

| Part | What it does | Built on |
|---|---|---|
| **Caption** | Up to three lines beside the thing looked at, after a short pause. They always draw in front (the author, 2026-12-23); a player may move them to the crosshair. Also spoken by the narrator | Heddle's hover events, and its own place on the screen: Heddle's HUD row is shared and sits above the crosshair |
| **Socket** | A place for one item: set, take or swap by hand, with a ghost of what is held. The owner says what fits and why not | Heddle props and picks |
| **Control** | Press, hold with a filling bar, or turn by steps | Heddle picks and meters |
| **Look closer** | Zoom on a key, with a slower mouse | Stint's pattern editor already has it |
| **Page** | A solid sheet with text beside the part, shown while looking closer ([as built](../../../suite/helve/docs/looking-closer.md)) | Heddle's text in a scene, drawn in front of the world |
| **Fan** | A ring of up to nine choices around a point, for one player ([as built](../../../suite/helve/docs/fans.md)) | Heddle props and picks |
| **Send** | One click moves a finished thing to a block nearby that accepts it | Two sockets, and a search for blocks nearby |

**What Helve does itself, because Heddle's picks don't:**

- **A hold ends when the player looks away.** Heddle's slides on to the next part but still counts for the first, so a player could finish a final cut while looking at another.
- **A record of what the player saw.** A pick report carries no contents, so Helve sends its own message, and the server refuses a click on something that has changed.
- **Words for whoever looks.** Hovering is known only to the client, so Helve asks the server for the words while the player goes on looking.

Left out on purpose: free cursors, camera flights, typing, scrolling lists and layout files. A system that needs one of those probably wants a book or an ordinary screen.

## Sending

The author's ruling (2026-12-22): "Workshop blocks near each other should have a way a player can move an output with one click to a near compatible workshop block. That will feel the best and keep player interaction true."

**Any block can say what it gives and what it accepts.** The workshop uses it first. Whether other stations do is a later question, not a ruling.

- **Before the click:** an arrow lies beside the finished thing, a part of its own, because a click on the thing itself takes it by hand. Looking at the arrow marks the target with a ghost and an outline, and the caption names it: "To the stand: north face".
- **When several fit:** each accepting block ranks its own places and may put the player's own things first. Between blocks a place that a block marks as the player's own comes first, near or far, then the nearest; ties always fall the same way.
- **To pick another,** left click the arrow (right click sends): it points at the next place, and after the last at the first. Sneaking is no good for this: it lowers the eye, and the crosshair falls off a part this small. The choice is each player's own and lasts until they look away for a few seconds.
- **A full place is never the first choice.** It is reached only by stepping to it, and the caption says what would be replaced.
- **A refusal moves nothing** and gives its reason: no room, wrong kind, already there, somebody working there, or changed since the player looked. Both blocks are asked, so a stint's hold on either one counts.
- **On the server it is one step.** The click names the thing, the target and what the player saw at both ends. The server asks both blocks first and writes both only if both agree, in the same tick, so nothing is lost or doubled. One limit is shared with hoppers: if the game crashes between saving two chunks, the two blocks may disagree afterwards.
- **It is seen:** the thing flies over in about half a second, for everyone near (placeholder). It has already arrived on the server, so breaking a block during the flight loses nothing.
- **Reach:** the player must reach the block they click, not the target. The target is within about 4 blocks (placeholder), and its chunk must be loaded.
- **Never automatic.** No hopper, redstone or timer can press the arrow.

## Who Needs What

| System | Caption | Socket | Control | Look closer | Page | Fan | Send |
|---|---|---|---|---|---|---|---|
| Staff stand | yes | yes | yes | yes | yes | | accepts |
| Cutting block | yes | yes | yes | | | | gives |
| Attuning stone | yes | | yes | | | | |
| Reading stand | yes | | yes | yes | yes | | |
| Garden: begin | yes | yes | yes | | | | |
| Garden: seeds, tool purchases | yes | | | | | yes | |
| Hearth hosts, such as the 16-place frame | yes | yes | yes | | | | later |
| Smithing stations | yes | yes | yes | | | | later |
| Lobby world | yes | | yes | | yes | yes | |

- **Cutting block:** its arc of cuts is made of ordinary controls that one player sees, not of a fan.
- **Garden:** sockets that one player sees to begin, and a fan for seeds and purchases ([the fan](fan.md)). Both hang in the air, so no part may assume a station.
- **Smithing** also needs a glowing piece, which its own design draws itself.
- **Lobby:** a server address must be typed. Clicks are answered by the lobby's own server ([lobby world](../lobby-world.md)). It does set one rule now: what a part *is* must stay apart from *where it is drawn and who answers*.

## Where It Lives

**A mod of its own that requires Heddle** (the author's choice, 2026-12-22, over putting it inside Heddle). Heddle draws and picks; this mod decides what is shown and when.

| | Own mod (chosen) | Inside Heddle |
|---|---|---|
| The author's question: "a mod specifically to solve this problem that others could use" | Yes | Only by taking all of Heddle's rules engine as the thing they came for |
| Other modders install | Two jars | One |
| Heddle's size | Gains text and a stricter hold | Gains seven parts |
| Suite rules | A third shared library, so the tier rule and `tools/suite.js` change | No change |

Only text in a scene goes into Heddle, because every scene can use it.

## How Another Mod Uses It

A mod describes its parts for a block or a point, and answers what they say, who may use them, how long to hold and what a use does. The calls are in [Helve's own pages](../../../suite/helve/docs/surfaces.md).

Three things follow from asking the garden, the mending bench and smithing what they need:

- **Helve never moves an item.** The mending bench keeps a tool in its player's save, and a hot piece changes as it leaves the fire, so only the owner can move them.
- **A click is out of date for each part, not each surface,** and only when the owner says the contents changed. A shared garden changes several times a second, and metal cools all the time.
- **Every press has an end the owner hears of,** so a tool just laid down isn't lifted again by the same press.

- **The server decides everything**, as with Heddle's picks today.
- **Each player has their own captions, pages and fans.** Socket contents are shared.

## Rules for Every Part

- **Shaders:** a page is a solid sheet. Heddle's thin drawings vanish in mid-air under Iris unless something solid stands behind them. The caption is drawn on the screen, so shaders don't touch it. Words in the world need their backing drawn first and themselves a little nearer: at one depth, letters go missing.
- **Colour is never the only sign.** Every state has a mark or a word.
- **Narrator:** it reads the caption once the look has settled.
- **Controllers:** everything is the crosshair, use, and one key, so a controller mod should need nothing special. This is untested.
- **Settings:** caption size, zoom without easing, and click twice in place of holding.
- **A missed click is used up** by the block, or the item in hand acts: a staff would cast.
- **Jade** shows its own box for the same block; ours must switch it off for these blocks.

## Try in the Game First

The author allowed this trial on 2026-12-22. One throwaway jar with two stands, a cutting block and an attuning stone, real staves and no saved data. It is not kept.

| Trial | Question | If it fails |
|---|---|---|
| T1 | Can sockets be hit from a normal distance without looking closer? | A larger staff on the stand |
| T2 | Caption beside the crosshair, or a tag beside the part? **Answered by the author, 2026-12-23: beside the part, and always drawn in front** | Use the other one |
| T3 | Is the page readable while looking closer? | The page goes in the spellbook |
| T4 | Turning ring, or just walking round? | Drop the ring |
| T5 | Does a fan work with paging? | Fewer choices, larger |
| T6 | Does carrying a staff between blocks feel like a workshop, or a chore? | Recharging moves to every block, and the author looks at the split again |
| T7 | Is it clear which nearby stand is being compared? | Compare only with the staff in the hand; comparing while trying a gem is lost |
| T8 | Sending a cut gem to a stand: is the target clear before the click, even on a face turned away from the player, and is the arrow easy to hit? | A right click on the gem sends it, and a left click takes it |

## Build Pieces

S is up to about 300 lines, M up to about 800, L more, tests included. These are estimates. [Helve's own pages](../../../suite/helve/docs/index.md) say what is built.

| Piece | Where | Size | After |
|---|---|---|---|
| 0. Trial jar | throwaway, tried by the author on 2026-12-23 | M | |
| 1. Caption, narrator, settings | Helve | M | 0 |
| 2. Sockets, sending a block's contents to players, and telling the server who looks and what they saw | Helve | M | 0 |
| 3. Controls | Helve | M | 0 |
| 4. **Attuning stone:** recharge, make a staff yours | Cantrip | S | 1, 3 |
| 5. **Staff stand:** set, take, turn, swap, gems | Cantrip | L | 1, 2, 3 |
| 6. Stands read the nearest staff: comparing | Cantrip | S | 5 |
| 7. [Fan](fan.md) | Helve | M | 1 |
| 8. **Cutting block** | Cantrip | M | 2, 3, 6 |
| 9. Text in a scene | Heddle | M | 0 |
| 10. Look closer and page | Helve | M | 1, 9 |
| 11. The stand's page, with comparison columns | Cantrip | M | 5, 6, 10 |
| 12. "What you wear" in the spellbook; the old station becomes a stand; the old screen removed | Cantrip | M | 4, 8, 11 |
| 13. **Reading stand** | Cantrip | L | 10, 12 |
| 14. **Send,** then the tray and the stand using it | Helve, then Cantrip | M | 2, 8 |

The workshop's blocks come in this order, each usable on its own: the staff stand with its comparing (5, 6), the cutting block (8), the attuning stone (4), sending (14), looking closer with the page (10, 11), and the reading stand (13).

**The old screen stays until the author has played the workshop** and says that it may go, so staves can always be edited. Piece 12 is made ready before that, and not switched on. The garden can start once 1, 2, 3 and 7 are done. Piece 9 and any lift of Stint's zoom touch mods other lanes own, so they need their agreement.
