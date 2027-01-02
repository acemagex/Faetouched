---
title: "Helve Looking Closer: the Page of a Part"
summary: "A key brings the view nearer to a part and shows its page: what the owner answers, how the page is laid out, and the player's settings."
kind: spec
status: active
updated: 2027-01-01
covers:
  - suite/helve/src/main/java/dev/acemagex/helve/api/Page.java
  - suite/helve/src/main/java/dev/acemagex/helve/client/**
depends_on:
  - suite/helve/docs/surfaces.md
---

# Helve Looking Closer: the Page of a Part

The words beside a part have three lines. Everything else goes on its **page**, which a player sees only while they look closer. Looking closer brings up the [words](surfaces.md#what-the-player-is-shown) as well, without touching anything. Since Helve 0.7.0. Your owner answers `page`, and nothing else has to be registered:

```java
public Page page(ServerPlayer player, String part) {   // default: Page.NOTHING
    return new Page(Component.literal("Embershot"),
            List.of(Component.empty(), Component.literal("This staff"), Component.literal("Other staff")),
            List.of(List.of(Component.literal("Damage"), Component.literal("6"), Component.literal("8")),
                    List.of(Component.literal("Flies straight and sets fire to what it hits."))));
}
```

- **A page is rows of 1 to 4 cells,** at most 128 of them, under a title and an optional row of heads. A row of one cell runs over the whole width. More is refused as you build it.
- **It is asked like the words:** on the server, for one player, about four times a second while they look closer. So it may depend on what they hold, and nobody else sees it. A click asks again at once. The same checks come first ([what Helve checks](surfaces.md)), and at most ten questions a second are asked and answered. An owner that throws shows no page.
- **An [arrow](sending.md) has none,** and its owner is never asked for one. The page of the part before stays while the player looks at it.
- **It ends with its part:** when that is gone, or out of the player's reach, so are the page and, a second later, the nearer view. A spectator gets none.

## What the Player Does

| They | What happens |
|---|---|
| Press the key (M, "Look closer") at a part | The view comes nearer and the mouse turns as much slower, so the crosshair crosses what is seen as fast as before |
| Hold the key down | It counts once, as a tap does |
| Look at another part | Its page takes the place of the first. While the crosshair lies on the sheet the page stays, whatever part is behind it: pressing the key twice reads that one |
| Turn the wheel at a page with more rows than fit | It moves by two rows, and the hotbar stays. The last line says which rows these are. A page with another title begins at its top |
| Press the key again, look at neither a part nor the page for a second, open a screen or die | The view goes back |

**The key works only at a part or while looking closer.** Anywhere else the same key is free for others: Stint's pattern editor uses it for its own zoom.

**Settings** (`helve-client.toml`): `zoom` is how many times larger things are, 1 to 8 with 2.5 as the default; 1 leaves the view alone and shows only the page. `ease` off makes the change at once. `page` is `WORLD` (the default) or `SCREEN`.

## How It Is Drawn

**On a sheet in the world,** left of the part, since the words stand to its right. Where the screen has no room left of a wide part, it covers that part's end, and never the crosshair. It faces the eye, as far away as the part (0.6 to 4 blocks), and its letters are as large as words on the screen. Heddle draws it in front of the world and in full light, so no ghost, glass, wall or night hides it. Only the reader has it.

**It keeps its place** while the player looks about on it and on the part. It is set up anew when they look at another part that would lie partly behind it, look far to the side, or look at the part again after walking half a block.

**With `page = "SCREEN"`** the same lines stand on the screen, left of the crosshair.

**A page is one text.** Its columns are set by spaces of two widths, so they stand within a pixel of their place. They keep the width of their widest cell if all fit. If not, the narrow ones keep theirs and the others share the rest, so numbers aren't broken for a long name's sake. At most 32 lines are shown at once, which is what one text of Heddle's holds.
