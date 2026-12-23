---
title: "Effluvia Testing"
summary: "Effluvia's plain tests, its server rows under -Deffluvia.test=true and what each proves, the pack's test E1, and what only a person can judge."
kind: guide
status: active
updated: 2026-12-22
covers:
  - suite/effluvia/src/test/java/**
  - suite/effluvia/src/main/java/dev/acemagex/effluvia/test/**
  - suite/effluvia/testing/**
depends_on:
  - suite/effluvia/docs/architecture.md
  - suite/effluvia/docs/engine.md
---

# Effluvia Testing

## Plain Tests

`:effluvia:test` covers cell codes, which cloud faces are hidden (against the layer boxes themselves), the gas table's saved form, and the [engine](engine.md) against every recorded movement trace. `node tools/effluvia-mutants.js` breaks the code one line at a time and expects these tests to notice.

## Server Rows

`-Deffluvia.test=true` registers two test clouds and `/effluvia test <row>`. `testing/world.json` runs these rows, and `testing/world-again.json` runs `reload` after a restart. `node tools/suite.js world-faults --mod effluvia` breaks each marked behaviour and expects its row to fail.

| Row | Shows |
|---|---|
| `cloud` | A cloud's answers: replaceable, no shape, light, pistons |
| `wakes` | What wakes the engine, and that its own writes do not |
| `liquid` | Water flows past a cloud, not into it |
| `blast` | An explosion clears a cloud |
| `cells` | Every cell code reads back as written |
| `cost <block>`, `tablecost` | Times only; they judge nothing |
| `save`, `reload` | A table changed after the last save comes back from an unloaded chunk, and through a restart |

Run them with C2ME as a third `--extra-mod` to test saving beside it. Such a run always fails two of the tool's own checks: C2ME's client mixins ask for client classes on a server, and it lists its nested mods.

`save` does not write a table while C2ME's worker is saving that chunk, so it is no proof of thread safety. The rules in [Architecture](architecture.md) are what keeps that safe.

## In the Pack

A cloud saved from the live KubeJS block loads unchanged when `EffluviaApi.cloud` registers the same id, so one startup flag can choose who registers the clouds.

`E1` compares two placeholder clouds, registered by `minecraft/kubejs/startup_scripts/faetouched_effluvia.js`, with the live steam and bog miasma clouds. It needs the jar and the gate file `minecraft/local/effluvia.json`, and says "skipped" without them. Run it by name: `--test-world E1`.

## Only a Person Can Judge

How clouds look, with and without shaders. With the jar and the gate file in place, put `/setblock ~ ~ ~ <cloud>[layers=3]` beside the same live cloud. The Java cloud draws no face between two equal cells, so a large cloud should look clearer inside than a live one.
