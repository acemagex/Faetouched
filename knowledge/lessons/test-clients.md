---
title: "Lessons: Test Clients"
summary: "Path-scoped traps with scripted test clients: clicks and aim, the hidden window and its focus, keys, and the runner that starts and ends them."
kind: reference
status: active
updated: 2027-01-01
covers:
  - suite/*/testing/**
  - suite/*/src/test/**
  - suite/*/src/main/java/**/test/**
  - tools/*-mutants.js
  - prototypes/performance/**
relates_to:
  - knowledge/lessons/index.md
  - knowledge/guides/testing/hidden-clients.md
---

# Lessons: Test Clients

Loaded automatically when working on a suite mod's tests or a timed run. What a scene shows and its pictures prove is in [Client Scenes](client-scenes.md), how a mod draws in [Client Drawing](client-drawing.md).

- **Aim a scripted click at the face you mean:** a click meant for the top of Anneal's trough met its side, and every later step showed nothing. (2026-12-23)
- **Work by hand is tried in survival, with the feet on the ground:** Heddle refuses an activity in creative ("That works in survival only"), and a player set down with the feet in the ground is pushed away by the game, so the pictures of Pollard's first hands run showed no trunk. Put the eye 1.62 blocks above the ground. (2026-12-25)
- **Put a test player somewhere from the server, never on the client alone:** Pollard's driver moved the player on the client, the way led through a felled log, and the server put them back every tick ("moved wrongly", 558 times). The two then disagreed on where the player stood, and a click with the axe stripped the bark in place of cutting. Search the log of such a run for "moved wrongly". (2026-12-25)
- **Aim a test player at the middle of a cell:** from `x.5` with a yaw of 180 the crosshair runs exactly between two of a carving's 16 cells, and a chip on such a corner was not taken. 0.03 blocks beside it the same chip was. Most likely the corner; not looked into further. (2026-12-25)
- **A walk over random draws is written for the worst draw:** a wedge of Pollard's takes three to six blows, by a grip drawn for each blow. A walk that had passed was shortened to four blows a wedge, and the tree stood. Before shortening, read the range in the code and give the most it can take. (2026-12-25)
- **Hide a test client's window from the thread that owns it:** `enqueueWork` in `FMLConstructModEvent` runs on a loading thread, and `glfwHideWindow` there hung the full pack's start for good, because the window's own thread was waiting for the loading. The first client tick is safe, and so is a mixin at the end of the constructor of `Window`. (2026-12-23)
- **A driver that charges the same bloomery twice must first lift the fuel left over:** "coal" burnt charcoal, and only the drift in `/anneal look` showed it. (2026-12-24)
- A test driver waits for a creature's state (`InstinctApi.state`), not for its clip: a climb is played by the pack's script and never shows as one. And `%.2f` given a whole number ends the client: write `-1.0`. (2026-12-25)
- `prototypes/performance/run.js` puts the scratch game back to the author's mods at each start and removes any other jar: try a jar of ours with `--add <jar>`, never by copying it into `client/mods`. It also ended with exit code 0 when the game never started: read `run.json` and `stderr.log`. (2026-12-25)
- **A hidden test client has no focus, and a mod may take a held key as let go in such a window:** Cantrip does (`HeldSpell.down`), so several runs showed no wind-up at any size, and nothing said why. Call `mc.setWindowActive(true)` before a key is held and in each tick that it is. (2026-12-30)
- In a scripted client, ask the integrated server's world on the server's own thread (`server.submit(...).join()`): from the client's thread `getBlockEntity` gives null, with no word of why. (2026-12-30)
- Aim a scripted crosshair at what the block says is there now (its parts, the arc it has laid), never at a place worked out by hand: three slips of the staff workshop's scene were a click through one part at another, or into a gap between two. (2026-12-30)
- **Build the client driver from your own checkout before a scene that needs a newer step** (`build-probe.js --work <work> --jars <folder>`, then `run.js ... --jars <folder>`): a shared `perfdrive.jar` was older than its source, `press` and `release` were unknown steps, and the ward was never placed. The run still ended with exit 0: read "failed steps" in its last line before the pictures. `build-probe.js` builds at once whatever you ask it, `--help` included: without `--jars` it writes over everybody's. Read a script's head for how to use it. (2026-12-30, twice)
- `/tp` puts a whole number for x or z in the middle of its block: a scene that stood at `z 2` stood at 2.5, every aim worked out from 2 was half a block off, the linen landed one block too far and the scene's own glass replaced it, with 0 failed steps. Write decimals (`2.00`). (2026-12-30)
- **Compile a test mod against the libraries the game starts with, never against a walk over Prism's `libraries` folder:** it keeps several versions, and an older DataFixerUpper compiled, then ended the game with `IncompatibleClassChangeError: Found interface ... DataResult, but class was expected`. Take the list from NeoForge's `version.json` and Prism's metadata (`classPath` in `prototypes/lobby-door/run.js`). (2026-12-30)
- **Immersive Portals in a small set of mods needs Faetouched Fixes beside it:** with Sodium 0.8.15 and without our patch, opening a world crashes in `MixinSodiumOcclusionCuller`. (2026-12-30)
- **A test that works a station by code can't notice that a player has nothing to click:** `TX1` shut the retting vat through its entity and passed 11 of 11, while the vat had no lid at all. Ask in the row for what the hand takes hold of, and let one client go the whole way by clicks. (2026-12-30)
- **On a hidden desktop a test client never loses the focus,** and a scale of the letters that the window has no room for changes nothing: both made a check of Wicket prove nothing. Tell the game that it lost the focus (`setWindowActive(false)`), make the window small (`getWindow().setWindowed(640, 480)`), and let the check say the size it found. (2026-12-30)
- **A run script that starts a meter which never ends must end with `process.exit(code)`:** `process.exitCode` waits for every child, so a finished run held the whole computer three minutes for nobody. Look for "LET GO" in its output. (2026-12-30)
- **A process's command line can be written over:** Sodium does it in a running game, so a search for a word in it finds nothing. Tell a program by its process ID or by its parent. (2026-12-30)
- **A `javaw.exe` is no proof that the author plays:** Wicket's castle runs as one too, as a child of the game. Two of its trials took their own castle for the author's game and stopped. Ask who its parent is: Prism for a player's game. (2026-12-30)
- **A test client copies the key settings of the installed game,** so a scene that pressed 9 for slot 9 held something else, and nothing said so. Choose the slot by code (`player.getInventory().selected`), or read the key from `mc.options` first. (2026-12-30)
- **Aim again once a scripted player sneaks:** the eye drops from 1.62 to 1.27. (2026-12-30)
- **A scene whose steps are listed while the mods load may read no data there:** the plate's scene worked out a half-done piece as it listed its steps, found no work file, and the game stopped after 9 seconds of a turn of the whole computer. Hand such a value over as something to ask for when the step runs. (2026-12-31)
- **Changing a setting in a CRLF file with `^\s*key` leaves a lone `\r`:** in a multi-line pattern `\s*` begins between the `\r` and the `\n` before it and eats the `\n`. NightConfig refuses such a file, and NeoForge writes the defaults over it with only "is not correct. Correcting" in the log, so three starts of Wicket played with the castle off. Match `^key *=`, and let the first fact of a scene say which setting is in force. (2026-12-30)
- **A scripted click in a hidden window is lost unless the mouse was taken before it:** the game takes the mouse only in a window in front, and then ignores clicks until the next tick (`grabMouse` sets `missTime` to 10000). Call `setWindowActive(true)` and `grabMouse()`, wait three ticks, then press through `MouseHandler.onPress`. And a held left button repeats its click only on a block within reach: to try "one press counts once", stand close to the wall. (read in the game's code, 2026-12-30)
- **A scripted click must go through the mouse handler:** `KeyMapping.click` and `setDown(true)` on the use key did nothing to a Heddle part, because Heddle listens for the raw mouse event. Call `MouseHandler.onPress(window, button, action, 0)` by reflection, press and release, with the window hidden. (2026-12-23)
- **Compare the warnings of two starts even when every fact holds:** that is how a second reading of the same data was found. (2027-01-01)
- **How much memory a trial asks for should be measured, not guessed:** `pack door start` asked for 15 GB and gave an install up twice at 14.7, while its sister trial had taken 12.8 at most. It takes 10, and asks for 14 now. `--heap` changes nothing for the parts that play with the launcher's own memory, and would only fool the check. (2027-01-01)
