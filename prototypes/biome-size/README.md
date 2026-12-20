# Biome size field: prototype (B-031, step 2)

The spec and test plan for step 2 of [Biome distribution](../../knowledge/proposals/biome-distribution.md): biome patches from small to massive on a bell curve, by wrapping the overworld noise router's climate fields so the biome source reads the climate noise at several scales, blended by a slow "size field". The game never loads this folder; a test copies one variant into `minecraft/kubejs/data/` for one new world, then takes it out.

Facts come from [the jar research](../../reference/research/2026-11-19-biome-size-field.md) ([C] there means read in a jar); nothing here has run in game.

## The analyst's check (2026-11-19): build with changes, after the author restates "massive"

An analyst ported vanilla's noise to Node (constants checked against the client jar), used the pack's noise parameters and Terralith's real list of 1,699 surface entries, and measured the maps with `tools/biome-patches.js`; calibrated against the real baseline (simulated 361-373 blocks typical with region cells, the game 369). Its scratch is in the session's scratchpad (`analyst-sizefield/out/results.txt`, 55 runs). What it found, superseding the design below where they differ:

- **Four times the width isn't reachable with terrain untouched.** The multi-noise lookup also reads continentalness, which can't be wrapped without breaking coasts. Measured typical-width gains: wrapping temperature and humidity (A) **1.7-1.8x**; "protected B" (also weirdness and erosion, see below) **2.1x**; at `xz_scale` 0.03125 instead of 0.0625, A 2.2x and protected B **3.0x**; the ceiling at any scale about **3.2x**. Wrapping continentalness too would give 2.9-3.5x and is ruled out. The fine branch gives 0.6-0.7x, not 0.5x.
- **Regions cut it further:** TerraBlender cells are 1,024 blocks at `overworld_region_size = 4` (4,096 at 6, the config's maximum); Lithostitched's region cells, which Regions Unexplored places every biome by, are about 500 blocks (frequency 0.002). At 1,024-block cells the broad gain falls to 1.35x (A) and 1.53x (protected B); at 4,096, 1.56x and 1.98x. So a world of its own should test enlarged regions (size 6, Lithostitched's region noise at 0.0005).
- **Protected B:** wraps temperature, humidity, weirdness and erosion, but reads the originals where the original weirdness is within 0.05 of 0 (river valleys) or the original erosion is at most -0.2225, and keeps the blended values out of those ranges elsewhere (all `range_choice`). It keeps A's low mismatch between biome and terrain (river biome on dry land 0%, valleys losing their river 0.8-1.1%, mountain biomes off mountains 0%), where plain B put river biomes on 8.8% of dry land; it also leaves the aquifer alone, which reads the router's erosion.
- **The size field's real spread:** sd 0.309 (0.293-0.313 by seed), near-Gaussian. The first guesses gave about 15% massive, not 26%. With a blend width of 0.1: 26% of land at `S_big` 0.155, 20% at 0.221, 16% at 0.269, 11% at 0.343; small 2% at `S_small` -0.59. `firstOctave -11` is right (massive cores 3.8-5.1k blocks across).
- **Small is already met:** 19.4% of floor-clearing patches in the baseline are under 185 blocks, so **the fine branch stays out of the first worlds** (it drove thin land to 72-74%).
- **Decorrelate the scales:** near spawn the three reads see almost the same coordinates (correlation up to 0.95 within 500 blocks), so the spread compensation over-expands there; offset the broad and fine reads' shifts by +-10,000 blocks, and feed the compensation spline the clamped weight.
- **Measure by zone, away from spawn:** record `S` per survey sample and report each zone's land share, typical width and thin share; an 8,000-block square sees 0-65% massive by chance, so shares need an S-only sampler over 32,000+ blocks; survey squares at least 5,000 blocks from spawn (79% of the 8,000-block square at spawn is inside the correlated zone). Measure cost with Chunky on a fixed square, not by the survey's time.
- **Test worlds, in order:** W0 control (only the noise file; S-only sampler; zone surveys), W1 enlarged regions (the new control), W2 A at 0.0625, W3 protected B at 0.0625, W4 protected B at 0.03125 if W3 falls short.
- **The author's call first:** "massive" is about 3x the typical width (the author, 2026-11-19), so the target is protected B at 0.03125 with enlarged regions; and massive covers **about a quarter of the land** (the author, 2026-11-19: `S_big` 0.155, blend width 0.1), not the count reading. The question was and whether to keep "1 in 50 by count" (the massive zone then needs 11-16% of land) or "about a quarter of the land" (massive then about 1 in 18 to 1 in 28 patches).

## Build (2026-11-19)

[`build.js`](build.js) writes each test world's files from the analyst's design (it supersedes the file names under "The design" below: the noise is `faetouched:size_test_field` and every file sits under a `size_test` path). `node prototypes/biome-size/build.js --help` prints its full header: the definitions, the quoted Terralith file it copies, and every option.

```
node prototypes/biome-size/build.js <variant> [--scale 0.03125] [--sbig 0.155] [--w 0.1] [--install | --uninstall | --out <dir>] [--check]
```

| Variant | What it adds | Purpose |
|---|---|---|
| `W0` | the noise `faetouched:size_test_field` and `faetouched:size_test/s` only | control: the noise loads, and the surveys record S |
| `W1` | W0, Lithostitched's overworld region noise at frequency 0.0005 (was 0.002), TerraBlender `overworld_region_size` 6 (was 4; 6 is its maximum) | enlarged regions: the control for A and PB |
| `A` | W1, wraps of the router's `temperature` and `vegetation` | the simple version |
| `PB` | W1, wraps of `temperature`, `vegetation`, `ridges` and `erosion`, with the river and low-erosion protection | the target, at `--scale 0.03125` |

Defaults are the author's (2026-11-19): broad reads at `xz_scale` 0.03125, `S_big` 0.155, blend width 0.1 (massive about a quarter of the land). No fine branch, and continentalness and depth are never wrapped. `--scale 0.0625` gives the analyst's W2 (A) and W3 (PB) worlds.

- `--install` checks the variant, writes it into `minecraft/kubejs/data/` and records every file it wrote, the folders it made and TerraBlender's old value in `prototypes/biome-size/.installed.json`. It refuses if a variant is already installed or any `size_test` file is already there.
- `--uninstall` moves exactly those files and the emptied folders to the Recycle Bin (`tools/recycle.ps1`), puts `overworld_region_size` back (only if it still holds the 6 the install set), and recycles the manifest.
- `--out <dir>` writes a variant into a folder instead, and `--check` validates one (every file parses, every `faetouched:size_test/*` reference is a generated file, nothing lies outside the `size_test` paths, only known types and fields, no reference loops, the region override equals Lithostitched's own file but for its frequency).
- Git: `.gitignore` keeps `minecraft/kubejs/data/faetouched/**/size_test*` and the region override out of git, and `prototypes/biome-size/.gitignore` the manifest. `minecraft/config/terrablender.toml` **is** tracked; with the permanent copy in the pack it holds 6 and is committed that way, and a W1 install leaves it at 6.
- **While a variant is installed, open no other world.** The wraps and TerraBlender's region size apply to every world the game loads, so an old world would grow new chunks with different biome borders.

### The permanent copy (2026-11-20)

The author kept variant PC, so it is pack content now: `node prototypes/biome-size/build.js PC --permanent` wrote it into `minecraft/kubejs/data/` under permanent names, tracked in git:

- the noise `faetouched:size_field` (`data/faetouched/worldgen/noise/size_field.json`);
- the density functions `faetouched:size/<name>` (`data/faetouched/worldgen/density_function/size/`: `s`, `t_big`, `comp`, the five broad reads and `base_erosion_broad`, `base_continents_broad`);
- five router wraps, `data/faetouched/lithostitched/worldgen_modifier/size_<field>.json` (temperature, vegetation, ridges, erosion, continents);
- TerraBlender `overworld_region_size` 6 in `minecraft/config/terrablender.toml`.

No Lithostitched region override (Claude's call, from the headless PB-r02 diagnostic: it only reshuffles Regions Unexplored's biomes slightly), so Lithostitched's region noise stays at its own 0.002. Thresholds are the tested defaults (`--scale 0.03125 --sbig 0.155 --w 0.1`). The files are vanilla density function types only, besides `lithostitched:wrap_noise_router` and `lithostitched:wrapped_marker`.

- `build.js --permanent --check` validates the files on disk (same rules as the test check with the permanent names, no `lithostitched:mix`, equal to what `--permanent` writes, region size 6); `build.js --permanent --remove` recycles them and puts the region size back to 4.
- `zz_biome_patches.js` reads S from `faetouched:size_field`, or from a test variant's `faetouched:size_test_field` when the permanent copy is out; the reports name the noise read (`sNoise`, `noise`).
- **The ID moves the zones:** Minecraft seeds each noise from its ID, so on the same seed `faetouched:size_field` puts the massive zones elsewhere than the test installs' `size_test_field` did (the PC the author tried). Surveys of the permanent copy need new centres from `/biome size`; the 2026-11-20 runs' centres and the `/biome share` with PC (taken on the test install, with the region override) don't carry over exactly.
- **Tests beside it:** `--install` and `run-variant.js` refuse every variant with fields (A, PB, PC, T) while the permanent files exist, since they would wrap the same router targets a second time. W0 and W1 still install, but beside the permanent copy they aren't controls: the surveys read PC's noise, so W0 measures PC and W1 measures PC plus the region override. For any test, `--permanent --remove` first and `PC --permanent` again after (close the game for both).

The surveys: `/biome size [half] [step]` (defaults 32000 and 64, about a million samples, at most 4 million) reads S only, with no biome or surface lookup, and writes `minecraft/local/visualizer/biome-size.json`: the S grid, its mean, spread and percentiles, the share of samples by massive weight and by zone, and suggested survey centres. `/biome patches` adds an `s` grid beside its biomes whenever the noise is installed, and `node tools/biome-patches.js [--sbig 0.155 --w 0.1]` then reports each zone (a sample is massive if S >= `S_big` + W/2 = 0.205; a patch goes to the zone holding most of its samples): its share of land, area-weighted width, thin share and floor-clearing patches.

### Steps for each test world

In order: W0, W1, PB (the target); A and the 0.0625 worlds only if the author wants the comparisons. Close the game before installing or uninstalling.

1. Take the permanent copy out first: `node prototypes/biome-size/build.js --permanent --remove` (beside it, W0 and W1 would measure PC, and the other variants refuse to install). Then `node prototypes/biome-size/build.js W0 --install` (the variant's name instead of `W0`; add `--scale 0.0625` for a W2 or W3 world). It prints `check passed` and `installed`.
2. Launch and create a new world with the baseline's seed, **7637826658531608882** (read from `New World (17)`'s `level.dat`, 2026-11-19), typed into the Seed field, with the same world type as the baseline. Don't open `New World (17)` or any older world while a variant is installed: the wraps and the region size apply to every world the game loads.
3. At spawn, run `/biome size`. Its message gives the mean, spread and massive shares of S, and the best massive and medium survey centres. Save the file as `minecraft/local/size-tests/<variant>-size.json` (copy `minecraft/local/visualizer/biome-size.json`; the next run overwrites it).
   - **Picking the centres:** `/biome size` scores every 8,000-block square (the size `/biome patches` covers by default) on a 1,000-block lattice whose centre is at least 5,000 blocks from where it was run (a square can still reach back toward that spot; it's the centre that's kept away from spawn's correlated zone), by its share of samples in the massive zone. `candidates.massive` in the file lists the three highest, `candidates.medium` the three lowest, none overlapping; take the first of each. S depends only on the seed and the noise's ID, not the variant, so W0's centres serve every later test world (not the permanent copy, whose noise has another ID): use the same two squares each time so the worlds compare like for like. If the best massive square is under about half massive, the zones are smaller than the analyst measured: say so with the results.
4. Fly to the massive centre (`/tp @s <x> 320 <z>` in spectator or creative: the survey generates no chunks, so the height doesn't matter) and run `/biome patches` (about 4 minutes; longer if the wraps are costly: its time is in the message). In a terminal: `node tools/biome-patches.js --baseline reference/research/biome-patches-baseline-2026-11-19.json --out minecraft/local/size-tests/<variant>-massive`. Always pass `--out`: the default overwrites `reference/research/biome-patches.*`.
5. The same at the medium centre, with `--out minecraft/local/size-tests/<variant>-medium`.
6. Shots: at each centre, a few F2 screenshots from high up, and JourneyMap's map of the area if it has rendered. Name them by variant and zone.
7. Close the game and run `node prototypes/biome-size/build.js --uninstall`, then put the permanent copy back if you took it out (`node prototypes/biome-size/build.js PC --permanent`). Check `git status` shows the size-field files and `terrablender.toml` unchanged again. Keep or delete the test world as you like.

Then judge the variant by zone against W1: the massive zone's area-weighted width against the medium zone's (target about 3x), its land share (target about 26% of land), thin land, river biomes on dry land and mountain biomes off mountains (by eye, from the shots), and the survey's run time. Cost properly measured is Chunky on one fixed square in each world (the analyst's advice; not scripted here).

### Headless runs (2026-11-20)

The same tests can run on the headless dedicated server ([`tools/headless-test.js`](../../tools/headless-test.js), see [the research note](../../reference/research/2026-11-13-headless-server.md)) instead of the game client. The runner itself leaves the pack folder and installed files alone, but a variant with fields needs the permanent copy out before the run and back after it (the first and last lines here; close the game for both):

```
node prototypes/biome-size/build.js --permanent --remove
node prototypes/biome-size/run-variant.js PB --region-freq 0.00025 --centres "8000,12000;-13000,-28000" --seed 7637826658531608882 --timeout 90
node prototypes/biome-size/build.js PC --permanent
```

`run-variant.js <variant> [--scale ..] [--sbig ..] [--w ..] [--region-freq ..] [--centres "x,z;x,z"] [--seed ..] [--timeout <min>] [--tag ..] [--dry-run]` (`--help` prints all of it) builds the variant with `build.js --out` into a temporary overlay (`kubejs/data/...`, plus `config-edits.json` setting `overworld_region_size = 6` for W1, A and PB), writes the console commands (`biomesize`, then `execute positioned X 320 Z run biomepatches` per centre), runs the headless tool with the full pack (`--tier full`), collects `biome-*.json` into `minecraft/local/size-tests/<variant>-<tag>/` (git-ignored) and runs `tools/biome-patches.js` on each survey with the 2026-11-19 baseline, into `patches-<x>_<z>/` beside them (one folder per centre, since the tool always writes `biome-patches.json` and `.md`), printing each zone's width and thin share and the size survey's best massive and medium centres. Without `--centres` only `/biome size` runs: use its centres for the next run (S depends only on the seed and the noise's ID, so W0's serve every test variant). Variants with fields run only with the permanent copy out, as in the example; always put it back after (`PC --permanent`), or the next game session generates chunks without the size field. `--dry-run` builds the overlay and commands in a temp folder, prints everything and starts nothing: check it first.

What it needs:

- **No Minecraft client running.** The machine's memory is tight (the client takes 12 GB, the server 6); `headless-test.js` refuses to start while a client of this pack is up (`--allow-client` overrides, which this script does not pass).
- **The scratch server** in `~/faetouched-headless` (`node tools/headless-test.js setup`, done 2026-11-13), the jars in `minecraft/mods`, and the baseline `reference/research/biome-patches-baseline-2026-11-19.json`.
- **The Minecraft EULA** accepted for that scratch server: item 12's session of the Fable week wrote it on 2026-11-13 without asking first, and the author kept it ([the review](../../reference/research/2026-11-13-fable-week-review.md)). `server/eula.txt` reads `eula=true`; the script refuses if it doesn't, never passes `--accept-eula` and never writes an acceptance.
- Time: about a minute to start, `/biome size` (about a million samples), then each `/biome patches` (about 4 minutes or more in the client; the server thread is busy meanwhile, and `max-tick-time` is off). The overall `--timeout` (default 90) must cover all of it.

Cheaper runs (2026-11-21): the tool pins other sessions' uncommitted changes to HEAD by default (`--use-working <path>` for a file the run tests), and the testing loop playbook's "Headless server runs" (`knowledge/playbooks/testing-loop.md`) says when the quick surface check (`biomeshare 20000`) is enough, which tier to use and when to time. The size surveys here are distribution decisions, so they keep their full radius.

The headless server is not the client: it runs the pack without the client-only mods, in a world made new each run from `--seed`, and the surveys are called as a console command, so what was checked in the client (the zz_biome_patches messages, the cost of the wraps with the client's other load) can differ. The commands' log lines (`[biomesize]`, `[biomepatches]`) are what the runner waits for; a refusal (`No size field`, `Too many samples`), an unknown command, or a script error inside a command (which a dedicated server reports as "An unexpected error occurred trying to execute that command") ends the run at once.

### Not confirmed until the first world

- That a noise and density functions under `kubejs/data` load and that `lithostitched:wrap_noise_router` accepts the inline wrappers (W0 shows the noise; `/biome size` says "No size field" if it didn't load).
- That a `kubejs/data` copy of `data/lithostitched/lithostitched/fast_noise_config/region/overworld.json` overrides the jar's (it is a datapack registry in Lithostitched 1.8.1; which source wins wasn't read).
- ~~The `lithostitched:` prefix of `mix`~~: confirmed by the reviewer (2026-11-19): "mix" is registered in the same array as "wrapped_marker" in `LithostitchedBuiltInRegistries`, and its codec fields are `input`, `argument1`, `argument2`.
- That `/biome size` and `/biome patches` can call `RandomState.getOrCreateNoise` and `NormalNoise.getValue` from KubeJS: both are in 1.21.1 (Lithostitched's `NoiseSlopePlacement` calls them), but scripts were only stub-tested; a failure drops S and says so. Reading S at (x/4, 0, z/4) leaves out the few-block shift the density function adds.
- The cost of the wraps, and how far the broad read's offset (10,000 noise units, which at `xz_scale` 0.03125 is 320,000 blocks) decorrelates it in practice.

## What the jars settle

- **Wrapping a router field changes biomes only.** Terralith's noise settings point each router field at `minecraft:overworld/noise_router/<field>`; the terrain reads the registered functions (`overworld/continents`, `erosion`, `ridges`, `offset`...), never the router fields. So `lithostitched:wrap_noise_router` on `temperature`, `vegetation`, `erosion` or `ridges` moves biome borders and leaves the land as it is. **Never** `wrap_density_function` on the registered functions: that would change terrain.
- **The format:** `data/faetouched/lithostitched/worldgen_modifier/<name>.json` with `type: lithostitched:wrap_noise_router`, `dimension: minecraft:overworld`, `target`, `priority`, `wrapper_function`; `{"type": "lithostitched:wrapped_marker"}` stands for the original field. Lower priority is inner. Underground Rivers wraps `vegetation` at priority 2000 (+0.25 underground in river zones), so ours uses **1000**, inside it.
- **The blend:** `lithostitched:mix` (`input`, `argument1`, `argument2`): the input is clamped to 0..1 and the result is `a1*(1-t) + a2*t`.
- **The climate functions today:** `overworld/temperature` and `overworld/vegetation` are `flat_cache(shifted_noise)` of the noises `minecraft:temperature` and `minecraft:vegetation` at `xz_scale` 0.25 (Terralith's noise parameters); `overworld/ridges` is `flat_cache(shifted_noise minecraft:ridge, 0.25)`; `overworld/erosion` is a `range_choice` on continentalness over `base_erosion` (`shifted_noise minecraft:erosion, 0.25`).
- **Limits:**
  - TerraBlender picks its regions (BOP's, BWG's, the vanilla one Terralith fills) from its own grid, about 1,000 blocks a cell at `overworld_region_size = 4`, so region borders don't move and can cut a massive patch.
  - Temperature and humidity set only about 45% of biome borders (a rough estimate from Terralith's list); erosion, weirdness (ridges) and continentalness set the rest.

## The design

**The size field `S`:** a new noise `faetouched:size_field` (`data/faetouched/worldgen/noise/size_field.json`), read through `shifted_noise` like the climate, slow enough that an 8,000-block survey sees several zones: `firstOctave -11` at `xz_scale 0.25` (a wavelength of roughly 8,000 blocks; the climate's is about 4,000), amplitudes `[1, 1]`. Its values cluster near 0: the bell curve.

**Three versions of each wrapped field**, all reading the same noise:

| Version | `xz_scale` | Patches |
|---|---|---|
| fine | 0.5 | about half today's width |
| normal | 0.25 (the wrapped original) | today's (typical 369 blocks) |
| broad | 0.0625 | about four times today's width (about 1,500 blocks) |

**Two weights from `S`:** `t_big = clamp((S - S_big) / W)` and `t_small = clamp((S_small - S) / W)`, built with vanilla `add`, `mul` and `clamp`. The wrapped field is

`mix(t_small, mix(t_big, normal, broad), fine)`

so where `S` is middling the field is today's; above `S_big` it fades to broad; below `S_small` to fine.

**Starting thresholds**, from the author's targets turned into land: with small patches a quarter of the typical area and massive sixteen times it, "1 in 10 small, 1 in 50 massive" by count means about **2% of land in the small zone and 26% in the massive zone**, the rest medium. Read off the noise's spread in the first test world and tuned by survey; the first guess is `S_big = 0.25`, `S_small = -0.55`, `W = 0.15`.

**Keeping the climate's spread:** blending two values that don't move together narrows their spread in the blend zone (the average of two independent values has about 0.7 of the spread), which would favour middle-climate biomes along the zone edges. Each `mix` result is multiplied by `1 / sqrt((1-t)^2 + t^2)`, written as a vanilla `spline` on `t` (1 at t = 0 and 1, about 1.41 at 0.5).

**Caching:** the whole wrapper sits in `flat_cache`; whether that makes biome lookups cheaper wasn't confirmed, so the survey's run time is the measure (today 237 s for 251,001 samples).

## Variants to test

| Variant | Wraps | Expected | Risk |
|---|---|---|---|
| **A** | `temperature`, `vegetation` | Borders set by temperature and humidity resize; terrain still matches every biome | Only about half the borders resize; the weirdness-sliced Twilight biomes stay stringy |
| **B** | A plus `ridges` and `erosion` (copies of `overworld/ridges` and of `overworld/erosion` with its `base_erosion` at the three scales) | Nearly all borders resize | Biomes and terrain come apart: a peak or slope biome can sit on flat ground, a plains biome on a hill, since the terrain still reads the originals |

`continents` is never wrapped: oceans and coasts would stop matching the land. `depth` is never wrapped: it carries the terrain's height.

## Test plan

1. Copy one variant into `minecraft/kubejs/data/faetouched/` (its `worldgen/noise/`, `worldgen/density_function/size/` and `lithostitched/worldgen_modifier/` files) and launch.
2. Create a new world with the baseline's seed (7637826658531608882; see "Build" for why not to reopen the old world), stand at spawn, run `/biome patches` (about 4 minutes, longer if the wrap is costly), and take shots of a few zones.
3. `node tools/biome-patches.js --baseline reference/research/biome-patches-baseline-2026-11-19.json` reports the width bands and the share of patches at least 3 and 4 times the baseline width.
4. Judge by the land share in each width band against the targets (small zone about 2%, massive about 26%), the thin-land share against the baseline's 54%, the run time, and the shots. Then take the files out again, or keep them for the next variant.

## Not confirmed before the first run

- That a datapack noise (`worldgen/noise/size_field.json`) under `kubejs/data` is picked up by the noise router.
- ~~The `lithostitched:` prefix for `mix`~~: confirmed (see "Build").
- `wrap_noise_router`'s default priority (ours sets 1000 explicitly).
- The noise's real spread, which sets the thresholds.
- The cost.
