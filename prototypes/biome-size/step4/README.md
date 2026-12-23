# B-031 step 4: the balancer (2026-11-20)

A record of the scripts that trimmed the over-share biomes, run from the session scratchpad like [step 3](../step3/README.md) (they read its outputs and the runs in `minecraft/local/size-tests/share-*`).

- `s4-list.js`: the 109 surface land biomes after step 3, with each one's share and sources (writes `s4-rows.json`).
- `s4-table.json`: the applied table, donor -> recipients with the equal-share units carved (the third round; rounds one and two were calibrated from their runs).
- `s4-build.js`: carves each donor's slices out of the rule that feeds it most (a 0012 slot rule, a Twilight partial rule, or a partial rule on the donor's own climate box) and writes the full injector set as an overlay, or with `--pack` into the pack.
- `s4-check.js`: bands and forecast misses for a run.
- `ids-add4.js`: the biome IDs it added to `reference/dumps/extra-ids.txt`.

Results are in [the proposal](../../../knowledge/archive/proposals/biome-distribution.md), "Step 4".
