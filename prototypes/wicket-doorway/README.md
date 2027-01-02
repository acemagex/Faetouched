# Wicket's doorway

Tries [the doorway and the orbs beside it](../../suite/wicket/docs/doorway.md) in a hidden, muted test client with few mods: Wicket, Immersive Portals, Sodium, ImmediatelyFast (which changes the order in which things are drawn) and what those need. Everything is done the way a player does it: with the mouse's own events, and on foot.

| File | What it does |
|---|---|
| `mod/` | The test mod. `Scene` plays the trial and takes the pictures. `Lent` hands Wicket a server that is already allowed to run. |
| `run.js` | Compiles the mod, then plays five parts one after the other, each with its own client and castle: the door, a new world, its land on World Preview's map, the menus with JourneyMap beside them, and how the door looks with Iris and the pack's own shaders. `--part door`, `new`, `land`, `menus` or `shaders` plays one, and `--part step` only the ways through the door into a world. `--part gold` is the shortest: the gold with the shaders on, and the block in the castle with them off. With `--wicket <jar>` another Wicket plays the same, for a look at what it did before. `--fixes <jar>` takes another Faetouched Fixes than the pack's. |

## Steps

1. `node tools/suite.js gradle :wicket:build`
2. `node tools/line.js add --what "Wicket: the castle's doorway" -- node tools/headless-test.js client --gb 6 --what "Wicket: the castle's doorway" --minutes 28 -- node prototypes/wicket-doorway/run.js`

**Leave `mod/` alone while a run waits for its turn:** the mod is compiled when the run starts, not when it is queued. A half-written mixin laid there ended a turn of three parts after 6 seconds. (2026-12-31)

Results and pictures go to `~/faetouched-wicket-doorway/run`, or into the folder given with `--work`. **Look at the pictures too:** the judge only knows the facts below.

**Nobody says yes to Minecraft's terms here.** The page is left with Escape, as in [the trial of the title](../wicket-title/README.md), and the castle's server is one of `tools/headless-test.js`.

**Films:** saving a picture stops the game for a third of a second, in which a wheel would have turned on unseen. While a film runs, the scene hands the game its time: 20 ms from one frame to the next, however long the frame took. So a flick of the wheel is the same on every computer.

## What It Plays

- **Saves:** one world is made, with a magenta wall, sheep and box right behind the place where its player stands, and copied seven times with other names and pictures. One name is far too long, one world has no picture.
- **Shut:** the door's night. Standing in it leads nowhere.
- **Orbs:** the one that is looked at turns green and grows. A left click opens nothing, a right click opens the wheel (a film).
- **Their rim:** one orb from close by, compared with the same view without it. What it changes fades out over many points of the screen.
- **Turned to the player:** a wheel opened from the left faces them, one opened from far to the right turns 48 degrees and no more, and it stays so while they walk.
- **Close up:** the name comes down to the world in the centre (a film of the way there). Behind an orb, a wheel and what is between them the game draws no frame round the wall's block, with a control beside them.
- **The wheel in the hand:** held it turns with the view, and what was taken hold of stays under the crosshair, with a control without the button. It goes on when the look has left the wheel, and slips out of the hand far beside it. Let go at rest, and flicked up and down (films): it settles dead in the centre, and each world that came there was heard once.
- **The arm:** a click on the wheel is a punch that is seen on the screen. And of every press on the menus in the whole part, short or long, the scene counts the swings: one each.
- **Arrows and other worlds:** both buttons on both arrows, a button held down, a left click on worlds one and two places away.
- **The world played last:** one save says that it was played later than all others. The button brings it to the centre with either mouse button, opens nothing, and is gone while that world is there. The wheel of servers has none.
- **The gold:** the outline is measured at 48 places all the way round. Plain, it is even, and light enough that nothing can lie over it. While a world loads (a film) the gleam goes round as fast as it should, the lower part is filled, and turned away the outline goes along. Once it is there, all of it is bright and swells and sinks. The scene itself says here how far the world is, so that each state lasts while it is measured.
- **Loading:** a left click on the world in the centre, then a picture of the door every 0.6 seconds until it is open.
- **The mist's light:** a faint glow at night and in a closed cave by day, and bright again with a lamp beside the door. The three hold each other's control.
- **In a tunnel** (at the beginning of the two parts with a free door): the one who waits stands in a tunnel one block wide and two high, and round its rock glows a shell. None of that may be seen beside the tunnel, from five blocks away and from right before the door, and nothing may stand before the tunnel itself. Planted fault: the rock is left hollow.
- **Open:** the door from seven places. All that is magenta over there lies between the eye and the door, so none of it may be seen in the doorway. Beside the doorway nothing is counted: the castle has a purple carpet.
- **Another world** chosen while one is open.
- **Minus and plus:** the question with the name, no, yes, and the world that is in use. The menu for a new world, and the game's screen for a new server.
- **Closing:** a punch among the words closes nothing, one beside the menu does (a film), and so does the other orb.
- **Servers:** one that answers (the castle itself), one that doesn't, and how few of them look on the wheel.
- **Words:** a world that was lost, and no way at all. Both are put there by hand. With no way, plus opens the game's own page for a new world.
- **Times:** from one picture to the next with a wheel open, with nothing, with a world in view and with one behind the back.
- **Through:** on foot into the world that was seen (a film), then onto a pillar and onto a ledge with the keys held all the way, onto a pillar once more while the world opens a screen as a greeting, and on foot to a server, first with a menu open.

**On the screen:** what the menus and the door say of themselves doesn't show that they are seen. So the gold, the night, the mist of a server's door, a thumbnail and the green of an orb must have their known colours in the picture, and the open door must show what a direct look into that world from the same place shows, square by square. Each of these has its planted fault in every run: with nothing drawn it must not hold. The rim, the turn, the gold and the new button have faults of their own: an orb that doesn't fade, a wheel that doesn't turn, no gold, gold that stands still, and a click that does nothing. So have the grip and the arm: a view that is locked, a wheel that slides in the hand, and an arm that hangs still. And so has the drawing: everything of one kind at once, and together with what the castle still holds back.

**The part with shaders** plays the light, the mist, an orb's rim, the wheel from close up, the arm, the gold, the seven views, an orb beside the open door, the costs and the step once more, all with the same facts. Then the shader pack is switched off and on again while a world stands in the door, and both pictures must be near a direct look. While it is off, a block that stands in the castle must be seen where it stands: Iris still holds it back when the menus are drawn. At the end the player turns round: what is magenta must count as magenta in the pack's colours too. Two short films of a still view show whether the picture flickers. A world is open in all of its times but the last. Each start of `run.js` empties the folders of the parts that it plays. With a shader pack the door is drawn at another moment, so no other part says anything about it.

**The part `new`** makes worlds with the mouse and the keys alone: a name and a seed are typed, each part is clicked, and the save must hold what was picked. The castle must go on while the data is read, no page of the game may be seen, and the new world must stand in the wheel's centre. Then the ways out: back and in again (a film), the three dots, a punch beside it, another world instead, also while the data is still read. The game's own list of worlds, opened in that time, must wait as well.

**The part `land`** has World Preview and the mods that its mending names, and the pack's shaders. Twelve places on the map are looked at and their names noted. Then the world is made and asked for its biomes at those places: once with any seed, once with a typed one. The map is dragged by hand, must be seen in the picture (with its planted fault), and may leave no server of World Preview's behind. The test mod itself vouches for the map here, since this small game lacks some of the mods that Faetouched Fixes asks for. **Whether the map is right in the whole pack** is the matter of two other trials: `wicket-title` with its part `menu`, and the one of Faetouched Fixes on a server.

**The parts `stars` and `stars-shaded`** play [the door of stars](../../suite/wicket/docs/door-of-stars.md), without the pack's shaders and with them. The scene itself says how far a world is. The shut door must be blue and its stars must move. The gold must stand as high on the frame's left side as the world has come, run back down for another world and not vanish, and fill the whole opening before the middle tears. Planted faults: stars that stand still, and nothing laid on the stones. Then a real world is loaded, and no gold may be left over it. The pictures `53-*` and `58-*` show the door from the side, from close up and from afar.

**The part `others-shaded`** (`others` without the pack's shaders) shows what players see of each other's doors, and here the scene says nothing by hand: every door goes the whole way, over a server and back. `Guest` is the other player, a real one on a connection that goes nowhere. First they join the player's own world, marked as open to others, and come by their door (films of both ends). Then the player walks to the castle's server as to any other, where a guest notes what they are told, and sees the guest's door over a real line.

**`--part others-alone-shaded`** is the first half alone, in a world opened from the title. It starts no server, so [another PC](../../knowledge/guides/testing/scenes-on-another-pc.md) can play it: the row `small-wicket-others`.

**`node run.js rows`** needs no client: three guests on a bare server, one of them without Wicket, and each step of a door in turn. The script's answer is "every row holds".

**The part `left`** plays what the door does with a world that the player has come out of, and with one who waits and is carried along. The scene says both by hand. The land is seen in the open door, nobody steps through, it fades to the night without any gold, and its keeper is told once. One who is carried takes the door along evenly from picture to picture, and one who falls goes on falling as fast after the step.

**A game that hangs** ends itself after 180 seconds without a tick, and writes down where it stood. Otherwise it would hold the computer until its time is up.

The part `menus` looks at what lies behind an open screen: the castle's menu and the settings of three mods, each with Wicket's cover (`client.Cover`) and without it. **JourneyMap's round map must show in the pictures without it, and in none with it.** It gets the player's settings of the map, but asks nobody on the internet.
