---
title: "Haft and Helm Testing"
summary: "Plain tests, schema checks, the server rows and their faults, the Create Deployer rows, and -Dhaftandhelm.test=true."
kind: guide
status: active
updated: 2026-12-31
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
| Plain tests: the seven kinds of file and each refusal, which pieces are which tool, wear and its states, what causes and symptoms add up to, the rules of mending, what is taken off a blow, what a body has after a reload, the sync, where a layered item's sides and faces are cut, and pieces going between two players and two forms with a crash at every write | `node tools/suite.js gradle :haftandhelm:test` |
| Schemas: the examples in these pages, and the bad files that must be refused | `node tools/suite-schemas.js` |
| The rows below, then each fault that must fail its row | `node tools/suite.js world-faults --mod haftandhelm` |

## The test switch

`-Dhaftandhelm.test=true` adds nine test tools (`haftandhelm:test_pick` and others), three test garments (`haftandhelm:test_coat` and others), the bench `haftandhelm:test_bench`, their data from `haftandhelm_test/` in the jar, and `/haftandhelm test <row>`. A row uses a tool the way the game does, through a stand-in player (who can leave, die and come back) or a machine, or strikes a creature that wears a garment, and prints `[haftandhelm-test] <row> ok` or `FAIL` and what was wrong. It is off in every other world.

- `testing/world.json`: the rows that need no other mod.
- `testing/world-faults.json`: one deliberate fault for each key and behaviour marked in `schemas/kinds.json` and `testing/behaviours.json`.
- `testing/deployer.json`: Create's Deployer breaks three blocks with a tool, and hits a pig. It needs Create's jar:

```bash
node tools/headless-test.js run --bare --extra-mod <create.jar> --extra-mod <heddle.jar> --extra-mod <stint.jar> --extra-mod <helve.jar> --extra-mod <haftandhelm.jar> --jvm-prop haftandhelm.test=true --commands suite/haftandhelm/testing/deployer.json --wait 60
```

  That run ends with exit code 0 when both rows pass. Flywheel and Ponder, which Create carries inside its jar, are in its mod list too.

## Not tested by any of these

The owner's save in a world of one's own (`level.dat`), which no server has. A real crash: rows put the bench and the player's save in the states one can leave behind (a picture too many, one missing, an older one), and do not stop the game. A bench that is blown up, moved by a machine, copied by a command, in a place not loaded or outside the world's height, or in a dimension that is gone: the rows only break one. A player with a high ping, or whose client sends a second use while the first goes on. A swing by an attacker whose weapon goes through armour in part, a garment beside another mod's armour, and a mod with a say of its own in what armour takes off. A trait whose rule reads a quale: the rows use Heddle's own rules, and the pack's rows (`prototypes/haft/commands.json`) read one of Qualia's. And what a client shows: a garment on a body, the tooltip on screen, the hand, the tool lying on the bench, the head in flight, the tooltip of a loose piece on the screen (a row asks for its lines), an item model's properties, the look of `haftandhelm:layers` and `haftandhelm:pieces` (the tests cover where a flat item is cut and which pieces have flown, not what `LayeredItem` and `PiecesItem` make of that), and the files as they arrive over a real connection.
