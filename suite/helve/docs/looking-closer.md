---
title: "Helve Looking Closer: the Page of a Part"
summary: "A key brings the view nearer to a part and shows its page: what the owner answers, how the page is laid out, and the player's settings."
kind: spec
status: active
updated: 2026-12-30
covers:
  - suite/helve/src/main/java/dev/acemagex/helve/api/Page.java
  - suite/helve/src/main/java/dev/acemagex/helve/client/**
depends_on:
  - suite/helve/docs/surfaces.md
---

# Helve Looking Closer: the Page of a Part

The words beside a part have three lines. Everything else goes on its **page**, which a player sees only while they look closer.

```java
public Page page(ServerPlayer player, String part) {   // default: Page.NOTHING
    return new Page(Component.literal("Embershot"),
            List.of(Component.empty(), Component.literal("This staff"), Component.literal("Other staff")),
            List.of(List.of(Component.literal("Damage"), Component.literal("6"), Component.literal("8")),
                    List.of(Component.literal("Flies straight and sets fire to what it hits."))));
}
```

- **A page is rows of 1 to 4 cells,** at most 128 of them, under a title and an optional row of heads. A row of one cell runs over the whole width. More is refused as you build it.
- **It is asked like the words:** on the server, for one player, about four times a second while they look closer. So it may depend on what they hold, and nobody else sees it. The same checks come first ([what Helve checks](surfaces.md)). An owner that throws shows no page.
- **An [arrow](sending.md) has none.** The page of the part before stays while the player looks at it.

## What the Player Does

| They | What happens |
|---|---|
| Press the key (M, "Look closer") at a part | The view comes nearer and the mouse turns as much slower, so the crosshair crosses what is seen as fast as before |
| Look at another part | Its page takes the place of the first |
| Turn the wheel at a page longer than the screen | It moves by two lines, and the hotbar stays |
| Press the key again, look at no part for a second, open a screen or die | The view goes back |

**The key works only at a part or while looking closer.** Anywhere else the same key is free for others: Stint's pattern editor uses it for its own zoom.

**Settings** (`helve-client.toml`): `zoom` is how many times larger things are, 1 to 8 with 2.5 as the default; 1 leaves the view alone and shows only the page. `ease` off makes the change at once.

## How It Is Drawn

The page stands left of the crosshair, since the words stand to its right. It is drawn on the screen like them, over everything in the world, so no ghost, glass or shader pack covers it. Columns keep the width of their widest cell if all fit. If not, the narrow ones keep theirs and the others share the rest, so numbers aren't broken for a long name's sake.
