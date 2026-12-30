# The Edge of a Guarded Land, Looked at

A small hidden, muted client stands at the edge of a land of 48 blocks and writes down what is there. It covers what no server row and no unit test can: the words on the screen, a refused block, the motes on the edge, and what they cost. What it answers to: [the land of a guardian](../../suite/instinct/docs/guardians.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, judges. Its head says how to call it |
| `idle.ps1` | How long nobody has touched mouse or keyboard: with `--visible` it starts only after ten minutes. [Hidden](../../knowledge/guides/testing/hidden-clients.md), as it is by itself, it doesn't ask |
| `mod/` | The scene, and a pig that has the area of a Leshy |
| `cost.txt` | A scene for the whole pack: a Leshy guards a real forest; pictures, then frames with the edge and without it by turns |

**What it plays,** with Heddle, Instinct, Sodium and Iris with the pack's shader, on flat ground with a stone wall through the sphere:

- Coming in from outside, with the words; breaking a block, which must still be there on both sides.
- The edge from within, along it and from outside, by day and by night, shaders off and on. Every mote must lie on the sphere, within 24 blocks of the eye and in no block. As a control the same view with the land taken away from the client.
- Frame and tick times with it and without, in turns, and the times that Heddle itself measures.
- The guardian killed: no mote is left.

**Needs:** `node tools/suite.js gradle :heddle:jar :instinct:jar` first. It takes a turn of the whole computer and stops when the author opens a game. Pictures and results land in `local/temp/guardian-edge/runs/` of the checkout, never in git; remove that folder when done. The runner comes from `prototypes/photon-effects`.

**In the whole pack,** also in a turn of the whole computer, 11 minutes at most, with the jar of this checkout:

```bash
node prototypes/performance/run.js copy --work local/temp/edge
node prototypes/performance/run.js edge-cost prototypes/guardian-edge/cost.txt --work local/temp/edge --add suite/instinct/build/libs/instinct-<version>.jar --minutes 11
node prototypes/performance/alternate.js edge-cost --a edge-off --b edge-on --work local/temp/edge
```

Both halves come from one run, so it may be hidden; its frame times are never compared with a visible run's.

The work folder wants `perfrecord.jar` and `perfdrive.jar` (`prototypes/performance/build-probe.js`).
