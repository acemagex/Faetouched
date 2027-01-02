# Truly Tiny: Dwindle Seen in the Game

A small hidden, muted client plays one scene as a player of 1/32 and writes down what happened. It covers what no server row and no unit test can: the picture, the water, a moving lift, leaving and joining. The page it answers to: [the spec](../../reference/research/2026-12-27-truly-tiny/9-spec-a-body-that-works.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, judges. Its head says how to call it |
| `check.js` | Judges the results; `--self-test` plants 110 faults in good results and must find each |
| `needs.js` | Names what the mods need and the list lacks. `run.js` asks it first, `run.js build` too: do that before joining the line |
| `mod/` | The scene. `UnmendedMixin` puts the picture's beginning back to 0.05 blocks for the control pictures |

**What it plays,** with Heddle, Dwindle, Faetouched Fixes, Sodium, Iris with the pack's shader, Immersive Portals, Steppy, Create and Amendments:

- At a wall, a floor and a ceiling with lit magenta behind them, at views of 70 and 110, with one's own eyes and from behind, shaders off and on. Any magenta means the camera saw through a block.
- Hills 40 to 170 blocks away, at the pack's view distance of 16 chunks: the nearer the picture begins, the less exactly the game tells which of two far things is in front. The same view is taken with the picture's beginning at 0.05 and with ours, and the far half must be the same but for what moves by itself.
- The body beside a block's pixels, seen by somebody else, at 1/16 and at 1/32.
- A walk and a sneak at 20 degrees, which must go 20 degrees.
- Held at the surface of a pool, then out over its rim.
- Leaving and joining under a ledge, then growing there.
- On a Create lift, 23 seconds down and 15 up, after a full-size player and one of a quarter. As it turns, Create itself moves the lift to a whole block, so the player is set on it anew.
- The time that Dwindle's own lines take in a tick and a frame, full-size and tiny.

**`--lift` plays only the lift,** a minute and a half: set down on it as it moves, then standing on it as it starts, stops, goes up and turns, tiny and full-size, with every tick written down.

**`--outside` plays only the far hills,** about two minutes.

**`--among` plays step 2 alone,** about three minutes, with the real keys in survival: digging, placing, a bow and aiming past grass, first at full size and then after the draught; the key that grows one back in a covered hole; and dying tiny, waking big and emptying the grave.

**`--moves` plays the ways of moving alone** (step 3), with the real keys, first at full size and then tiny: flying in creative, elytra, a rocket, Icarus' feathered wings, the hang glider (its wind off, since a gust comes by chance), the jetpack rising and hovering, a jump, a second one in the air, clinging to a wall and leaping off it, climbing, the dust of a sprint and a landing, a fence and a gate in the way, footsteps, and a web. Each flight begins from rest, so the tiny one must be the full-size one, a quarter as large. In the middle of each a tiny player grows.

**`--flight` flies on open wings with the flight limit** of Faetouched Fixes: Icarus' wings level, ahead, straight down, steeply up and opened in a fall, an elytra, and a rocket, at full size and tiny. Each must come to the speed that [speeds.js](../../reference/research/2026-12-30-flight-speed/speeds.js) works out. Then `/faetouched_flight speed 25.2` gives the wings the game's own pace, so that only the limit holds. The server takes the player for a guest and must never set them back, until the player's own game cheats, leaping three blocks a tick. **`--numbers` flies nowhere:** it asks the player's own game and the server at what pace they would glide, as the player has joined, after `/faetouched_flight speed 10`, after leaving and joining again, and after `back`.

**`--houses` lives in the tiny house** of `/dwindle house` (step 4), with the real keys: in through the small double door, a jump, the lever, the candle and the chest, up the ladder onto the loft, and straight at a fence, a table and a chest to see what one walks over. Then a shelf, with a door and a lantern of the game's own beside a door of Macaw's Doors and a lantern of Macaw's Lights, small and whole, and a small chest beside a whole one. Pictures by day and by night, with shaders and without. Last a hundred houses beside bare grass: frame times from above and from the street, graphics memory, the heap, faces made anew while doors swing, and whether they are let go after. `--rooms` leaves out the hundred. What the trial of two sizes before it gave: [the study](../../reference/research/2026-12-27-truly-tiny/11-two-block-sizes.md).

It is played in sections, once full-size and once tiny. A step that fails ends its own section, and the judge names it. What the game answers to each command stands in `console.log`.

**`--carry` carries the tiny house away:** a large player breaks it with the real button in survival and sets it down looking another way. It counts what lies there, what stands there and what is in the chest, takes pictures of the item on the ground, in the hand, from before, in the bag with its words, without and with shaders, and times a bag full of houses beside one full of planks.

**`--carve` carves real blocks as a tiny player,** with the real button: two pixels of stone by an iron pickaxe; stone by an empty hand, glass and a chest refused with words; a pixel of earth taken and set back, and it is real earth again. Eight kinds stand in a row, each with a niche, a step and one single pixel carved out, beside a whole one of its kind; pictures of each, from within the niche, and with shaders. The day behind a wall of stone is counted: whole, carved from outside, carved through. A large hand takes the stone, and it is seen in the hand and in the bag.

**`--hands` builds as a tiny player,** with the real buttons: a stone, a fence that joins it, stairs, earth, a stone against a stone, a flower on the real grass; a furnace is refused. The other button held takes two up, one click each in creative. A pouch picked up takes the heaps in, and the wheel chooses what it sets down. A stone with a name is opened and made whole again, and its tiny ones have the name in the player's own game too. Pictures of a heap and of the pouch in the hand and in the bag, without and with shaders. Last a large hand tries.

**`--small` furnishes a wall as a tiny player,** with the real buttons: double doors, torches, a ladder, a lever, a lantern under a stone that juts out, candles, a chest and a flower in a pot. The doors open and shut by a click on one leaf; one leaf is taken by its upper half, the chest with the diamonds in it, and a torch falls with its wall. It counts what is in the bag and how large the flames are. Pictures by day, by night and with shaders, of heaps in the hand and in the bag, and from above at full size.

**`--lights` compares light,** about six minutes: the same small scenes, a house by day, by night and in its dark, a niche, a hall across two real blocks and a row of things, once of real blocks and once of tiny ones. Each pair is photographed from the same place in the scene, without the shader pack and with it, and laid side by side (`Pairs.java`; given the pictures of an earlier run it adds them as a third column). Whether they are alike is judged by eye: the judge only holds that every view was seen twice and from the same place, and that by torchlight the ground at a tiny one's feet has two thirds of the light of a large one's. The sheets lie in `shots`, the single pictures in `pairs`. It also counts the faces that were made and how long that took.

**`--held` holds a burning piece of Anneal's** at full size and then tiny, and measures the sparks, the smoke that each spark leaves behind, and the puffs of a piece that is nearly lost.

**`--spells` casts with the real key** at full size and then tiny, with the test spells of Cantrip: a bolt, a line looked at from aside, and a wind-up held for 24 ticks. It measures the sparks at the hand, the size of the bolt's gem and where the wind-up is. The line is judged by its picture alone.

**`--golem` shows Stint's golem** at a fletching table: the player trues one sheaf of arrows with the charm in the other hand, a golem is woken and makes one after another, with pictures from three sides. All must be alike. Then the golem is brought into each of its eight stances, seen from before and from where a player stands.

**Needs:** `node tools/suite.js gradle :dwindle:build` first, and Faetouched Fixes 1.31.0 (`--fixes <jar>`); `--held` needs Anneal and Stint built too; `--golem` needs Nock and Stint built; `--spells` needs Heddle, Cantrip and Helve built, and takes LDLib2 and Photon from the pack; `--among` needs Instinct built, and Fixes 1.32.0; `--moves` and `--houses` need Fixes 1.36.0, and `--flight` needs 1.37.0. It takes a turn of the whole computer and stops when the author opens a game. Pictures and results land in `~/faetouched-truly-tiny/runs/`, never in git.

**Played on 2026-12-28,** at 1/16, twice, 1.7 and 3.7 minutes. The first run found that the camera from behind saw through a wall at a view of 110, mended since. In the second every picture was clean and everything else held. Two of its lines failed by the scene's own fault, both mended here and not played again: a shader made the skin's purple eyes count as magenta (counted again with the stricter rule, every picture has none), and the lift came to its top after 14 blocks up.

**The lift alone, the same day:** in all nine parts the player stayed where they stood, tiny and full-size. In the first run a tiny player had been shoved off the lift, and in the second a full-size one aside. Both times the scene had set them down with the head inside the pulley's block, out of which the game shoves a player by 0.1 blocks a tick. That fits the speeds written down; the fall itself was not played again.

**Played on 2026-12-29,** at 1/32: the whole scene (5 minutes), `--among` twice and `--outside` twice. Everything holds: no wall, floor or ceiling is seen through, the body is 0.9 pixels tall beside a block, and what is refused, the way back and the grave work with the real keys. Three faults were the scene's own, mended and played again: the full-size player on the lift stood in the pulley's block, the tiny one stood beside the grass instead of in it, and the far ridge was never sent, since the server goes by the view distance that the client last told it.

**The far ridge, looked at by eye:** the judge compares the whole far half of a picture, and there the difference is lost. Cut out, 1.1% of the ridge at 160 blocks differs without shaders and 1.5% with them: thin dark lines in tree crowns, a pixel high.

**`--moves` played on 2026-12-30,** at 1/32, 5 minutes: everything holds. Each flight is 0.25 of the full-size one, to within 0.001. A ladder and rough walls go at 0.253 of the full-size pace, with Better Climbing's speed-up in both. The specks of a sprint, a landing and an apple are 1/32 as wide, and steps come half as often again, at 0.4 of the loudness. It took five runs. They found four faults of ours, all mended: a patch that named a method which Mixin passes over, own footsteps as loud as ever, a fall instead of a slide when one lets go of a rough wall, and legs that swung in a glide, seen in a picture. The rest were the scene's own: two missing libraries, and a player who fell before the scene began.

**`--houses` played on 2026-12-30,** twice, 9 and 12 minutes: every picture is right, and the two runs agree on the costs. Up the ladder and onto the loft failed in the 1/16 house both times, and once more in `--rooms`. The house was at fault, not the scene: beside a ladder on the far wall, a body half a block tall drops into the hole. The ladder stands at the loft's front edge now. `--rooms` played with it holds whole, in 3.6 minutes: forward alone brings one up and onto the loft, in both houses and at every pace.

**`--houses` played on 2027-01-01** with Dwindle 0.7.0, 6.5 minutes: everything in the house works by the real keys, and a hundred houses cost what they did before they had small furniture. With nothing but forward one walks over the fence, the table and the chest, and not over a bookshelf two blocks high. Macaw's door and lantern look and work like the game's own, small and whole. The last step before the hundred houses failed by the scene's own fault, mended and not played again: the full-size player was set down in the air above the garden and fell. So the large player's `/dwindle house away` was not seen here; a row on the server holds it.

**`--held` played on 2026-12-30,** twice, under a minute each. Before Dwindle 0.6.1 the sparks were small in a tiny hand, but the smoke that they left behind was as wide as at full size, and so were the puffs. Since then all three are 1/32 as wide, and the smoke flies 3.7 of their body's lengths, 3.8 at full size.

**`--golem` played on 2026-12-30,** five times, under a minute each; the last holds whole. The sheaf by hand took 7 taps and came out fully true, and the golem's two were like it. The four runs before broke on the scene's own faults, never on the golem's:

- The first didn't compile, and that was seen only after the wait for the computer: `run.js build` with the same options finds it before.
- **A click made on the server alone begins no stint.** A client sends that click when nothing else has used it, so a scene calls `StintApi.stints().touch`. A tap works the same way: the client names the part, and the server makes the act.
- Compiled against every version of a library in Prism's folder, it broke in the game ("Found interface ..., but class was expected"). `run.js` compiles against the game's own list now.
- What is given to a player fills the chosen slot first, so putting something in the hand overwrote it. The scene puts away what the hand holds.

**`--spells` played on 2026-12-30,** six times, under a minute each; the last holds whole. At 1/32 the sparks of a cast, the gem and the wind-up are 1/32 as large and as near, and nothing begins in the floor. It found two faults of ours, both mended: Heddle lifted every speck 5 cm, above a tiny body's head, and a trail and a line made as small as the caster could not be seen. The rest were the scene's own: the staff's ID, a staff never attuned, one without a model that hid the picture, and a window without the focus, in which Cantrip takes a held key as let go.

**`--flight` played on 2026-12-30,** twice, 4.3 minutes each: every flight comes to within 0.04 blocks a second of what was worked out, tiny as at full size, and a fall that opens its wings at 78 goes the worked-out way in each of a hundred ticks. The server sets nobody back who flies by the rules. Who leaps three blocks a tick comes 271 blocks far in 8 seconds instead of 484. The first run found that Wall-Jump's second jump ends a fall before the wings are open, so the scene turns it off. In the second the judge expected the wrong figures for the fall; they are mended, and the run holds. Both were flown at 0.4 of the game's own pace; it ships as half since. The judge's figures are the worked-out ones for half, and no run has flown it. **`--numbers`** took half a minute the same day: the player's own game goes by the server's numbers as it joins, at each change, and after joining again.

The runner comes from the shelved door trial on the branch `feat/tiny-door-trial`.
