---
title: Hidden Test Clients
summary: How a test client runs on a Windows desktop that nobody sees, why it can't take the mouse, how to end it from outside, and what the proof showed.
kind: guide
status: active
updated: 2027-01-01
covers:
  - tools/hidden-desktop.js
  - tools/hidden-desktop.cs
  - tools/castle-switch.js
  - tools/test-hidden-desktop.js
relates_to:
  - knowledge/guides/testing/how-much-is-tested.md
  - knowledge/guides/testing/while-the-author-plays.md
  - knowledge/guides/testing/whole-computer.md
---

# Hidden Test Clients

Every test client runs on a Windows desktop of its own (the author, 2026-12-30). No window comes up where the author works, and the mouse stays theirs. So a client may run beside light use of the PC, but never beside a game.

## Starting One

`node tools/headless-test.js client --gb <n> --what "<why>" --minutes <n> -- <command>`, where the command is one of these. A run that measures time takes `whole` in place of `client --gb <n>`. Two clients may run at once: [A Client's Turn](whole-computer.md#a-clients-turn-headless-testjs-client).

| Client | Command |
|---|---|
| The full pack, with a scene | `node prototypes/performance/run.js <name> <scene>` |
| The runners of `truly-tiny`, `photon-effects`, `portal-crossing`, `workshop-look`, `plate-look`, `fleece-look`, `mail-look`, `guardian-edge`, `failed-join`, `lobby-door`, `wicket-doorway`, `wicket-waking` and `wicket-title` | `node prototypes/<name>/run.js ...` |
| A mod's own client through Gradle | `node tools/suite.js gradle :<mod>:run<Name>` |
| Anything else that starts a client | `node tools/hidden-desktop.js -- <command>` |

On another PC all of these are played by [one recipe with a list of scenes](scenes-on-another-pc.md): a new runner that should run there needs a row in it.

The first three hide by themselves. `--visible` keeps a runner's window on the desktop in use: only while nobody is at the PC. A new runner needs two lines, shown at the top of `tools/hidden-desktop.js`; `node tools/verify.js` refuses one in `prototypes/` without them. Its check for another client asks `neighbours()` of `tools/headless-slots.js` too, as `prototypes/mail-look/run.js` does. A command with no `--work` and no runner, such as Gradle's, says with `--folder` where its game plays.

**Without the castle** (the author, 2027-01-01): every copy of the pack starts with [Wicket's castle](../../../suite/wicket/docs/index.md) off, whatever the author's own setting says. It would take about 3 GB more and stand before the scene. `performance/run.js copy` sees to it, and `failed-join pack` and the [recipe for another PC](scenes-on-another-pc.md) use the same function, `tools/castle-switch.js`: a new runner that copies the pack's settings calls it too. **With the castle** only two kinds of run are played: those about the castle itself, and one before the final version of anything that could touch it, to see that nothing was missed: `node prototypes/wicket-title/run.js pack door once`. `performance/run.js` can't play it: it ends when a `javaw.exe` starts, as Wicket's own castle does, and its copy has no yes to Minecraft's terms.

**Never beside a game:** while the author's Minecraft or [another heavy game](while-the-author-plays.md#another-heavy-game) is open, the starter runs nothing, says `GAVE UP: never ran, a game is open`, and ends with exit code 75. If Minecraft opens later, the turn ends the client after 2 minutes. Another game does that only once the author has chosen `gentle` or `still` there.

**The other rules stay:** a client takes a turn, starts with `java.exe` and is muted. A `client` turn waits until its `--gb` and [4 GB more](whole-computer.md#a-clients-turn-headless-testjs-client) are free. A `whole` turn doesn't look at free memory, so a runner refuses by itself (exit code 7) and the turn is spent: wait until there is enough, and ask for the turn then. Another session's Java may hold 13 GB long after its own turn (2026-12-31).

**A game that runs out of memory goes on half alive:** its scene never ends, and no crash report tells the runner. One held the whole computer 11 minutes for nothing (2027-01-01). Start a test client and its server with `-XX:+ExitOnOutOfMemoryError`, and let the runner look for "Terminating due to java.lang.OutOfMemoryError" in what they wrote, as [Wicket's trial](../../../prototypes/wicket-title/README.md) does. What a player starts never gets that switch.

**A crash within seconds that names `FMLConfig.getBoolConfigValue` and `DisplayWindow.initRender` is NeoForge's own:** it reads `config/fml.toml` twice at the start, and its early window may ask for a value while the second reading has only begun. It can hit any client. Of the fleeces' client it hit the first start of all three turns, and never the one right after, so probably when little of the game is in memory yet; no other run whose folder was still there had it. Start again once in the same turn, as [the fleece runner](../../../prototypes/fleece-look/run.js) does. Without the early window there is nothing to trip: `earlyWindowControl = false` in the copy's own `config/fml.toml`. The fleeces' runner sets it, and its next first start went through (one try so far). (2027-01-01)

**A scene's `cmd` is silent:** neither its answer nor `Test passed` reaches the chat or the log, so a command that did nothing looks like one that worked. Ask with `execute if ... run say <text>` and look for the text in the log.

**No sound:** set `soundCategory_master:0.0` in the copy's `options.txt`, never in the author's own (on 2026-12-23 they heard a client whose settings were copied from theirs). `whole` can't check this, since it doesn't see what its command starts: the script that starts the client refuses a copy that isn't muted, unless the run says why it needs sound.

## A Stand-In for Something a Mod Starts

**A stand-in gets everything from the same source as the real thing, the switches as well as the memory,** or its figures say nothing about the mod. Wicket's trial lends the game a castle's server, and that server had half the heap and lacked the switches that Wicket turns off in its own. So other mods made land round the castle, its own was still incomplete after 15 s, and a sound version was nearly held back (2026-12-31). With the real settings all of it was there after 1.3 s.

- **Ask the stand-in itself** in each run whether it is what the real one would be: the trial has it say which land it makes.
- **Look at the pictures before you blame the mod:** a forest that nobody had built stood on the horizon.

## Looking at It and Ending It

| Command | What it does |
|---|---|
| `node tools/hidden-desktop.js list` | Names the hidden desktops and the windows on them |
| `... close [<name>]` | Clicks the game's cross: Minecraft saves and ends, and its script goes on |
| `... end [<name>]` | Ends everything there at once, the script too |

Both reach only what this tool started. If the program that asked for the client ends first, everything on the hidden desktop ends too.

## What Keeps the Mouse Free

- **Windows itself refuses.** The right to limit or move the mouse, and to use the clipboard, belongs to the "window station", which holds all desktops. The starter opens it without those two rights, and everything it starts inherits that. Minecraft believes that it holds the mouse, and nothing happens on the desktop in use.
- **The desktop is given by its name alone** (`Faetouched-<pid>`). With `WinSta0\` before the name Windows opens the station anew, with all rights, and the mouse can be taken again.
- **A second line of defence:** the starter looks five times a second. If a window of ours comes up where somebody could see it, the run ends with exit code 8. At the end one line says how many looks there were and in how many the mouse was held.

A test can therefore not work the game by real mouse input or the clipboard. Ours call the game's own code, which needs neither.

## What the Proof Showed

The full pack (288 mods), the same scene both ways, with a separate program that looked 20 times a second at the windows and the mouse of the desktop in use:

| Run | Windows opened | Mouse held | Mouse moved |
|---|---|---|---|
| Visible, the old way | 1 | in 1,107 of 5,728 looks | once |
| Hidden | 0 | 0 of 5,782 | never |
| Hidden, the game's window in front and holding its mouse, then `close` | 0 | 0 of 2,698 | never |
| Hidden, `end` while the game was loading | 0 | 0 of 852 | never |
| Hidden, Trellis's own client through Gradle: 34 of 34 cases right | 0 | 0 of 1,685 | never |

No Java program of ours was left after any of them.

**Pictures** are the same: between visible and hidden 0.11% of the pixels differ in a landscape and 0.03% in the inventory, nearly all by a shade or two. With shaders two pictures of one run already differ in up to 31% of the pixels by a trace, and so do visible and hidden.

**A world made by a script is met by BCLib's `ConfirmFixScreen` when it is opened again.** A scene may answer it (`resolve(false, true)`, as `prototypes/wicket-title` does) and open the world once more before it is copied: the world counts as repaired only then.

**Leave the minimap out of a comparison.** In a world that is new to JourneyMap up to three of the four map tiles around the player can stay dark grey for minutes: in 6 of 11 hidden openings and 3 of 10 visible ones, so it isn't the hidden desktop. The cause is unknown.

**The frame rate is not the same,** so timed measurements keep `--visible` and a `whole` turn, with nobody at the PC. Without a frame limit the hidden client is faster, because handing over a finished picture (`swap`) takes less time there:

| Scene | Visible | Hidden |
|---|---|---|
| Land, standing | 295 frames a second (`swap` 2.05 ms) | 495 (0.83 ms) |
| Land, turning | 306 | 603 |
| Shaders | 97 (`swap` 7.58 ms) | 140 (4.90 ms) |
| Land, limited to 60 with VSync | 59.7 | 59.6 |

The graphics card's own time for a frame is the same both ways (1.6 ms, with shaders 7.0). Two hidden runs may be compared with each other, but never a hidden one with a visible one.

Tests of the tool: `node tools/test-hidden-desktop.js` (Windows, about 11 seconds, no game).
