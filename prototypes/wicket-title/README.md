# Wicket in the title's place

Tries [Wicket](../../suite/wicket/docs/index.md) in a hidden, muted test client: the page with Minecraft's terms, the waking screen, the way into the castle, its menu, and the title when there is no castle. And it measures what the castle's own Java settings save.

| File | What it does |
|---|---|
| `mod/` | The test mod. `Scene` plays the trial and takes the pictures, `Lent` hands Wicket a server that is already allowed to run, `WicketLook` tells the runner about that server. |
| `author.js` | Tells the author's game, which stops a run, from the castle: both are `javaw.exe`. `node author.js` tries it. |
| `run.js` | Compiles the mod, starts the client and the server, measures their memory, judges. |

## Steps

1. `node tools/suite.js gradle :wicket:build`
2. `node tools/line.js add --what "Wicket: the castle's Java settings" -- node tools/headless-test.js whole --what "Wicket: the castle's Java settings" --minutes 20 -- node prototypes/wicket-title/run.js server`
3. The same with `--minutes 15` and `run.js`, or `--minutes 60` and `run.js pack` for a copy of the whole pack.

**The trial sets Wicket's switch itself, both ways.** The pack's own `wicket-client.toml` holds whatever its player chose. Any other test client that copies the pack's config and waits for the title must write `castle = false` there, or it waits in front of the terms or the castle.

Results and pictures go to `~/faetouched-wicket-title/`, or the folder given with `--work`. `--heap <MB>` gives the game another heap than the trial's own, `--castle-heap <MB>` the lent castle. `run.js pack door --world <folder>` takes a copy of that world in place of the one that was played last. Whichever of the two runs out of memory ends at once, and the trial says so in one line and fails. `--beside <folder>` lets one other test client run at the same time ([two clients at once](../two-clients/README.md)); not with `--press-accept`.

## The terms

Wicket starts its castle only after a player has accepted Minecraft's terms on its page.

**Without a switch nobody says yes here.** The trial looks at the page and leaves it with Escape. It never presses "accept", presses no other key there, and writes no `eula.txt`; its last check looks for one. `Lent` gives Wicket a server of `tools/headless-test.js` in place of its own, with the castle's room and Java settings.

**With `--press-accept` the test game presses "I accept the terms".** The author allowed that on 2026-12-30, for a hidden test game on their own PC and in its own test folder, and for nothing else. The button is pressed as a player would; no file is written by hand. `run.js` refuses the switch in the launcher's folder and in any instance. Don't use it unless the author has told you yourself that you may: a yes that somebody passes on is none. No player is answered for: the page stays, and nothing that ships holds an `eula.txt`.

## The door

`run.js door` tries [a world beside the castle](../../suite/wicket/docs/door.md) with Immersive Portals, Sodium and JourneyMap, `run.js pack door` in the whole pack. It makes a world (in the whole pack it takes a copy of the one that was played last, and holds its time of day at the morning), copies it, and opens the copies: three as always, one through the door, one that is given up, one that is changed for another, and two with too little memory. After each it writes down the running world's ids, tags, recipes and settings, the save on the disk and the chat (`Digest`). The whole pack gets a heap of 8 GB for it and wants 15 GB free: each of the 13 worlds of one start leaves 120 to 200 MB behind ([who keeps them](../../fixes/docs/closed-worlds.md)), and with 6 GB the last one ran out of memory.

In the whole pack it also leaves AStages' stopwatch running before the last two openings, as an error in EMI's list once did ([`astages_stopwatch`](../../fixes/docs/start-races.md)): with Faetouched Fixes older than `1.38.0` both fail. `--without <fix>` adds a second start with that one of the Fixes off, as far as the first way back, and prints for both the pictures at the step and what EMI held. `--fixes <jar>` tries Fixes that aren't installed yet, `--add <jar>` puts any other jar in place of the installed one of the same mod, and `--overlay <folder>` lays pack files over the copy. Both may repeat, and the castle gets them too: a last fact looks into its folder. The log says which jars left and which came. `run.js check pack door ...` does all that and starts no game.

`saves.js` lays them beside one another. What three ordinary openings of the pack differ in isn't held against the door; in the small client they may not differ. `node saves.js --self-test` plants each kind of fault and must find it.

| What may differ | Why, and what is still compared |
|---|---|
| A recipe whose sum differs among the ordinary openings too | Its text isn't steady. That it is there, and its kind |
| How far the loot dice are (`random_sequences.dat`) | They go on with every fruit that falls. Only those of blocks, creatures and trees. That none is lost, and the rest of the file |
| The next run of a function that sets itself anew every second (`ScheduledEvents`) | It goes with the world's own clock, and who waits lives on. That it stands within a second ahead of that clock. One set for later must stand where it stood |
| The half tick of the day (`neoDayTimeFraction`) | The pack's day goes at half speed, so every odd tick leaves one over. That the day went on as long as the world did, or not at all where the trial has stopped it |
| The warden's clock | It goes with the time played, and is compared less that time |
| "Games Quit" of the world that ran short of memory | It may have been left once more, and the one that was chosen, given up and chosen again twice more. No other world, and not another player's |
| Up to a block flown by who went through | They walk on beside their last place, and the first bit counts before their feet are down |

**The log** may hold no complaint about the two worlds but one that is known ([the door's page](../../suite/wicket/docs/door.md)), and EMI must hold as many recipes and things in every world as in the game's first ([`copycats_idle_refresh`](../../fixes/docs/start-races.md)). Immersive Portals' "Memory seems not enough" in the chat comes from the trial's small heap and is let pass. So is its "The current shaderpack is incompatible", once, in "again": it says so whenever the shaders go on, and there the trial switches them.

**Two servers, one game** (`Halves`). Mods clean up when a server stops or a connection ends, and most take it for the only one. So whenever one half has ended, the other is asked whether it still works:

| Asked | When | What it would show |
|---|---|---|
| The castle's server answers a question | A world was given up, changed for another, or left | A connection that a cleanup has cut or muted, either way |
| Mods still listen to the castle as they did before the first world | The same | A cleanup of Fabric's listeners that took the other half's too |
| The world's server answers, and mods listen to it as after an ordinary opening | In every world, once the castle has ended | The same, the other way round |
| The world's server can still build a village | The same | Templates thrown away for good |
| No kind of error in the log that ordinary openings lack | At the end | A script, a sound or a picture that broke. The kinds that do no harm are named in `saves.js` |

**The chat's commands** are asked for in every world, after its door or an ordinary opening: the world's `gamemode` and a command of the game's own must be known, all names must be those of the first ordinary opening, `/me` must count as one that is signed, and `/gamemode` must change the mode and change it back. In "door" the list is once taken away as NeoForge does at a login, and the question must notice.

**A new world's preview** (World Preview, in the small client too): with a world waiting in the door, the page to make a new one is opened and its preview drawn. The waiting world must be closed and saved before the page is there, the castle must stay, and its server's settings must still be there once the preview has ended.

**Who waits behind the door:** `run.js door wait` plays the blows against a player whose world stands beside the castle, in copies of one world: too early, while nobody looks, with a page open, a killing one in a hardcore world, a fall, and two in the very moment in which the player chooses another world or gives it up. Nobody may die, and the first blow that counts must bring them into the world. Then it leaves a world through its door, takes a picture every fifth of a second and measures how long it takes.

**A world's data, read beside the game:** `run.js door read`, and `run.js pack door read`, where it counts. Four copies of one world are read by turns on [Wicket's own thread](../../suite/wicket/docs/door.md#how-a-world-opens) and in the game's own way. What each world then holds is laid beside three ordinary openings, entry by entry: recipes with their order, tags, advancements, loot tables and every registry, each with its content. A mod that loses a recipe and an advancement is planted, and must be found. Then a reading is given up, changed for another world, met with Escape, broken by a mod that fails, and ended with the window; each time the save must be as it was, to the byte. In the whole pack these cuts are a start of their own (`run.js pack door read cut` plays it alone): Streams Reflowing keeps every closed world, and the 13 worlds of one start filled a heap of 6 GB. It also counts what stays in memory: a second reading that is given up must add nothing. The other start counts too: a world read on Wicket's thread may leave no more than one read in the game's own way.

**The hall while a door loads:** `run.js door hall`, and `run.js pack door hall`, where it counts. Four copies of one world are gone through, by turns with the item groups built ahead ([why](../../suite/wicket/docs/sessions.md)) and without (`HallPart`). It prints the usual and the longest picture of the hall in the same five seconds of each, how many of them only the building made slow, those at the step, and how long each group takes. Before the step every group is written down, and afterwards none may have been built again; then each is built anew in the world and must hold the same things in the same order. The control builds them in the castle's session, where they must differ. Before all that, the list of servers is looked at, which the castle must leave alone. After `run.js door`, and after `door`, `door hall` and `door back` in the whole pack, `maps.js` looks at the map pictures that JourneyMap has written: no square of a world's map may be one of the castle. A fifth world is given up in the middle of the building, and in the small game nothing of it may stay in memory.

**The same page beside C2ME:** `run.js [pack] door page --fixes <jar>` plays it alone (`PagePart`), with no castle and in a few minutes. The game starts two or three times:

- **Without [`world_preview_put_away`](../../fixes/docs/worldgen-and-c2me.md)** (not in the whole pack): World Preview's error must come when the page is left. In the whole pack a run without that fix stays on this page, and everything behind it fails.
- **Without [`world_preview_no_standstill`](../../fixes/docs/world-preview.md):** the trial holds the making of the map's server for three seconds and counts the pictures meanwhile. There may be one at most.
- **With both:** there must be more than 20. Then "Create New World" is pressed, another seed typed and the page left while that server is being made, and at last a drawn map is put away with Escape, twice. No map's server may read the game's data on its own: what was read for its map must still be there when it comes for it.

The last two starts must agree, at twelve places: on the maps of two seeds, and on a world made from the page, by its biome, its climate and the height of its ground. That holds for the world made once its map is drawn and for the one made in the middle of the making. The map must also be right about the world. The pictures are counted and no time is judged, so the trial needs no quiet computer. `run.js [pack] door page left` plays only who leaves in the middle of the making, and one world from a finished map as the control.

**Cooked tags:** Once a map was drawn, Load My F***ing Tags says in every later world, ordinary ones too, that "some tags are a bit cooked": the small server behind the map knows no commands, so functions fail there, and that mod remembers it until the game ends.

**EMI fills its list for 6 to 17 s after a world opens.** A world that is left sooner leaves two errors of EMI's in the log ("Comparison threw an exception", "Critical error occured during reload"); `saves.js` knows them by their cause.

**The menu for a new world:** `run.js pack door menu --fixes <jar>` plays [it](../../suite/wicket/docs/new-world.md) among all the pack's mods (`MenuPart`): World Preview's map, kind of game and difficulty switched, the game's own page behind the three dots and back, a second seed typed in, and a world made. "Make it" is pressed while the data is read for a map, and must wait. Twelve places of its map must be those of the world. Then the player goes through the door into it and back, and into it once more. No world may be told of cooked tags after a map.

**What the land is called:** the first world of the session is the one made after the maps, as it may well be for a player. At the end the same trial makes one of the same seed without a map. In each world the game's lists of biomes and the like must have the order of the server's, and the biome under the player the same name and colours. The minimap is a closed mod, so what it says stands in the pictures alone, beside the game's own words (F3).

**Wicket's own castle, in a few minutes:** `run.js pack door start --press-accept`, for what a lent server can't show. The yes, Wicket's own process, the hall, one world through the door and back, with the heap and `free_mb` as the player has them. A second start kills the game while the castle sleeps behind that world: nothing of it may be left. With `--castle <zip>` [a castle with a name](../../suite/wicket/docs/castle-file.md#which-one-counts) stands in both starts, by the word of its own server, and the first one ends by its boat. `--own-castle` lays the player's own beside it, which must stay the same file. Both starts took 5.5 minutes with the crescent (2027-01-02): it stood 45 s after its process was begun, the player was in it 65 s after the second start of the game, and could walk in it again 5.0 s after leaving the world.

**The lent castle gets Java's settings as Wicket gives them** (`CASTLE_JAVA`, after `start/Launch.java`): change both together. With half the heap its server ran at a quarter of its speed in the whole pack, and the way back took 42 s, which said nothing about Wicket.

The doorway's picture must be at least a third as bright as the world is after the step. In the opening `again` two more things are looked at (`Pictures`):

- **The player's list of servers** (`ServersPart`, only in the small game, in two starts): servers are added, renamed and deleted on the game's page and at the wheel, and looked for after the way into the castle and after another start. Then the file is missing, cut in half and empty, and each time the wheel must keep what it knew and refuse a change.
- **The world `door` is chosen on the wheel** (only where Wicket has its orbs), with the player's own mouse buttons, among all the pack's mods; the others by a call. What fails there is a failed fact, and the trial goes on. The wheel itself is measured finely in [its own trial](../wicket-doorway/README.md).
- **Heddle still finds an entity by its ID after the crossing** (only where Heddle is, so in the whole pack). It keeps a list of its own, which empties at a farewell and at a login. An entity that only the client knows is asked for before and after, and as a control one that comes later.
- **A creature behind the door is seen in it.** Mods that leave out what the eye can't see ask from the castle. The creature is the client's alone, so no save hears of it.
- **The shader pack is switched off and on** (only where Iris is, so in the whole pack). The door must then show that world as if its land were built for the other way of drawing, and at the end what it showed before. Iris writes the switch into its config, in the copy.

**The way back is timed until the player can walk,** and until the castle is there, which is earlier: the unseen look and the flight come between. The trial looks at the save only after that.

**What the player sees on the way back** is looked at picture by picture (`WaitPart.seen`, in `run.js door wait` too): the last picture of the world stands still until the hall is there, its land lies behind the door, stands there, fades after 3 s and is gone after 4. `wait-3` to `wait-7` in `shots/` show it.

And after each world that was closed the trial writes down how many worlds the game still holds (`kept-*.txt`).

**A thread of another mod** is played by `Glance`: it reads `Minecraft.level` and `.player` without a pause while the castle is closed behind the player, and while a world is closed that was given up. It must find the player's own each time ([why](../../suite/wicket/docs/sessions.md#what-another-mods-thread-finds)). **Control:** while a world waits it finds both. `run.js door once` ends after the first way back. `run.js pack door once straight` goes there with no world opened as always before it: each of those leaves 120 to 200 MB in the game, so only this one shows what an evening with the door takes. It holds nothing against an ordinary opening. Wicket 0.8.1 fails it. In the whole pack EMI is such a thread, and its log may not say "no ID available".

## The way in

`run.js passage` tries [the two ways at the door](../../suite/wicket/docs/castle.md#the-two-ways-at-the-door) with a real world behind it: drawn back out from three places, and pulled in from the gate, from the side with the menu open, and out of the boat. Each leaves a strip of pictures in `shots/`, and one pull and one way back are measured picture by picture (`PassagePart`). The way back must begin with the world as a flying player saw it last. **Control:** with the hall's field of view it doesn't. And the eye stands still just before and just behind the place where the doorway begins to cut the land: nothing may change there. In the small client with a shader pack something does, since only Immersive Portals lets the doorway cut without moving the near plane, so there it is noted and not judged. `run.js passage plain` leaves the shaders out. `run.js pack passage` does the same in the whole pack (`--minutes 35`). How long the step into the world takes after the pull is noted and not judged: in the whole pack it is 0.8 s.

**The world's first picture must be like its second.** Comparing it with the largest step on the way let a broken one pass, since the pull itself makes larger ones. **Control:** with the doorway of Wicket 0.7.1, which left the game drawing into the window, the two are 12.7 of 255 apart without shaders, else 1.4. Both were measured with a flying player, whose view widens between the two; the trial has them stand now, which gives 0.0.

`run.js works` tries [the world in which the castle is built on](../../suite/wicket/docs/castle-file.md#changing-it-in-the-game) (`WorksPart`; `--minutes 12`, and `run.js pack works` with 35). It goes there with `/wicket castle edit` from a world behind the castle's door, from one without a castle, and from the hall while that world itself waits behind the door. There it harms the door by hand, with blocks, paintings, commands, water, a piston and an explosion, and by writing into the land past every event. **Control:** each of these must change something right beside the door. It saves with the place of arrival walled in and again with it free, and a second start of the game looks for the changed block in the castle.

`run.js pack named --castle <zip>` plays [another castle than Wicket's, under a name](../../suite/wicket/docs/castle-file.md#which-one-counts) (`NamedPart`; `--minutes 30`), with the picture that it brings: that picture at two moments of loading and in its full light, both ways in, a picture of every view in the `.tour.json` that lies beside the zip and how long a picture takes there, its boat, the fall into its clouds, the way back from a world, and the castle built on and saved into its own file. [The crescent's `build.js`](../wicket-island-castle/README.md#the-file-for-the-game) writes both files. It also takes the time of a picture with the castle's own sky over the shader pack's and without, turn about, and six pictures in a row from one place, to see whether that sky stands still. With `views` after `named` it takes only the way in, those pictures, some of them once more with the shader pack off (`plain` in the same file), and the door from both sides with a new world behind it: enough for a look at what was built, in one hidden game (`--minutes 30`).

`run.js flight` tries [the flight from the waking picture into the hall](../../suite/wicket/docs/castle.md#the-way-in) with few mods, once plain and once with Sodium, Iris and the pack's shader pack; `run.js pack flight` in the whole pack (`--minutes 25`). The castle's server is a lent one. `run.js` gives it Wicket's own Java settings and switches (`CASTLE_JAVA`, `SWITCHED_OFF`), or its times say nothing about Wicket's: with less memory, or with the pack's own land made round it, the castle's land comes late. `FlightPart` flies the way several times, since a picture that is saved halts the game:

| Flight | What is looked at |
|---|---|
| Untouched | Its parts in their order (without the wait for the land, if none of it is missing at the first step), all of the land there before the picture goes, the longest picture. No piece of it may still fade in once the painting is gone, by Sodium's lists; **control:** while the land comes, the same count must find some. `shared/land-*.csv` holds picture by picture how it came. One picture as the painting is gone (`first-at-0.0`), whose halt isn't counted: only here the land comes for the first time. Then the player's own eyes, the floor, a step forwards by key, and on foot out of the open gate to the boat, which is boarded, left again and comes back by itself, and far out onto the lake, where the mist leads back into the hall. The run with shaders, and the one in the pack, end by the boat. **Planted:** a camera that stays outside must be seen |
| Every picture sampled | None is black, and none is a cut, up to half a second after the player has control: a step from one picture to the next that stands out from the eight around it. **Control:** a cut from the painting to the hall and a single black picture, put among the steps, are found |
| For its pictures | Eight of the long way, two of the hall, three of the short way. Look at them |
| A key in the middle | In the hall within a second |
| The short way | All of it, and its longest picture |
| Back from a world | A new world is opened beside the castle and gone into through the door. The castle rests, wakes, and is in view again within 5 seconds; the land that this way shows is there before the picture goes, and the rest follows. The report's lines `memory` say what the castle and the world took |

In the plain start the castle is then built on: `/wicket castle edit`, said in the castle itself, a gold block, `/wicket castle save`, and a second castle out of the saved file, with that block in it.

## The starts and their parts

**Without `--press-accept` the game starts once**, with a lent server, and plays the first list.

**First launch**

- **The terms:** the page comes where the title would be and before any start, fits into the smallest window too, and Escape leads to the ordinary title, which says why.
- **Waking:** nothing to press. Escape leads to the ordinary title, which stays until its castle button is pressed.
- **In by themselves:** no title is drawn on the way. No hearts, notice, line of chat or bag: each is sent or opened once and must not show. Without the window's focus the plain menu opens.
- **The plain menu:** each of its screens, and back.
- **A world:** opening one ends the castle, and leaving it leads in again. Escape opens the usual menu there, and the same four things must show (not asked in the whole pack, where a mod may take one). The waking screen after it, Escape on it and the title's button are tried too.
- **A killed castle:** its process is ended by force while the player is in it. The title comes, with a reason, and "try again" starts another.
- **Too little memory:** more is asked for than any computer has. The title comes, with a reason.
- **Switched off while it starts:** the ordinary title, and no process is left.

**Switched off** (only with `--press-accept`): nothing on the title, no process. It gives the time that the game's start takes alone.

**As the launcher starts it** (only with `pack --press-accept`): the heap and the Java arguments of the instance, and `free_mb` as shipped, so it shows whether the castle really starts early there. The player stands in it for a minute, then opens the world from the list.

**Every later launch** (only with `--press-accept`): the castle begins while the game loads. No title is drawn from the first picture to the castle, though the first one is opened and set up. Then a world that is there already: from the castle's menu through the game's list, a few seconds in it, out by the pause menu, and in again. At the end the game itself is killed while its castle stands, and nothing of the castle may be left.

`run.js` prints when the first screen came, how far ahead the castle was, when the player was in, both processes' memory, how much of the processor the castle takes while the player only stands there, the least memory that was free, and the hitches the castle's server owned up to at each of its starts (2 s or more).
