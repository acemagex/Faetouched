# B-031 step 3: mod totals and the retarget (2026-11-20)

The scripts that measured mod and biome totals on the headless server and retargeted decision 0012's replacements. They ran from the session scratchpad (each reads its inputs from its own folder and the pack at its absolute path), so they are a record, not a tool: rerunning means copying them to a scratch folder with the run outputs (`inj-map.json`, `retarget.json`, `hand-result.json`, the `minecraft/local/size-tests/share-*` runs).

- `modtotals.js`: land share per namespace and per biome from a `/biome share` report.
- `share-variant.js`, `share-commands.json`: one headless `/biome share` run with other region weights (overlay only).
- `fit.js`: fits each namespace's land per TerraBlender region group from four probe runs and searches the weights.
- `inj-map.js`: the 0012 replace_fully map; `--overlay` writes an overlay with every replacement switched off (the slot run).
- `retarget.js`: natural areas and slot areas; a first automatic retarget (its tag-based fits were poor, not used).
- `hand.json`, `hand-score.js`: the hand-picked table and its forecast (weirdness slices of equal mass, normal with sd 0.36).
- `calib.js`: fits the weirdness spread from a confirming run.
- `hand-overlay.js`: the table as an overlay for a confirming run; `hand-apply.js`: writes it into the pack (`--plan`, then `tools/recycle.ps1` on the list, then `--write`).

Results are in [the proposal](../../../knowledge/archive/proposals/biome-distribution.md), "Step 3".
