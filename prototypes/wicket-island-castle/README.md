# The castle of the crescent: picture, castle and island

The second castle of Wicket's lobby, for the pack: a castle on a floating island, and the loading picture that melts into it. The first
one ([`prototypes/wicket-castle`](../wicket-castle/README.md)) stays Wicket's own and keeps to Minecraft's blocks.

## How I work

1. **One model for both.** The castle stands as blocks first. The picture asks it what lies behind each painted pixel and paints light,
   colour, sky and clouds itself. So no edge of the picture can lie where the castle has none, and a change to the castle only needs the
   picture painted anew.
2. **Look after every change.** Building and drawing takes seconds, so each step ends with a picture and a list of what is wrong in it.
3. **From afar to near.** Outline, masses, windows, rooms and ways, edge of the island, and only then ornament, plants and lamps.
4. **Materials have parts, not names.** The building says `wall`, `trim`, `roof`; [`palette.js`](palette.js) says which block that is, and
   what stands in for a mod that is missing.
5. **Walk it.** A walker follows every way a player can go and names each room that cannot be reached.

## The design

- **The crescent.** A ring of pale stone, thick at the left and thinned to two horns at the upper right, where its stones float on. The
  moon hangs in it. A tall tower stands behind its thick side, a shorter wild one holds the lower horn, a keep sits on its top, and a
  small turret hangs in the air beyond.
- **The island repeats it.** Seen from above, two arms of rock reach out towards who arrives, like the moon's horns. The castle's square
  of walls stands on the meadow between them. Out of a lit grotto under the gate falls the spring.
- **Night blue and gold.** Dark blue roofs, slate-blue walls, moon-silver trim, gold glass. Colour comes from leaves: pale blue, violet
  and deep green.
- **The moon is the clock.** In the picture it waxes from a sickle to full while the game loads; a small light wakes the windows one
  after the other, runs round the ring, and goes home through the gate.

## Files

| File | What |
|---|---|
| `unpack.js` | Unpacks the looks of all blocks of the pack into `local/temp/assets` (read only, never in git) |
| `swatches.js` | Boards of blocks side by side by night, for choosing materials |
| `grid.js`, `models.js`, `light.js`, `draw.js` | The block grid, the blocks' looks, light, and the drawer |
| `palette.js`, `kit.js` | Materials by their part; the mason's tools (towers, spires, gables, windows, stairs) |
| `land.js`, `castle.js`, `green.js`, `shore.js` | The island, the castle, what grows and flows, the quay and its boat |
| `eye.js`, `see.js` | The picture's eye and the views for judging; `node see.js front above` draws them |
| `paint.js`, `play.js`, `stills.js`, `film/` | Paints the picture's sheets, plays them, single frames, and the film |
