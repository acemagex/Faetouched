# Photon as the effects backbone: the proofs

A throwaway test mod (`mod/`, our own code only) and a runner that plays it in a small hidden, muted client of its own. It backs the
design page [Photon as the Effects Backbone](../../knowledge/technical/photon-effects.md). Nothing here is part of the pack.

**State: run on 2026-12-25; all 30 checks held.** What was seen, the measured costs and what stays open: [the evidence](../../reference/research/2026-12-25-photon-backbone.md), sections 5 and 7.

| Scene | Shows |
|---|---|
| `editor` | A "Spell moment" object and a "Spell colour" kind of ours in Photon's own editor, with no mixin, picked in its dropdown, saved by its own Save and read again. Then the same in an editor of ours (a subclass with a panel, a creature to aim at, our file type), saved as text in a folder outside `ldlib2/assets` |
| `cast` | That text file played as a cast in the world: charge, release, a moving flight, impact, linger, fade; in two gem colours; three times as wide; and under a cap of 20 particles |
| `cost` | Frame and tick times with nothing, 2,000 of Photon's sprites (drawn the processor's way and the card's) and 2,000 of Heddle's, there and back, without and with the pack's shader pack |
| `player` | Not run by itself, only with `--scenes player`: the same bolt as `.spellfx` files in a live folder, played by Heddle's own player (0.28.0, [Spell files](../../suite/heddle/docs/spell-files.md)): every moment in two gems, a line, a wind-up of another length, a moment under its own cap, a reload, a moment switched off in Photon, sparks frozen in the air, and the plain mark for files that can't be played |

```
node tools/line.js add --what "..." --kind build -- node prototypes/photon-effects/run.js build
node tools/line.js add --kind whole --what "..." -- node tools/headless-test.js whole --minutes 8 --what "..." -- node prototypes/photon-effects/run.js
```

It starts nothing while Minecraft or Hardspace: Shipbreaker is open, and stops if one of them opens: exit code 6, so queue it again
later. `build` takes a build slot, so that no compile runs inside another session's measurement.

It wants Heddle's jar of this checkout (`node tools/suite.js gradle :heddle:jar`) and copies Photon, LDLib2, Sodium, Iris and the
shader pack out of the pack's own folders into its work folder (`~/faetouched-photon-proof`); none of them is in git. Every check
prints one line, `{"check": ..., "ok": ...}`, and pictures lie in `runs/<time>/shots`. The bolt it plays is a stand-in made in code
from vanilla's round glow: no art.
