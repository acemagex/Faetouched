# Blockbench MCP check (2026-11-20)

- Connected: yes. Blockbench 5.2.2 desktop, MCP plugin 1.10.1 (build a66e717a...), GeckoLib plugin 4.2.5.
- Tools, no project open: 18 enabled (of ~155 registered; get_capabilities include_tools). Matches the playbook.
- Tools, GeckoLib project (Block) + 1 cube: 74 enabled (counted from enabled flags; `undo` among them because of edit history).
- GeckoLib tools that appear with a GeckoLib project: geckolib_export_animations, geckolib_export_display, geckolib_export_model,
  geckolib_get_format_info, geckolib_get_keyframe_easing, geckolib_reverse_keyframe_easing, geckolib_set_keyframe_easing,
  geckolib_set_project_settings, geckolib_validate_model (+ geckolib_list_easings, always on). 10 total.
- Format list includes `geckolib_model` ("GeckoLib Animated Model").
- Export codecs (list_export_formats): 16, none is GeckoLib: bedrock, bedrock_entity_file, bedrock_old, bedrock_voxel_shape,
  collada, fbx, gltf, image, java_block, modded_entity, obj, optifine_entity, optifine_part, project, skin_model, stl.
  With a GeckoLib project open only `project` (bbmodel) is available; GeckoLib geo/animation/display export goes through the
  geckolib_export_* tools instead (compile mode returns JSON without writing).
- Round trip: create_project(geckolib_model) -> geckolib_set_project_settings(Block, faetouched, mcp_roundtrip_test) -> place_cube
  16^3 -> offscreen view screenshot rendered the cube -> geckolib_validate_model valid (0/0) -> geckolib_export_model compiled
  470 bytes, identifier geometry.mcp_roundtrip_test, loose cube wrapped into auto bone `bb_main`.
- Failures / oddities:
  - delete_offscreen_view returned error "onContextMenu is not defined", but list_views showed the view gone (plugin bug, harmless).
  - trigger_action close_project (confirmDialog false) left the project open, presumably at the unsaved-changes prompt; the
    Blockbench window was hidden so the app screenshot was stale. The author closed the tab without saving;
    get_capabilities then showed project: null, and the 56 project-only tools left the session's tool list (dynamic tools/list).
  - risky_eval shows enabled:true: the playbook says keep Settings > General > Enable risky_eval off. Not called.
  - Hytale tools are registered (disabled) in the plugin; irrelevant here.
- No files written to the repo; nothing committed.
