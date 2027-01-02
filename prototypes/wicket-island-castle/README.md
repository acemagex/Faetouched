# The castle of the crescent: picture, castle and island

The second castle of Wicket's lobby, for the pack: a castle on a floating island, and the loading picture that melts into it. The first
one ([`prototypes/wicket-castle`](../wicket-castle/README.md)) stays Wicket's own and keeps to Minecraft's blocks. What the author wants
of it is in [their own words](../../knowledge/gameplay/lobby-castle.md).

## How I work

1. **One model for both.** The castle stands as blocks first. The picture asks it what lies behind each painted pixel and paints light,
   colour, sky and clouds itself. So no edge of the picture can lie where the castle has none, and a change to the castle only needs the
   picture painted anew.
2. **Look after every change.** Building and drawing takes seconds, so each step ends with a picture and a list of what is wrong in it.
   Nothing is called fixed, in a commit or a message, before its picture was looked at.
3. **From afar to near.** Outline, masses, windows, rooms and ways, edge of the island, and only then ornament, plants and lamps.
4. **Materials have parts, not names.** The building says `wall`, `trim`, `roof`; [`palette.js`](palette.js) says which block that is, and
   what stands in for a mod that is missing.
5. **Walk it.** A walker follows every way a player can go and names each room that cannot be reached; another look finds every place where
   somebody could step off a floor into the deep.
6. **Look with a stranger's eyes.** Contact sheets show all rooms side by side, so that two that look alike stand out.

## The design

- **The crescent.** A ring of pale stone, thick at the left and thinned to two horns at the upper right, where its stones float on. The
  moon hangs in it. A tall tower stands behind its thick side, a shorter wild one holds the lower horn, a keep sits on its top, and a
  small turret hangs in the air beyond, held by a bridge of vines.
- **A grown island, not a made one.** Its outline runs in and out as rock does. Streams cross it, gather in pools and fall over the edge,
  and out of a lit grotto under the gate comes a spring that fills the lake at the island's foot. A mill stands at one stream, a round
  temple at a quiet pool, and rope bridges lead to three small islands.
- **A ruin one wants to live in.** Walls have fallen and lie as stones in the grass, trees have taken towers, ivy hangs over battlements.
  Rooms, ways and light are whole all the same.
- **Night blue and gold.** Dark blue roofs, slate-blue walls, moon-silver trim, gold glass. Colour comes from leaves: pale blue, violet
  and deep green.
- **The moon is the clock.** In the picture it waxes from a sickle to full while the game loads, and the windows warm up one after
  the other, now here, now there: the next one is always where the fewest are lit, so that half of them is half of the castle. Then the
  marks in the ring, the rose window, and last the moon on the gate, which parts as the gate opens.
- **Every room has a signature.** Something of its own hangs from its ceiling, its floor and walls have colours of their own, and things
  that fit its name stand along the walls. Its middle stays free for characters and showpieces ([all rooms](ROOMS.md)).
- **All ways join, without a jump.** Stairs rise by half blocks, ways are three blocks wide or more, and a tower always leads to the
  next storey and out to the next wall.
- **Two ways out.** A rowing boat lies at the landing in the grotto's mouth: whoever sits down in it drifts over the lake, and the game
  ends. Whoever falls off the island is caught by the clouds and stands in the hall again.

## Files

| File | What |
|---|---|
| `unpack.js` | Unpacks the looks of all blocks of the pack into `local/temp/assets` (read only, never in git) |
| `swatches.js` | Boards of blocks side by side by night, for choosing materials |
| `grid.js`, `models.js`, `light.js`, `draw.js` | The block grid, the blocks' looks, light, and the drawer |
| `palette.js`, `kit.js` | Materials by their part; the mason's tools (towers, spires, gables, windows, stairs) |
| `land.js`, `map.js` | The island with its streams, pools and lake; a map of it from above |
| `castle.js`, `ruin.js` | The castle, and what time has done to it |
| `green.js`, `shore.js` | What grows; the landing with its rowing boat |
| `ways.js`, `rooms.js`, `pieces.js` | Stairs, doors and bridges; what the rooms look like; showpieces |
| `signs.js`, `galleries.js`, `wild.js` | What makes each room unlike the others; the five long galleries; the tower that a tree has taken |
| `grounds.js`, `around.js`, `houses.js` | Paths, courts, gardens, the grotto, the clouds; the way round the island and its islets; the mill and the temple |
| `gate.js` | The two leaves, shut and open |
| `walk.js`, `edges.js`, `ids.js` | The proofs: every room is reached, no floor ends in the deep, every block exists (`--mods`: which mods it needs) |
| `sheet.js`, `list.js` | Contact sheets of all rooms; writes `ROOMS.md` |
| `flight.js`, `tour.js`, `build.js` | `castle.json` with the two ways in; what the hidden trial looks at; the one file that Wicket unpacks |
| `plain.js`, `look.json`, `small.js` | The castle as an ordinary world, for [the scene `castle-look`](../../knowledge/guides/testing/scenes-on-another-pc.md) on any PC: no lobby, no server. `look.json` says what is looked at; `test-plain.js` tests its judge |
| `eye.js`, `see.js` | The picture's eye and the views for judging; `node see.js front above` draws them |
| `paint.js`, `play.js`, `stills.js`, `film/` | Paints the picture's sheets, plays them, single frames, and the film |

## The picture

`paint.js` writes seven sheets of 880 by 480 painted pixels (the sky, the castle asleep, by full moon and with its windows lit, and three
strips of cloud), a sheet that says when each window wakes, and `picture.json` with where the moon and the stars stand and
where the words go. Nothing is drawn while the game loads: a shader of Wicket's lays the sheets over each other. Loading stops at times,
and then the falls, the clouds, the stars, the lamps behind the windows and the sparks under the island go on.

`play.js` does the same in JavaScript, for stills and the film. `film/serve.js` serves both: `/` records the film in a browser, and `/twin`
runs the game's own shader file beside `play.js` and compares the two, pixel for pixel. Open it after every change to either. `/heaven`
does the same for the sky that the game paints around the real castle (`heaven.fsh`), against the painted picture.

## The file for the game

```bash
node prototypes/wicket-island-castle/paint.js --to local/temp/picture
node prototypes/wicket-island-castle/build.js --zip local/temp/crescent.zip --picture local/temp/picture
```

`build.js` stops if a room can't be reached, a block doesn't exist, something stands in the eye's or the boat's way, the clouds' mist
would reach a place where one walks, somebody could land on a cloud and stay there, or the gate has no room to open. The land is 416 by
416 blocks at most, its level 100, its underside at about 30. [The hidden trial](../wicket-title/README.md#the-way-in) plays it in the whole pack (`run.js pack named`).
**The file counts, not the script,** as soon as somebody has changed the
castle in the game.

- **A block that the game keeps more of than its looks (a bell, a barrel) must be named in its chunk's `block_entities`.** `anvil.js`
  writes `id: "DUMMY"` with `keepPacked` for each block that `HOLDS` in `grid.js` matches, and the game makes the rest itself. Read in
  the game's source (`LevelChunk.promotePendingBlockEntity`), not yet seen in a game. A new such block needs a place in `HOLDS`.
- **Taking stones out of a parapet can open a deep fall beside a way.** `stumps` in `ruin.js` puts a low wall back wherever `edges.js`
  finds one. It runs before the gate is hung, since behind a shut gate the walker can't reach all of the castle.
- **The film page once failed to open at the first try;** cause unknown, and the second try worked. Look at a new film before it is
  handed on: `/watch` lays twelve of its moments side by side. A film shown by a server that hands out whole files only stays at its
  first second, whatever moment is asked for: `serve.js` answers requests for a part (`Range`).
- **A room can look lit in a picture and be too dark to see a character by.** `glow` in `rooms.js` hangs light without a lamp wherever a
  room is darkest, until a head has light 12, the walls 10 and the ceiling 9, and one more over dark wood; with shaders, dark wood at 7
  sank into the night. `list.js` names every room where half of the floor has less than 7. Roof tiles stay black from inside however much
  light falls on them: rooms under them are lined with boards (`lineSpires`, `boards`).
- **A shader pack's water is clear.** What lies under and behind it gives it its colour: the beds are of prismarine (`land.js`), and behind
  falling water runs white ice in streaks, with light before it (`foam` and `shine` in `grounds.js`).
- **A thing that finds its place taken must stop the build.** The three nests stood empty from the start: their railing was there first,
  and their furniture was left out without a word.
