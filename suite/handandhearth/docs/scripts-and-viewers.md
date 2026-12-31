---
title: "Hand and Hearth in Scripts, Jade and EMI"
summary: "Making stations in a KubeJS startup script, what Jade says of a station's pools and levels, and the pages EMI has for its processes."
kind: guide
status: active
updated: 2026-12-31
covers:
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/compat/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/page/**
  - suite/handandhearth/src/main/java/dev/acemagex/handandhearth/rules/Lasting.java
depends_on:
  - suite/handandhearth/docs/data-formats.md
  - suite/handandhearth/docs/surface.md
---

# Hand and Hearth in Scripts, Jade and EMI

KubeJS, Jade and EMI are optional, each by itself. Without one of them the mod is whole, and only what this page says of that one is missing.

## Stations from a Script

A startup script makes the block. What happens in it is for a [station file and process files](data-formats.md) of the pack's data, which `/reload` reads anew; the block itself changes only with a restart. The station file has the block's own ID, and `"machines": false` in it leaves the station to hands alone. A whole set, five blocks with their files, is in `testing/scripts/kubejs/`.

```js
// kubejs/startup_scripts/stations.js
StartupEvents.registry('block', event => {
  event.create('mypack:salting_table', 'handandhearth:surface').grid(4, 2).height(0.5).margin(0.125)
})
```

| Type | Makes | Its own calls |
|---|---|---|
| `handandhearth:stack` | A [layered stack](stack.md) | `heap()`: begins where its thing is laid, is gone with its last layer, and has no item |
| `handandhearth:surface` | A [slotted surface](surface.md) | `grid(across, rows)`, `height(blocks)`, `margin(blocks)` |
| `handandhearth:vessel` | A [vessel](vessel.md) | `height(blocks)`, `inset(blocks)`, `holds(thousandths of a bucket)`, `lid()` |
| `handandhearth:site` | A [process site](site.md) | `body(...)`, `place(...)`, `handle(name, ...)`, `arrow(...)` |

- A stack, a surface and a site also take `tool('#a:tag')`: what lifts a finished thing off, instead of an empty hand. Hoppers then take nothing.
- Each spot of a site is six numbers in blocks: to the right, up, and towards whoever stands before the block, all from the middle of its floor; then how wide, high and deep it is.
- KubeJS's own calls for strength, sound, tool, item, tags, textures, models and drops work as on any block. Those a station has no use for (`rightClick`, `randomTick`, `blockEntity`, `box`, `property`, `transparent` and their like) do nothing, and the startup log names them.
- A size nobody could work, such as a height of 0, 41 places, or 48 places and handles together, is an error of the startup script: KubeJS shows it as the game starts, and a server does not start with it. The block is there, in the usual size.
- Where the pack has no model, the block is a plain box of its size, in the script's textures or in one of the block's own name; a side that `textures` leaves out has the one that `texture` names. A stack has a model for each number of layers: `<name>` for none, then `<name>_1` to `<name>_8`. Its textures may be called `top` and `side`.

There are no events and nothing to call from a server script: outcomes run what a process file names.

## Jade

Whoever looks at a station reads a line for each pool and each level of its [station file](data-formats.md): "Fuel: 12 of 8000", "Heat: 52.3". Pools come first, each group by name, four at most; sneaking shows them all. The numbers are the server's, a second old at the most. What lies in the station Jade lists by itself, as in any container; its stage and how far along it is are read in the world, on the part itself. Jade's settings switch the lines off (`handandhearth:stores`).

## EMI

Each station that a process names is a category, with its block as the icon and the workstation. A heap and an anchor have no item, so their category has a clock and no workstation. A station whose block is not in the game has none. A process has a page for each station, and one for each part of four stages when it has more. A process in which nothing happens and that gives back the item it takes, such as a heap that only stores, has no page.

A page shows what goes in, or that it begins by itself; then a row for each pool the process goes by, with what fills it and the tools of its handles; then each stage in order:

- its name, and how long each dose wants when it is right: "10 to 30 min with Heat at least 80";
- what is used up: "3 of Salt", and over how long where that takes a minute or more: "12 of Leaves over 10 min"; what must not be missing for long: "at most 4 min without Mulberry leaves or Water";
- "stages before included" where the dose `carries` on what it had in a stage that turns into this one: the time is the one it takes in all, as fast as it gains now;
- what right and too much become, and whether what is done falls out by itself;
- the things that come off, as items that EMI can look up, each with how the work must stand for it.

Last comes a line where the station's file keeps machines out.

A time is told in the largest unit that keeps it within a tenth, by the process's clock: by the `day` clock, days and hours of the day. "At best" marks a dose that does not gain the same in every tick, or that loses: the page tells the shortest time there is, since it cannot know how things will stand. Where all that counts is not to take too long, that time is told "at worst". It is told as if whatever hurries the work held throughout: what gains by day alone and takes more than one day takes the nights longer. Lines that never hold together are not added up, such as one by day alone and one by night alone, and what is lost all the while is taken off. A dose that never gains has no line.

A condition is told where the work gains nothing without it. Where each line asks for another amount of the same thing, it is told from the lowest to the highest; nothing at all or any of it is no condition.

A process is found by what goes in and by everything that may come off. EMI's recipe tree leaves these pages out: what comes off goes by when it is taken, which the tree cannot know.

## Words

A pack names what its files name in its own language file. Jade, EMI and the station itself read the same keys. A name without a text is shown as it is in the file, with spaces for its underscores.

| Key | Names |
|---|---|
| `handandhearth.stage.<namespace>.<path>.<name>` | A stage of a process, with a dot for each slash |
| `handandhearth.measure.<name>` | A pool, a level or a reading |
| `handandhearth.handle.<name>` | A handle of a site |
