---
title: "Wicket Documentation"
summary: "How Wicket (0.15.0) starts the game in a castle instead of the title: the server's process, its folder and mods, the terms, its bare screen, and what is not tried."
kind: router
status: active
updated: 2027-01-01
covers:
  - suite/wicket/gradle.properties
  - suite/wicket/build.gradle
  - suite/wicket/src/**
---

# Wicket (`0.15.0`)

The game starts in a castle instead of the title menu: a small server in a process of its own, which the game starts, joins and ends. **It is off as shipped.** The castle stands on an island in a lake, [a file that is changed in the game](castle-file.md).

## From the Game's Start to the Castle

| Moment | What happens |
|---|---|
| The game starts, switch off | Nothing: the ordinary title |
| It starts for the first time with the switch on | The page with Minecraft's terms, below, where the title would be. After a yes the waking screen follows |
| It starts after a yes | The castle's server starts while the game is still loading, and the waking screen takes the title's place |
| The server lets players in | The player goes in by themselves. The waking picture lies over the game's own screens of connecting and loading, and then [becomes the castle](castle.md#the-way-in): the gate opens, and the eye flies in |
| Escape on the waking screen | The ordinary title, with a button "To the castle". It stays until that button is pressed or a world was opened; the castle goes on |
| Escape in the castle, or the window loses the focus | A plain menu: worlds, multiplayer, options, mods and quit, each the game's own screen |
| A world is chosen | It opens [beside the castle](door.md) and shows in [the door](doorway.md). As the player steps through, the castle [goes to sleep](#while-the-player-is-away) |
| A server is joined, or there is no door in this run | The castle goes to sleep, and the game's own way in follows |
| It is left | The castle wakes and the player goes in. If it had ended meanwhile, the waking screen, and it starts again |
| The castle puts the player out while it stands | They knock once more by themselves. Put out again, the ordinary title, with a line that says why |
| The game ends or crashes | The castle's process ends by itself: it watches the game's (`boot.Watch`) |

**Without a castle there is the ordinary title,** with a line that says why and a button that tries again: too little memory, no answer to the terms, a castle that couldn't start, took too long, or died. The button takes the first free place beside the title's rows, so it covers no other mod's.

**One door:** whatever leads to the title opens a `TitleScreen`. Wicket puts its own screen in its place before that one is set up, so the title is never drawn, not for one picture. **The first one of a run is let through and set up,** and gone before the next picture: Cupboard, Fzzy Config, Twilight Forest and Iris do a part of their own start with it, and KubeJS puts its page of errors there, which stays until the player closes it.

### While the Player Is Away

**The castle's process is kept, asleep** (`room.Rest`). Two seconds after its player has gone, its server stands still within a tick, so no mod in it does anything. It collects its heap, lets it shrink, and hands its memory back to Windows, which fetches a part again when it is touched. It wakes by itself when somebody knocks, and doesn't make up for the ticks it slept through. Before the first visit it waits five minutes, since the game may still be loading.

| `keep` | What happens |
|---|---|
| `AUTOMATIC` | It sleeps as long as 1.5 GB stay free beside the game (`Memory.roomForRest`), asked at the way in and every ten seconds after. Else it ends |
| `ALWAYS` | It sleeps, however little is free |
| `NEVER` | It ends at the way into a world |

- **What it costs all the same:** what Windows has promised it stays promised, even when nothing of it lies in memory.
- **One that dies in its sleep is no failure:** the next way in starts a new one. So does one that no longer lets the player in.
- It still ends with the game, asleep or not. It goes on with the settings and scripts it started with.

### The Early Start

The castle starts when NeoForge makes the mods, in Wicket's own constructor (`WicketClient`). Nothing earlier is safe: only then are the list of mods, the switch and the yes to the terms all known. Two things are not known yet:

- **The numbers.** They are complete once every mod has registered what it has. The castle's server starts without them, and waits for the file when it needs it (`room.Numbers`). At the first screen they are compared once more; if a mod changed them after that, the castle starts again.
- **Which mods registered something,** and so must come along. Wicket goes by the last start (`registered.txt`). If that was wrong, the castle's process starts once more.

The game still has most of its own memory to take then. So the early start needs `free_mb` on top of what the game will take until the player stands in the castle: about 3.5 GB, and of its heap 4000 MB at most, since it fills a larger one only in a world. With less, the castle waits until the game is loaded and only needs `free_mb`. The log names both figures.

**The waking screen shows how far it really is** (`start.Progress`): the server writes down each step it reaches (server, mods, names, room), and between two of them the times of the last start fill in (`took.txt`).

## What the Castle Leaves Out

The castle has no inventory and nothing on the screen but what a hand needs (`client.Bare`; the author's wish, 2026-12-23). It holds from the way in until the player is somewhere else, and no setting of theirs is touched, so a world looks as always.

- **Not drawn:** hearts, hunger, hotbar, boss bars, chat, the player list, and whatever other mods draw, minimaps included. The game's whole drawing of the screen is refused, and a few named layers are drawn again: the crosshair, the castle's own line above the hotbar's place, subtitles, the debug screen, the camera's overlays and Helve's words beside a thing.
- **Not shown or read aloud:** notices in the corner (advancements, "Chat messages can't be verified") and lines of chat.
- **Doesn't open:** the inventory, also one that a mod puts in its place, the chat and the advancements. Chests and workbenches would. A mod's own page opens with its key as ever, such as JourneyMap's map.
- **Behind an open screen lies the room alone.** Some mods draw right before the screen, where no event refuses them: JourneyMap its round map, at the head of `ClientHooks.drawScreen`. So the finished picture of the room is kept, and laid over what they drew as the screen begins (`client.Cover`).
- **Empty hands:** the castle's server takes away whatever a mod gives a new player.
- **Out of reach of this rule:** what a mod draws after the game's drawing. In this pack four were found, and none has anything to show in the castle: Immersive Portals (its wand), Watut (what other players do), Do a Barrel Roll (a joke) and Collective (used by nobody).

## Minecraft's Terms

Minecraft's server program stops until `eula.txt` in its folder says yes. The page explains that, links to the terms and has two buttons:

- **"I accept the terms"** writes that file. Nothing else in Wicket writes it, and no start or setting skips the page.
- **"Play without the castle"** turns the switch off: the ordinary title from then on.

Escape closes the page without an answer. The title says so, and the page comes again with its button or the next start of the game. A pack must never ship `wicket/castle/eula.txt`: the yes is the player's own.

## The Server

`start.Launch` puts the command together from the running game: its class path, library folder and versions are system properties that NeoForge's boot loader leaves there, whichever launcher started it.

- **No window:** on Windows it runs as `javaw.exe`, as the game itself mostly does, since `java.exe` would open a black one. What the list of programs shows as its command line is no sure sign of it, since a mod can write over that (Sodium does); its parent, the game, is.
- **No server files are needed.** A player's game has the client's jar only. `boot.CastleServer`, a small jar inside Wicket's, starts NeoForge's server side from it. Minecraft's own start of a server is unchanged.
- **Small Java:** a heap of `heap_mb`, the simple collector, the quick compiler alone, and small object headers from Java 25 on. The quick compiler alone would leave 48 MB for compiled code, which the pack fills again and again, each time with a full collection: it gets 192 MB. One such collection is left, and it falls within the seconds of the player's arrival: 1.1 to 1.9 s in each of seven starts, in which the castle's server stands still.
- **Its start has "server" in its name** (`wicketcastleserver`). Mixin tells the server's side from the client's by that name alone, and without it skips every mixin meant for one side, Connector's among them.
- **The room's chunks are kept loaded.** Without that the room never reached the player with the whole pack: Immersive Portals logs "Chunk loading failure" for chunks it asked for too early. Cause unknown; it still logs that for chunks farther out.
- **It listens on `127.0.0.1` alone,** at a free port, and doesn't announce itself to the network. It doesn't check who joins, so another program on the same computer could.

### Its Folder

Everything is in `wicket/castle` of the game's folder. The server is never told the game's folder, so its mods read and write here. Before anything is written or deleted, Wicket checks that the place really lies here: if a link leads elsewhere, there is no castle, and the log says why. Only one game at a time may use the folder.

| What | How |
|---|---|
| `mods/` | Hard links to the player's jars, or copies where they lie on another disk or it knows no links. A linked jar is the same file, so a mod that rewrote a jar in place would change the player's too (nobody has looked for such a mod) |
| `libraries/` | Links to the four files of the player's libraries that NeoForge asks for by name, and Minecraft's classes a second time under the server's name: Connector asks a server for those, and a player's game has them only as the client's. They are the same classes, and nothing is put among the player's libraries |
| The folders in `folders` | Copies, made new from the player's at each start. What `never_copy` names is left out, such as files that hold a password. Some switches are off in these copies: Immersive Portals' warnings in the chat; WorldWeaver's `force_default_world_preset`, which would give the castle the pack's own land instead of an empty world; Streams Reflowing's four, since an empty world has no rivers to plan and the castle would ask the player's game to help with them. In the castle's own folder JourneyMap's server allows no map of it (`Folder.noMap`): the player's game wrote one at each step into a world, and stood still for it. Now and then a few pictures of it are written all the same |
| `world/` | Deleted before each start, and then filled from [the castle's file](castle-file.md). Links in it are removed and never followed |
| `console.txt` | What the server said: the first place to look when there is no castle |

### Its Mods

The server gets every jar but those for the player's side alone: a mod whose own file asks for Minecraft and NeoForge on the client only, or that the launcher's records (`mods/.index`) mark as `client`. Wicket itself always comes along. Three things bring another such mod back: another mod in the castle needs it, it registered something that a server numbers, or `bring` names it. `leave_out` wins over all of them.

**Mods that would only work for nothing there stay out too:** so far Just Enough Structures, which reads where the loot of every structure lies as soon as a server stands. It registers nothing. `bring` brings it back. Streams Reflowing has blocks and must come along, so it is switched off instead.

### Its Numbers

A player who joins a server gets that server's numbers for blocks and items. So the castle takes the game's: the game writes them to `numbers.txt`, and the castle applies them before its world loads. If it lacks a name the game has, or has one too many, it doesn't stand, and `console.txt` names them. A whole registry that it lacks does no harm: the game keeps its own numbers there. Two kinds of recipe that JEI registers in the game alone get stand-ins.

## Settings (`config/wicket-client.toml`)

| Key | As shipped | Meaning |
|---|---|---|
| `castle` | `false` | The switch |
| `which` | empty | [Which castle](castle-file.md#which-one-counts), by its name; from the next start of the game on |
| `flight` | `LONG` | [The way in](castle.md#the-way-in): `LONG` at the game's start and short after a world, always `SHORT`, or `NONE` |
| `night` | `true` | The castle has [the night of its picture](castle.md#the-way-in), if it brings one. `false`: the night of every other world. It counts at once |
| `keep` | `AUTOMATIC` | Whether it [sleeps or ends](#while-the-player-is-away) while the player is in a world |
| `read_apart` | `true` | A world chosen in the castle is read on [a thread of Wicket's own](door.md#how-a-world-opens). `false`: as the game does it, with two standstills |
| `heap_mb` | `2560` | The server's heap. It takes about 1200 MB more outside it |
| `free_mb` | `4500` | Free memory it needs to start. On Windows also what the system can still promise |
| `folders` | `config`, `defaultconfigs`, `kubejs`, `ldlib2`, `trees`, `local/*` | What it gets a copy of; with `/*` only the files right in a folder. A script that registers something only when a file is there needs that file here too, or the castle lacks the name |
| `never_copy` | Two files with passwords, six folders of caches and pictures | What it never gets |
| `leave_out`, `bring` | empty | Mod IDs, as above |
| `java_properties` | `unium.leadOnServer=false` | For mods that want a Java property on a server. Unium would take the chunks over from C2ME there, which the pack rules out on every server; it is not what brings the room to the player ([Unium](../../../knowledge/technical/mods/performance/unium.md)) |

A change counts from the castle's next start.

## What It Takes

Four starts with the whole pack, 2026-12-30, on one computer:

| | |
|---|---|
| The first picture | 50 to 51 s after the launch with the castle beside it, 48 s with the switch off |
| The player in the castle, at a later launch | 66 to 67 s after the launch, with no click |
| The castle | up to 2.6 GB in use, 3.2 GB its own |
| The game beside it | 7.2 to 8.6 GB in use, 9.6 to 11.3 GB its own; the most with a launcher's larger heap |
| Until it stands | 44 s beside the loading game, 37 to 41 s once that is loaded |
| Its server's stop at the way in | 2 s |

## The Code

| Package | What | Needs Minecraft |
|---|---|---|
| `start` | The command, the folder, the choice of mods, the memory, the terms, the process | No: plain tests cover it |
| `room` | The server's side: numbers, and the castle out of its file ([page](castle-file.md)) | Yes |
| `flight`, `client.flight` | The way in: the eye's curve; the camera, the gate and the air ([page](castle.md)) | `flight` no, `client.flight` yes |
| `client` | The early start, the page, the waking screen, the menu, the way in and out, the bare screen | Yes |
| `picture` | What the waking screen and the menu look like: the castle by night, its windows, how it follows the progress ([page](screens.md)) | No: plain tests cover it |
| `door`, `client.door` | A world open beside the castle, and what guards it ([page](door.md)), [the ways back](back.md), and how the two take turns ([page](sessions.md)) | `door` no, `client.door` yes |
| `others` | Whose doors stand on a server, and who near them is told ([page](free-door.md#what-other-players-see)) | Yes; `PorchTest` covers who is told |
| `doorway`, `client.doorway` | What is seen of the door: [its stars and its gold](door-of-stars.md), the world behind it and the two orbs beside it by which one chooses ([page](doorway.md)); the same door [in the joined world](free-door.md) | Yes; the wheel's movement, how the door opens and where one may arrive have plain tests |
| `client.newworld` | A new world, made on the game's own page that nobody sees ([page](new-world.md)) | Yes |
| `boot` (its own jar) | NeoForge's server side from a player's files; ends with the game | NeoForge's loader; its watch over the game needs nothing |

`CastleTest` plays the process with a small Java program: a killed castle, a world opened while it starts, a second start during the first, one that never stands. `WatchTest` ends one process by force and sees the other follow. `FolderTest` lays a link to a player's save into the castle's world and deletes that world.

[The trial](../../../prototypes/wicket-title/README.md) plays it in a small test game and with the whole pack, in three starts of the game: as on a first launch, with the switch off, and as ever after.

## Not Tried Yet

- **A sleeping castle whose memory Windows has really taken**, for another program. In the whole pack it held 0.03 GB asleep instead of 2.5, and nothing of it was left a second after the game was killed meanwhile (2026-12-31; [more numbers](castle.md#what-it-takes)).
- Launchers other than Prism.
- What is kept about a server that was joined, by the game (`servers.dat` is left alone: `ServerListMixin`) and by other mods, such as a map of the room.
- The line to the castle being closed before a world opens. The game's own way in (`Minecraft.doWorldLoad`) closes none, since it expects nobody to be on a server; left open, it broke as the castle ended, and the game wrote a report of 93 KB into `debug` each time.
