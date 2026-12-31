# Wicket's doorway

Tries [the doorway and the pictures beside it](../../suite/wicket/docs/doorway.md) in a hidden, muted test client with few mods: Wicket, Immersive Portals, Sodium and what those need.

| File | What it does |
|---|---|
| `mod/` | The test mod. `Scene` plays the trial and takes the pictures. `StandIn` is the other half of the door for as long as Wicket has none: a world really opens beside the castle, but nobody can step through. `Lent` hands Wicket a server that is already allowed to run. |
| `run.js` | Compiles the mod, then plays two parts one after the other, each with its own client and castle: the door, and the menus with JourneyMap beside them. `--part door` or `--part menus` plays one. |

## Steps

1. `node tools/suite.js gradle :wicket:build`
2. `node tools/line.js add --what "Wicket: the castle's doorway" -- node tools/headless-test.js whole --what "Wicket: the castle's doorway" --minutes 28 -- node prototypes/wicket-doorway/run.js`

Results and pictures go to `~/faetouched-wicket-doorway/run`, or into the folder given with `--work`. **Look at the pictures too:** the judge only knows the facts below.

**Nobody says yes to Minecraft's terms here.** The page is left with Escape, as in [the trial of the title](../wicket-title/README.md), and the castle's server is one of `tools/headless-test.js`.

## What It Plays

- **Saves:** one world is made, with a magenta wall right behind the place where its player stands, and copied seven times with other names and pictures. One name is far too long, one world has no picture.
- **Shut:** the dark door. Standing in it leads nowhere.
- **Words:** beside a picture, a long name, the empty frame, and from near by.
- **Loading:** a click on the first picture with the button held down for a second, then a picture of the door every 0.6 seconds until it is open.
- **Open:** the door from seven places. The magenta wall lies between the eye and the door over there, so none of it may be seen. Standing in the door asks for the crossing.
- **Closing:** a click on the chosen picture gives it up.
- **Pages:** the arrow, the wheel, a world given up while its server starts, and the empty frame.
- **Servers:** a new one through the game's own screen, one that answers (the castle itself), one that doesn't, one that fails and one with nothing to show.
- **Times:** from one picture to the next with nothing beside the castle, with a world in view and with one behind the back.
- **No way:** the words when there is no door in this run.

The second part looks at what lies behind an open screen: the castle's menu and the settings of three mods, each with Wicket's cover (`client.Cover`) and without it. **JourneyMap's round map must show in the pictures without it, and in none with it.** It gets the player's settings of the map, but asks nobody on the internet.
