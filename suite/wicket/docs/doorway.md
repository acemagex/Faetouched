---
title: "Wicket: the Doorway and the Orbs Beside It"
summary: "What the player sees of the castle's door: two orbs that open into wheels of worlds and servers, the light while one loads, the world behind the door, and the step."
kind: spec
status: active
updated: 2026-12-31
covers:
  - suite/wicket/src/main/java/dev/acemagex/wicket/doorway/**
  - suite/wicket/src/main/java/dev/acemagex/wicket/client/doorway/**
  - suite/wicket/src/main/resources/wicket.doorway.mixins.json
  - suite/wicket/src/main/resources/assets/wicket/shaders/core/**
depends_on:
  - suite/wicket/docs/door.md
  - knowledge/gameplay/lobby-wheel.md
---

# The Doorway and the Orbs Beside It

One great door in the castle's wall, and an orb in the air on each side of it: Singleplayer and Multiplayer. An orb opens into a wheel of the player's worlds or servers, and what is chosen there opens behind the door ([the author's design](../../../knowledge/gameplay/lobby-wheel.md), 2026-12-30). This half of the door shows and asks; [the other half](door.md) opens worlds. All that the two know of each other is `client.door.Beyond`. In the world one came into, the same door [stands free for a while](free-door.md).

## What the Player Does

| They | What happens |
|---|---|
| Look at an orb | It turns green and grows a little |
| Right click an orb | It shrinks away, its wheel grows out of the same place, turned to face them, and the other wheel closes |
| Hold right click on the wheel and look up or down | What they took hold of stays under the crosshair, so the wheel turns. Let go in motion, it flies on, is braked and settles on the nearest world |
| Click an arrow, left or right | The wheel turns by one |
| Left click a world beside the centre | The wheel turns to it |
| Left click the world in the centre | It is chosen, and the light in the door begins to rise. The wheel stays. Another one that is chosen takes its place |
| Click the clock on the right, left or right | The wheel of worlds turns to the one played last, the shorter way round. Nothing is loaded |
| Click plus | On the wheel of worlds the [menu for a new world](new-world.md) grows in the wheel's place. For a server it is the game's own screen |
| Click minus | The game's own question about deleting the one in the centre. The world that is open behind the door says no |
| Punch beside the menu, the other orb included | All of it shrinks into its middle, and the orb is back |
| Walk into the open door | They step through |
| Walk into the closed door | Nothing: a shallow, dark niche |

- **Order:** the worlds as in the game's list, the last played first. The servers as the player has sorted them. The wheel opens with the chosen one in the centre, or else with the first.
- **Round and round:** after the last the first comes again. The wheel has seven places at least; with fewer worlds the rest are empty, and none is seen twice.
- **It turns once,** as it begins to grow, and stays so while they walk about. It turns 48 degrees at most from the wall's own way (`Feel.FACES`), so that its words stay out of the stones.
- **The clock** is there only while the world played last isn't in the centre, and never on the wheel of servers: the game doesn't note when one was played. A damaged world doesn't count, since the game knows only when its file was written.
- **Over the wheel** stands the name of the one in the centre, and what the game's own list says of it. A world: folder, when it was played last, its mode and version. A server: its greeting, how many play there and some of their names.
- **From close up** those words would be out of view, so they come down to just over the picture in the centre, on a dark plate, and are as large on the screen from any place. How close that is follows from the player's own field of view.
- **No frame round a block** is drawn behind an orb or a wheel, since no click goes there. The game itself draws none in adventure mode, in which the castle keeps its guests.
- **What can't be opened** (a world of a newer version, a server while online play is not allowed) is dimmed and says why.
- **A click sounds** for each world that comes into the centre, at most once in a picture.
- **A button held down** counts once, and each press swings the arm once, as on a block. The game does that itself: the click is taken from it, but not the swing.
- **If there is no door in this run,** the orbs still work. The line over the door says why, and a click opens the world as ever.
- **The game's own reader** says what is looked at, and which world came to stand in the centre.
- **The game's warning** about online play comes before the first server, until the player switches it off there.

**Over the door** stands which click comes next while nothing is chosen. After that it is the name of what was chosen, and under it what is being done, that one may step through, or why it failed. All of it is in view from where one arrives (`Feel.OVER_DOOR`, and a test for it).

**Every light letter has a dark edge,** as on a glowing sign, so it can be read before a lantern or a bright world too.

**An orb fades** before an eye that comes close, and from inside it nothing of it is seen: it hangs where people walk.

## How the Wheel Is Made

| Class | What it does |
|---|---|
| `doorway.Feel` | **Every number** of how the orbs and wheels move, look and where they are. Tune here |
| `doorway.Wheel` | How a wheel moves: held, free, on its way to a world. Knows nothing of the game |
| `doorway.Grip` | A hand on the wheel: how far it turns with the look |
| `doorway.Bloom` | How an orb becomes a wheel and back, and how a thing turns green |
| `doorway.Stand` | Where everything is, which way it is turned, and what the crosshair meets |
| `doorway.Gilt` | How bright the gold about the chosen world is, all the way round |
| `doorway.Bubble` | How an orb fades out towards its end |
| `client.doorway.Menu` | One orb with its wheel, drawn |
| `client.doorway.Orbs` | Both, the player's hands, and the words over the door |

- **By time, not by picture:** the wheel's way is worked out exactly for the time that went by, so it moves the same at 20 and at 240 pictures a second. The tests compare five rates.
- **The hand:** how fast the wheel flies on is the hand's speed over the last twentieth of a second. A hand that rests before it lets go throws nothing.
- **Held,** the wheel goes where the look meets the circle on which the grabbed point lies. The mouse itself is never read: the game turns the view before each picture, and the wheel follows in the same one, also when the player walks.
- **Towards its end** the rim turns away from the eye, and the least look would send it round. So beyond a slant of `STEEP` it goes on as fast as it goes there, also beside the wheel, until it slips out of the hand at `FOLLOWS`.
- **Free,** it loses its speed evenly by share (`DAMPING`). Below `SLOW` a spring without a swing brings the nearest world to the centre.

## The Gold

The world in the centre has an even gold outline, wide enough to be seen on the brown stones without any glow. The one the door leads to has a wider one with a soft glow about it, wherever on the wheel it stands. `Gilt` takes that one's state from the light in the door (`Opening`), so the two always agree:

| The light in the door | The outline |
|---|---|
| Rises | Filled as high, from the middle of its lower edge up both sides. A gleam runs round it once in 1.8 seconds, also while nothing is known of the progress |
| Thins, and the world is seen | Whole and bright. It swells and sinks a little, once in 3.6 seconds |
| Dies | Fades back to the plain one, or to none beside the centre |

**What fades has a shader of its own** (`shaders/core/soft.*`): the orbs, the outline and its glow. The game's shader for words, which draws the rest, throws away every point that is less than a tenth there, and a soft rim would end in a hard edge.

**The order is `Ink`'s own.** What is drawn later lies on top, so everything of one kind goes to the screen before another kind begins. The game does that by itself, but ImmediatelyFast gathers all of a kind first, and the dark plate behind a picture would then lie over its gold.

## What the Door Shows

`Opening` decides it, and plain tests cover it.

| State of the other half | The door |
|---|---|
| Nothing chosen | Dark |
| Loading | Warm light rises from the sill with the real progress, and never falls back. It follows gently, as on [the waking screen](screens.md), and creeps on a little when nothing is said |
| Ready | The light fills it, then thins until the world behind is clear. Only then does the step count |
| Ready, but nothing to show (a server) | Pale mist. The step leads to the game's own way of joining |
| Failed | The light dies |
| The player has just come out of it | Open from the first picture on, without any light. A step back into it counts while the other half allows it (`Beyond.mayStepBack`), and for whoever arrives in the niche only once they have come out of it. Then the land fades into the dark within a second, and the gold about it too. `Beyond.left` says which of the two it is, and `Beyond.faded` is called at the end. Until the fading begins the other half hears whether the player is within two blocks (`Beyond.nearTheDoor`), and may wait for them |

## The World Behind It

Before each picture of the castle, `Sight` draws the other world with the game's own renderer, from where the player's eye would be if the door were one place. That picture has the window's size, or the share of it that the other half names, and each point of the doorway shows its own spot of it (`shaders/core/doorway.*`). So the door needs no portal of another mod.

- **Nothing between the eye and the door over there is drawn:** the near plane is laid into the door. With a shader pack another way is needed (below).
- **Where the plane of the door runs through solid blocks over there, it shows their cut faces** (`Section`, `Rock`), as bright as the place where one comes out. The game draws nothing between two solid blocks, so from a tunnel that is narrower than the door one would look into the rock beside it, with every cave in it.
- **While a world loads it is drawn all the time,** since the game builds land only where it draws. Once it is ready, only while the door is in view.
- **The opening is drawn as a shallow box,** not as a flat plane, so an eye right in the plane still sees it.
- **The one who waits over there may move:** they fall, or a current or a minecart carries them along. The door goes with them, smoothly between two ticks, and who steps through goes on as fast as they did.
- **A world in which nothing is ticked** is drawn at one moment between its last two ticks (`View.at`), or what moved last would jerk back and forth. With the moment of the last picture in that world, the door shows the very same.
- **What tilts or twists the view over there doesn't count,** such as a hit, death or nausea: the land would no longer fit the door.
- **When the castle's land is built anew,** after a change of settings or of the shader pack, the land beyond is too. The game tells only the world that is its own at the moment.
- **Immersive Portals** hangs its own work round each picture of a world. `Portals` does the same round this one. It finds those parts by name at the start of the game; if one is missing, there is no door in that run, and the log says so.

**With a shader pack** (`ShaderPacks` asks Iris by name) three things are different:

- **The doorway, the orbs and the wheels are drawn once the pack has finished the castle's picture,** against the depth it leaves. Before that Iris throws away what a shader draws that it doesn't know. So the pack's light doesn't fall on them.
- **The land before the door over there is cut off by a plane in the pack's own shaders** (`Cut`). A pack works out from the depth where each point lies, and with a slanting near plane its clouds and mist come out wrong. Immersive Portals puts such a plane there for its own portals, and it is borrowed. It cuts land only, so creatures and chests that stand wholly before the door are left out one by one. Without Immersive Portals the near plane stays, and the sky in the doorway is wrong from the side.
- **The world in the doorway shimmers a little.** Packs smooth edges over several frames, and Iris keeps one memory of the last frame for both worlds, so neither finds its own in it.

## The Step

`Crossing` counts when the eye is in the niche and none of the game's screens is open. Where somebody was last may be the top of a pillar or a bridge over lava, so **the land decides how they arrive**. `Footing` goes in thought to every place that they could come to at first, along walls, through gaps that just fit them and over whatever they can jump over, and what is in doubt counts as harm: an edge, a fluid, fire, a ladder, a block it doesn't know.

| The land over there | How they arrive |
|---|---|
| Level and free from the last place to where they walk, and no harm within a block of it | Beside their last place, as far as they walked beside the middle of the door |
| Anything else, or they sat, flew or swam there | Exactly at their last place, without a push |
| No harm within three blocks where the held keys lead, nor aside of that | They walk on |
| Any there | They stand. A key that was held on the way in counts again once it was let go |

- **The keys tell the way,** not the last push: the niche's wall may have turned that aside. They are read before the two worlds change places. After it the world's hidden loading screen counts as open, and the game then calls no key held.
- **An edge** is a fall of more than a block, or as much less as the player is smaller.
- **The view** makes up what the player was not moved within a quarter of a second.
- **Nothing else goes on over there:** a held jump, the buttons of the mouse, and clicks since the last tick. Who rides keeps their seat until the key for sneaking was let go.

## Reading the Lists

- **They are read again** when one of the game's screens closes, since a world may have been made, renamed or deleted there, and when another world is open behind the door. Never twice at once: both would try the same lock file, and the game leaves a world out whose lock it can't try.
- **No server hears anything before its wheel is open.** Then all are asked, and again after 30 seconds at the earliest.
- **Pictures** are the save's `icon.png` and the server's icon, 64 by 64 as in the game.

## Placeholders

The castle's look is the author's. These are stand-ins: the stones round the door (blocks of [the castle's file](castle.md)), the orbs, arrows, plus, minus and the clock (plain shapes, drawn by `Ink`), the colours (constants in `Menu`, `Orbs` and `doorway.fsh`), and the click, which is the game's own button sound. No file of art or sound is used.

## Not Tried Yet

- Another shader pack than the one this modpack comes with, and a shader pack without Immersive Portals.
- Worlds on the local network: the game's list finds them, this wheel doesn't.

[The trial](../../../prototypes/wicket-doorway/README.md) plays it in a small test game.
