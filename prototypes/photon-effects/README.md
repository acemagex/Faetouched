# Photon as the effects backbone: the proofs

A throwaway test mod (`mod/`, our own code only) and a runner that plays it in a small hidden, muted client of its own. It backs the
design page [Photon as the Effects Backbone](../../knowledge/technical/photon-effects.md). Nothing here is part of the pack.

**State: run last on 2026-12-26 with Photon 2.2.14, Gobo 0.1.0 and Heddle 0.29.0 (scenes `gobo,player`: 133 checks, in 2.8 minutes); every check held.** `machine` held on 2026-12-25, with Heddle 0.28.1. What was seen, the measured costs and what stays open: [the evidence](../../reference/research/2026-12-25-photon-backbone.md), sections 5 and 7 to 9.

| Scene | Shows |
|---|---|
| `gobo` | [Gobo](../../suite/gobo/README.md), the spell editor, by its commands: a new spell, the file menu, the two elements picked in Photon's lists by the presses a hand makes, one moment alone in the preview, a change saved and then cast with nothing typed in between, tabs, undo, saving over what another wrote, Save As, and files that it refuses to open |
| `player` | The same bolt as `.spellfx` files in a live folder, played by Heddle's own player (0.28.0, [Spell files](../../suite/heddle/docs/spell-files.md)): every moment in two gems, a line, a wind-up of another length, a moment under its own cap, a reload, a moment switched off in Photon, sparks frozen in the air, the plain mark for files that can't be played, and a flight 300,000 blocks out |
| `orb`, `orb-cost` | Only by name: writes the [Sheerie](../../knowledge/world/creatures/sheerie.md)'s orb as a spell file and shows it close by, from 15 blocks, in its colours, by brightness, in flight and while it flickers, without and with shaders; and what twenty cost. Run on 2026-12-30 (9 checks held); the flicker was added after that run |
| `cost` | Only by name (`--scenes cost`): frame and tick times with nothing, 2,000 of Photon's sprites (drawn the processor's way and the card's) and 2,000 of Heddle's, there and back, without and with the pack's shader pack. Compiled, but not run, since it moved to Gobo's jar |
| `machine` | Also only by name: the pack's one Multiblocked2 machine, the gas vent, which stands on LDLib2. Read from its file, turned by a shaft of Create's, drawn, its own screen (in the pack a script shows another), and Multiblocked2's editor. For after an update of LDLib2 or Multiblocked2 |

```
node tools/line.js add --what "..." --kind build -- node prototypes/photon-effects/run.js build
node tools/line.js add --kind whole --what "..." -- node tools/headless-test.js client --gb 6 --minutes 8 --what "..." -- node prototypes/photon-effects/run.js
```

The scenes that measure a cost (`cost`, `orb-cost`) take `whole` in place of `client --gb 6`. It starts nothing while Minecraft or Hardspace: Shipbreaker is open, and stops if one of them opens: exit code 6, so queue it again
later. `build` takes a build slot, so that no compile runs inside another session's measurement.

It wants Heddle's and Gobo's jars of this checkout (`node tools/suite.js gradle :heddle:jar :gobo:jar`) and copies Photon, LDLib2, Sodium, Iris and the
shader pack out of the pack's own folders into its work folder (`~/faetouched-photon-proof`); none of them is in git. Every check
prints one line, `{"check": ..., "ok": ...}`, and pictures lie in `runs/<time>/shots`. The bolt it plays is a stand-in made in code
from vanilla's round glow: no art.
