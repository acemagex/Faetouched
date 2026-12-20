# Stint 0.13.0 on Heddle 0.20.0: a cut that spreads, and uneven dark (the sketch)

B-223, 2026-12-17. The author, having seen 0.12.1's line: "Addition for chiselling: the affected area should spread out from where you click in chunks, with a small particle effect and tink sound on each chunk as it propogates. The darkening could also use some noise, so it's not all the same darkness. Say, a 30% variance in brightness with where it currently is being the center of that 30%."

What a click cuts does not change ([0.11.0's sketch](api-sketch-0.11.md), section 1), nor when it counts: on the server, at the click. What is new is how it shows.

## 1. The spread

New settings of `stint:chisel`, all optional. A file without `spread` plays as 0.12.x.

```json
"spread": { "chunk": 0.125, "ticks": 2, "sound": "minecraft:block.lantern.hit", "particles": 2 }
```

| Setting | Default | Meaning |
|---|---|---|
| `chunk` | 0.125 (0.03125 to 8) | blocks of line a chunk takes, on each side of the click |
| `ticks` | 2 (1 to 20) | from one chunk to the next |
| `sound` | none | played once as each chunk goes dark |
| `particles` | 0 (0 to 8) | chips of the rock under it, at each place the chunk darkens |

- **A station's chunk** is its straight distance from the place clicked, over `chunk`, rounded down: the measure that decides what a click cuts, so a second leg close by joins in as the spread reaches it, and a sliver cut with the click comes last. A reach of 1 is 4 chunks (half a block each way), so 8 ticks with the last one's own.
- **Chunk 0 is dark at once**, whatever the clocks say, so a click is answered at once. It has its sound and chips too. `sound` (the click's, the stone hit) stays beside it.
- **The state** keeps each spread while it runs: a number (the count of clicks that cut), the tick it began, the place, and the stations this click cut as runs. A later click drops those that are over, and at most 8 are kept (the oldest is then simply drawn whole). An old save has none.
- **Shown** to clients beside `cut`, the pace with it. A client draws as uncut what a spread has not reached, worked out from game time, as the finish's light is: a watcher sees what the player sees, whoever comes midway sees it midway, and whoever comes later sees it finished. Nothing more is sent as it goes.
- **Bytes:** a run is 4 bytes, so a spread is some 70. A web near the 4 KiB limit keeps its line: spreads are left out of the shown data, oldest first, before the line would be.
- **Sound and chips are each client's own**, from the chunks that fall due while it watches: one sound a chunk, at the place clicked, a little quieter and its pitch a little different each time; the pitch comes from the spread's number and the chunk, so everybody hears the same. Places less than two and a half stations apart puff once (two legs on one line, their stations out of step).

**The next step waits.** When the click that finishes the line is made, the step passes only once every spread is over. It plays a choreography of its own for that long (`stint:chisel_spread`), so the wait survives a save, an unloaded chunk and the player leaving, as the hammer's end does. (A record plays one choreography at a time: a sequence with another step open beside the chisel that plays its own would replace this one, and the chisel would pass at the next touch.) Clicks in the meantime are taken. Two ways past it:

- A hammer blow on a spike ends the chisel step at once and lands, and the spread goes on being drawn. On a line not yet cut the first blow only warns, as ever; here nothing is left to lose, so the step says it is finished (`StepType.finished`, a new default method, false unless a type says otherwise) and the engine does not ask for a second.
- A `length`'s deadline during the wait passes the step instead of failing it: the line was finished in time.

## 2. The uneven dark

`look` gains `cut_grain` (0 to 1, default 0): how far apart the brightest and the darkest of the cut rock are, centred on `cut_colour`. 0.3 at the pack's 60% gives 45% to 75%. The band stops at 0 and at the rock's own light.

**Heddle 0.20.0:** `Drawing.Mark` gains a last part, `float grain` (0 to 1, default 0, the old constructors kept). Only a mark in `Blend.DARKEN` takes one; a grain on a tint is refused.

- **The pattern** is one 64 by 64 grey picture, `heddle:textures/drawing/grain.png`, made by `tools/grain-texture.js`: soft patches 2 to 5 pixels wide, tiling, every grey used equally, so the whole band is there. A placeholder for the author.
- **On the rock's own pixels:** a ribbon's corners take their texture coordinates from where they are in the world, 16 pixels to a block, on the two axes the surface lies along. So the pattern stays put: no change as the viewer moves, as the line is redrawn, as the light passes over it, or between two players. It repeats every 4 blocks, moved by a fixed amount for each plane, so faces one behind another do not match. Coordinates are taken from the quad's own 4-block cell: far from the world's middle a plain float would smear.
- **How it is drawn:** the same type as 0.19.0's darkening (the game's cracks), with a texture in place of the white one. The texture is made for a colour and a grain together: each pixel is `Darkening.source` at its own strength. So there is still one draw a place, no new blend, and the numbers are exact for a coloured darkening too. Complementary multiplies a crack's texture by its colour, so it needs nothing new; it takes one colour for a whole quad, so colouring the corners instead would not have worked there.
- **Small versions** (mipmaps) are made for it, so it does not glitter from afar.
- At most 32 such textures are kept, the one longest unused going first: a colour or grain that changes every frame is the wrong use of it, and the javadoc says so.
- **`drawing_darken = tint`:** the same pattern as an alpha, so the laid-over black is uneven by the same amount.
- A resource reload makes the textures again, so a replaced picture shows.

The finish's light draws what it has not reached with the same grain.

Left out: a grain on a ribbon's own strip or a decal, other pictures by name, other sizes. Each can join later with a default.

## 3. Tests

| What | Where |
|---|---|
| The chunks, their order, two legs, a sliver last, two spreads side by side, the end | plain, `SpreadTest` |
| Chunk 0 at once, a latecomer's share, each chunk told once | plain, `SpreadTest` |
| 45% to 75% from 60%, both ends reached, the mean at 60%, clamped at the ends, the tint the same | plain, `GrainTest` (Heddle) |
| The same place gives the same pixel: two draws, a mark cut in two, far from the middle | plain, `GrainTest` |
| A click counts at once and its spread is stored and shown | row `chisel-spread` |
| The next step waits for the last spread | row `chisel-wait` |
| The first blow during that wait goes through | row `chisel-wait-blow` |
| The player leaves, and the chunk goes away, mid-spread: nothing lost, the step passes | row `chisel-spread-left` |

Faults: the step passes at the click; the spread is not stored; the wait is lost with its player; a blow during it is asked for twice. Mutants: the chunks from the far end, every chunk at once, the grain by the quad's own corners, the band off its centre.

For the author, one setup: whether the spread reads as chunks with a tink each, and whether the rock is unevenly dark and stays put as he walks.
