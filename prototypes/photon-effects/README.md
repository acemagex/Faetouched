# Photon as the effects backbone: the proofs

A throwaway test mod (`mod/`, our own code only) and a runner that plays it in a small hidden, muted client of its own. It backs the
design page [Photon as the Effects Backbone](../../knowledge/technical/photon-effects.md). Nothing here is part of the pack.

**State: it compiles against the installed jars; it has not run yet.** The table says what each scene is there to show, not what was seen.

| Scene | Shows |
|---|---|
| `editor` | A "Spell moment" object and a "Spell colour" kind of ours in Photon's own editor, with no mixin, saved by its own Save and read again. Then the same in an editor of ours (a subclass with a panel, a creature to aim at, our file type), saved as text in a folder outside `ldlib2/assets` |
| `cast` | That text file played as a cast in the world: charge, release, a moving flight, impact, linger, fade; in two gem colours; three times as wide; and under a cap of 20 particles |
| `cost` | Frame times with nothing, 2,000 of Photon's sprites (drawn the processor's way and the card's) and 2,000 of Heddle's, there and back, without and with the pack's shader pack |

```
node tools/line.js add --what "..." --kind build -- node prototypes/photon-effects/run.js build
node tools/line.js add --what "..." -- node tools/headless-test.js whole --minutes 8 -- node prototypes/photon-effects/run.js
```

It wants Heddle's jar of this checkout (`node tools/suite.js gradle :heddle:jar`) and copies Photon, LDLib2, Sodium, Iris and the
shader pack out of the pack's own folders into its work folder (`~/faetouched-photon-proof`); none of them is in git. Every check
prints one line, `{"check": ..., "ok": ...}`, and pictures lie in `runs/<time>/shots`. The bolt it plays is a stand-in made in code
from vanilla's round glow: no art.
