# The door between two living sessions

The trial at the heart of [the lobby world](../../knowledge/gameplay/lobby-world.md). A hidden client joins a lobby on a server of its own, opens a save beside it, shows the save live in a doorway, and walks through while both run.

| File | What it does |
|---|---|
| `mod/` | The test mod. `Sessions` lets the two sessions take turns in the game's fields, `SaveOpener` opens and closes a save beside the lobby, `Door` draws it and does the crossing, `Guard` and `Held` keep the two apart, `Scene` plays the trial, `Digest` writes down what a save holds. `LobbyRoom` is the lobby's half: a plain stone room. |
| `run.js` | Compiles the mod, starts the lobby's server and the client, measures their memory, calls the judge. |
| `check.js` | The judge. `--self-test` plants each kind of fault in good results and wants it found, alone. |

## Steps

1. Try the judge and the compiler: `node prototypes/lobby-door/check.js --self-test`, `node prototypes/lobby-door/run.js build`.
2. Queue the run: `node tools/line.js add --what "lobby door" -- node tools/headless-test.js client --gb 6 --what "lobby door" --minutes 25 -- node prototypes/lobby-door/run.js`.

Results and pictures go to `~/faetouched-lobby-door/run/`, or the folder given with `--work`.

## What it needs and what it leaves alone

- 8 GB of free memory: a heap of 3 GB for the client and 1 GB for the lobby. It reads Prism's libraries and the pack's jars of Immersive Portals, Cloth Config, Sodium and Faetouched Fixes, and writes nothing there.
- The lobby is a bare server of `tools/headless-test.js`, reachable from this computer only.
- The client is silent, [hidden](../../knowledge/guides/testing/hidden-clients.md) and offline, under a test name. It ends at once when the author starts their game.
- It makes one test world and opens copies of it. No other world is touched.
- Only these few mods are loaded. The judge reads the saved pictures itself: `node prototypes/lobby-door/check.js <run folder>` judges a finished run again.

## The parts of the scene

- **Normal openings,** first and last: the measure for all others.
- **The door:** a gold post stands behind the door in the save, a magenta wall before it. The post must be seen, the wall never; with the near plane switched off on purpose it must be.
- **Waiting:** for ten seconds the player jumps and strikes in the lobby. Both sessions must run at 20 ticks a second, nothing of it may reach the save, and a zombie there must leave the waiting player alone. Unfrozen on purpose, that player's effect must run out.
- **The guard:** one act is sent to the save on purpose, with the guard on and off.
- **The still crossing:** from two hundredths of a block before the door. The last picture of the lobby and the first of the save must be the same.
- **The walk:** through the door without stopping.
- **The way back:** a save is closed while the lobby lives on.
- **The saves:** ids, tags, recipes, settings, `level.dat` and the player's file, each against the first normal opening. A setting changed on purpose must be found.
