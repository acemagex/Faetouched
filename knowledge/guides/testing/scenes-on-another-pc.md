---
title: Scenes on Another PC
summary: tools/play-scene.js plays one listed scene of the game in a fresh clone on another PC, judges it, and hands back texts and pictures.
kind: guide
status: active
updated: 2027-01-01
covers:
  - tools/play-scene.js
  - tools/play-scenes.json
  - tools/test-play-scene.js
relates_to:
  - knowledge/guides/testing/hidden-clients.md
  - knowledge/guides/testing/whole-computer.md
  - knowledge/guides/tester-pack.md
---

# Scenes on Another PC

One recipe plays every full game test that may run away from the developer's own PC. Whoever owns such a PC reads it once. The command there never changes: a request picks a commit, and the commit names the scene.

## What It Needs There

- Windows, Node, Git and a JDK 21 (`JAVA_HOME`, if it isn't in a usual place).
- The [published test pack](../tester-pack.md) in Prism Launcher, up to date and started once. It is only read.
- For the scenes whose list entry says so, the shader pack that `minecraft/config/iris.properties` names, in the instance's `shaderpacks` folder. The published pack brings none. The scenes of the whole pack play with it too if it is there, and `result.txt` says which.
- A fresh clone for this alone, at the commit that is tested. It may lie anywhere outside the test pack.
- 8 GB free on the disk, as much free memory as the game may take, and nobody playing.

The clone needs the files in its root and the folders `tools`, `suite`, `fixes`, `prototypes`, `minecraft`, `reference` and `trials` (`git sparse-checkout set <these>`). `art`, `knowledge` and `visualizer` may be left out.

## Playing One

| Command | What it does |
|---|---|
| `node tools/play-scene.js list` | The scenes: what each plays, its minutes and memory, what counts as passed |
| `node tools/play-scene.js --pack <instance> [--memory <MB>] [--java <name>] [--results <folder>]` | Plays the scene that the commit names |
| `node tools/play-scene.js <scene> --pack <instance> ...` | The same with the scene named here, to try one |
| `node tools/play-scene.js restore` | Clears what a cut-off run left. The next start does that too |

**To have another scene played, make another commit:** `trials/play.txt` holds one name from the list. Lines that begin with `#` don't count.

`--pack` is the instance's own folder, the one that holds `minecraft`. `--memory` takes 4096 to 12288, `--java` takes `usual` or `zgc`. The small clients keep their own memory and Java switches, whatever comes with the request.

Each run empties the usual results folder first. One given with `--results` must be empty. Without `--results` they go to `local/temp/play-scene-results/<scene>`.

**The last line is the answer:**

| Last line | Exit code | Meaning |
|---|---|---|
| `PASSED <scene>` | 0 | Played to its end, and everything held |
| `FAILED <scene>: <why>` | 1 | The build, the game or a fact of the scene failed |
| `NOT RUN <scene>: <why>` | 3 | It says nothing about the commit: something is missing here, or the run was disturbed |
| `BEGAN <scene>` | | It was cut off while it played: counts as failed |

A request that can't be read ends as `NOT RUN: <why>`, without a scene. The results hold `result.txt` (verdict, commit, the memory it was given and the most it took, each of our jars with its SHA-256, the stamp of their sources), each step's words in `texts/`, and what the scene left.

**Which jars were played:** the same sources built elsewhere with `node tools/suite.js build` or `node tools/fixes.js build` give the same SHA-256. The stamp covers the whole suite, so a change in one of its mods changes the sums of all its jars.

## What Is Played

The suite, the Fixes, the settings and the scripts are those of the commit. The other mods' jars come from the test pack, by the commit's own `reference/modlist.csv`. One that the pack lacks ends the run as NOT RUN, before the build. The unit tests are left out: GitHub runs them for every commit.

The scenes are the rows of `tools/play-scenes.json`. A new one is a row there, and its command must be a script of this repository that ends by itself, gives its verdict by exit code (or is judged by the row's `judge`), and keeps to `{work}`. `node tools/test-play-scene.js` checks each row.

## What It Promises

- **A request brings no command.** Names are small letters, digits and hyphens, and must be a row. Any option it doesn't know is refused.
- **It runs alone and ends by itself.** It asks nothing. After the scene's minutes it ends everything it started, and with the build it takes less than an hour. Where the PC has [a line of tests](whole-computer.md), it takes its turn there: the whole computer, or for a small client, whose row says with `gb` how much it takes, [a client's turn](whole-computer.md#a-clients-turn-headless-testjs-client).
- **It puts everything back.** What it lays into the clone is noted before the first file is copied, so the next start can clear a run that was cut off. Programs are ended only if number and start time are still the noted ones. It refuses a clone in which somebody plays or that differs from its commit.
- **The test pack stays as it is.** Each file's size and time are compared before and after, and `result.txt` says so if one changed.
- **Only texts, pictures and figures leave:** `.txt` (a log or `.json` gets that ending too), `.csv`, `.png` from the scenes' own `shots` and `screenshots`, and the recorder's two `.bin`, 200 MB at most: the texts first, then the figures, then the pictures as they fit. Names and folders of the PC, other programs on it and anything like a sign-in are replaced, and a text that still holds a name or folder stays there. What stayed is listed in `result.txt`.

## Minecraft's Terms

Scenes marked "needs the terms" start a server for [Wicket's castle](../../../suite/wicket/docs/index.md). **The recipe accepts nothing for anybody.** It looks whether the test server of that PC has been allowed (`eula=true` in `faetouched-headless/server/eula.txt` of the home folder) and is the commit's NeoForge version, and ends as NOT RUN if not.

Only the person who may answer for that PC can allow it. They read [the terms](https://aka.ms/MinecraftEULA) and then run `node tools/headless-test.js setup` and `node tools/headless-test.js run --bare --accept-eula` themselves, once. No agent does that for them.

## Limits

- **No scene of the whole pack begins in Wicket's castle.** `castle = false` is written for each, whatever the commit's own setting says. Only the castle's own scenes (`small-wicket-*`, `pack-door`, `pack-door-straight`) play one, and it is lent to them.
- **`castle-look` shows a castle without its lobby:** the pack's second castle as an ordinary world of one player, so it takes one game, no server and no terms. `prototypes/wicket-island-castle/look.json` of the commit says what is looked at. What only the lobby has is tried elsewhere.
- **The castle's scenes say right or wrong, never how fast.** Whoever asks how long a transition takes doesn't ask there. A fact that missed only by a time stands in `result.txt` under `told` and fails nothing. A world that stood still, or a moment that never came, still fails (`prototypes/wicket-title/times.js`).
- **The whole pack with a castle fits into 16 GB, but tightly:** `pack-door` with 5,120 MB for the game, 1,536 MB for the castle and 6 chunks of view took 9.2 GB in all, measured once on a PC with more memory. Its row plays so. With 4,096 MB the game ran out of memory.
- **Proven on another computer** (2027-01-01, nobody at it, each once): `start` in 8 minutes, `pack-sea-silk` in 9 with the shader pack, `small-failed-join` in 4, `small-photon` in 5, `small-portals` in 9, `small-trellis` in 3, and with the shader pack `small-guardian` in 7, `small-workshop` in 5, `small-plate` in 4, `small-mail` in 9, `small-tiny` in 8, `small-tiny-light` in 9 and `small-wicket-others` in 4 (2027-01-02); `castle-look` with 290 pictures (2027-01-02).
- **Not proven yet:** `fresh-world`, `pack-door` and `pack-door-straight` have never ended as PASSED through this script, nor have the small scenes that want the terms. `fresh-world` also covers the screen with its window. Play one here before it is asked for elsewhere.
- **`test-play-scene.js` needs the memory it tests for:** with 3.5 GB free 6 of its 21 tests failed, with 6.9 GB none. Its trial scene asks for 5,000 MB and is refused with less. Look at the free memory before looking for a fault. (2027-01-01)
- **A hidden picture is a picture, not a speed.** Only `fresh-world` is drawn on the desktop in use, since it is timed. Its figures are compared with others from the same PC alone.
- **Another graphics card draws slightly differently,** so the pictures are for looking at. No row compares them with pictures from elsewhere.
