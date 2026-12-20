# Lode

An ore mod of the systems suite (`lode`, package `dev.acemagex.lode`, version 0.2.3). Its first job is the vein
generator: each ore vein is placed whole, the first time a new chunk is complete, grown face to face into rock that encloses
it on every face, at a size the pack's data sets or not at all; no vein under its least size or over its most, none touching
another, none showing in a cave wall or under water. Every ore, its host rock and vein blocks, rarity, size and height come
from the pack's data files: Lode names no pack's content. Its second, since 0.2.0, is the dowsing rod, which points the
player to the nearest vein (measured across, so it works from the surface) of the ore it is attuned to.

| What it holds | Docs |
|---|---|
| Ore files, `data/<namespace>/lode/vein/<path>.json` (the `lode:vein` datapack registry); a JSON Schema in `schemas/` | [Data files](docs/data-formats.md) |
| The generator, on NeoForge's chunk load for a new chunk, on the server's main thread; all or nothing per vein | [Data files](docs/data-formats.md), "How a vein is placed"; [the sketch](docs/api-sketch-0.1.md), sections 3 to 5 |
| The chunk record `lode:veins` (veins placed: ore, centre, size; the mark of a placement to finish), saved with the chunk | [The sketch](docs/api-sketch-0.1.md), section 6 |
| The public api: `LodeApi.veinsIn`, `pending`, `stats` | [The sketch](docs/api-sketch-0.1.md), section 8 |
| `/lode stats` and `/lode here` (operators) | [The sketch](docs/api-sketch-0.1.md), section 9 |
| The dowsing rod `lode:dowsing_rod`, its component `lode:attunement`, rod files `data/<namespace>/lode/rod/<path>.json` (the `lode:rod` datapack registry), the payload `lode:dowse` and `/lode rod <file>` (operators) | "The dowsing rod" below; [Data files](docs/data-formats.md), "A dowsing rod's attunement" |
| The block tag `#lode:not_cover` (empty) | [Data files](docs/data-formats.md) |
| Under `-Dlode.test=true` only: test ores (a built-in datapack in the `lode_test` namespace), the rod's test files (the vein files `rod_target` and `rod_other`, never placed, and the rod files `test` and `wide`), and `/lode test run`, `/lode test check <key>` and `/lode test rod <key>`, the server rows of the suite's rule 8 | [Testing](docs/testing.md) |
| Plain tests, rule 8's rows and faults, and the pack's generation tests L1 to L3 | [Testing](docs/testing.md) |

**Public surface:** `dev.acemagex.lode.api`; everything else is internal.

**Depends on:** Heddle 0.11.0 or later (required by the suite's rule; Lode names nothing of it yet), NeoForge and
Minecraft. Both sides since 0.2.0: the rod is an item with a data component and a payload of its own, so a client
needs Lode to join a server that has it (0.1.0 was server side only).

## The dowsing rod

B-173, the author's call (2026-12-13): "Build a dowsing rod that the player holds like a map, that dynamically points to
it's attuned ore vein. For now, that's just tin. If directly over a vein, the two held rods should cross."

- **Held as a map:** in the main hand with the off hand empty, both arms are drawn in the pose vanilla gives a map held
  in both hands, at level gaze, each fist holding one L-shaped rod whose long arm points ahead, level. With something in
  the off hand, or the rod in the off hand, that hand holds one rod. Drawn by `client/RodRenderer` through NeoForge's
  `RenderHandEvent`; in third person it is a plain held item.
- **Pointing:** each rod turns about its handle toward the bearing of the vein the server names, eased, at most 90
  degrees either way; with none, they point ahead and sway a little. Nearing a vein below, they close gradually
  (0.2.2, B-191, the author: "quite abrupt when you walk over a vein"): from the rod file's `close` blocks (default 8)
  outside its `over` columns they swing inward along an S-shaped ease, and over the vein they are fully crossed.
  Between two veins they ease from one to the other (0.2.3, B-193, the author: "ease between two veins, rather than
  snapping"): the server also sends the nearest other vein, and within the rod file's `blend` blocks (default 6) of a
  tie in distance the rods point between the two, half and half at the tie. The weighting comes from where the player
  stands, so it changes continuously, with no jump when the server's chosen vein changes, and none at all with one vein
  near. On top of that the drawing eases the angles over time (as since 0.2.0), which smooths the server's 10-tick steps
  and what the blend leaves: the pair sent can still change while its second vein holds a share, when a third vein
  becomes the nearer other, when the second leaves the range or is worked out, or while the server keeps a farther vein
  (its 4-block keep) with another between; the aim then steps by up to the second's share of the angle between the
  veins, which the time ease spreads over a fraction of a second. Two veins exactly opposite at a tie point the rods at
  the server's vein. [Data files](docs/data-formats.md) has the rule.
  The angles come from `rod/RodAim`, common code the server's tests judge.
- **The server's side:** `rod/DowsingServer` checks each player holding a rod every 10 ticks, runs the rule of
  `rod/Dowsing` on the records of the loaded chunks round them, and sends `lode:dowse` when the answer changes. The rule,
  the rod file's keys and what the rod can know: [Data files](docs/data-formats.md), "A dowsing rod's attunement".
- **Placeholders,** for the author to replace. The two textures are made by `art/placeholders.mjs`, which keeps any
  texture the author has replaced: the inventory icon `src/main/resources/assets/lode/textures/item/dowsing_rod.png` and
  the held rod's `src/main/resources/assets/lode/textures/item/dowsing_rod_held.png`. The two models are written by hand
  (the script does not touch them): the inventory model `src/main/resources/assets/lode/models/item/dowsing_rod.json` and
  the rod drawn in each hand, `src/main/resources/assets/lode/models/item/dowsing_rod_held.json` (two cuboids, a handle and
  a long arm, for Blockbench). No sounds.
- **Not made here:** a recipe. Lode names no pack content, so the pack gives the rod one: Faetouched's
  `minecraft/kubejs/server_scripts/faetouched_dowsing.js` (`faetouched:lode/dowsing_rod_tin`, shapeless, two sticks and
  a tin ingot, a placeholder, the author's "89. A"). `/lode rod <file>` gives an operator a rod for any rod file.
- **A rod that finds nothing says so** (0.2.1, B-180). The bare item, as a recipe viewer or `/give` hands it out, has no
  attunement, and in 0.2.0 it only swayed, without a word: the author took one from EMI and read it as the rod failing.
  Now such a rod (not attuned, or attuned to a rod file the world does not have) says why on the action bar every two
  seconds while held, and its tooltip reads "Not attuned: finds nothing". The pack lists its tin rod beside the bare
  one in EMI (`faetouched_dowsing.js`); the bare one stays listed, since EMI applies removals after every addition and a
  removal by the item's ID would hide both (one matching only the bare stack was not found or tried).
- **What the rod thinks, in ten seconds** (0.2.1): `/lode rod` with no file prints, for the rod held, its attunement and
  rod file's numbers, how many veins of its files lie in the loaded chunks round you (in range, worked out), the vein it
  is drawn to with the distance across, the compass point, the turn from where you face and the depth, whether you
  stand over it, and what the server last sent your client; or "none in range". Since 0.2.2 "over it (fully crossed):
  yes" means your feet are within the rod file's `over` columns of the vein's centre, above it, where the rods are
  fully crossed, and a "closing" percentage says how far they have closed where you stand. Since 0.2.3 an "easing
  between" line names the second vein, each vein's share and where the rods point.

## Where later work attaches

Neither is designed or built here; both are the author's to specify (B-166).

- **Prospecting:** the record Lode keeps with each chunk, read through `LodeApi.veinsIn(chunk)` for the chunks round a
  player: each vein's ore, a block near its middle and its size. It is a record of placement: it does not know what players
  have mined since.
- **Ores for particular host materials** (a cave biome's sandstone, say): one more host line in the ore's file, ahead of
  the general one, naming that rock and its own vein block (the pack's block and texture). The first line whose host holds
  the vein's first block wins, and the vein grows only through that rock.

## The cost and the rarity, as measured

The generator runs on the server's main thread, inside the step that makes a chunk full, so its time adds to the tick in
which a chunk finishes generating: where players explore fast, that is where it would show as lag. It is timed per chunk
(`/lode stats`, `LodeApi.stats()`).

Measured on the Faetouched pack's server (test tier, without C2ME; 2,304 new chunks a run, from chunk 400, 400; the
pack's two tin ores at 20 tries a vein, B-166, 2026-12-13), on three seeds:

| Seed | Veins a chunk (0.292 intended) | Share | Mean time a chunk | Worst chunk |
|---|---|---|---|---|
| 1166 | 0.153 | 52% | 84 to 87 µs (two runs) | 7.4 to 11.8 ms |
| 2024 | 0.291 | 100% | 90 µs | 15.3 ms |
| 31337 | 0.279 | 96% | 88 µs | 31.5 ms |

- **Time:** the mean is steady near 90 µs a new chunk; the worst chunk reached **31.5 ms**, more than half of a 50 ms
  server tick, in the tick where that chunk finishes generating. What makes a chunk the worst is not measured (a chunk
  whose searches mostly fail costs the most tries, which is the likely cause). Most chunks win no roll and cost a few
  random draws; the worst case can only grow with `tries`.
- **Rarity:** the intended number (the files' `chance`: tin 1 in 6, deepslate tin 1 in 8, one vein each) was met on two
  seeds of three (96 to 100%) and about half met on the third (seed 1166's square, 52%, with the same pack and
  generator). It is not the cover rule: with `cover: 0` (veins allowed to show) the same square still gave 53%. The
  cause was measured (2026-12-13, a scratch build counting why each try failed): seed 1166's square is mostly ocean (65%
  of its biome samples; the tin band is 47% water and about 22% host rock) with Alex's Caves' Abyssal Chasm under it (40%
  of the deepslate band's samples; its rock is on no host line, and its biome, like Primordial Caves', is not in
  `#minecraft:is_overworld`). Failed starts: 2,724 tin and 1,807 deepslate tin in water, 714 deepslate tin in Alex's Caves
  rock, 427 refused for the biome; none for size and few for cover. On seed 2024, with no ocean, 99% of tin rolls and 84%
  of deepslate tin rolls placed a vein. So it is the rules working as the files set them (the old features' heights,
  hosts and biomes), not a fault. The author kept these settings (2026-12-13: "We'll keep today's settings for the
  time."), and left the shortfall as it is, those cave biomes to get ores of their own with the per-material ores
  ("85. A and C").
- **The two settings that would move it:** `tries` (more spots tried a vein: more veins, and a higher worst case per
  chunk) and `chance` (more chunks roll: more veins, the worst case per chunk unchanged, the mean higher). Smaller veins
  (`size`) would also fit more often, at the cost of the size the author chose. None of these was measured beyond 20
  tries and today's chances. Lowering `tries` is the lever on the worst chunk's time.

## Changes

- **0.2.3** (B-193): the rods ease between the vein they are drawn to and the nearest other near a tie, over the rod file's new `blend` (blocks,
  default 6; 0 as before); the closing is the greater of the two veins'; `lode:dowse` carries the second vein and
  `blend` (network format 3); `/lode rod` prints what it eases between; the server's row `lode-rod-blend` and its fault.
- **0.2.2** (B-191): the rods close gradually as the player nears a vein below, over the rod file's new `close` (blocks
  across, default 8; 0 as before); `lode:dowse` carries the file's `over` and `close` (network format 2); `/lode rod`
  prints the closing; the server's row `lode-rod-close` and its fault.
- **0.2.1** (B-180): a rod with no usable attunement says so (tooltip, action bar); `/lode rod` with no file reports
  what the held rod knows; the rods' angles worked out in common code (`rod/RodAim`) so the server's test judges them;
  the server's tests `lode test rod flow` and `lode test rod pack`.
- **0.2.0** (B-173): the dowsing rod, its data kind `lode:rod`, its component and payload, `/lode rod`; Lode needed on
  both sides.
- **0.1.0** (B-166): the vein generator, its data kind, the chunk record, the api, the commands.
