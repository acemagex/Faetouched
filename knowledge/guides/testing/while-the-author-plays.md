---
title: While the Author Plays
summary: Our builds, servers and tests stand still beside the author's Minecraft; for another heavy game the author chooses (off, gentle or still).
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/game-pause.js
relates_to:
  - knowledge/guides/testing/headless-server.md
---

# While the Author Plays

## Minecraft (`tools/game-pause.js`)

From about 4 busy processor threads beside the game, new land begins to hitch; at 8 it hitches some 240 times a minute (measured 2026-12-23). So everything of ours stands still while the author's game is open, and for 5 minutes after it closes, in case it is started again. `slots` says so in its first line.

- **Nothing new starts:** no run, build, place or whole turn. The line keeps its order.
- **What runs already:** a build finishes (2 to 3 minutes). A mutant or fault set stops before its next piece, gives its slot back, and goes on by itself at its old place in the line. A server run has 2 minutes; then the tool ends its own server and makes the whole run again after the game, since a run gives no verdict before its end. A whole turn has 2 minutes too, then it ends with exit 1.
- **A long script of small pieces** calls `await whileGame()` from `tools/whole-run.js` before each, and passes `pauses: true` to `runInTurn` (`whole --pauses`): it keeps its turn, whose clock stands still. The gas control does. A `hold` finds no slot during such a turn: end the turn with its stop file.
- **The author's game** is a Minecraft client that Prism started: `javaw.exe`, or Prism's launcher class in the command line. Start a [hidden test client](hidden-clients.md) with `java.exe` and it never counts.
- **Beside the game:** `hold` and `--allow-client`, ahead of the line. For anything else set `FAETOUCHED_BESIDE_GAME` to the reason, only at the author's word.
- **Cost:** the waiters ask whether the game's process still lives, which is free, and one of them lists the processes every 5 minutes. Running work looks for a new `javaw.exe` once in 10 seconds, for all tools together.
- **Not covered:** a program in a `place`, a `gradlew` started by hand, and copies of the tool from before this, so merge `main` into older branches. Tests: `node tools/test-game-pause.js`.

## Another Heavy Game

On 2026-12-23 a test used the whole processor beside Path of Exile 2, because the pause knew only Minecraft. Such a game is recognised now, and what follows is the author's choice. **It is off until they choose;** no session switches it on by itself:

`node tools/headless-test.js slots --other-games <off|gentle|still>`

| Choice | What starts | What runs already |
|---|---|---|
| `off` | Everything but a [hidden test client](hidden-clients.md). `slots` says that a game is there. | Goes on. |
| `gentle` | Builds and bare servers (up to 2.75 GB), at the lowest processor priority. No client, no whole turn, no pack server. | Small work is lowered within about 30 seconds and raised again afterwards. The rest has 2 minutes, as beside Minecraft. A turn with `--pauses` (the gas control) goes on, lowered. |
| `still` | Nothing, nor for 5 minutes after, as beside Minecraft. | As beside Minecraft. |

- **What counts:** a program that holds 1 GB or more and lies in a game library's folder (Steam, Epic, GOG, Xbox, Riot, EA, Ubisoft, Grinding Gear Games). Left out: SteamVR, Wallpaper Engine, launchers, Unreal Engine, and Hardspace: Shipbreaker, which the ShipCoop test runs start; so it does not count when the author plays it either. Work that must keep clear of it looks for `Shipbreaker.exe` itself, once it holds its slot: a script that looked before it queued waited 11 minutes, and its server ran beside the game (2026-12-25).
- **Corrections:** `"games": ["name.exe"]` and `"notGames": ["name.exe"]` in `~/faetouched-headless/settings.json`. A game that hides its folder from other programs, as some with cheat protection may, needs its name there.
- **A job says that it starts a client:** `series --client`, or `client: true` for `acquireSlot`. Its label counts for nothing. A full screen alone does not count: a film or a browser fills it too.
- **Memory is still shared:** `gentle` lowers the claim on the processor, not on memory. The memory rule keeps 2 GB free beside a build and 4 GB beside a server.
