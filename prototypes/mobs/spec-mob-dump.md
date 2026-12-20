# Spec: mob catalogue, the dump mod and the Mobs tab (B-042)

The author's request (2026-11-22): research and catalogue every mob in the pack, and a visualizer tab that shows them one at a time as a 3D model the author can drag, animated with whatever the mods have built in. The author approved this plan the same day ("Yes, as planned").

## Corrections from the analyst's check (2026-11-22, built in)

The analyst checked Part 1 against the installed jars (javap; nothing run in game) and confirmed the approach: FML 4.0.45 loads a plain javac jar, both events are on the game bus, and capture into a recording `MultiBufferSource` works through Sodium 0.8.13 (one "does not support optimized vertex writing" WARN per run), Iris, ImmediatelyFast, GeckoLib 4.9.3 and Citadel 2.7.1. These points below override the text further down:

1. **Classpath** from Prism's metadata (`meta/net.minecraft/1.21.1.json`, `net.neoforged/21.1.265.json`, `org.lwjgl3/3.3.3.json`; `tools/mob-dump/classpath.js`), never a folder scan: the library folder is shared with another instance holding 1.20.1-era brigadier, guava, FML and NeoForge copies.
2. **Placing**: `moveTo` (sets the previous-position fields; `setPos` leaves them at 0) and the `...O` rotation fields, since partial tick 0 reads only those; `setInvisible(false)`.
3. **Walk step**: `update` advances the position by the speed, so "0.5 per frame at speed 1" is impossible: speed = step = 2 x (2pi / 0.6662) / 40, about 0.4716, two full cycles of the usual leg formula in 40 frames (a seamless loop); a small forward motion during walk for mods that test velocity.
4. **Paused**: ticks wait while the game is paused (GeckoLib's time stops).
5. **Name tags**: non-Mob living renderers draw one without a custom name; `RenderNameTagEvent` cancels it for the dumped entity.
6. **GeckoLib**: the two-argument resource methods first (as GeckoLib's own render), `getAnimationResourceFallbacks` recorded.
7. **Citadel** shows only in the model's class chain (`LivingEntityRenderer.getModel()`), recorded as `model`.
8. **Atlas textures** (a snow golem's pumpkin, a mooshroom's mushrooms, held items) are split by sprite, with sprite-local UVs.
9. **Draw mode** recorded per group; the viewer draws quads and triangles and leaves lines out.
10. **Null renderer** and each section's errors are caught, so the facts survive; static clips are stored as one frame (`still`); `index.json` is flushed every 50 types (`complete: false` until the end).
11. **Sizes** were about 2x low: 80 frames cost 972 bytes per vertex, so a typical mob is 0.2-1 MB, the heaviest 2-6 MB, the folder about 130-300 MB, doubled by Part 2's copy (both git-ignored).

Still unknown until the first run: multipart bosses (Hydra, Naga) may capture only the body; mods that draw into the global buffer instead of the one passed in aren't captured.

## What exists

- `minecraft/local/visualizer/entities.json` (from `zz_dump_visualizer.js`): 694 entity types with `category` and `loot_table`; 432 are not `misc` (43 of them Easy NPC presets). Some living mobs are `misc` (iron golem, villager, snow golem), so "is a mob" must be decided in game (`LivingEntity`), not by category.
- `minecraft/local/visualizer/biomes/<ns>.json`: each biome's `spawns.spawners` by category with `type`, `weight`, `minCount`, `maxCount`, after all biome modifiers.
- `minecraft/local/visualizer/loot/`: loot tables.
- Model sources, counted in the jars: GeckoLib `.geo.json` and animation files in Creeper Overhaul (27/18), Enderman Overhaul (29/15), Critters and Companions (33/28), Mowzie's (24/14), BWG (3/3), YUNG's Cave Biomes (1/1); none in vanilla, Twilight, Alex's Mobs and Alex's Caves (Citadel's Java models), Longwings, Rotten Creatures, V&V, BetterEnd, BetterNether, Regions Unexplored. Those exist only as Java code at run time.

## Part 1: the dump mod (`tools/mob-dump/`)

A one-off client-only NeoForge mod, `faetouched_mobdump`, compiled with `javac` from Prism's bundled JDK (`%APPDATA%/PrismLauncher/java/java-runtime-delta/bin/javac.exe`) against:

- `libraries/net/minecraft/client/1.21.1-20240808.144430/client-1.21.1-20240808.144430-srg.jar` (Mojang names; NeoForge 1.21.1 runs with Mojang names in production),
- `libraries/net/neoforged/neoforge/21.1.265/neoforge-21.1.265-client.jar` (patched classes, first on the classpath) and `-universal.jar`,
- every other jar under `libraries/` (brigadier, joml, FML, bus, logging).

No GeckoLib or Citadel compile dependency: GeckoLib calls go through reflection.

`tools/mob-dump/build.ps1` compiles to `tools/mob-dump/build/` (git-ignored), writes `META-INF/neoforge.mods.toml` (modLoader javafml, loaderVersion `[4,)`, `side="CLIENT"` dependency on neoforge `[21.1,)` and minecraft `[1.21.1]`), and packs `build/faetouched-mobdump.jar` with `jar.exe`. `-Install` copies it into `minecraft/mods/`; `-Remove` sends it to the Recycle Bin through `tools/recycle.ps1`. The jar is in `minecraft/mods/` only for a dump run; it never stays in the pack (the `.index` and modlist are not touched, so no modlist or dump refresh follows).

### The command

`/mobdump [filter]` registered on `RegisterClientCommandsEvent` (NeoForge game bus, client dist only). Run in any world, standing anywhere. `filter` is an optional namespace or full ID for a quick retry. It runs on the client thread, one entity type per client tick (a `ClientTickEvent.Post` queue) so the game never freezes for long, and prints progress every 50 types and a summary at the end.

For each `EntityType` in `BuiltInRegistries.ENTITY_TYPE` (filtered):

1. `type.create(mc.level)`; null or a throw -> record `{ id, error }` and go on. Not a `LivingEntity` -> record `{ id, living: false }` and go on (no geometry).
2. Place it at the player's position, `yBodyRot = yHeadRot = yRot = 0`, `xRot = 0`, `tickCount = 0`, not added to the level, never ticked.
3. **Facts**: `type.getDescription().getString()` (name), `type.getCategory()`, `type.getWidth()`/`getHeight()`, `getMaxHealth()`, and for each of `ARMOR`, `ARMOR_TOUGHNESS`, `ATTACK_DAMAGE`, `MOVEMENT_SPEED`, `FLYING_SPEED`, `FOLLOW_RANGE`, `KNOCKBACK_RESISTANCE`, `SCALE` the base value when `getAttributes().hasAttribute(...)`; `entity instanceof Mob`, `Enemy`, `Animal`, `WaterAnimal`, `FlyingMob`; `type.fireImmune()`; the renderer's class name and its superclass chain (to tell GeckoLib, Citadel and vanilla apart afterwards).
4. **Renderer**: `mc.getEntityRenderDispatcher().getRenderer(entity)`; `getTextureLocation(entity)` (catch throws).
5. **GeckoLib**: if a class in the renderer's superclass chain is named `software.bernie.geckolib.renderer.GeoEntityRenderer`, call `getGeoModel()` by reflection and then `getModelResource`, `getTextureResource`, `getAnimationResource` (the one-argument overloads, falling back to the two-argument ones with the renderer, catching throws); record the three resource locations.
6. **Geometry by capture, for every living entity, GeckoLib included** (GeckoLib's capture is a fallback if its geo file fails to load in the viewer): call `renderer.render(entity, 0f, partial=0f, new PoseStack(), captureSource, LightTexture.FULL_BRIGHT)` inside a try/catch. `captureSource` is a `MultiBufferSource` that hands out one recording `VertexConsumer` per `RenderType`; each records, per vertex, position (already transformed by the renderer's pose stack), colour (ARGB), and UV0. The `RenderType`'s texture comes from parsing its `toString()` (`texture[Optional[<ns>:<path>]`), with `null` when it has none (leash, lines). Shadows are not drawn by `render` (the dispatcher draws them), and name tags only show with a custom name, so neither appears.
7. **Clips**, each a fixed number of frames, recorded by calling `render` once per frame:
   - `idle`: 40 frames, `tickCount` 0..39 (2 s), `walkAnimation.setSpeed(0)`.
   - `walk`: 40 frames, `walkAnimation` set so `position` advances 0.5 per frame at `speed` 1 (`setSpeed(1f)` then `update(1f, 1f)`-style stepping; WalkAnimationState's fields are private, so the steps go through `setSpeed` and `update`, and the recorded `position()` and `speed()` per frame go into the meta for checking), `tickCount` advancing too.
   Frame 0 of `idle` is the rest mesh. A frame whose vertex count or per-`RenderType` layout differs from frame 0 ends that clip (recorded as `truncatedAt`), so every stored frame shares one layout.
8. **Output** to `minecraft/local/visualizer/mobs/`:
   - `index.json`: one entry per entity type: facts, renderer info, GeckoLib resources, errors, and for meshes `{ file, vertexCount, groups: [{ texture, renderType, start, count }], clips: { idle: n, walk: n }, bounds }`.
   - `<ns>/<path>.bin` per mesh: little-endian. Header `MOB1`, u32 vertexCount, u32 frameCount; then UV0 (2 x f32 per vertex), colour (u32 ARGB per vertex), then per frame positions (3 x f32 per vertex), idle frames first, then walk.
   - Size check: a vanilla mob (~150 vertices) is about 80 KB; a heavy Alex's mob (~3,000 vertices) about 1.5 MB; the folder is expected under 200 MB and stays out of git (`minecraft/local/` is ignored).
   Everything written in one place per mob; a failure in one mob never stops the run; the log line names the mob and the exception.

### Known limits, accepted

- Animations driven by server state (attacks, Citadel `Animation`s triggered by the server, sitting, sleeping) don't play: only what `ageInTicks` and the walk cycle drive. GeckoLib mobs get their authored clips from the jar instead.
- Mobs whose renderer needs a ticked or level-added entity may throw or render blank: recorded as errors, shown in the tab as "no model".
- Dynamic textures (player skins on Easy NPC, generated maps) can't be found by path: the viewer shows the model untextured.
- Some renderers randomise per entity (sheep colour, variants): the captured instance is whatever `create` gave.

## Part 2: the data build (`visualizer/scripts/lib/mobs.ts`, run by `npm run data`)

- Reads `mobs/index.json`, `entities.json`, the biome files (spawns) and loot tables.
- Keeps living entities only; a mob's spawns are every biome spawner naming it (biome, category, weight, group size), plus the biome's dimension from the biome file.
- Drops: the item IDs reachable in its loot table (pools, entries, nested `loot_table` references followed once), with the item's name from `names.json`.
- Textures: for each texture used (captured groups and GeckoLib texture), copy the PNG to `public/data/mobs/textures/<ns>/<path>.png`, looking first in `minecraft/kubejs/assets/`, then the enabled mod jars (`assets/<ns>/<path>`), then the vanilla client jar. Missing -> listed in the build's warnings.
- GeckoLib: copy the geo and animation JSON from the jar to `public/data/mobs/geo/...`.
- Copies each `.bin` to `public/data/mobs/bin/`.
- Writes `public/data/mobs.json`: per mob `{ id, name, mod, category, flags, stats, size, spawns[], drops[], model: { kind: 'geckolib' | 'mesh' | 'none', ... } }`, validated by a zod schema in `src/shared/mobs.ts`.
- Writes `public/data/mobs-warnings.json` (errors, missing textures).

## Part 3: the Mobs tab (`visualizer/src/tabs/mobs.tsx`)

- Route `/mobs` beside the other tabs.
- Left: a searchable, filterable list (mod, category, dimension, biome, has model), with counts.
- Main: one mob at a time with previous and next (buttons and arrow keys); the URL holds the mob ID.
- Viewer: three.js (pinned `three` and `@types/three`), `OrbitControls` (drag to rotate, wheel to zoom, right-drag to pan), a ground grid scaled to blocks, the hitbox as a wire box (toggle), nearest-filter textures, alpha test for cutout, a background that follows the theme.
  - `mesh`: one `BufferGeometry` per group (quads split into two triangles), positions swapped per frame from the `.bin` at 20 frames per second, clip picker (idle, walk), play/pause, speed.
  - `geckolib`: bones from the geo file (pivots, rotations, cubes with box UV and per-face UV, inflate, mirror), animations from the animation file (rotation, position, scale; linear and catmull-rom keyframes; loop modes), with a small Molang evaluator for the common subset (`query.anim_time`, `query.life_time`, `math.*`, numbers and arithmetic); an expression it can't read counts as 0 and is listed under the viewer. Clip picker lists every animation in the file. Falls back to the captured mesh if the geo file fails.
- Side panel: name, ID, mod, category and flags, stats, hitbox, spawn biomes (sorted by weight, grouped by dimension, linking to the biomes tab), drops (linking to the recipe tree).

## Part 4: the catalogue concept (`knowledge/systems/mobs.md`, `Pack System`)

A summary read as a whole: the counts by mod and category, what each mob mod brings, where the pack's mobs spawn by dimension, overlaps (several mods filling one niche), mobs that spawn nowhere (only from structures, spawners or eggs), and how to refresh the data (the dump run). Per-mob data stays in the generated JSON (CLAUDE.md: individual entries belong in dumps).

## Test plan

1. `build.ps1` compiles with no errors; the jar lists the toml and classes.
2. The author: install, start the game, open a world, run `/mobdump minecraft:pig`, check `mobs/index.json` and the `.bin`; then `/mobdump` for all (expected a minute or two); quit; `build.ps1 -Remove`.
3. `npm run data` with no schema errors; warnings reviewed.
4. In the browser pane: pig (mesh walk), a creeper overhaul creeper (GeckoLib clips), an Alex's mob (Citadel capture), a Twilight boss; dark mode; phone width.
