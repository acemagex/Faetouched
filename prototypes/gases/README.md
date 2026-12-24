# Gases (B-034): specs and stub tests

The design notes and the stub test for the gas system described in [Gases](../../knowledge/gameplay/gases/index.md). The game
never loads anything here.

- `specs/`: the build specs in order (`gases-spec.md` to `gases-spec-5.md`), the quest-gas design (`design.md`, adopted as
  [quest-gases](../../knowledge/archive/proposals/quest-gases.md)) and the later ones (`spec-sculk.md`, `spec-drift.md`,
  `spec-top-split.md`, `spec-rig-signs.md`, `spec-bleach-replace-jade.md`, `spec-fans-pumps.md`: fans, nozzles and gas
  filters, built 2026-11-20).
- `tests/sim-test5.js`: runs the real server script against the real startup script on a faked level (Java collections and
  Minecraft objects stubbed, kept to what KubeJS scripts can actually call):
  `node sim-test5.js <path to server_scripts/faetouched_gases.js> <path to startup_scripts/faetouched_gases.js>`.
  Set `SEED=<n>` for other random sequences; run several before trusting a chance-based check.
  The two scripts must sit in a kubejs folder (theirs or a copy with `assets/faetouched/` and
  `startup_scripts/faetouched_metals.js` beside them): the condensates block reads those, and with scripts copied anywhere
  else the run stops there with a `path` TypeError, after about 534 checks (builder-drift, 2026-11-20).
  Its last two blocks are the drift checks (`spec-drift.md`, with the split of `spec-top-split.md`) and the ceiling checks
  (`spec-top-split.md`: the world's top, which the stub level gives through `getMaxBuildHeight()`; `makeLevel` takes
  `dim` for a dimension's name). The main copy's rising gases keep a test ceiling of Y 10 (a number); the ceiling block
  loads fresh copies with the startup table's own `'top'`, kept in `TABLE_CEILING` before the test ceiling replaces it.
  The stub also fakes the vanilla classes of the sculk vibration call (`GameEvent`, `GameEvent$Context`, `Vec3`) and
  records `GameEventDispatcher.post` calls in `level.events` (`level.gameEvent` throws); the block before the drift checks is the sculk checks (`spec-sculk.md`).
  The rig's signs (`spec-rig-signs.md`) come next, and the last block is the fans (`spec-fans-pumps.md`, every check named
  `fans:`): a fake `EncasedFanBlockEntity` (`getSpeed`, `getMaxDistance`, a live `airCurrent` cut by the stub's own flow
  limit) in the level's `bes` map, which `getBlockEntity`, `hasChunkAt` and `getChunkAt(...).getBlockEntities()` read, and
  fake item stacks and players for the filters (`makeStack`, `makeTag`, `mkFilterPlayer`). Gas near a fan placed with
  `addFan` is woken by the placement (rule E), as in game, so a case that needs it dormant sets it more than 4 cells away. The stub server (`rigServer`) reads every summon's compound as
  1.21.1 does (`snbtParse`: brigadier's quoting rules, so a bad escape fails the summon and no entity appears), then the text
  with `JSON.parse`, and keeps both kinds of failure in `server.errors`. `SIGNS_OUT=<file>` writes every chamber's sign there.
- `tests/control-par.js` (parallel) and `control.js` (serial): build broken copies of the scripts from the
  `mutants-*.js` lists (`mutants-sculk.js` holds the vibration ones, `mutants-drift.js` the drift ones, `mutants-top.js` the
  ceiling and split ones, `mutants-signs.js` the rig sign ones, `mutants-bleach.js` the bleaching, replaceable cloud, tank and
  sign-fix ones, `mutants-fans.js` the fan, nozzle and filter ones) and check each fails the test. **Copy the folder
  somewhere else to run them**: they write a `mutants/` folder beside themselves. `control-par.js` loads
  `../../../tools/whole-run.js`, so a copy must sit three folders below a folder holding `tools/` (a copy in a scratch
  folder stopped with MODULE_NOT_FOUND, B-096, 2026-12-02); in a task folder of your own run it in place (`mutants/` is
  git-ignored). `control-par.js` reads `LAST=<n>` (only the
  last n mutants) and `WORKERS=<n>` (the parallelism) (the full control of 410 mutants took 40 minutes on 10 workers,
  2026-11-20; of 430 with the sign mutants, 38 minutes, 2026-11-20; of 442 with the bleach mutants, about 48 minutes,
  2026-11-20).
- The `sky_shade` checks read the live `reference/dumps/` (`block.txt`, `full/tags.txt`; set `FAETOUCHED_ROOT` to read
  another copy): a refresh by another session with new stained glass failed one of them on every run until the sky_shade check was changed to expect only what the glass tags reach (2026-11-20), the control's
  included, so a mutant that expects that check proves nothing until rerun against a fixed copy (builder-topsplit,
  2026-11-20: the committed dumps, put in a scratch root with `git show HEAD:<path>`).
- **A check that reads the script's own table can't catch a mutant of that table**: the copy changes the table and the check's
  expectation together, so both agree. `rig signs: every reaction ... names its gas` reads the server script's rule-number map,
  so the sign-rule-number copy (R20 numbered 21) passes it and only the checks that compare against the startup table's comments
  or a fixed string catch it (review of spec-rig-signs, 2026-11-20). Give a table mutant at least one expectation fixed in the
  test itself (a literal, the startup table, the dumps).
- Run the controls from a copy laid out as a kubejs folder: the copied `tests/` beside `kubejs/server_scripts/`,
  `kubejs/startup_scripts/` (with `faetouched_metals.js`) and `kubejs/assets/faetouched/`. Pointed at script copies anywhere
  else, every copy stops at the condensates block with a `path` TypeError, and copies whose checks come later look missed (the
  sign-fix copies did, 2026-11-20).

- `traces/`: recordings of the live engine under fixed seeds, for the Java port to match ([its README](traces/README.md)). It loads
  the stub from `tests/sim-test5.js` up to the line `// ===== First-slice tests`, so keep that line.

The stub can't prove a call works in game: KubeJS hides or renames some vanilla methods (see `.claude/rules/kubejs.md`),
so each new world call still needs an in-game check. The run no longer prints the "reaction cooling has a bad partner
gas condensate" line: `tests/sim-test5.js` filters that expected warning (lines 2663-2669; R-032, done 2026-11-22).
