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
5. **Walk it.** A walker follows every way a player can go and names each room that cannot be reached; another look finds every place where
   somebody could step off a floor into the deep.
6. **Look with a stranger's eyes.** Contact sheets show all rooms side by side, so that two that look alike stand out.

## The design

- **The crescent.** A ring of pale stone, thick at the left and thinned to two horns at the upper right, where its stones float on. The
  moon hangs in it. A tall tower stands behind its thick side, a shorter wild one holds the lower horn, a keep sits on its top, and a
  small turret hangs in the air beyond.
- **The island repeats it.** Seen from above, two arms of rock reach out towards who arrives, like the moon's horns. The castle's square
  of walls stands on the meadow between them. Out of a lit grotto under the gate falls the spring.
- **Night blue and gold.** Dark blue roofs, slate-blue walls, moon-silver trim, gold glass. Colour comes from leaves: pale blue, violet
  and deep green.
- **The moon is the clock.** In the picture it waxes from a sickle to full while the game loads; a small light wakes the windows one
  after the other, runs round the ring, and goes home into the moon on the gate. That moon wakes last, and parts as the gate opens.
- **Every room has a signature.** Something of its own hangs from its ceiling, its floor and walls have colours of their own, and things
  that fit its name stand along the walls. Its middle stays free for characters and showpieces ([all rooms](ROOMS.md)).
- **All ways join, without a jump.** Stairs rise by half blocks, ways are three blocks wide or more, and a tower always leads to the
  next storey and out to the next wall.

## Files

| File | What |
|---|---|
| `unpack.js` | Unpacks the looks of all blocks of the pack into `local/temp/assets` (read only, never in git) |
| `swatches.js` | Boards of blocks side by side by night, for choosing materials |
| `grid.js`, `models.js`, `light.js`, `draw.js` | The block grid, the blocks' looks, light, and the drawer |
| `palette.js`, `kit.js` | Materials by their part; the mason's tools (towers, spires, gables, windows, stairs) |
| `land.js`, `castle.js`, `green.js`, `shore.js` | The island, the castle, what grows and flows, the quay and its boat |
| `ways.js`, `rooms.js`, `pieces.js` | Stairs, doors and bridges; what the rooms look like; showpieces |
| `signs.js`, `galleries.js`, `wild.js` | What makes each room unlike the others; the five long galleries; the tower that a tree has taken |
| `grounds.js` | Paths, courts, gardens, islets, the grotto, the clouds |
| `gate.js` | The two leaves, shut and open |
| `walk.js`, `edges.js`, `ids.js` | The proofs: every room is reached, no floor ends in the deep, every block exists (`--mods`: which mods it needs) |
| `sheet.js`, `list.js` | Contact sheets of all rooms; writes `ROOMS.md` |
| `flight.js`, `build.js` | `castle.json` with the two ways in; the one file that Wicket unpacks |
| `eye.js`, `see.js` | The picture's eye and the views for judging; `node see.js front above` draws them |
| `paint.js`, `play.js`, `stills.js`, `film/` | Paints the picture's sheets, plays them, single frames, and the film |

## The file for the game

```bash
node prototypes/wicket-island-castle/paint.js --to local/temp/picture
node prototypes/wicket-island-castle/build.js --zip local/temp/crescent.zip --picture local/temp/picture
```

`build.js` stops if a room can't be reached, a block doesn't exist, something stands in the eye's way, or the gate has no room to open.
The land is 416 by 416 blocks at most, its level 100, its underside at about 30. **The file counts, not the script,** as soon as
somebody has changed the castle in the game.
