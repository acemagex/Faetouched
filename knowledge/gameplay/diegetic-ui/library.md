---
title: The Diegetic UI Library
summary: Six small parts for in-world interfaces, their home in a mod over Heddle, who needs which, build pieces with sizes, and trials to run first.
kind: proposal
status: draft
date: 2026-12-22
updated: 2026-12-22
depends_on:
  - suite/heddle/docs/scenes-picking-and-effects.md
relates_to:
  - knowledge/gameplay/diegetic-ui/staff-station.md
  - knowledge/gameplay/suite-roadmap/hand-and-hearth.md
  - suite/trellis/docs/gameplay.md
---

# The Diegetic UI Library

The smallest set of parts that lets a system be worked by hand. It is a mod of its own; the author has yet to pick its name.

## The Six Parts

| Part | What it does | Built on |
|---|---|---|
| **Caption** | Up to three lines beside the crosshair for the thing looked at, after a short pause. Also spoken by the narrator | Heddle's hover events, and its own place on the screen: Heddle's HUD row is shared and sits above the crosshair |
| **Socket** | A place for one item: set, take or swap by hand, with a ghost of what is held. The owner says what fits and why not | Heddle props and picks |
| **Control** | Press, hold with a filling bar, or turn by steps | Heddle picks and meters |
| **Look closer** | Zoom on a key, with a slower mouse | Stint's pattern editor already has it |
| **Page** | A solid sheet with text, shown while looking closer | **New in Heddle: text in a scene** |
| **Fan** | A few choices around a point, with paging | Heddle props and picks |

**What Heddle lacks for this:**

- **Text in a scene**, for pages.
- **A hold that ends when the player looks away.** Today it slides on to the next part but still counts for the first, so a player could finish a final cut while looking at another.
- **A record of what the player saw.** A pick report carries no contents, so the library sends its own message, and the server refuses a click on something that has changed.
- **A sign that somebody is looking.** Hovering is known only to the client, so the library tells the server when a player starts and stops.

Left out on purpose: free cursors, camera flights, typing, scrolling lists and layout files. A system that needs one of those probably wants a book or an ordinary screen.

## Who Needs What

| System | Caption | Socket | Control | Look closer | Page | Fan |
|---|---|---|---|---|---|---|
| Staff stand | yes | yes | yes | yes | yes | |
| Cutting block | yes | yes | yes | | | yes |
| Attuning stone | yes | | yes | | | |
| Reading stand | yes | | yes | yes | yes | yes |
| Garden: begin | yes | yes | yes | | | |
| Garden: seeds, tool purchases | yes | | | | | yes |
| Hearth hosts, such as the 16-place frame | yes | yes | yes | | | |
| Smithing stations | yes | yes | yes | | | |
| Lobby world | yes | | yes | | yes | yes |

- **Garden, begin:** four seed sockets at the plot's near edge. The caption gives tier, time and plot size. Holding on the stake begins.
- **Garden, seeds:** a click on an empty tilled tile opens a fan of the shared seeds over it, with counts. Looking away closes it.
- **Garden, purchases:** holding the tool opens a fan with prices, and a click buys one. The fan hangs over the tile, not a block, so the parts must not assume a station.
- **Smithing** also needs a glowing piece, which its own design draws itself.
- **Lobby:** a server address must be typed, and before a world loads there is no server to answer clicks. Both stay with the lobby research. It does set one rule now: what a part *is* must stay apart from *where it is drawn and who answers*.

## Where It Lives

**A mod of its own that requires Heddle** (the author's choice, 2026-12-22, over putting it inside Heddle). Heddle draws and picks; this mod decides what is shown and when.

| | Own mod (chosen) | Inside Heddle |
|---|---|---|
| The author's question: "a mod specifically to solve this problem that others could use" | Yes | Only by taking all of Heddle's rules engine as the thing they came for |
| Other modders install | Two jars | One |
| Heddle's size | Gains text and a stricter hold | Gains six parts |
| Suite rules | A third shared library, so the tier rule and `tools/suite.js` change | No change |

Only text in a scene and the stricter hold go into Heddle, because every scene can use them.

**Names to choose from,** none taken on Modrinth or found by web search on 2026-12-22:

| Name | Meaning |
|---|---|
| **Helve** (recommended) | The handle of an axe or hammer: the part the hand holds |
| Treadle | The foot lever that works a loom or a grindstone |
| Pawl | The catch that lets a wheel turn one step at a time |
| Snath | The handle of a scythe |
| Thole | The pin that holds an oar while you row |

## How Another Mod Uses It

A mod describes its parts for a block or a point, and answers two questions. Names are not settled.

```java
Surface.at(pos)
    .socket("gem", shape, stack -> rules.fits(stack))      // the reason for a refusal is shown
    .control("grip", shape, Control.hold(20))
    .caption((part, held) -> words.about(part, held));     // client side, at most three lines
// on the server, after reach, order, claims, held item and what was seen are checked:
void used(ServerPlayer player, String part, ItemStack held, ItemStack seen);
```

- **The server decides everything**, as with Heddle's picks today.
- **Each player has their own captions, pages and fans.** Socket contents are shared.

## Rules for Every Part

- **Shaders:** a page is a solid sheet. Heddle's thin drawings vanish in mid-air under Iris unless something solid stands behind them. The caption is drawn on the screen, so shaders don't touch it.
- **Colour is never the only sign.** Every state has a mark or a word.
- **Narrator:** it reads the caption once the look has settled.
- **Controllers:** everything is the crosshair, use, and one key, so a controller mod should need nothing special. This is untested.
- **Settings:** caption size, zoom without easing, and click twice in place of holding.
- **A missed click is used up** by the block, or the item in hand acts: a staff would cast.
- **Jade** shows its own box for the same block; ours must switch it off for these blocks.

## Try in the Game First

One throwaway jar with two stands, a cutting block and an attuning stone, real staves and no saved data. It is not kept.

| Trial | Question | If it fails |
|---|---|---|
| T1 | Can sockets be hit from a normal distance without looking closer? | A larger staff on the stand |
| T2 | Caption beside the crosshair, or a tag beside the part, with shaders on and off? | Use the other one |
| T3 | Is the page readable while looking closer? | The page goes in the spellbook |
| T4 | Turning ring, or just walking round? | Drop the ring |
| T5 | Does a fan work with paging? | Fewer choices, larger |
| T6 | Does carrying a staff between blocks feel like a workshop, or a chore? | Recharging moves to every block, and the author looks at the split again |
| T7 | Is it clear which nearby stand is being compared? | Compare only with the staff in the hand; comparing while trying a gem is lost |

## Build Pieces

S is up to about 300 lines, M up to about 800, L more, tests included. These are estimates.

| Piece | Where | Size | After |
|---|---|---|---|
| 0. Trial jar | throwaway | M | the author's go-ahead |
| 1. Caption, narrator, settings | library | M | 0 |
| 2. Sockets, sending a block's contents to players, and telling the server who looks and what they saw | library | M | 0 |
| 3. Controls, with the stricter hold in Heddle | library, Heddle | M | 0 |
| 4. **Attuning stone:** recharge, make a staff yours | Cantrip | S | 1, 3 |
| 5. **Staff stand:** set, take, turn, swap, gems | Cantrip | L | 1, 2, 3 |
| 6. Stands read the nearest staff: comparing | Cantrip | S | 5 |
| 7. Fan | library | M | 1 |
| 8. **Cutting block** | Cantrip | M | 2, 3, 6, 7 |
| 9. Text in a scene | Heddle | M | 0 |
| 10. Look closer and page | library | M | 1, 9 |
| 11. The stand's page, with comparison columns | Cantrip | M | 5, 6, 10 |
| 12. "What you wear" in the spellbook; the old station becomes a stand; the old screen removed | Cantrip | M | 4, 8, 11 |
| 13. **Reading stand** | Cantrip | L | 7, 10, 12 |

The attuning stone comes first because it is the smallest real block and holds nothing.

**The old screen stays until piece 12**, so staves can always be edited. The garden can start once 1, 2, 3 and 7 are done. Pieces 3 and 9 and any lift of Stint's zoom touch mods other lanes own, so they need their agreement.
