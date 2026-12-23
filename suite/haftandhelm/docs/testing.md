---
title: "Haft and Helm Testing"
summary: "Plain tests, schema checks, the server rows and their faults, the Create Deployer rows, and -Dhaftandhelm.test=true."
kind: guide
status: active
updated: 2026-12-23
covers:
  - suite/haftandhelm/src/test/java/**
  - suite/haftandhelm/src/main/java/dev/acemagex/haftandhelm/test/**
  - suite/haftandhelm/testing/**
depends_on:
  - suite/haftandhelm/docs/data-files.md
---

# Testing

| What | Command |
|---|---|
| Plain tests: the three kinds of file and each refusal, wear and its states, what causes add up to, the sync | `node tools/suite.js gradle :haftandhelm:test` |
| Schemas: the examples in these pages, and the bad files that must be refused | `node tools/suite-schemas.js` |
| The rows below, then each fault that must fail its row | `node tools/suite.js world-faults --mod haftandhelm` |

## The test switch

`-Dhaftandhelm.test=true` adds six test items (`haftandhelm:test_pick` and others), their data from `haftandhelm_test/` in the jar, and `/haftandhelm test <row>`. A row uses a tool the way the game does, through a stand-in player or a machine, and prints `[haftandhelm-test] <row> ok` or `FAIL` and what was wrong. It is off in every other world.

- `testing/world.json`: the rows that need no other mod.
- `testing/world-faults.json`: one deliberate fault for each key and behaviour marked in `schemas/kinds.json` and `testing/behaviours.json`.
- `testing/deployer.json`: Create's Deployer breaks three blocks with a tool, and hits a pig. It needs Create's jar:

```bash
node tools/headless-test.js run --bare --extra-mod <create.jar> --extra-mod <heddle.jar> --extra-mod <haftandhelm.jar> --jvm-prop haftandhelm.test=true --commands suite/haftandhelm/testing/deployer.json --wait 60
```

  That run ends with exit code 1 even when both rows pass, because the report's "Only the given mods are loaded" counts Flywheel and Ponder, which Create carries inside its jar. Read the lines of the two rows.

## Not tested by any of these

What a client shows: the tooltip on screen, the hand, and the parts and tools as they arrive over a real connection.
