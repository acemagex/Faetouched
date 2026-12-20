# The suite and the pack's libraries: what to reuse, what to keep (2026-12-10)

A read-only survey asked for by the suite's plan session for the author, whose words were: "research our available mod libraries/toolkits like photon; are there any wheels we've reinvented that they do better? I know we should keep outside dependencies minimal, but Photon for sure seems like it does a lot of what we want better than we could without unreasonable effort."

The question: among the libraries installed in the pack (and a few strong ones that are not), which do something the systems suite has built or plans to build better than the suite reasonably could, and at what cost in dependency? The suite as of today is Heddle 0.8.0, Qualia 0.9.0 and Knack 0.2.3 (built), and Stint on paper ([the contract](../../knowledge/apis/suite-stint.md), with the author's refinement into a kit of pieces at its head, and Gemini's two critiques: [first](2026-12-10-stint-pieces-gemini-critique.md), [second](2026-12-10-stint-pieces-gemini-critique-2.md)).

How it was read: every enabled mod in `reference/modlist.csv` (281 enabled on 2026-12-10) was screened for libraries; the ones that touch the suite's work were read in their installed jars with `node tools/jar.js`, in source clones under `reference/source/` where they exist, and in upstream docs and the Modrinth API. Three `model-router:researcher` subagents did most of the reading in parallel; the main session re-checked the claims that carry the recommendations against the jars (Photon's executors, shapes, `IDynamicMesh` and licence line; GeckoLib's free-standing renderer; Catnip's outliner inside the Ponder jar). Nothing was run in the game. Abbreviations: **PJ** = `minecraft/mods/photon-neoforge-1.21.1-2.2.11.a-all.jar`, **LJ** = `minecraft/mods/ldlib2-neoforge-1.21.1-2.2.47-all.jar`, **GJ** = `minecraft/mods/geckolib-neoforge-1.21.1-4.9.4.jar`, **CJ** = `minecraft/mods/create-1.21.1-6.0.10.jar`; Photon's docs **DOC** = https://low-drag-mc.github.io/LowDragMC-Doc/en/photon2/.

# Summary: what matters

1. **Photon covers exactly one of the author's five pieces: animated effects played over a block or zone when a step completes.** It does that much better than the suite could (an in-game editor, particles, trails, beams, bloom, timelines, and its own Iris handling). It does not detect blobs, designate zones, place or pick interactable props, or draw dynamic lines, meters, overlays and cracks along faces. **Recommended: an optional hook.** Heddle defines an "effect" slot (play this effect ID at this anchor, with a few parameters); a small client class, loaded only when Photon is present, plays it through Photon; without Photon the same slot falls back to vanilla particles. Not a hard dependency, because of its licence (below), one author's fast-moving API, and unchecked behaviour under the author's shader pack.
2. **Keep Heddle's own world drawing for lines, meters, overlays and cracks (piece 4), and Heddle's own picking (piece 3).** No installed library offers decals or ribbons on block faces, and none offers crosshair picking of client-side objects. Photon could host custom quads through `IDynamicMesh`, but that is the same quad code the suite would write anyway, routed through a render path the suite does not control. Create's outliner (Catnip) draws lines and boxes, but it lives inside Create's bundled Ponder jar; borrow its ideas (it is MIT), don't depend on it.
3. **Props (spikes and the like): start with ordinary block models moved by Heddle, and reach for GeckoLib only for skeletal animation.** A spike driven in, or a vein splitting, is a translation and rotation over time, which a vanilla JSON model drawn with a pose stack does with no library. GeckoLib 4.9.4 is installed, MIT-licensed, and can draw an animated Blockbench model with no entity (`GeoObjectRenderer` with `StatelessGeoObject`): the right tool when a prop needs bones and keyframes (a wisp, a swaying plant), through an optional hook or as Stint's one outside dependency, the author's choice.
4. **The rigid log has no library to lean on.** No physics library is installed; the one for NeoForge 1.21.1 (Sable) is intrusive by its own description and licensed PolyForm Shield; Valkyrien Skies 2 has no 1.21.1 build; Dynamic Trees' falling tree is a cosmetic entity that turns into item drops on landing, with no felling event and no API to take it over. A draggable log is the suite's own entity (vanilla collision, kinematic dragging) in the planned Dynamic Trees compatibility mod.
5. **Everything else the suite has built stays the suite's own:** sync and saved data (NeoForge attachments beat LDLib2's annotations, which would tie the suite to LDLib2), config (NeoForge's `ModConfigSpec`), Jade (already a soft plugin), test tooling, blob detection and zones. Two small optional hooks are worth keeping in view for later: **playerAnimator** (installed, MIT; a strike swing on the player's body) and **Ponder for KubeJS** (installed; teaching a stint in a scene), both as hooks, neither needed now.
6. **Fold a Photon row into the visual spike Gemini proposed** before Stint's core: one `.fx` played on a block face from code, with Complementary Reimagined on and off, next to Heddle's cue. Photon composites its effects with Iris in its own way (it may hold them back and blend them onto the finished frame), and nobody has looked at that in this pack.

# Capabilities and verdicts

Verdicts: **keep ours**; **replace** ours with the library; **hook** (use the library through an optional hook; the suite works without it); **hard, new work only** (adopt as a hard dependency for new work only).

| Capability | The suite has or plans | What the libraries offer | Verdict and reason |
|---|---|---|---|
| Lines, meters, overlays, decals and cracks on block faces, drawn live (piece 4) | Heddle's cue: flat `POSITION_COLOR` quads on faces at `AFTER_BLOCK_ENTITIES`, `shared` or `own` buffer, tuned against Iris (`suite/heddle/src/main/java/dev/acemagex/heddle/client/CueService.java`); Gemini proposes textured, lit decals with depth slots and quad ribbons in place of GL lines | **Photon:** no decal or face object; custom per-frame quads through `IDynamicMesh` (PJ `client/gameobject/emitter/data/model/IDynamicMesh`; DOC live-meshes-and-ui-scenes.html); a beam between two points (PJ `emitter/beam/BeamEmitter`), its end an authored value. **Catnip** (in Create's Ponder jar): `Outliner` lines, boxes, block clusters, chasing lines, no ribbons or decals, no picking. **Iris API:** only `isShaderPackInUse`, `isRenderingShadowPass` and the like, no render-stage hooks (`iris-neoforge-1.8.14-beta.1+mc1.21.1.jar`, `net/irisshaders/iris/api/v0/IrisApi`). **Veil** (not installed): custom render types and stages, but Iris compatibility unstated | **Keep ours.** Nothing ready-made fits; building ribbons and decals into Heddle is the same work either way, and Heddle already knows where its quads land under Iris. Borrow Catnip's chasing outline and `LerpedFloat` ideas (MIT) |
| Client-side props attached to a face, a point or a line (piece 3, drawing) | On paper: a prop is a line in the record drawn as vanilla display and interaction entities; both critiques argue for client-drawn props from the record | **GeckoLib:** `GeoObjectRenderer` draws an animated `.geo` model with no entity or block entity; `StatelessGeoObject` plays, loops, holds and stops animations from code; bones exposed (GJ `software/bernie/geckolib/renderer/GeoObjectRenderer`, `animatable/stateless/StatelessGeoObject`, `cache/object/GeoBone`). No Iris code in the jar: it draws ordinary entity render types. **Easy Model Entities:** needs real entities. **Photon:** can draw OBJ or glTF meshes as particles, not placed objects | **Keep ours** for static and simply moving props (vanilla baked models, Heddle drives the pose). **Hook, or hard for new work only (author's choice),** GeckoLib for props with bones and keyframes |
| Picking those props with the crosshair (piece 3, input) | Planned: Heddle's own hotspot picker, with generous hit volumes and a zone-scoped reach (second critique) | **None.** Photon has no interaction; LDLib2 has a block ray trace (`utils/RayTraceHelper`) and an editor-only picker (`editor/ui/sceneeditor/sceneobject/utils/ScenePicking`); GeckoLib none; Catnip none | **Keep ours.** No library does it; it belongs beside Heddle's unused right-click and arbiter |
| Particles and animated effects over a zone, block or face (piece 5) | Nothing built; vanilla particles available | **Photon:** authored `.fx` effects anchored to a block (`client/fx/BlockEffectExecutor`) or an entity (`EntityEffectExecutor`), with offset, rotation, scale, delay, finish callback; server-triggered through its payloads; runtime overrides of colour, size, rate | **Hook.** Photon is far better than anything the suite should build; the licence and churn argue against hard. Vanilla particles are the fallback |
| Animation of models | Nothing built | GeckoLib (keyframes, bones); playerAnimator for the player's own body (`dev/kosmx/playerAnim/api/layered/ModifierLayer`, `KeyframeAnimationPlayer`; MIT, both sides); Citadel's `AnimationHandler` (entities only) | GeckoLib as above. **Hook** playerAnimator if a strike should swing the arm (Better Combat already uses it in this pack) |
| Block-blob detection (flood fill through a tag) | Planned: the ore-vein kind of target (H2), never loading a chunk | Multiblocked2's patterns are fixed shapes around a controller (`com/lowdragmc/mbd2/api/pattern/BlockPattern`, `FactoryBlockPattern`), not flood fills; Dynamic Trees walks its own trees only (`TreeHelper.startAnalysisFromRoot` with a `NodeInspector`) | **Keep ours.** A bounded flood fill is a page of code; Dynamic Trees' walker is what the tree kind calls, in the compat mod |
| Zone designation (a shape, or contiguous blocks) | Planned | None found: no zone or area-selection tool among the libraries (read from their descriptions and jar listings, not their source) | **Keep ours** |
| Data on chunks, blocks, entities, and its sync | Heddle: `PlayerData`, sync channels; planned place data on NeoForge chunk attachments (H1) | LDLib2 `syncdata` annotations (`@Persisted`, `@DescSynced`, `@RPCMethod`), built for block entities; Architectury networking (pointless on NeoForge alone); Fzzy Config syncs config only | **Keep ours.** NeoForge's attachments sync chunks already; LDLib2 would tie every suite mod to it |
| A rigid log that is dragged and collides | Idea (woodcutting) | No physics library installed. Sable 2.0.6 (not installed): Rapier physics, "incredibly intrusive" mixins, PolyForm Shield 1.0.0. Valkyrien Skies 2: no 1.21.1 build. Create contraptions: terrain collision only for translating contraptions (`AbstractContraptionEntity.supportsTerrainCollision`). Dynamic Trees: `FallingTreeEntity` is cosmetic and drops items on landing | **Keep ours:** a plain entity with vanilla `Entity.move` collision and kinematic dragging, in the Dynamic Trees compat mod |
| An entity or multipart thing as a stint target | Planned through kinds of target (H2); the second critique adds an entity-local anchor | NeoForge's `PartEntity` (not read here); Citadel has no multipart helper | **Keep ours** (H2 already allows any kind); read `PartEntity` when the log is designed |
| In-world UI and HUD widgets | Heddle's HUD row (`HudLayer`) | LDLib2's large screen UI framework (213 element classes, a `Scene` element that renders a world view), no in-world or billboard UI (grep for WorldSpace, InWorld, Billboard: none) | **Keep ours** for the HUD row; LDLib2's UI is for screens, and would only matter if a suite mod ever needs a rich screen |
| Jade lines | Plugin classes inside each mod, found only when Jade is present | Jade's `IWailaPlugin` with `@WailaPlugin` (Jade jar `snownee/jade/api/`) | **Keep ours** (already the right soft hook) |
| Cue and timing display | Heddle's beat cue, timed input, HUD row | Nothing comparable | **Keep ours** |
| Config and data-driven definitions | NeoForge `ModConfigSpec`; data files with format versions; KubeJS optional | Cloth Config, YACL, Resourceful Config, Fzzy Config (screens, validation); Configured gives a screen over `ModConfigSpec` without any dependency | **Keep ours** |
| Teaching a stint | Planned (what a player has been taught, `PlayerData`) | Ponder for KubeJS (scenes; ties teaching to Create's Ponder), Patchouli books, FTB Quests | **Hook later,** pack side: a Ponder scene or a book written by the pack, not by the mods |
| Test tooling | Plain Java tests, headless test-world rows, mutants, `node tools/suite.js` | NeoForge's GameTest hooks (`net/neoforged/neoforge/gametest/`, `RegisterGameTestsEvent`) | **Keep ours;** GameTest is worth a look when entity movement (the log) needs a repeatable row |

# Photon

Photon 2.2.11.a is installed as Multiblocked2's optional effects library ([Photon](../../knowledge/mods/photon.md)); no pack effect exists yet. It sits on LDLib2 2.2.47, already in the pack for Multiblocked2.

## What an effect attaches to

- **A block:** `BlockEffectExecutor(FX, Level, BlockPos)`, the root at the block plus an offset; `setCheckState(true)` retires the effect when the block's state changes (PJ `client/fx/BlockEffectExecutor`; DOC java-api/built-in-executors.html). A **face** is an offset and a rotation on a block anchor.
- **An entity:** `EntityEffectExecutor(FX, Level, Entity, AutoRotate)`, following the entity's interpolated eye position, turning with it by `NONE`, `FORWARD`, `LOOK` or `XROT` (PJ `client/fx/EntityEffectExecutor$AutoRotate`).
- **A free position:** no built-in executor; a mod writes its own `IEffectExecutor`, or offsets a block anchor.
- **A model bone:** no. Nothing in the jar attaches an effect to a bone.
- **A zone:** a Box emitter shape scaled to the zone, or several block anchors. Emitter shapes are Box, Circle, Cone, Cylinder, Dot, Function (X, Y, Z expressions) and Mesh (emit from a model's edges or triangles); there is **no line shape** (PJ `client/gameobject/emitter/data/shape/`). An arbitrary blob, such as a vein, can only be filled by giving the emitter a mesh built from the blob.

## Starting and stopping it from another mod

- **On the client:** `FXHelper.getFX(ResourceLocation)`, then an executor, its setters (`setOffset`, `setRotation`, `setScale`, `setDelay`, `setForcedDeath`, `setAllowMulti`, `setStartSection`, `setOnFinished`), then `start()`; `getRuntime()` gives the live `FXRuntime` (DOC java-api). An effect ends by itself (its timeline, chunk unload, its anchor gone, the block state changed with the check on); a mod can end one early with the public `FXRuntime.destroy(boolean)`, which the docs do not present as the way to stop one.
- **From the server:** `/photon fx <id> block|entity ...` and matching remove and section commands; under them, the payloads `BlockEffectCommand` and `EntityEffectCommand`, whose constructors, setters and codec are public (PJ `command/*`; DOC commands.html). A mod could build and send one, but these are not documented as an API. For the suite, the cleaner shape is Heddle's own message to the client that then plays the effect through the hook, so the server never names Photon.
- **Changing it while it runs:** named objects can be moved, turned and scaled (`runtime.findObject(name)`, `updatePos`, `updateRotation`, `updateScale`), and an emitter's values (start colour, size, emission rate, gravity; a beam's width, colour, rate) overridden through `emitter.runtime()` slots, after `start()`, on the client thread (DOC runtime-objects-and-transforms.html, runtime-data-injection.html). So "a burst whose colour is the quale's colour" is possible from code.

## How effects are authored and shipped

- **The editor** is in game: `/photon_editor`, single player only (DOC commands.html). The author builds effects visually there; a mod does not write them by hand.
- **Files:** loose `.fx` files at `assets/<namespace>/fx/<path>.fx` in a resource pack or mod, or `.fxpack` bundles in `<game folder>/photon/fxpacks/`, the file name becoming the namespace (PJ `FXHelper`, `FXPacks`; DOC distribution.html). Since 2.2.9, exporting into a loaded `.fxpack` replaces it in place and the new version plays at once; otherwise a resource reload.
- **KubeJS:** no integration (no "kubejs" in PJ; none in the docs); a script reaches Photon only by running the `/photon fx` command. A Heddle hook would give scripts a way in, through Heddle's own script surface.
- **What the effects belong to:** the licence says content made with Photon (`.fx` files, graphs) is not covered by it, so the pack's effects are the author's.

## Performance and shaders

- Particles can be GPU-instanced (`ParticleInstanceRenderer`, `GlInstancing`); a cap is set per emitter (`maxParticles`). Trails, beams, physics trails, meshes (OBJ, glTF), shader-graph materials, bloom and post-processing, dynamic lights and fog volumes are all there; the dynamic lights' voxel shadows are on by default in `minecraft/config/photon-client.toml` (`shadow_mode = VOXEL`, `voxel_budget_ms = 2.0`) and are the obvious frame cost. No benchmark was found and nothing was measured.
- **Iris:** Photon carries its own bridge (PJ `client/compat/iris/IrisCompat`, `IrisBridge`, `IrisCompositeMode`, `IrisOverlay`, `IrisDiagnostics`). Its modes are `AUTO`, `PREMULTIPLIED_ACCUM`, `AFTER_PACK`, `SCENE_REPLACE` and `DISABLED`; its diagnostics speak of effects "held back, blended onto the finished frame after the pack's passes", and of packs under which effects are not drawn; if the bridge fails to load, effects fall back to the unshaded path. `/photon_iris status|dump|overlay|mode` reports what it chose. The pack's config has `iris_composite_mode = "AUTO"` and `enable_bloom_with_iris_shader = true`. Nothing in the jar speaks of Sodium, and **nothing tells how it looks under Complementary Reimagined**.
- What that means for the suite: Photon solves its own Iris problem for its own effects, separately from Heddle's cue. An effect and a cue on the same face may sit in different places in the frame (a Photon effect blended after the pack, a Heddle cue drawn inside it). That is fine for a burst of particles; it is a reason not to draw Stint's lines and meters through Photon.

## The author's five pieces, against Photon

| Piece | Photon |
|---|---|
| 1. Detect a contiguous blob of natural blocks | **No.** Its collision classes are for particle physics |
| 2. Designate a play area by shape or contiguous blocks | **No.** A Box or mesh is only where particles come from |
| 3. Interactable objects on a face, a point or a line (spikes) | **No.** It draws; it does not place or pick. It could add sparks to a spike being driven in |
| 4. Meters, lines and overlays drawn live along a zone, block or face (the strike web, notches, cracks) | **Not ready-made.** Custom quads through `IDynamicMesh` are possible, but that is the suite's own drawing code inside Photon's pipeline; a beam joins two points, its end an authored value (setting it from Java is unconfirmed) |
| 5. Animated effects over a zone, block or face when a step completes | **Yes, and well:** a block anchor with offset, rotation and scale, a finish callback, sections, runtime colour; triggered from the server; authored in the editor |

## The cost of depending on it

- **Licence.** The repository's licence is CC BY-NC-SA 4.0 with extra terms (https://raw.githubusercontent.com/Low-Drag-MC/Photon/1.21/LICENSE): modpacks allowed if not distributed commercially; bundling inside a mod allowed if the mod is not sold or monetised; commercial use needs written permission; ports beyond 1.21.x need the author's consent; forks share alike. The jar's own `META-INF/neoforge.mods.toml` says `license = "GPL-3.0 license"` (checked), which contradicts it; the repository is the one to trust until the author of Photon says otherwise. A free published suite mod can depend on it; a monetised one cannot.
- **Side.** Photon's entries for its two libraries (`ldlib2` and `kilagraph`) are `side = "BOTH"` (checked), and Modrinth marks it required on client and server; so a hard dependency puts Photon and LDLib2 on every server that runs the suite. An optional hook avoids that.
- **Weight and churn.** It brings KilaGraph (about 2.4 MB, bundled) and LDLib2 (which bundles taffy, yoga and the Kotlin standard library: LJ `META-INF/jarjar/`). One author (KilaBash) for both; releases every week or two (Photon 2.2.12 on 2026-12-06 and LDLib2 2.2.49 on 2026-12-05, both newer than installed), with documented behaviour changes inside 2.2.x and Photon 2.2.9 raising its LDLib2 floor to 2.2.43. A hook isolates the suite from that churn to one small class.

# Other libraries worth using

## GeckoLib 4.9.4 (installed)

- Draws an animated Blockbench model anywhere, with no entity or block entity: `GeoObjectRenderer` (a `GeoModel` in the constructor, `render(PoseStack, ..., light, partialTick)`), and `StatelessGeoObject` for `playAnimation`, `playLoopingAnimation`, `playAndHoldAnimation`, `stopAnimation`; bones reachable through `BakedGeoModel` and `GeoBone` (GJ, classes checked). Keyframes can carry sound, particle and custom events.
- MIT; depends only on NeoForge; declared on both sides (so a hard dependency puts it on servers too, which every pack with GeckoLib content already does). Already relied on in this pack by Multiblocked2, EntityJS and several content mods, so it is the least risky outside library there is.
- Iris: no Iris code in the jar; it draws ordinary entity render types, so under Iris it behaves like an entity drawn at the stage the caller chooses. Unchecked in this pack for a free-standing draw at `AFTER_BLOCK_ENTITIES`.
- Fit: wisps, swaying plants, a spike with a split animation, a log with a moving saw. Not needed for a prop that only moves as a whole.

## playerAnimator 2.0.4 (installed)

- Animates the player's own body from code with layered keyframe animations (`dev/kosmx/playerAnim/api/layered/ModifierLayer`, `KeyframeAnimationPlayer`, `minecraftApi/PlayerAnimationAccess`), first person included. MIT, both sides. Better Combat already uses it here. A **hook** if a strike, a pry or a chop should move the arms; nothing needs it yet.

## Create's Catnip, Ponder and Flywheel (inside Create 6.0.10)

- Create bundles Ponder 1.0.82 (whose jar holds Catnip, `net/createmod/catnip/`), Flywheel 1.0.6 and Registrate (CJ `META-INF/jarjar/`; the outliner checked at `ponder-neoforge-1.0.82+mc1.21.1.jar!net/createmod/catnip/outliner/Outliner.class`). Catnip has no mod ID of its own.
- Useful ideas: `Outliner` (`showLine`, `chaseAABB`, `showCluster` over a set of block positions, kept alive by key), `LerpedFloat` (chased, eased values), `GhostBlocks`, `VoxelShaper`. Ponder and Flywheel are MIT; Create's assets are all rights reserved.
- **Verdict: borrow, don't depend.** Depending on it means depending on Create's bundled jars. Flywheel's instancing is likely switched off under a shader pack (it checks `IrisApi.isShaderPackInUse`; the fallback logic was not decompiled), so it buys nothing for the author's setup.
- **Ponder for KubeJS** (installed) can teach a stint in a scene, pack side, later.

## Dynamic Trees 1.7.2 (installed; a compat mod's target, not a library for Heddle)

- How the tree kind of target would read a tree: `TreeHelper.findRootNode`, `startAnalysisFromRoot` with a `MapSignal` and a custom `NodeInspector` (`reference/source/dynamictrees`, `tree/TreeHelper.java`, `api/network/NodeInspector.java`; the clone is upstream HEAD of 2026-06-10, possibly newer than 1.7.2).
- Felling: `BranchBlock.destroyBranchFromNode` returns a `BranchDestructionData` (branches, leaves, species, wood volume); `FallingTreeEntity.dropTree` spawns a cosmetic falling tree that collides only with living entities and drops its logs as items when it lands. No felling event. A woodcutting stint would cancel the break through H3, call `destroyBranchFromNode` itself and spawn its own log entity, or mixin `dropTree`; whether `destroyBranchFromNode` is stable public API is unconfirmed.
- MIT. Stays behind the planned Dynamic Trees compat mod.

## Not installed, and not recommended now

| Library | What it is | Why not now |
|---|---|---|
| **Veil** 4.5.2 (FoundryMC; https://github.com/FoundryMC/Veil; Modrinth `veil`, 2026-10-10) | A render toolkit: custom render types and stages, framebuffers, shader injection, post-processing, lights, bone animation (Necromancer), particles (Quasar). LGPL-3.0, client required | 3.4 MB; Iris compatibility not stated anywhere read, and shader injection is the part most likely to clash with it; overlaps what Heddle needs only in part |
| **Lodestone** 1.8.2 (LodestarMC; Modrinth `lodestonelib`, 2026-01-12) | Rendering back end for Malum and others. LGPL-3.0, both sides | Feature list and Iris behaviour unconfirmed; built around its author's mods |
| **Sable** 2.0.6 (https://github.com/ryanhcode/sable; Modrinth `sable`, 2026-10-03) | Rigid-body sub-levels on the Rapier engine; adds no survival content; both sides | Calls itself "incredibly intrusive"; PolyForm Shield 1.0.0 (a non-compete licence that needs a careful read before any use); far beyond a dragged log |
| **Valkyrien Skies 2** | Physics ships | No NeoForge 1.21.1 build (latest for 1.20.1, 2026-04-10) |

# Checked and found not to matter

One line each; "no" means nothing the suite needs that NeoForge and Heddle don't already give.

- **LDLib2 2.2.47** (beyond Photon): a screen UI framework and block-entity sync annotations; no in-world UI, no client picking; LGPL-3.0, both sides. Worth it only if a suite mod ever needs rich screens.
- **Multiblocked2 21.1.3**: fixed-shape pattern matching around a controller; no flood fill or zones.
- **Azimuth 1.4.10**: Create-centred API (Flywheel wrappers, an expanding line outline); MIT; nothing beyond Catnip for Stint.
- **Sparkweave 0.510.0**: one author's shared code (events, datagen, a debug line renderer); "all rights reserved".
- **Citadel 2.7.1**: entity animation helpers and a leg solver; no multipart helper.
- **Easy Model Entities 2.6.0**: Blockbench to real entities from data; props must not be entities.
- **EntityJS 1.5.2**: script-registered entities (GeckoLib); a pack tool, not a suite dependency.
- **Highlight 3.0.0**: shape-following outlines for players; not an API.
- **ImmediatelyFast 1.6.15**: batches immediate-mode drawing (HUD, text); untested against `RenderLevelStageEvent` geometry, probably harmless.
- **Sodium 0.8.14-beta.3**: its API package was not found or read; its licence is PolyForm Shield.
- **Iris 1.8.14-beta.1 API**: queries only (shader pack in use, shadow pass); no hooks for custom geometry.
- **Jade Addons 6.1.2**: unread (its Modrinth page was not found); Jade itself suffices.
- **Architectury, Kiwi, Balm, Moonlight, Puzzles Lib, Resourceful Lib, Bookshelf, Cyclops Core, CorgiLib, ShetiPhianCore, Necronomicon, WunderLib, BCLib, Addons Lib, BaguetteLib, Mechanicals Lib, Sophisticated Core**: cross-loader layers or one author's shared code for their own mods; no.
- **Cloth Config, YACL, Resourceful Config, Fzzy Config, Configured, CreativeCore**: config screens and GUI toolkits; `ModConfigSpec` plus Configured already gives a screen. CreativeCore's `RenderBox` was not read for overlays.
- **Keeper Wisps 1.0.2**: a death-inventory wisp that only wanders; "all rights reserved"; nothing for a chore wisp.
- **Patchouli, FTB Quests**: pack-side teaching (books, milestones), not suite dependencies.

# Not confirmed

- How Photon effects look under Complementary Reimagined with Sodium; whether its `AUTO` composite mode places them sensibly beside Heddle's cue.
- Whether a Photon beam's end point can be set from Java at run time; whether its server payloads are meant as an API; the API differences between 2.2.11.a and 2.2.12.
- The contradiction between Photon's jar licence line (GPL-3.0) and its repository licence (CC BY-NC-SA 4.0 with extra terms).
- GeckoLib's `GeoObjectRenderer` drawn at `AFTER_BLOCK_ENTITIES` under Iris, on either of Heddle's buffer paths.
- Flywheel's exact behaviour with a shader pack on.
- Whether Dynamic Trees' `destroyBranchFromNode` is stable public API at 1.7.2 (the clone may be newer than the jar); NeoForge's `PartEntity` for a multipart log.
- Veil's and Lodestone's behaviour under Iris; Sodium's API.
- No web source refused a read.

# Questions for the author

1. **Photon for effects (piece 5).**
   - (a) An optional hook: Heddle defines the effect slot, plays it through Photon when installed, vanilla particles otherwise; effects authored in Photon's editor and shipped by the pack. **Recommended.**
   - (b) Heddle only: the suite draws its own bursts with vanilla particles and quads, no Photon.
   - (c) Photon as a hard dependency of Stint, for new work only (Photon and LDLib2 on every server, the licence's non-commercial terms on the suite).
2. **Props with animation.**
   - (a) Static props as ordinary block models posed by Heddle now; GeckoLib through an optional hook when a prop needs bones. **Recommended.**
   - (b) GeckoLib as Stint's one hard outside dependency, so every prop is a GeckoLib model from the start (one way to author them all).
   - (c) No GeckoLib: anything animated is built from posed parts by Heddle.
3. **The draggable log.**
   - (a) The suite's own entity with vanilla collision and kinematic dragging, in the Dynamic Trees compat mod, designed when woodcutting is planned. **Recommended.**
   - (b) Look at Sable first (its licence and how intrusive it is), accepting a large outside dependency for real rigid bodies.
   - (c) Leave the log out of scope until the fae garden or another stint shows whether it is needed.
4. **Photon's look under the author's shaders, before choosing 1.**
   - (a) Add a Photon row to the visual spike the critiques propose: one effect on a block face from code, Complementary on and off, beside a Heddle cue. **Recommended.**
   - (b) Decide question 1 on paper and look later.
5. **Photon and LDLib2 versions.** The pack runs Photon 2.2.11.a and LDLib2 2.2.47; 2.2.12 and 2.2.49 are out. (a) Update both before any hook is written, as a mod change with its usual checks (Multiblocked2 depends on LDLib2). (b) Keep the installed versions until a hook exists and needs something newer.
