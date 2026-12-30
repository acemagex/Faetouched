---
title: NPC Bodies, Skins & Easy Model Entities
summary: Picking built-in skins, Doppler, or Easy Model Entities for NPCs, plus EME Blockbench project rules, bone presets, coordinate parity, clips, and exports.
kind: guide
status: active
updated: 2026-12-30
covers:
  - art/blockbench/npcs/README.md
  - minecraft/config/easy_npc/**
relates_to:
  - knowledge/guides/custom-npcs/presets-and-behavior.md
  - knowledge/guides/blockbench/setup-and-mcp.md
  - knowledge/technical/mods/core-and-tooling/easy_npc.md
---

# NPC Bodies, Skins & Easy Model Entities

Every Easy NPC supports identical dialogs, trading, actions, equipment, and attributes regardless of appearance. Pick the lightest body that sells the character:

| Target Silhouette | Body Type | Extra Requirement | Author Art Needed |
|---|---|---|---|
| Human, orc, villager, fairy | Built-in type + **custom skin** | None | One skin PNG per NPC |
| Existing Minecraft or mod mob | **Doppler** (borrows another entity's model) | None | None |
| Custom silhouette (winged noble, unusual fae, custom Merchant) | **Easy Model NPC** (`easy_npc:easy_model_entities_npc`) | Easy Model Entities (`2.7.0`, installed) | Model texture PNG |

Built-in types include `easy_npc:fairy`, `humanoid`, `humanoid_slim`, `villager`, `wandering_trader`, `orc`, and `orc_warrior`. Reach for a full Blockbench model only when a skin cannot carry the character.

## Custom Skins (Built-In Types)

- Place PNGs in `minecraft/config/easy_npc/skin/<type>/` (tracked in git alongside the folder's templates) and pick them after clicking **Reload Custom Textures**.
- Custom skin config options live in `minecraft/config/easy_npc/custom_skin.cfg` alongside the rest of Easy NPC's startup configs.
- Doppler and Easy Model NPCs have no skin screen — their visuals come from the model.
- Never use URL or player-name skins for pack NPCs (external dependencies break or change).

## Blockbench NPCs via Easy Model Entities (EME 2.7.0)

Easy NPC renders Blockbench models solely through Easy Model Entities (`easy_model_entities` in [Mod Catalog](../../generated/mod-catalog.md)). Unlike [GeckoLib machine/creature models](../blockbench/models-and-exports.md), EME reads the `.bbmodel` file directly — no `.geo.json` conversion.

### Project Setup

- Install the reviewed **Easy Model Entities Exporter** plugin from Blockbench's plugin browser.
- Create projects with **File > New > Easy Model Entity** (`eme_entity` format — not GeckoLib, Java Block, or Item).
- Save editable sources to `art/blockbench/npcs/<npc>.bbmodel`.

### Required Bones & Coordinate Parity

Use lowercase bone (group) names; missing a required bone blocks export:

| Body | EME Preset | Required Bones |
|---|---|---|
| Person | `humanoid_still` | `head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg` |
| Winged person (fae nobles) | `winged_humanoid_still` (experimental) | `body`, `head`, `left_arm`, `right_arm`, `left_wing`, `right_wing` |
| Quadruped | `quadruped_still` | `body`, `head`, `front_left_leg`, `front_right_leg`, `back_left_leg`, `back_right_leg` |
| Limbless (wisp, lantern spirit) | `floating_still` (experimental) or `static` | `body`, or none |

- Enable **File > Preferences > Settings > Show experimental presets (Easy Model Entities)** to expose `winged_humanoid_still` and `floating_still`.
- **Use `_still` presets:** Easy NPC drives movement via its own objectives, not EME's wander AI (inferred, not tried).
- **Left/right parity (`-X` is left):** With the character facing `-Z`, the character's **left side is at `-X`** in Blockbench (`AbstractBbModelParser` converts pivots to `(-x, 24 - y, z)`, matching Bedrock's X-flip; EME's own bundled example models disagree with each other, so trust the parser).
- **Pose editor & held items:** Easy NPC's pose editor moves standard bone names (plus `tail`, `tail_fin`), so name wings `left_wing`/`right_wing`, not `wing_l`. Name held-item anchors `left_hand`/`right_hand` (or `left_item`/`right_item`). Put every cube in a named group; extra decorative groups are allowed.

### Animations, Textures & Limits

- **Built-in clip names:** `idle` (plus `idle_2`, `idle_3` variants), `walk`, `swim`, `fly`, `attack`, `hurt`, `death`, `sit`. Missing clips fall back to procedural motion.
- **Keyframe restrictions:** Rotation and position keyframes with **linear or step** interpolation only. Scale keyframes are ignored, smooth/bezier curves degrade to linear, and any clip containing Molang is dropped entirely.
- **Custom clips:** Easy NPC's `PLAY_ANIMATION`, `STOP_ANIMATION`, and `RESTART_ANIMATION` actions accept EME clip names (verified in Core jar; untested in game on Easy Model NPCs).
- **Textures & visibility:** Keep textures `<= 128×128` (hard limit `2048`), one texture per cube. Hidden cubes (eye icon) still render in EME — disable their **export checkbox** instead.
- **Opacity & glow:** Easy Model NPCs pass Easy NPC's own opacity attribute (`SET_OPACITY`) to EME (`withOpacity`; untested in game). Emissive/translucent texture slots are set via EME commands, not model properties (untested whether EME's emissive flag reaches Easy Model NPCs).
- **Hard limits:** 2 MiB file size, 128 bones, 512 cubes, 64 animation clips.

### Exporting into KubeJS

1. Run **File > Export > Export Easy Model Entity**: namespace `faetouched`, lowercase profile ID (capitals or spaces fail silently with `"Invalid path in pack"`), type **Entity**, mode **Complete**.
2. Place the exported files under KubeJS data/assets (untested whether EME reads `kubejs/assets/` directly vs a standalone enabled resource pack):
   - `minecraft/kubejs/data/faetouched/easy_model_entities/profiles/entity/<id>.json`
   - `minecraft/kubejs/assets/faetouched/easy_model_entities/render_profiles/entity/<id>.json`
   - `minecraft/kubejs/assets/faetouched/easy_model_entities/models/<id>.bbmodel`
   - `minecraft/kubejs/assets/faetouched/textures/entity/<id>.png`
3. Keep `version` identical across both JSON profiles (a mismatch renders the placeholder model — always re-export **Complete** after dual-side edits).
4. Validate in game after `/reload` with `/easy_model_entities validate_profiles`.

## Open Questions

- Does EME 2.7.0 load `.bbmodel` and render profiles directly from `minecraft/kubejs/assets/`, or must they ship via a separate enabled resource pack?
- Do EME's emissive blend commands and Easy NPC's `PLAY_ANIMATION` / `SET_OPACITY` actions work live on Easy Model NPCs?
- Exact SNBT field syntax for referencing an EME profile in a `.npc.snbt` preset (confirm by exporting one Easy Model NPC from the in-game editor).

## Sources

- Archived v1 snapshot: [custom-npcs.md](../../archive/v1-snapshots/playbooks/custom-npcs.md).
