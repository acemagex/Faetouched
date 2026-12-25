---
title: "Helve Fans: A Ring of Choices for One Player"
summary: "How a mod opens a ring of up to nine choices for a player, how they pick from it, and what is checked before the owner hears of it."
kind: spec
status: active
updated: 2026-12-24
covers:
  - suite/helve/src/main/java/dev/acemagex/helve/api/**
  - suite/helve/src/main/java/dev/acemagex/helve/surface/**
  - suite/helve/src/main/java/dev/acemagex/helve/client/**
depends_on:
  - suite/helve/docs/surfaces.md
---

# Helve Fans: A Ring of Choices for One Player

A **fan** is a ring of 1 to 9 things in the air that one player sees and picks from once. Your code opens it, at any moment and for any reason.

```java
Fan fan = Fan.of(ResourceLocation.fromNamespaceAndPath("mymod", "seeds"), Vec3.atCenterOf(tile), List.of(
        FanChoice.of("carrot", new ItemStack(Items.CARROT), Component.literal("Carrot"), Component.literal("12 left")).inTheMiddle(),
        FanChoice.of("wheat", new ItemStack(Items.WHEAT_SEEDS), Component.literal("Wheat")).greyed(Component.literal("Wheat"), Component.literal("None left"))));
Optional<FanHandle> open = HelveApi.fans().open(player, fan, (p, choice) -> plant(p, tile, choice));
```

- **A choice has a name, never a number.** The ring keeps the order you give, clockwise from the top.
- **Nothing comes, goes or moves in an open fan.** `draw` gives a choice a new price or look. `changed` makes it another offer: a pick of the old one is refused with "It changed. Look again". Both take a choice with the same name in the same place.
- **`greyed`** leaves a choice in its place, pale and marked. Say why in its words.
- **`inTheMiddle`** puts one choice where the fan opens, so a second click in the same place picks it.
- **`held(ticks)`** is for what can't be taken back: the button stays down on it until the bar is full, and then letting go picks it.
- **`tagged(component)`** puts a few letters under it that are always seen, such as a price or how many are left. The words stand beside the ring, and only for the choice looked at.
- **`flattened()`** draws the ring flat on the screen. Picking is the same.
- **One fan for each player.** Another one, from any mod, closes the first.

`FanHandle` also says whether the fan is still `live`, and closes it. `HelveApi.fans().of(player)` finds the one a player has, whoever opened it: compare its `kind`.

## How a Player Picks

| The fan came | Picked by | Closed by |
|---|---|---|
| while the right button was down | letting go on a choice | letting go on nothing |
| with the button up | a right click on a choice | a right click on nothing, 0.4 seconds or more after it came |

- **A tap only opens it:** let go within a quarter of a second, and where the fan opened, the fan stays for a click. So two clicks in one place pick the choice in the middle, on a fast server and on a slow one.
- **A click on nothing in the first 0.4 seconds leaves the fan open,** since it may be the second of two quick ones, made before the player saw it.
- **A quick second click counts even while walking.** The ring stays where it opened, so it slides from under the crosshair of a player who walks. For the same 0.4 seconds the middle counts for everyone who looks where they did, or at the spot they looked at then, or between the two (within 4 degrees). The picture they aimed in shows the world from up to a tick behind the game, and that counts too. Turning to a choice while standing is never taken for that.
- **A press works one fan.** If a pick opens another fan, letting go does nothing in it.
- **A full bar only makes a choice ready.** Letting go picks it, and looking away empties the bar, so reading a price with the button down never buys.
- **A pick that fails to happen leaves the fan open:** on a grey choice, or let go too early. From then on a click picks.
- **The left button closes it** and still strikes what it was aimed at. No right click reaches the world until the button has come up again. A mod that counts presses of its own asks `HelveClientApi.pressTaken()`: a press may have begun before the fan came, and picked from it, been let go on a grey choice, or been down as the fan closed.
- **It also closes** after half a second of looking well away, 2 blocks of walking, or when a screen opens.

## Where It Stands

1.5 blocks from the eye, around the crosshair, wherever the thing it is about lies: what lights up there is what a click picks. It then stays where it is.

**Draw nothing of your own around the crosshair while one is open:** ask `HelveClientApi.fanOpen()`.

**What it is about** only says how far away the player looked as it opened. That tells a second click on that thing from a turn to a choice.

**Nothing in the world covers it,** neither a plant nor a wall nor a creature, and it is as bright at night as by day: it is one of [Heddle's scenes in front](../../heddle/docs/scenes-in-front.md). It can stand inside a wall or behind it, and is picked there all the same.

**Straight down and straight up it is cramped:** looking lower or higher than about 70 degrees, the bottom or the top choice lies past the vertical, and the player must turn round to reach it.

**How a choice looks:** a dark sheet behind it (`assets/helve/models/heddle_prop/fan_sheet.json`), its tag at the sheet's lower edge, and a red ✖ on a grey one. The one looked at is larger, and never wider than its sheet. The sizes, the sheet and the ✖ are placeholders.

## What the Owner Hears

For every fan exactly one of these comes, once, and the fan is closed by then:

| Call | When |
|---|---|
| `picked(player, choice)` | after the checks below. Decide again and do the work: a price may have been paid elsewhere |
| `closed(player)` | in every other case, a refused pick included |

`open` returns nothing for a machine's player, a dead one or a spectator, and then neither call comes.

**Checked before `picked`:** the fan is this player's and open; the choice is there, not grey, and as they saw it; they are alive, in the same level, and within 4 blocks of where it opened. **A hold is counted by the player's own computer:** it guards against a slip, not against cheating, so never make it the only thing that protects something.

If your code throws, Helve logs it once for each kind and call, and the fan stays closed.
