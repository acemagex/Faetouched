---
title: Garden Plant Editor
summary: "The visualizer's Garden tab: make and change Trellis's plants, try them on a plot through time, compare, save and undo."
kind: guide
status: active
updated: 2026-12-24
covers:
  - visualizer/src/garden-editor/**
relates_to:
  - knowledge/guides/pack-visualizer.md
  - knowledge/technical/suite-bridges/suite-trellis.md
  - suite/trellis/docs/data-formats.md
---

# Garden Plant Editor

Open the visualizer (`/visualizer` in Claude Code, or `npm --prefix visualizer run dev`) and choose **Garden**.

![A plant's form at the left, a plot at 1:10 at the right](garden-editor-light.jpg)

## Start Here

1. **Add examples** puts in three plants called Example, one bred from the other two. They are only something to play with: which plants there are and what they are called is the author's. Undo (Ctrl+Z) takes them out again.
2. **New plant** makes one of your own. It starts with the traits of the plant you choose there.
3. Change its fields. What is wrong is said at the field, and the button at the top right leads to it.
4. Try it on the plot, at the right.
5. **Compare and save** shows every file line by line. Nothing is written before you press **Save** there.

Undo still goes back after a save; save again to write that. **Last saves** puts the files of a whole save back as they were, days later too, as long as nothing has changed them since; it first shows every line, and what would be wrong then. In a running game, `/reload` reads traits and pairs again; names and art need a restart, since F3+T hangs this pack with a world open ([Dev Loop](testing/dev-loop-and-author-checks.md)). A save is not a commit: git still has the files as they were.

## The Form

- **Name:** one for the whole plant. Trellis has no names for stages.
- **Looks:** four stages, and dry. A dashed frame is a stand-in, drawn because there is no art yet; the file each picture belongs in stands below, with a button that copies it. The round arrow at the top reads new art. Stand-ins take their colour from the plant's place in the alphabet, as in the game, so a new plant can recolour others.
- **Traits:** what each number does is worked out under it.
- **Neighbours:** Trellis's plants have no likes or dislikes. A neighbour matters because the two can breed, because it is the same kind (harvested together, they give more), because it is a weed that drinks along, or because a pest eats. Only the breeding pairs are yours to set here.
- **What a harvest leaves:** mana in the garden; afterwards, by hand, seeds and one item if you name one.

Files that changed on disk meanwhile are never written over: the save says so, and **Read the files again** puts your changes on top of the new ones. Only changes to a plant whose file is gone are lost with it.

Take a plant out only before anyone plays: its seeds in a world stop working, and a running garden that holds it does not go on.

## The Plot

![Two pairs that can breed, a weed beside two plants and a pest that eats one, in the dark theme](garden-editor-dark.jpg)

Choose what a click does (Plant, Weed, Pest and so on), then click tiles. **Look** shows what acts on a tile. The marks between tiles say who helps (+), hinders (−) or can breed (heart).

The slider moves through the garden's time; the small lines under it are the things that happen, also listed below. The two harvest cards show what a harvest gives at that moment and at the end.

**The garden and who tends it** sets how it is watered, whether neighbours are crossbred, plants harvested and weeds cut, and the garden's size, tier and mana. Two things are the preview's own and no rule of Trellis: that helper, and pests, which reach a plant when you say instead of walking there.

## Why the Plot Can Be Trusted

The garden's rules stand in the browser a second time (`visualizer/src/garden-editor/rules.ts`, `readers.ts`, `looks.ts`). Trellis's own code recorded what it does in a set of cases (`suite/trellis/src/test/resources/preview/`). Two checks hold them together:

- Trellis's tests fail when the mod plays a case otherwise than recorded.
- `node tools/test-editors.js`, a part of `node tools/verify.js`, fails when the browser does.

After a change of Trellis's rules that is meant, record again with `sh ./suite/gradlew -p suite :trellis:test -PtrellisRecord`, then change the browser's copy until `node tools/test-editors.js` passes. A case marked `since` waits for that version of Trellis. Where weeds come up is chance; the preview draws the same luck for the same number.

After larger changes to the roster, run `node tools/suite.js gradle :trellis:test`: its `PackDataTest` plays every tier and says which can no longer be won in time.
