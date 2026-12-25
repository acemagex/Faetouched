---
title: "The Garden's Fans and Seed Sockets"
summary: "What Trellis puts into Helve's fan and one-player surface: each choice's act, when it is grey and in which words, what redraws it, and what asks for a hold."
kind: proposal
status: draft
date: 2026-12-23
updated: 2026-12-24
depends_on:
  - knowledge/gameplay/diegetic-ui/fan.md
  - suite/trellis/docs/gameplay.md
---

# The Garden's Fans and Seed Sockets

The garden's side of [Helve's fan](fan.md): two fans and one surface with sockets. Built in Trellis 0.6.0. Prices and times are placeholders.

**One rule for all three:** a choice sends the garden's own act, and the garden decides again on the server. Grey only saves the player a refusal.

## The Press That Opens Them

With the gardening tool in hand, in a garden the player works:

| The press | Does |
|---|---|
| Let go within 6 ticks, on an empty tilled tile, any mode but the trowel | opens the seed fan for that tile |
| Let go within 6 ticks, elsewhere on the board | works the tile, as today |
| Held for 6 ticks, anywhere | opens the purchase fan; the tile isn't worked |

- **The trowel is left out** because an empty tilled tile is where it puts a plant.
- **The act waits for the release.** The game sends a click as the button goes down and repeats it while it stays down. Trellis takes that press away and sends its own message when it knows which of the two it was.
- **While a fan is open the right button belongs to it.** The garden opens nothing and works nothing until it is closed. A press that began before the fan was seen is the fan's too: once it has picked or closed there, the garden forgets it, and held on it opens no purchase fan.
- **Only a gardener's presses are sent.** Anybody else's click is the game's own, so a claim can refuse it. One who has just lost their place is told so.
- **One press is one click,** also where it is the game's own: joining, staking, changing the mode, and the tool in the other hand. The game's repeats of a held button do nothing there. The seed fan of a joining click comes while the button may still be down, so letting go late picks from it, as in any fan.
- **The fans are for the main hand.** A tool in the other hand plants the first seed there is.

## The Seed Fan

**Decided by the author (2026-12-23):** every click on an empty tile opens this fan, with the kind planted last in the middle, so two quick clicks plant it again.

| Part | Rule |
|---|---|
| Choices | each kind in the shared hand: a species, brought or bred here. At most 9 with the pack's data |
| Name | `seed_` or `bred_`, the species' path and a hash of its ID: Helve takes letters, digits and underscores, 32 at most |
| Act | `Plant(tile, species, bred)` |
| Order | brought kinds by name, then bred ones, so a kind has the same neighbours each time |
| Middle | the kind this player planted last, if one is left and it isn't bred. Otherwise empty |
| Looks | the seed, and how many are left under it. A bred one glints and says "Bred here" |
| Hold | bred kinds, about half a second |

| News | What happens |
|---|---|
| The number left changes | `draw` |
| None left | grey: "You have no seed of that kind" |
| One is back | `draw`, no longer grey |
| A new kind | shown the next time the fan opens |
| The tile is taken: a weed, another gardener's plant | the garden closes the fan and says "Seeds go on tilled, empty soil" |

**Nothing here is ever `changed`:** a kind stays the same offer however many are left.

**A bred seed never lies in the middle.** It is usually the only one, and planting it calls more pests and weeds. The player always turns to it.

### A Second Click Before the Fan Is Seen

The fan opens one answer from the server after the first click. A quick second click can come before that, so it reaches the tile and not the fan. If the garden opened a new fan for it, a fast player would need three clicks for each seed.

So: **a click on a tile, from a player whose seed fan for that same tile is open, plants the middle choice and closes the fan.** With an empty or grey middle it does nothing and the fan stays. The row by the crosshair names that seed before the first click, so the player knows what they get.

## The Purchase Fan

| Choice | Name | Act | From tier | Hold |
|---|---|---|---|---|
| Summon a seed | `summon` | `Buy(SUMMON)` | 1 | |
| Raise a cap, one for each tool | `raise_mattock`, `raise_watering_can`, `raise_scythe` | `Buy(RAISE, mode)` | 1 | about half a second |
| Trowel uses | `trowel` | `Buy(TROWEL)` | 4 | |
| A spare charge, one for each tool | `spare_mattock`, `spare_watering_can`, `spare_scythe` | `Buy(SPARE, mode)` | 5 | |

- **What a tier doesn't offer isn't shown.** A garden's tier never changes, so the ring has 4, 5 or 8 choices for the whole garden.
- **Each kind has its own side of the ring,** and the three tools come in the same order in both groups.
- **The middle is empty.** Letting go there buys nothing.
- **Nobody pays more than they were shown.** If another gardener raised the price in the moment of the pick, the garden says what it costs now and buys nothing.
- **A price stands on each,** and the shared mana by the crosshair, where it is already.

| Why grey | Words |
|---|---|
| Too little mana | "Not enough mana", with the price and what there is |
| The cap is at its highest | "That tool is already at its highest" |
| The tool still has a charge | "Spare charges are only sold when a tool has none left" |

If two are true, the one that waiting won't mend comes first: the cap, then the charge, then the mana.

| News | What happens |
|---|---|
| The mana changes | `draw`: what can be paid turns grey or back |
| A charge comes back or is spent | `draw` on that tool's spare |
| Somebody raised the same cap | `changed`: the next raise costs more |

## What Closes a Fan From the Garden's Side

- The garden ends, won or failed.
- The player is no longer one of its gardeners.
- The tool leaves their hand.
- The seed fan's tile is taken.

## The Seed Sockets

A surface for the player who staked, in the air two blocks from them towards the plot, chest high. The middle of an edge can be 13 blocks from the corner they just clicked, so it hangs by the player and not by the plot. It has four sockets and one control.

| Part | A click | Refused |
|---|---|---|
| Empty socket | marks the seed in the main hand. It stays in the inventory | no seed in hand; "The four seeds must be of four different species"; "One of these is a crossbreed you have not bred and defended yet" |
| Filled socket | clears it | |
| Control | a hold of about a second begins the garden | the garden's own reason, with the marks kept |

- **The control's words,** three lines: the tier, its timer and its rounds; the seeds' difficulty and plot size against the interior; why it can't begin, if it can't.
- **`changed`:** a socket when it is filled or cleared, and the control with it, since it would begin something else. **`draw`:** when a marked seed has left the inventory.
- **It begins through `GardenBegins.begin`,** which checks everything again and takes the four seeds, or takes nothing.
- **It goes** when the garden begins, when the player stakes another plot, walks more than 8 blocks from it, or after a minute without a click.

A set that can't reach its rounds is refused in the garden's own words. They don't say which pair is missing: finding pairs is the player's part.

## For the Author

| Question | Default |
|---|---|
| May a bred seed lie in the middle? | No |
| Does what a tier doesn't offer stay hidden, or is it shown grey as a promise? | Hidden |

## Build Pieces

| Piece | Tested by |
|---|---|
| 1. The press: 6 ticks, the release, the messages and their refusals | JUnit on the rule; a server row for each message |
| 2. The seed fan, with the second click | JUnit on choices, greys and the middle; a server row that plants through it |
| 3. The purchase fan | JUnit on choices, greys and prices; a server row for each act |
| 4. The sockets | JUnit on marks; a server row that begins, and one refused with nothing taken |

All four are built. The rings are drawn in front of the world, each choice with its number or price under it ([pieces 3 and 4 of the fan](fan.md#build-pieces)).
