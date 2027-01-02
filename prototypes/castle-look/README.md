# A castle looked at as an ordinary world

Wicket's castle stands in a server of its own beside the game, and a computer with little memory can't hold both. For pictures alone
that isn't needed: `as-world.js` unpacks the castle's file as an ordinary world and writes the scene that visits its views.

- `castle.zip`: the castle to look at, as its generator writes it. `views.json`: the places, each with the eye's height.
- `node prototypes/castle-look/as-world.js --test` checks both and writes nothing.
- The scene `castle-look` in `tools/play-scenes.json` plays it in the whole pack: 4 pictures by day, 6 at night without a shader pack, then all views at night with it.

**What a plain world lacks:** what Wicket draws itself (the glowing ball of the moon and its shine, the mist and the clouds below, the
open gate) and what its server does (the boat's drift). The gate is shut, as in the file. The field of view is the game's own 70 degrees
everywhere. So these pictures show blocks, plants, rooms and lamps, and not the castle's sky.
