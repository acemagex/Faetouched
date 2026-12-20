# Spike tier B: four automatic tests (B-089)

Tier B of the systems suite's spike (`knowledge/proposals/systems-suite-spike.md`, "Tier B, cut by the three rules"): four tests in the test world (`prototypes/test-world/README.md`). They need a few things registered at startup, so they sit behind a gate file and are off in normal play.

## Switching it on

1. Create the file `minecraft/local/spike.json` with the text `{"on": true}` (any content opens the gate; the folder is git-ignored: never commit it).
2. In the main folder, run `node tools/mbd2-gen.js`. With the gate file in place it writes the test machine's file, `minecraft/ldlib2/assets/mbd2/machine/spike_machine.sm` (git-ignored); without it, it skips the spec.
3. Restart the game. Startup scripts and Multiblocked2's machine files are read only at launch, so the recipe type and the machine exist only after a restart.
4. In a "Faetouched Test" world, type `/test start` (all tests, tier A's included) or `/test start B1,B2,B4,B5`.

## Switching it off

Recycle `minecraft/local/spike.json` and `minecraft/ldlib2/assets/mbd2/machine/spike_machine.sm` with `tools/recycle.ps1`, then restart. The tests then say "skipped: gate off: spike-b". A world saved with the machine in it loads with the block gone (the game turns an unknown block to air and logs it).

**The generator follows the gate.** The spec carries `"gate": "local/spike.json"`, so `node tools/mbd2-gen.js` skips it while that file is missing, empty or `null` (the scripts' own rule): an ordinary run for the gas vent neither writes `spike_machine.sm` nor, with `--check`, reports it missing, and says `skipped mbd2/machines/spike_machine.json`. With the gate file in place it writes and checks it like any other spec. Recycling the gate file doesn't remove a `.sm` already written, so it is recycled too; until then each run warns that the file is still on disk.

## What each test reports

| Test | What it builds | Pass | It says `error` when |
|---|---|---|---|
| **B2** Multiblocked2 script writes the input's data on a run's outputs | The test machine (raw iron in; an iron ingot and 100 mB of water out, 10 ticks). Two runs: one raw iron marked 1, then one marked 2; the outputs are emptied between them | All four rows pass: each run's ingot and water carry that run's mark | the machine or recipe isn't registered, the input is refused, a run never ends, or the stamping script throws |
| **B1** a KubeJS callback writes data on a crafted result | Row 1: the test recipe's own assemble call, inputs marked 1 and 2. Row 2: one Create mechanical crafter, turned by a creative motor through a cogwheel, crafting one raw iron marked 2 into a chest above it | Each row's result carries its input's mark. The rows are reported apart | another recipe wins for one raw iron, the script's call throws, or the crafter never crafts |
| **B5** what a script callback costs for 300 sites | No blocks: whole rounds of 300 calls of a stand-in callback (read a mark, compute, write it back), called from Java through `ArrayList.forEach`, timed until at least 100 ms have passed | Under 0.5 ms a tick for 300 sites settling once a second; the number is reported either way | the callback ran a different number of times than the rounds need |
| **B4** a server script reads a mod's component by its ID | No blocks: a Create package made by script around three raw iron, read with `stack.get('create:package_contents')` | A non-null value that shows the three raw iron | the package carries no `create:package_contents`, so the read tells nothing |

The evidence is in the results file (`minecraft/local/test-world/<world>/latest.json`): B2's `data.runs` holds each run's output and what each machine event saw (`onBeforeRecipeWorking`'s mark, `onRecipeFinish`'s output before and after the stamp), B1's `data` each result's custom data, B5's `data` the timing, B4's `data` the value's class and text. If B2 fails, its rows say which event fired and what the output carried.

Not tested, read in code instead: what `stack.get('<id>')` does with an unknown ID (KubeJS's wrapper looks the ID up in the registry, gets null and passes it on; what `get(null)` does was not read).

## How long

With tier A, `/test start` still takes about half a minute (A7 is the slowest). Tier B alone took 2 s on the headless server: B1 2 s (its crafter crafted in 35 ticks), B2 1.6 s, B4 and B5 a tick each (B5's batch holds one tick for about 100 ms).

## The headless runs (2026-12-01)

All four tests have run on a dedicated server, by `tools/headless-test.js` with the pack from this task's folder. That tool's world is a normal one with no `faetouched:testlab`, so the run's overlay added the dimension with a datapack in `world/datapacks/` (the preset's own `faetouched:testlab` entry as `data/faetouched/dimension/testlab.json`), with the gate file and the generated machine file, and `/test start B1,B2,B4,B5` went in as a console command. (The overlay also needs the pack's `ldlib2/assets/mbd2/create_machine/` files, which the tool doesn't copy: without them the gas vent's recipe fails and KubeJS reports an error.)

- **Run 1:** B2, B4 and B5 passed. B1 was an error twice, both faults of the script: KubeJS discards a `modifyRecipeResult` handler's return value (`EventHandlerContainer.handle` pops it), so `assemble` gave null; and a mechanical crafter has no shaft, so a motor at its back left it at 0 RPM. Fixed in 171de43: `event.success(out)`, and a cogwheel beside the crafter.
- **Run 2:** all four passed. B2: both runs' ingot and water carried their own run's mark, plain before the stamp. B1: the recipe's call (marks 1 and 2) and the crafter (mark 2) each carried the input's mark. B4: a vanilla `ItemContainerContents` holding the three marked raw iron. B5: 10.9 us a call, 0.16 ms a tick for 300 sites (budget 0.5).

**Not yet seen in single player.** The runs were on a dedicated server. Single player runs the same server code, but MBD2 also posts its events to server scripts on the client thread there; the stamping script returns at once on a client level, and that guard has not run yet.

## Checks without the game

```
node prototypes/test-world/stub/tierb.js
node prototypes/test-world/stub/tierb.js --mutants
```

`tierb.js` fakes a Multiblocked2 machine and the game around the runner, the server half and the B2 and B5 tests: the gate (open, shut, unreadable), both runs stamped, and every setup fault ending as an error. `--mutants` is its control. B1 and B4 are single calls the stub can't judge; their first run in game is their check.

## Everything to remove when the spike ends

Files:
- `minecraft/kubejs/startup_scripts/spike_tier_b.js`
- `minecraft/kubejs/server_scripts/test_world/spike_tier_b.js`
- `minecraft/kubejs/server_scripts/test_world/tests/b1_crafted_result_data.js`, `b2_machine_stamps_output.js`, `b4_mod_component_by_id.js`, `b5_callback_cost.js`
- `mbd2/machines/spike_machine.json`, and its generated `minecraft/ldlib2/assets/mbd2/machine/spike_machine.sm` (untracked)
- `minecraft/local/spike.json` (untracked)
- `prototypes/test-world/stub/tierb.js`
- this note
- the generator's `gate` key (`tools/mbd2-gen.js`, its tests in `tools/test-mbd2-gen.js`) may stay: it is general, and no other spec uses it
- in `minecraft/kubejs/server_scripts/test_world/runner.js`, the `spike-b` branch of `twGateOpen` (the mutant `gates open` in `prototypes/test-world/stub/mutants.js` matches the line above it, so it keeps working)

IDs, all in `reference/dumps/extra-ids.txt` under the B-089 comment: `faetouched:spike_machine`, `faetouched:spike_run`, `faetouched:spike_b1`, `faetouched:spike_b2` (and `create:package_contents`, a real Create ID, which may stay).

The scripts also leave two keys in a test world's saved data while B2 runs, `faetouched_spike_b2_mark` and `faetouched_spike_b2_trace`; B2's cleanup removes them.
