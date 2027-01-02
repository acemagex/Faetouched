# A Look at the Tracing Table

A small hidden, muted client traces the pack's staff at Stint's tracing table with the game's own mouse and key handlers and a look that moves every frame, and keeps pictures. It covers what no server row can: whether a held button follows the line on so narrow a side, whether the arrows and keys turn the staff once each, and what all of it looks like. What the table does is written in [Stint's page](../../suite/stint/docs/tracing-table.md), what the staff needs in [the pack's page](../../knowledge/technical/suite-bridges/cantrip-log-to-cast.md).

| File | What it is |
|---|---|
| `run.js` | Compiles the test mod, prepares a game folder of its own, plays, says what held. Its head says how to call it |
| `mod/` | The two scenes and their driver |

**What it plays,** with Heddle, Helve, Cantrip, Stint, KubeJS, Sodium, and Iris with the pack's shader, and of the pack's own files only those of the staff:

- The staff set on, its first side traced in two strokes, the arrow clicked, the second side traced.
- The third side reached by an arrow key held for a moment, and traced in the closer view from above. Looking away ends that view. The fourth side by key.
- A key that would tip the staff onto its end, which does nothing, and the staff taken back with four glyphs.
- Another one half traced, with shaders.

Where the line and the arrows lie is worked out in the scene, not asked of Stint, so that a mistake there can't hide.

**With `--scene words`** it plays [when a station speaks](../../suite/heddle/docs/station-words.md) instead: a staff stand and a stave at a glance, after a click, closer, and 30 and 75 ticks after looking away; the stave with an empty hand, a stick and the carving tool; and a word each at Nock's stick and arrow, to the one who works there.

**Needs:** `node tools/suite.js gradle :heddle:jar :helve:jar :cantrip:jar :stint:jar :nock:jar` first. It takes a turn of the whole computer and stops when the author opens a game. The pictures land in `local/temp/table-look/runs/<time>/shots/`, never in git. A check that fails is named in the last lines; what a picture shows is for eyes.
