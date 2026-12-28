# Truly Tiny: Dwindle Seen in the Game

A small hidden, muted client plays one scene as a player of a sixteenth and writes down what happened. It covers what no server row and no unit test can: the picture, the water, a moving lift, leaving and joining. The page it answers to: [the spec](../../reference/research/2026-12-27-truly-tiny/9-spec-a-body-that-works.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, judges. Its head says how to call it |
| `check.js` | Judges the results; `--self-test` plants 17 faults in good results and must find each |
| `mod/` | The scene. `UnmendedMixin` puts the picture's beginning back to 0.05 blocks for the control pictures |

**What it plays,** with Heddle, Dwindle, Faetouched Fixes, Sodium, Iris with the pack's shader, Immersive Portals, Steppy, Create and Amendments:

- At a wall, a floor and a ceiling with lit magenta behind them, at views of 70 and 110, with one's own eyes and from behind, shaders off and on. Any magenta means the camera saw through a block.
- A walk and a sneak at 20 degrees, which must go 20 degrees.
- Held at the surface of a pool, then out over its rim.
- Leaving and joining under a ledge, then growing there.
- 23 seconds on a Create lift going down, and 23 going up. As it turns, Create itself moves the lift to a whole block, so the player is set on it anew.
- The time that Dwindle's own lines take in a tick and a frame, full-size and tiny.

**Needs:** `node tools/suite.js gradle :dwindle:build` first, and Faetouched Fixes 1.31.0 (`--fixes <jar>`). It takes a turn of the whole computer and stops when the author opens a game. Pictures and results land in `~/faetouched-truly-tiny/runs/`, never in git.

The runner comes from the shelved door trial on the branch `feat/tiny-door-trial`.
