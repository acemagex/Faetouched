---
title: Leaning Trees, Drawn (Trial)
summary: "Trial of drawing Dynamic Trees tilted by their lean: no frame cost found, a small cost when map sections are built, and what the real thing must solve."
kind: proposal
status: superseded
date: 2026-12-24
updated: 2026-12-25
superseded_by: suite/pollard/docs/leaning.md
depends_on:
  - knowledge/gameplay/professions/felling-by-the-lean.md
relates_to:
  - knowledge/lessons/client-drawing.md
  - suite/pollard/docs/index.md
---

# Leaning Trees, Drawn

**Archived:** Pollard 0.5.0 draws the trees leaning, and [its page](../../../suite/pollard/docs/leaning.md) says how. This is the trial before it.

[Felling by the Lean](../../gameplay/professions/felling-by-the-lean.md) gives every tree a lean of 0 to 7 degrees and wants it seen in the tree itself. A throwaway client tried it, and this page holds what it showed. **The author chose it:** "Yes, up to 7 degrees", as [pull request 361](https://github.com/acemagex/Faetouched/pull/361) records, which builds it.

**The way that did best:** the **wood slanted and each leaf block moved whole**. It looks like slanting everything, and adds far less to the building of map sections.

## What It Costs

One hidden client with Sodium 0.8.15, Iris 1.8.14-beta.1 and Dynamic Trees 1.7.2. A wood of 324 trees, 196 map sections in view, one run, each figure a stretch of 200 ticks.

| | As it is now | Wood and leaves slanted | Wood slanted, leaves moved whole |
|---|---|---|---|
| Frame, mean | 1.18, 1.17, 1.16 ms | 1.21, 1.17 ms | 1.16, 1.15 ms |
| Frame with shaders, mean | 8.45, 8.84 ms | 8.77 ms | 8.72 ms |
| Building all 196 sections | 42, 40, 40 ms | 72, 59 ms | 43, 46 ms |

- **Frames:** no difference beyond the spread between two stretches of "now". The tilt is worked out when a section is built and is part of it from then on.
- **Building sections:** 3 to 6 ms more for all 196 together, against 19 to 32 ms when leaves are slanted too. Paid when a section is loaded or changes. An earlier run, with code that lit the leaves wrongly, put both ways at 10 to 25 ms: read it as small, not as exact.
- **Not measured:** the whole pack, a flight through new land, and a weaker computer.

## What the Pictures Show

- **The trunk stays whole** and meets the ground at every lean up to 7 degrees, thick dark oaks included.
- **Leaves** moved whole and leaves slanted can't be told apart, even close up.
- **Light is right.** A crown at 7 degrees is as bright as an upright one (43.1 against 42.7 of 255).
- **Shadows** under shaders follow the lean.
- **The lean is subtle.** Straight ahead at 13 blocks, 5 and 7 degrees are plain, and 3 can be seen by who looks for it. Towards the edges of the screen a wide view slants upright trunks as much. So the plumb line stays needed.

## What the Real Thing Must Solve

1. **A felled tree jumps upright.** For a moment the leaning tree and Dynamic Trees' upright falling one are both seen, then only the upright one. The falling tree has to be drawn with the same lean, which fades as it turns.
2. **A hook in the drawing.** The trial gave the blocks a draw offset, which the game refuses for blocks with a solid shape once tags are loaded. The mod needs its own hook in how Sodium and the game build a section. It must move the corners **after** they are lit: moved before, crowns at 7 degrees come out 14% darker.
3. **Leaves past the edge of their map section.** Sodium keeps one block of room round a section when it decides what is in view, so what is drawn farther out vanishes once the section itself is off the screen. An oak about 12 blocks tall loses nothing to see at 7 degrees, and a large piece of its crown at 14. A tree twice as tall moves as far at 7, so the top of a tall tree has to be moved less, by a cap on how far any block goes.
4. **The outline stays upright.** The hand gets the block where it stands: off by 0.12 block for each block of height at 7 degrees, so hardly at the foot, where felling happens.
5. **What hangs on a tree** (vines, cocoa, bee nests, snow) stays where it is, and stands off from a leaning trunk.
6. **Finding the tree** from a leaf goes along the wood to its base. 54 of 151,000 blocks found none and stayed upright: loose twigs between crowded trees.

## How It Was Tried

Five oaks side by side at 0, 1.5, 3, 5 and 7 degrees, the same with spruces, three dark oaks, a mixed wood from inside and outside, then all again with Complementary Reimagined. One leaning oak was felled and filmed. A second, short run took the edge of a map section, with 14 degrees as the control, and one oak straight ahead at 0, 3, 5 and 7 degrees. The clients ran hidden, with an offline test name.
