# Tempo (archived)

Taken out of Knack and the pack in Knack 0.4.0 (B-181, 2026-12-13). The author: "Archive everything related to tempo testing and the ability itself in case I care to add a system that utilizes it again later, but for now, they can be removed from the pack." Nothing in this folder is built, loaded or tested.

## What it was

`faetouched:tempo`, "Tempo striking", a pickaxe knack of the behaviour `knack:timed_strike`: a right-click switched a mode on with a beat every 8 ticks; a press inside the window broke the block looked at (hardness up to 5) for 1 point of the tool plus the game's own; a miss flashed the block red; after 10 seconds with nothing carrying it the mode ended.

## Last working

Knack 0.3.3 with Heddle 0.13.0. The last commit with Tempo in place is the parent of the commit that added this folder:

```
git log --diff-filter=A --format=%h -- suite/archive/tempo/README.md
```

## What it needs from Heddle

Timed input (`HeddleApi.timedInputs()`, `TimedInputHandler`, `TimedInputSpec`, `Beat`), its client half (`RegisterHeddleClientEvent.timedInput`, `TimedInputClientHandler`), the block cue on the face looked at, `PlayerActions.breakBlock` with `charge`, and `tools().correctFor`. All of it is still in Heddle: the author's call of 2026-12-14 ("107 - A") keeps the timed input, the timing readout and the calibration, unused. If they are ever removed, they have to come back too, from Git history.

## What is here

- `files/`: the removed files under their old paths (the behaviour, its client half, their tests, the settings schema, its page, the pack's `tempo.json`, the test world's K5 file), and `k6_pack_knacks.js` as it was, with its four Tempo rows.
- `restore-shared.patch`: the cuts made to files that stayed (registrations, `KnackCosts.strike` and the `"strike"` cost, lang lines, the pickaxe tool type, the knack schema, the K4 and K6 test files, the tests' registry, the headless test's ignore list, the mutants), as a patch that puts them back.

## Bringing it back

1. Move each file under `files/` back to the same path from the repository's root, except `k6_pack_knacks.js` (the patch below restores that one).
2. Apply the patch: `git apply --3way suite/archive/tempo/restore-shared.patch`. Those files will have changed since, so expect some hunks to need doing by hand. The mutants in `tools/knack-mutants.js` are there too.
3. Put back the docs that named it (`suite/knack/README.md`, `behaviours.md`, `knack-files.md`, `testing.md`, `suite/README.md`), from the same parent commit.
4. Raise Knack's version and run `node tools/suite.js check`, `node tools/knack-mutants.js` and the test world's module K.

A pickaxe that carried Tempo when it left keeps the entry, shown as a knack that is not loaded, until the knack swapper or `/knack` replaces it.
