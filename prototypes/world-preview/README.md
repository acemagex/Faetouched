# World Preview's map against the world

Holds the map that [World Preview](../../fixes/docs/world-preview.md) draws of a seed against the world that the seed makes, in the whole pack on a test server.

| File | What it does |
|---|---|
| `mod/` | The test mod. It draws maps the way World Preview does, with all data read anew for each, before there is a world and beside the running one. Then it reads the same places out of chunks that the world has really made. |
| `run.js` | Compiles the mod, plays the runs and judges what they left. |

## Steps

1. `node tools/fixes.js build`
2. `node prototypes/world-preview/run.js build`
3. `node prototypes/world-preview/run.js second first untouched`
4. The planted faults: `node prototypes/world-preview/run.js fault-land fault-announced fault-world fault-reading as-it-was`

Each run waits for a slot of `tools/headless-test.js`. Results go to `local/temp/world-preview`; `run.js judge` reads them again.

## What Is Compared

- **200 places**, a quarter of them up to 200,000 blocks away, each at 6 heights: the biome's name. 100 are made before the maps are drawn beside the world, 50 while they are drawn, 50 afterwards.
- **60 heights** of the ground.
- **The structures** of 1,600 chunks with the space they take up, and **the Nether and the End**, drawn before there is a world. These are printed and don't count: [what stays](../../fixes/docs/world-preview.md) says why.

**Not played here:** what hangs on World Preview's own page, which a server doesn't have: `ReadingMixin`, `ReadBeforeMixin` and `PutAwayMixin`. The test mod does the work of the first two itself. All three are at work in a client, in the parts `page` and `menu` of [the lobby's trial](../wicket-title/README.md).

## The Runs

| Run | Maps before the world | Its world has | Asks |
|---|---|---|---|
| `second` | seeds 1, 2, 3 | seed 2 | Is the map right for a seed that wasn't the first, and the world unmoved by the maps? |
| `first` | seeds 3, 1, 2 | seed 3 | And for the first one? Do eight more maps leave memory behind? |
| `untouched` | none | seed 2 | Is the world of `second` the one that a game makes in which nobody looked at a map? This stands for a restart. |
| `fault-land`, `fault-announced`, `fault-world`, `fault-reading` | as `second` | seed 2 | One fix is off, and the check of its own must see it. |
| `as-it-was` | as `second` | seed 2 | The four of that page are off (without `world_preview_quiet_server` only the first map of a game can be drawn, since AStages then loses its data), and only the closing beside C2ME and the word about cooked tags are still mended: how far off the map was, and how long one took to make. |

**Beside the running world** the server's settings, the current server, and what Wover, BetterEnd, Lithostitched, Immersive Portals, KubeJS, Structurify, LDLib2, Attribute Setter and Kiwi hold of it are noted before the first map and compared after each. What only a reading of data writes is compared around the maps before the world too. At the end Wover writes its settings, which must land in the world's own folder.
