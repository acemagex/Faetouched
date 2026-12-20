# Spike tier C: check C1 (B-092)

> **Retired (B-201, 2026-12-16), on the author's word ("I assume the spike jar is a deprecated file? If so, remove it.").** The test mod, `tools/spike.js`, `startup_scripts/spike_c1.js`, the C1 test, module `C` and the `spike-c` gate are gone; the code is in git at commit `b58b9824` (the last change to `suite/spike/`; it stays in every commit before this branch merges). Module B and its gate file (`minecraft/local/spike.json`, `spike_tier_b.js`, `mbd2/machines/spike_machine.json`) stay: tier B needs no jar. The text below is the record of what was built.

Tier C of the systems suite's spike (`knowledge/proposals/systems-suite-spike.md`, "Tier C, cut by the same rules") was cut to one buildable check. **C1: can a KubeJS startup script register a block whose class, with a block entity, comes from a Java mod, so that the block places, holds an item, saves and reloads, in single-player and on a dedicated server?** It is one automatic test in the test world (`prototypes/test-world/README.md`), with a throwaway Java mod standing in for the suite's library.

## The pieces

- **The test mod**, `suite/spike/` (mod ID `faetouched_spike`, a Gradle project set up as `fixes/` is): `SpikeBlock` (a `BaseEntityBlock`), `SpikeBlockEntity` (holds one item stack, saves it under `item`, counts its loads from saved data) and the mod class, which registers only the block entity type `spike_c1`. The type's valid blocks are every `SpikeBlock` in the block registry when the type is built: blocks are registered before block entity types, so the script's block is there by then. The mod registers no block and no item. No mixins, client code, config, recipes or art.
- **The startup script**, `minecraft/kubejs/startup_scripts/spike_c1.js`: inside `if (Platform.isLoaded('faetouched_spike'))`, `StartupEvents.registry('block', e => e.createCustom('faetouched:spike_c1_block', () => new SpikeBlock(Properties.of().strength(1.0))))`. With the mod absent it touches nothing.
- **The test**, `minecraft/kubejs/server_scripts/test_world/tests/c1_script_block_from_mod_class.js`, module `C` in `modules.js` (on). It requires the gate `spike-c`, which `twGateOpen` in `runner.js` opens while the mod is loaded (one line added there).
- **The tools**: `node tools/spike.js check|install|remove|status` builds and reads the jar and copies it into, or recycles it from, the main folder's `minecraft/mods/`; `node tools/headless-test.js run --test-world <ids>` runs test world tests on the headless server (B-092 added the option; `knowledge/playbooks/testing-loop.md`, "Headless server runs").

## Switching it on and off

- **On:** `node tools/spike.js check`, then `node tools/spike.js install` (with the game closed), restart the game, and in a "Faetouched Test" world type `/test start` (module C is on, so a plain run is C1 alone) or `/test start C1`.
- **Off:** `node tools/spike.js remove` (with the game closed), restart. The test then says `skipped: gate off: spike-c`, the block is not registered, and the startup script logs nothing. A test world saved with the block in it would load with it gone; C1 removes its block at the end of a run, so none is left.

Installing adds exactly one file, `minecraft/mods/faetouched_spike-0.1.0.jar` (git-ignored, like every jar). It does not run `tools/modlist.ps1`, the dumps or `tools/mod-meta.ps1`, so nothing in `reference/` or `knowledge/mods/` changes; removing recycles the jar and restores the folder as it was.

## What the test reports

Four rows, in order; a setup fault is `error`:

| Row | What it reads |
|---|---|
| the block and its block entity type | `faetouched:spike_c1_block` is in the block registry, the placed block is the mod's `SpikeBlock`, the type was built with that many `SpikeBlock`s and `isValid` accepts the placed state |
| placed by script, it has a block entity of the mod's class | `setblock`, then the block entity is a `SpikeBlockEntity` |
| one marked raw iron put in is read back | `setItem` of one raw iron with `custom_data {spike:1}`, read back with `getItem` |
| it survives the game's own chunk save and load | the block sits alone in lab chunk (0, 256), at x 8, z 4104, held by a forceload while it is set up; the forceload is removed, the test waits until the server has saved and evicted the chunk (the old block entity is marked removed, which the chunk map does only after saving; ceiling 60 s, then `error`), runs `save-all flush`, adds the forceload again and reads the new block entity: a new object filled from saved data (its loads counter), holding the raw iron and its mark |

`data` holds what each step saw (registry, type count, the reloaded entity's item, mark and loads, ticks). A forceload left by a run cut off mid-way is removed at the next load (its restore list).

## Results

**C1 passes on a headless dedicated server** (2026-12-01, `tools/headless-test.js --test-world C1` with the jar as `--extra-mod`, run `2026-12-01T230321Z`, flat, test tier). All four rows passed in 6 ticks (0.3 s): the block was in the registry as the mod's `SpikeBlock`; the mod's type was built with 1 `SpikeBlock` and accepted the placed state; the placed block had a `SpikeBlockEntity`; the marked raw iron read back as `{id: raw_iron, count: 1, mark: 1}`; the chunk unloaded 2 ticks after its forceload was removed (the old block entity object `isRemoved`), loaded again 2 ticks after it was added back, and the block entity there was a new object filled from saved data once, holding the raw iron with its mark. The log has `[spike] faetouched_spike: block entity type built for 1 SpikeBlock(s)` after KubeJS's registration line, which confirms the order the code reads gave. KubeJS: 0 errors.

**The control, with the jar out** (run `2026-12-01T230522Z`): C1 said `skipped` ("gate off: spike-c"), the startup script loaded and logged nothing, KubeJS had 0 errors, and the server log had the same 53 ERROR lines as with the jar (none naming the spike). The headless tool's ID check then lists `faetouched:spike_c1_block` as not resolved (26 became 27), as it already lists tier B's gated IDs: expected while the jar is out.

Both runs' other failures were there before this task: tier B's gated recipes and IDs, the treehouse village's unbuilt templates, `entityjs:mob`, and six client classes asked for by other mods.

**Single player, first run** (the author, 2026-12-01, run `2026-12-01T23-20-58-250Z`): rows 1 to 3 passed; the reload row said `error` ("not filled from saved data (new object: false, loads: 0)"): the test took `getChunkNow` going null as the unload, asked for the chunk again 2 ticks later and got the same block entity back, unsaved. Read in NeoForge 21.1.265's `ChunkMap` (javap): a dropped chunk waits in `pendingUnloads` until its unload task runs (`processUnloads` drains that queue only while the tick has time to spare), and a request before then reuses the same holder; the task saves the chunk, then `ServerLevel.unload` calls `LevelChunk.clearAllBlockEntities`, which marks each block entity removed. On the dedicated server the task had run within the 2 ticks; on the integrated server it had not. The test now waits for the old block entity's `isRemoved()` (and the chunk gone) before reloading, with a 60 s ceiling that ends in `error`. The rest was clean: the block registered with 0 script errors, the type was built for 1 `SpikeBlock`, and the only complaint was the expected missing model for `faetouched:spike_c1_block`.

## Everything to remove when the spike ends

Files:
- `suite/spike/` (the whole folder; its `build/` and `.gradle/` are git-ignored) and its three lines in `.gitignore`
- `tools/spike.js`
- `minecraft/kubejs/startup_scripts/spike_c1.js`
- `minecraft/kubejs/server_scripts/test_world/tests/c1_script_block_from_mod_class.js`
- module `C`'s line in `minecraft/kubejs/server_scripts/test_world/modules.js`
- in `runner.js`, the `spike-c` line of `twGateOpen` and its comment
- this note
- the jar in the author's instance: `node tools/spike.js remove`
- `tools/headless-test.js --test-world` stays: later tiers need it

IDs: `faetouched:spike_c1_block` in `reference/dumps/extra-ids.txt` (under the B-092 comment). The mod's block entity type (`spike_c1` in the mod's own namespace) is never written in a pack file. A test world's saved data holds the key `faetouched_testworld_c1_forceload` only while C1 runs.
