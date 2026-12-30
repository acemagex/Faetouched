---
title: Blockbench Setup, MCP & Editor Sharing
summary: Installing Blockbench and the MCP plugin, navigating tool quirks, running isolated profile copies, and sharing the editor safely across agents and humans.
kind: guide
status: active
updated: 2026-12-30
covers:
  - .mcp.json
  - art/blockbench/README.md
  - tools/bbmodel-uv-check.js
  - tools/bbmodel-rebone-check.js
relates_to:
  - knowledge/guides/blockbench/models-and-exports.md
  - knowledge/guides/custom-npcs/bodies-and-eme.md
---

# Blockbench Setup, MCP & Editor Sharing

## Installation & MCP Connection

- **Blockbench** 5.2.4 desktop (`C:\Program Files\Blockbench`, profile at `%APPDATA%\Blockbench`).
- **Blockbench MCP plugin** (v1.10.1): **File > Plugins > Load Plugin from URL** with exact URL `https://jasonjgardner.github.io/blockbench-mcp-plugin/mcp.js` (do not paste the repository URL). Appears as `MCP` in the plugin list.
- The plugin hosts a loopback-only HTTP MCP server at `http://localhost:3000/bb-mcp` (**Settings > General > MCP Server Port / Endpoint**, listening on `127.0.0.1` / `::1` with Host validation).
- **Open Blockbench before starting an agent session** that uses the `blockbench` MCP server (`.mcp.json` for Claude Code, `~/.gemini/config/mcp_config.json` for Antigravity). First-time MCP approval belongs to the user.
- Tool surface expands by project state: 18 tools with no project open (screenshots, offscreen views, modes, project creation, actions, dialogs, `geckolib_list_easings`), expanding to ~74 of ~155 when a GeckoLib Block project is active.

## Sharing the Editor & Ownership Rules

- **Single active tab:** The desktop MCP plugin operates on Blockbench's active project on the UI thread. Confirm which tab is active before an agent runs, and avoid concurrent manual and agent edits on the same tab.
- **Offscreen self-checks:** Agents verify geometry and paint via offscreen renders rather than asking the user to inspect every step.
- **`risky_eval` safety:** Runs arbitrary Node-capable JavaScript inside Blockbench. Keep **Settings > General > Enable risky_eval** off by default. **On a test copy** (a [parallel profile](#parallel-profile-copies) with a port of its own) any code may run without asking. **Never on port 3000,** the window the author works in (the author's call, 2026-12-30): check the port before the call.
- **Attribution & art boundary:** Models written through MCP carry `ai_used` and `ai_agents` metadata. Final art and textures belong to the author (`AGENTS.md` Rule #5). Agents build geometry, UVs, animations, exported JSON, and clearly labelled placeholders (`tools/placeholder-art.mjs` for 16x16 templates, or flat Blockbench fills for box-UV entities) — never image-generator assets unless explicitly requested.

## MCP Tool Quirks (v1.10.1)

| Area | Quirk & Workaround |
|---|---|
| **GeckoLib export** | Absent from `list_export_formats`. Use `geckolib_export_model`, `geckolib_export_animations`, `geckolib_export_display` (compile mode returns JSON in memory for inspection before writing). |
| **Loose cubes** | Unparented cubes export into an automatic `bb_main` bone. Place every cube in a named group (bone). |
| **Offscreen views** | The plugin has only 4, so a script deletes its own when done. `delete_offscreen_view` throws `"onContextMenu is not defined"` in 1.10.1, but its `finally` block still frees the view (verify with `list_views`). Views drop on MCP reconnect; recreate them before calling camera tools. |
| **Camera zoom** | Orthographic zoom is inverted: `1.6` zooms tight on a face; `0.3`–`0.35` frames a 32–55 px model in a 640 px render. |
| **Modes & tools** | Paint tools load only in Paint mode; `modify_cube` loads only in Edit mode (`set_mode`). Switching unloads the previous mode's tools; if deferred tool loading returns empty immediately after `set_mode`, retry once. Closing the project unloads every project tool, and `close_project` can hang at the save question. |
| **Project UV size** | New projects default to 16×16. Run `trigger_action project_window` (without auto-confirm), load `fill_dialog` while the dialog is open, and submit `{"texture_size":[128,64]}`. |
| **Painting & erasing** | `draw_shape_tool`'s `blend_mode` and `opacity` persist globally — pass `blend_mode: "default"` and `opacity: 255` on every call (rectangle ends are inclusive). Use `paint_fill_tool` with `fill_mode: "element"` for base colors. Erase with `eraser_tool` (size `100` wipes a 128×64 sheet in two stamps; size `1` with `connect_strokes: false` clears exact pixels). Before resizing a painted cube, erase its old UV area or stale paint remains. |
| **Linked textures** | `create_texture` from a file path may time out while still loading the linked PNG. Create a blank PNG on disk first, load it, then save edits cleanly via `trigger_action save_textures` (no dialog). Blockbench stores linked paths as absolute paths. |
| **Saving `.bbmodel`** | No dedicated save tool exists. Call `export_model` with codec `project`, `path`, and `options: {"bitmaps": false}` (verify no `data:` URI leaked into the file). Because `export_model` does not clear dirty state, closing prompts Save/Discard — verify the file on disk first, then pick Discard (Save opens a native OS dialog). |
| **Hidden window** | While Blockbench is minimized or hidden, `capture_app_screenshot` returns a stale frame, hiding save prompts. Bring the window forward or ask the user before clicking Discard. |
| **Opening files** | No plain MCP tool opens an existing `.bbmodel` without a native dialog. On a test copy a script can call `loadModelFile({ path, content })` via `risky_eval`, checking `ModelProject.all` first so an open tab with unsaved work is not misidentified. |
| **Mirroring** | `flip_in_place` flips each cube around its own center rather than mirroring a selection across an axis. Scripted box-UV mirroring must negate X, swap east/west faces, and flip face textures horizontally — validate by applying the script twice and checking identity. |

## Parallel Profile Copies

Run isolated Blockbench instances with `Blockbench.exe --userData <folder>` (parsed before the single-instance lock). Copy `%APPDATA%\Blockbench` to inherit plugins, assign each copy a unique **Settings > General > MCP Server Port** (press **Enter** — Tab does not save — then close cleanly and restart), and immediately run **File > Recent > Clear Recent Files** so an isolated agent copy cannot click into live repo models. Set each port with only that copy running: every window is titled "Blockbench", and a copy whose port is already taken starts no MCP server and says nothing.

Scripts can render PNG views directly over HTTP against a copy's MCP port (see `prototypes/blockbench-bench/render-views.js`, which reads base64 transparent PNGs from `set_camera_angle`).

## Installed Plugins

| Plugin (ID) | Purpose | Status |
|---|---|---|
| Blockbench MCP (URL plugin) | Agent control over Blockbench | Installed |
| GeckoLib Models & Animations (`geckolib`, 4.2.5) | Animated machines & creatures (BB 5.0–6.0) | Installed |
| Easy Model Entities Exporter (`easy_model_entities`) | `eme_entity` format for Easy NPC models | Installed |
| Resource Pack Utilities (`resource_pack_utilities`) | Batch re-export, spritesheets, missing-texture checks | Installed |
| Group Exporter (`outliner_group_exporter`) | Splits large Java models into per-block exports | Installed (untested on 5.2) |
| Asset Browser (`asset_browser`) | Vanilla texture & model scale references | Installed |
| Re-export on Save (`reexport_on_save`), Texture Stitcher (`texture_stitcher`) | Synced exports and single-sheet GeckoLib stitching | Installed |
| `tools/blockbench/geckolib_glowmask.js` (repo file plugin) | Full-brightness `_glowmask.png` + night preview inside Blockbench | Installed via File > Plugins > Load Plugin from File |
| Plaster (`plaster`) | Texture bleed fix | Optional, not installed |

Excluded plugins: `pbr_preview` (BB 4 only), `multi-layer` (superseded by NeoForge per-element `render_type`), `animated_java`, VoxelShape generators (MBD2 defines shapes in its editor), and unvetted third-party Minecraft MCP servers.

## Optional Headless Server (Not Installed)

`blockbench-mcp-plugin` ships a stdio headless server (Node 23.6+ and GPU required, ~130 MB download on first render) capable of editing `.bbmodel` files, validating Java/GeckoLib limits, and rendering PNG contact sheets without opening Blockbench. Never edit the same `.bbmodel` in both desktop Blockbench and headless mode simultaneously (Blockbench does not hot-reload disk edits). If adopted later, pin to a version tag and pass both `--root art/blockbench` and `--root minecraft/kubejs/assets`.

## Sources

- Archived v1 snapshot (including B-054 benchmark notes and 2026-11 NPC session logs): [blockbench.md](../../archive/v1-snapshots/playbooks/blockbench.md).
