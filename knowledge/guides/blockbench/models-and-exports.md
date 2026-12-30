---
title: Blockbench Models, Exports & Modeling Discipline
summary: File layout, Java block models, GeckoLib 4.9.6 machine & creature pipelines, glowmask compositing, UV/bone checks, and objective render review rules.
kind: guide
status: active
updated: 2026-12-30
covers:
  - tools/mob-export.js
  - tools/blockbench/geckolib_glowmask.js
  - art/blockbench/README.md
relates_to:
  - knowledge/guides/blockbench/setup-and-mcp.md
  - knowledge/guides/cascadeur/index.md
  - knowledge/technical/mbd2/mbd2-machine-design.md
  - knowledge/world/creatures/leshy-design.md
---

# Blockbench Models, Exports & Modeling Discipline

## File Layout

- **Editable source models:** `art/blockbench/<system>/<model>.bbmodel` (see [art/blockbench/README.md](../../../art/blockbench/README.md)). Keep textures as separate linked PNGs (`bitmaps: false`). In `.bbmodel` 5.0, groups live in a top-level `groups` array and `[0, 0]` `uv_offset` is omitted.
- **Pack exports:** Under `minecraft/kubejs/assets/<namespace>/`:
  - Java block models: `models/block/`
  - GeckoLib geometry: `geo/<name>.geo.json` (creatures: `geo/entity/`)
  - GeckoLib animations: `animations/<name>.animation.json` (creatures: `animations/entity/`)
  - Textures & glowmasks: `textures/`
- Commit every `.bbmodel` alongside its exports. Draft NPC models in `art/blockbench/npcs/` may be committed before export when the animation pass follows later.

## Model Pipelines

### 1. Java Block Models (Multiblocked2 Parts & High-Count Machines)

Baked and cheap — use for casings, conduits, and machines players place in bulk ([MBD2 machine design](../../technical/mbd2/mbd2-machine-design.md)):

- Elements must stay within `[-16, 32]` on every axis, and rotate on **one axis** by `-45`, `-22.5`, `0`, `22.5`, or `45` degrees only (NeoForge rejects other angles). Split larger formed models per block via `outliner_group_exporter`.
- Connected textures for casings use Athena (`athena` in [Mod Catalog](../../generated/mod-catalog.md); `ctm`, `giant`, `pillar` loaders — untested directly on MBD2's machine renderer).
- Emissive faces use NeoForge's `neoforge_data` (`block_light`, `sky_light`) on elements/faces (untested whether Blockbench re-export preserves the block, or how Sodium + Iris honor it).

### 2. GeckoLib 4.9.6 Models (Showpiece Machines)

Animated per-frame via the `geckolib` Blockbench plugin (model type **Block**):

- **Re-check Model Type before every export:** The plugin forgets model type `Block` on restart (plugin issue #901).
- **No bezier easing in GeckoLib 4.9.6:** GeckoLib 4.9.6 supports `LINEAR`, `STEP`, and `CATMULLROM` only — never bezier. Avoid bezier keyframes or enable **Bake in bezier keyframes** in the plugin. Do not rely on `blockbench-mcp`'s built-in GeckoLib validator (it targets GeckoLib 5.5).
- **Single texture sheet:** GeckoLib takes one texture per model; use Texture Stitcher if working across multiple sheets.
- **Glow layer:** MBD2's **Use Glowing Layer** reads `<texture>_glowmask.png` next to the main texture.
- **State animations & VFX:** With **Schedule State Animation** enabled, name each animation clip identically to its MBD2 machine state. Instruction keyframes fire `MachineCustomKeyframeEvent` on the client (planned hook for [Photon](../../technical/mods/content-and-qol/photon.md) effects; untested).

### 3. Custom Creatures (EntityJS 1.5.3 + GeckoLib 4.9.6 + Tendon IK)

Custom mobs are authored as `.bbmodel` skeletons, animated in [Cascadeur](../cascadeur/index.md), and exported headlessly — no Blockbench window required:

- **Headless export:** `node tools/mob-export.js <mob>` compiles geometry, animations, gait speeds, and glow textures from `<mob>.bbmodel` + `<mob>.mob.json` (`--check` verifies disk parity; `node tools/test-mob-export.js` runs tests). Supports box UVs and cubes only; refuses bezier keyframes and Molang.
- **Half-alpha glowmask pitfall:** GeckoLib 4.9.6's `AutoGlowingTexture` clears underlying body pixels wherever `_glowmask.png` has alpha > 0 and draws only the mask at that alpha, making semi-transparent glow pixels see-through in game. `mob-export.js` composites semi-transparent glowmasks into an opaque `<texture>_glow.png` overlay so the in-game look matches Blockbench.
- **In-editor glow preview:** Load `tools/blockbench/geckolib_glowmask.js` (**File > Plugins > Load Plugin from File**) to preview `<texture>_glowmask.png` at full brightness (including a night preview toggle in the **View** menu) without altering the `.bbmodel` or exports (`node tools/test-geckolib-glowmask.js`).

### 4. NPCs & Stave Patterns

- **NPCs:** Easy NPC renders Blockbench models exclusively through Easy Model Entities (`easy_model_entities` in [Mod Catalog](../../generated/mod-catalog.md)), reading `.bbmodel` directly (`eme_entity` format, fixed bone names, no GeckoLib). See [Custom NPCs — Bodies & EME](../custom-npcs/bodies-and-eme.md).
- **Stave patterns:** Blockbench stave drafting (`art/blockbench/staves/stave-template.bbmodel`, `tools/stave-boxes.js`, `tools/blockbench/stave_cells.js`) was superseded by in-game pattern authoring; see [Stint Pattern Editor](../../../suite/stint/docs/pattern-editor.md).

## Modeling Discipline & Automated Checks

Lessons carried forward from NPC and creature modeling passes:

1. **Color before the first render:** A blank linked PNG renders every cube invisible. Fill base colors first (`paint_fill_tool` with `fill_mode: "element"`).
2. **Whole silhouette before detail:** Block out all parts, fill base colors, and verify proportions and silhouette at distance before painting surface detail.
3. **Avoid coplanar flicker:** Overlay parts wrapping a limb or head (scarves, collars, armor plates) flicker when faces share a plane — offset by 1 px or inflate slightly.
4. **Rotation order:** Blockbench rotates cubes X → Y → Z; build parts oriented along X when you need clean axial spin.
5. **Two drafts when the author will choose:** One model's runs on one brief differ enough in head, proportions and take to be a real choice.
6. **Objective render review (4 steps).** Self-reviews run too kind (one called a sheet clean with stray pixels on it), so describe before judging and let the scripts below count defects:
   - Describe plainly what reads from 10 blocks and what does not.
   - List and fix every objective defect: gaps, coplanar z-fighting, paint on wrong faces, stray pixels, broken brief rules.
   - Check silhouette, role readability, and Minecraft cohesion against the brief; make at most one highest-leverage readability change per pass.
   - Stop once no objective defects remain — leave stylistic calls to the author. Never reuse one winning model as a rigid shape template for unrelated characters.
7. **Automated texture & rig checks:**
   - **Stray pixels & UV holes:** `node tools/bbmodel-uv-check.js <model.bbmodel> [texture.png] [--erase]` flags pixels painted outside mapped faces and transparent holes inside faces. Pass `[texture.png]` explicitly inside a task worktree (the `.bbmodel` link points into the main instance).
   - **Reboning verification:** `node tools/bbmodel-rebone-check.js` validates bone hierarchy and pivot consistency after refactoring a `.bbmodel` skeleton (such as adding real feet, clavicles, or toes for Cascadeur/Tendon).

## Open Questions

- Does MBD2 load GeckoLib models from `kubejs/assets/` when typed as a resource location (its file picker only browses `minecraft/ldlib2/assets/`, which git ignores but for `mbd2/create_machine/`: a model left there is not committed)?
- Do Sodium and Iris honor NeoForge `neoforge_data` face lighting under shaders?
- Does MBD2's GeckoLib renderer run cleanly on GeckoLib 4.9.6? (Shared with [Multiblocked2](../../technical/mods/core-and-tooling/mbd2.md).)
- Does Blockbench's built-in Flip rename left/right parts cleanly enough to replace custom mirror scripts?

## Sources

- Archived v1 snapshot: [blockbench.md](../../archive/v1-snapshots/playbooks/blockbench.md).
