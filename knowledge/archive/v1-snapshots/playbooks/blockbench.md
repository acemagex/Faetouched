---
type: Playbook
title: Blockbench
description: Co-authoring models in Blockbench with Claude through the Blockbench MCP plugin: setup, how the editor is shared, which plugins to use, the Java block-model and GeckoLib rules for Multiblocked2 machines, and lessons for modelling jobs from the B-054 benchmark.
tags: [art, models, blockbench, factories, tooling]
mods: { mbd2: "21.1.3", geckolib: "4.9.6", athena: "4.0.6" }
status: draft
generated: { by: claude-code/claude-opus-5-5, at: 2026-12-18T02:20:09Z }
files: [../../.mcp.json, ../../art/blockbench/README.md]
sources:
  - id: mcp
    resource: https://github.com/jasonjgardner/blockbench-mcp-plugin
    title: Blockbench MCP plugin, README, headless/README.md and server/net.ts at v1.10.1, read 2026-11-20
  - id: plugins
    resource: https://github.com/JannisX11/blockbench-plugins/blob/master/plugins.json
    title: Blockbench plugin list (plugins.json), versions and Blockbench limits, read 2026-11-20
  - id: gl
    resource: ../../minecraft/mods/geckolib-neoforge-1.21.1-4.9.4.jar
    title: Installed GeckoLib jar (AutoGlowingTexture, easing names)
  - id: mbd2
    resource: https://github.com/Low-Drag-MC/Multiblocked2
    title: Multiblocked2 source at tag v21.1.3 (GeckoLib renderer, state animations, keyframe events), read by a research subagent 2026-11-20
  - id: nf
    resource: https://github.com/neoforged/NeoForge
    title: NeoForge 21.1.265 client jar from Prism's libraries folder (block model element and face deserializers), read 2026-11-20
  - id: check
    resource: ../../reference/research/2026-11-20-blockbench-mcp-check.md
    title: Connection check by a separate Claude session through the blockbench MCP server, 2026-11-20 (its notes)
  - id: npcs
    resource: ../../art/blockbench/npcs/README.md
    title: The nine NPC modelling sessions' final reports and hand-over notes, 2026-11-21 to 22 (their brief and model notes are in this README)
  - id: probe
    resource: http://localhost:3000/bb-mcp
    title: MCP handshake and tools/list against the running plugin, 2026-11-20
---

# Setup

- **Blockbench** 5.2.4, desktop (installed with winget; 5.2.2 when set up on 2026-11-20).
- **Blockbench MCP plugin** 1.10.1: File > Plugins > Load Plugin from URL, with exactly `https://jasonjgardner.github.io/blockbench-mcp-plugin/mcp.js`.[^mcp] Pasting the repository's address instead gets saved as a plugin that never runs (it happened on 2026-11-20). It appears as "MCP" in the plugin list.
- The plugin runs an MCP server inside Blockbench at `http://localhost:3000/bb-mcp` (Settings > General > MCP Server Port and Endpoint). By default it listens on 127.0.0.1 and ::1 only and checks the Host header, so nothing outside this computer can reach it.[^mcp]
- Claude Code connects through `.mcp.json` (server `blockbench`, project scope). Claude Code connects at session start, so **open Blockbench before starting the session**; otherwise the server shows as failed until reconnected. The first session after the server was added asks the author to approve it once. Auto mode refused pre-approving it with `enabledMcpjsonServers` in `.claude/settings.json` ("undermining oversight", 2026-11-20): that approval stays the author's.
- With no project open the server offers 18 tools (screenshots, offscreen views, modes, project creation, actions, dialogs, `geckolib_list_easings`); with a GeckoLib Block project open, 74 of the about 155 it registers.[^probe][^check]
- The first session after setup approved the server and made a round trip (2026-11-20): a GeckoLib project (model type Block) with one cube, rendered in an offscreen view, validated with no errors, and compiled to geo JSON in memory.[^check]

# Tool quirks

- GeckoLib isn't in `list_export_formats` (16 codecs, `java_block` among them; with a GeckoLib project open only `project`). Export with `geckolib_export_model`, `geckolib_export_animations` and `geckolib_export_display`; their compile mode returns the JSON without writing a file, so check an export before it lands in `kubejs/assets`.[^check]
- Loose cubes go into an automatic bone `bb_main` on export: give every part a named bone (group), since animations target bones by name.[^check]
- `delete_offscreen_view` fails with "onContextMenu is not defined" (a plugin bug, it seems) but the view is gone anyway: confirm with `list_views`.[^check] Offscreen views don't survive an MCP reconnect either: the Mason's view was gone after one mid-task, and camera calls failed until a new view was made (2026-11-21).
- From the Smith NPC model (2026-11-21, MCP 1.10.1, an Easy Model Entity project; the session's own notes):[^npcs]
  - **Painting:** `draw_shape_tool`'s `blend_mode` and `opacity` stick as Blockbench's paint settings. One call with `set_opacity` at 0 made every later rectangle paint transparent, which wiped the texture, so pass `blend_mode: "default"` and `opacity: 255` on every call. Rectangle ends are inclusive. To erase, use `eraser_tool` (brush size 1, `connect_strokes: false`): a `set_opacity` rectangle at 0 leaves the pixels.
  - **Linked textures:** `create_texture` from a file path timed out but had loaded the texture, linked to that path. So write a blank PNG first and load it that way; `save_textures` (through `trigger_action`) then writes it with no dialog. Blockbench stores the link as an absolute path only.
  - **UV size:** a new project's UV size is 16 x 16. Set it with `trigger_action project_window` (no auto-confirm), then `fill_dialog` with `{"texture_size":[128,64]}`. The same dialog shows AI Used and AI Agents, already filled in by the plugin.
  - **Modes:** paint tools appear only in Paint mode, and `modify_cube` and its relatives only in Edit mode (`set_mode`). Each switch drops the other mode's tools until they are loaded again.
  - **Saving:** no tool saves a project. `export_model` with codec `project`, a `path` and `options: {"bitmaps": false}` writes the `.bbmodel`; without that option it embeds the texture. It doesn't give Blockbench a save path either, so closing asks "Do you want to save your model?". Check the written file first, then pick Discard: Save opens a native Save As dialog.
  - **The file format:** in `.bbmodel` 5.0 files, groups sit in a separate `groups` list, and a cube's `uv_offset` is left out when it is [0, 0].
  - From the Prospector (2026-11-22):[^npcs]
    - **No skeleton:** `create_project` with format `eme_entity` opens an empty project with no preset-skeleton dialog, so the bones are made by hand.
    - **Texture embedded once:** one early export embedded the blank texture despite `bitmaps: false`; later exports didn't (cause unknown). Check the saved file for a `data:` source.
    - **Camera zoom:** the orthographic zoom works backwards: 1.6 showed only the face, and 0.35 framed a 32 px model.
    - **Closing:** with the save prompt visible in a screenshot, `emulate_clicks` on Discard closed it (the first time this was confirmed).
    - **Connections:** Blockbench's MCP panel can list more than one Claude Code session; the parent session's client reconnects once Blockbench opens (likely the second one seen).
  - From the Cultivator (2026-11-22):[^npcs]
    - **Fill by cube:** `paint_fill_tool` with `fill_mode: "element"` paints a cube's whole box-UV layout in one call. Fill base colours that way, then paint rectangles only for the details: about half the calls.
    - **Erasing:** `eraser_tool` at size 100 wipes a 128 x 64 sheet in two stamps, and at size 1 it takes a list of exact pixels in one call.
    - **Rotation order:** a cube turns about X, then Y, then Z, so to turn a part about its own length, build it along X.
  - From the Metallurgist (2026-11-22):[^npcs] `fill_dialog` exists only while a dialog is open (load it after `project_window` opens one), and closing the project unloads every project tool at once. Overlay parts as wide as what they wrap (a scarf against the head) flicker where their side faces share a plane: move one by a pixel or inflate it.
  - From the Artificer (2026-11-22):[^npcs] while Blockbench's window is hidden, every action returns the same stale screenshot, so a save prompt can't be seen or clicked: bring the window to the front, or ask the author to click Discard. To resize a painted cube, remove it and place it again, wiping its old UV area with the eraser first, or the old paint stays.
  - From the Alchemist (2026-11-22):[^npcs] loading a mode's tools straight after `set_mode` can come back "No matching deferred tools found"; the same request a moment later works (cause unknown, likely the tool list refreshing after the switch).
  - **Opening:** no plain tool opens an existing `.bbmodel` without a native dialog (as of 2026-11-21). `risky_eval` can: `loadModelFile({ path, content: require('fs').readFileSync(path, 'utf8') })` opens it with its linked texture (B-054's `render-views.js`, 2026-11-24). If a tab already holds that file, it switches to that tab instead of opening a new one (Blockbench's `app.asar`), so check `ModelProject.all` for the path first before treating the current tab as the new one: that tab may hold unsaved work (a reviewer caught it). Keep that to scripts the author runs, since `risky_eval` runs any code.
- **Mirroring:** `flip_in_place` turns each cube about its own centre, not the selection about one axis (the Mason, 2026-11-21). Mirroring a box-UV model by script takes more than negating X: each cube's east and west faces swap and every face's texture flips horizontally, or the sides show the other side's paint, drawn reversed. Check a mirror script by applying it twice: the result must equal the original (the Smith's flip, 2026-11-22).
- `close_project` (through `trigger_action`) left an unsaved project open, most likely at Blockbench's save prompt, and while Blockbench's window is hidden `capture_app_screenshot` shows an older state, so the prompt couldn't be seen. Don't answer it blind: ask the author to close the tab.[^check]

# Parallel copies

- Blockbench is installed in `C:\Program Files\Blockbench` (not under `%LOCALAPPDATA%`); its profile is `%APPDATA%\Blockbench`.
- `Blockbench.exe --userData <folder>` runs a separate copy on its own profile: the switch is read before the single-instance check (`app.asar`, 2026-11-24). Copy the author's profile to get the same plugins and settings, then give each copy its own Settings > General > MCP Server Port. Used by the benchmark in `prototypes/blockbench-bench/` (B-054), with ports 3101 to 3104.
- Setting the port: type it and press Enter (Tab left it unsaved), close the copy normally so the setting is written, and start it again. Every copy's window is titled "Blockbench", so set one with only it running; a copy whose port is taken starts no MCP server and says nothing (2026-11-24).
- A copied profile keeps the author's File > Recent list (repo models such as `mason.bbmodel`, with linked textures in `minecraft/kubejs/assets/`), so an agent driving that copy is one click from opening a repo model and saving over it: clear it (File > Recent > Clear Recent Files) before any agent uses the copy (a reviewer found it, 2026-11-24).
- **Rendering views to files:** a script can call a copy's MCP server over HTTP itself (`prototypes/blockbench-bench/render-views.js`). `set_camera_angle` on an offscreen view returns the frame as base64 PNG with a transparent background, so the script saves it. An orthographic camera at zoom 1 shows only a chest; at zoom 0.3 a model about 55 px tall fills a 640-pixel frame. In plugin 1.10.1 `delete_offscreen_view` reports "onContextMenu is not defined" (2026-11-24), but its `finally` block still frees the view, so the plugin's limit of 4 offscreen views isn't used up (13 renders ran in one go; a reviewer read the plugin's code).

# Sharing the editor

- The desktop plugin works on Blockbench's one active project, on the editor's thread: while Claude runs a tool, the author waits. Say which tab is meant before Claude starts, and don't edit the same project at the same moment.
- Claude checks its work with screenshots of offscreen views rather than asking the author to look.
- `risky_eval` runs arbitrary JavaScript inside Blockbench, which has Node access. Clearing Settings > General > Enable risky_eval hides the tool and refuses its calls;[^mcp] keep it off unless the author turns it on, and even then Claude uses it only with the author's say-so for that call. It was found switched on at the first check (2026-11-20).[^check] Two standing say-sos, for the bench's own Blockbench copies only (ports 3101 to 3104, never the author's at 3000): `render-views.js` opening and closing finished models to render them, and `close-copies.js` closing the projects a finished run left open with Blockbench's no-prompt `ModelProject.close(true)`, before each new pair (the author's calls, 2026-11-25, B-072). A run's files are saved in its `out/` folder by then, so nothing is lost, and a save prompt never needs answering.
- Every model Claude writes is marked with the plugin's `ai_used` and `ai_agents` fields.[^mcp]
- The author makes all final textures. Claude builds geometry, UVs, animations and the exported JSON, and may make placeholder textures by the project's placeholder script (`tools/placeholder-art.mjs`) or, for entity and NPC models whose box-UV layouts the script's 16x16 templates can't cover, by painting flat colours with Blockbench's own tools (the author's call, 2026-11-21). Each one is listed as a placeholder, and none comes from an image generator: skip any image-generation skill.

# Files

- Editable projects: `art/blockbench/<system>/<model>.bbmodel` (see its [README](../../art/blockbench/README.md)). Textures stay separate PNGs linked from the project.
- Exports go under `minecraft/kubejs/assets/<namespace>/`: Java block models in `models/block/`, GeckoLib models in `geo/<name>.geo.json`, animations in `animations/<name>.animation.json`, textures in `textures/`.[^mbd2]
- Commit each `.bbmodel` with what it exports. The exception is rough NPC models (`art/blockbench/npcs/`), which are committed before they're exported, since the export comes with the animation pass ([the brief](../../art/blockbench/npcs/README.md)).

# Two model kinds for Multiblocked2

Each machine state takes a block model or a GeckoLib model ([MBD2 machines](/technical/mbd2/mbd2-machine-design.md) "Rendering").

**Java block models** (baked, cheap; for parts and machines players build many of):
- Elements must stay inside -16..32 on every axis,[^mcp] and an element rotates on one axis by -45, -22.5, 0, 22.5 or 45 degrees only (the game rejects other angles).[^nf] Larger formed-state models get split into one model per block (Group Exporter, below).
- Connected textures for casing blocks come from [Athena](/archive/mods-legacy/athena.md) (`ctm`, `giant`, `pillar` loaders); whether MBD2's own machine renderer goes through Athena is untested.
- Glowing faces: NeoForge reads `neoforge_data` on elements and faces (`block_light`, `sky_light`).[^nf] Claude adds it to the exported JSON; whether a Blockbench export keeps it is untested.

**GeckoLib models** (animated, drawn every frame; for showpiece machines):
- Use the **GeckoLib Models & Animations** plugin (id `geckolib`, 4.2.5, Blockbench 5.0.0 to 6.0.0), model type **Block**. It replaces the deprecated GeckoLib Animation Utils (`animation_utils`, capped at Blockbench 5.0.0).[^plugins]
- The model type is forgotten when Blockbench closes (plugin issue #901): check it says Block before every export.
- GeckoLib 4.9.3 has no bezier easing: don't use bezier keyframes, or turn on the plugin's "Bake in bezier keyframes". The blockbench-mcp GeckoLib validator follows GeckoLib 5.5, so its pass doesn't prove a model loads on 4.9.3.[^gl][^mcp]
- GeckoLib takes one texture per model; Texture Stitcher merges several.
- Glow: MBD2's "Use Glowing Layer" reads a second texture `<texture>_glowmask.png` beside the main one, which the author draws.[^gl][^mbd2]
- With MBD2's "Schedule State Animation" on, each animation is named exactly like its machine state. Instruction keyframes fire MBD2's custom keyframe event on the client, the likely hook for [Photon](/technical/mods/content-and-qol/photon.md) effects (untested).[^mbd2]

**Creatures without Blockbench open:** `node tools/mob-export.js <mob>` writes a creature's geometry, animations and glow from its `.bbmodel` and `<mob>.mob.json` (the manifest's fields are at the top of the tool), and `--check` compares them with the files on disk. Its walk is the same, value for value, as the one Blockbench's GeckoLib plugin compiled from the Leshy (`node tools/test-mob-export.js`). It writes box UVs and cubes only, and refuses bezier keys and Molang.

**A half-strength glowmask pixel is see-through in the game** (GeckoLib 4.9.4's `AutoGlowingTexture`, read in its source 2026-12-16): it empties the body's texture under every painted pixel and draws the glow there at the mask's alpha. The preview below blends over the body instead, so it looks solid in Blockbench. The Leshy's mask has 1,200 such pixels, so `mob-export.js` blends the mask into a `<texture>_glow.png` that is drawn over the whole body, which gives the preview's look.

**Seeing the glow in Blockbench:** `tools/blockbench/geckolib_glowmask.js`, a plugin written by the Gemini session of the Leshy at the author's request (2026-12-14), draws `<texture>_glowmask.png` at full brightness over the linked texture, with a night preview, and adds nothing to the project or its exports. Load it with File > Plugins > Load Plugin from File; its three commands are in the View menu. `node tools/test-geckolib-glowmask.js` tests its helpers and its load and unload against stand-ins for Blockbench's classes.

# NPC models

NPCs are a separate pipeline: Easy NPC renders Blockbench models only through the [Easy Model Entities](/archive/mods-legacy/easy_model_entities.md) mod (installed 2026-11-20), which reads the `.bbmodel` itself in its own "Easy Model Entity" format, with fixed bone names, linear or step keyframes and no GeckoLib. The rules are in [custom NPCs](/playbooks/custom-npcs.md).

# Modelling lessons

From the B-054 benchmark (2026-11-24 and 25): 16 runs of the Tailor from one brief and one reference, by Opus, Fable, Gemini Neon and Gemini Carbon ([results](../../prototypes/blockbench-bench/README.md)). The author picked Gemini Neon xhigh run 2 as the draft and named Neon xhigh run 1 second, as readable and executing the reference's concept well (2026-11-25, B-069). The author's direction for the pack's NPCs (ambition, variance, how each session works) is in the [cast brief](../../art/blockbench/npcs/README.md); the lessons here hold for any modelling job.

- **Which model drafts:** Gemini Neon XHigh, as [0015](/archive/decisions/0015-creative-work-on-gemini.md) says. Both of the author's picks came from it, and they differ in head and proportions, so its run-to-run variance is real and useful. When the author will choose, run two drafts. Cost: a Neon xhigh run took 26 to 27 minutes and roughly a sixth of Gemini's five-hour window (an estimate from its share of tokens: the meter was read only per pair, 40 to 41% for Neon plus Carbon); Opus xhigh cost $8 to $9 at API rates, Fable xhigh $18 to $24.
- **Variance is the point:** the two picks share readability and a confident take on the concept, not a set of shapes. Don't turn a winning model into a template for the next one.
- **Colour before the first look:** a blank linked texture renders every cube invisible, so fill base colours before the first render (15 of 16 runs found this out by trial).
- **Whole figure first:** block out every part and fill base colours, then make the first review about silhouette and proportions only, before any detail paint. Neon xhigh run 2's first whole-figure review moved the head, collar and shoulders (step 208) before detail began.
- **How to review a render**, so a review neither praises itself nor chases taste. Self-reviews in the benchmark ran high ("stunning", "perfect"), and one run's notes called its sheet clean while 36 stray pixels sat on it. So each pass:
  1. Describe what the render shows, plainly, before judging: what reads from 10 blocks, what doesn't.
  2. List the checkable defects and fix them all: gaps, flicker on shared planes, paint on the wrong face, stray pixels, broken brief rules.
  3. Check the take against the run's own plan and the brief's aims (a readable silhouette, the character's role, at home in Minecraft), not against taste or the reference's details. Name the one change that would most help readability, if any, and make it or say why not.
  4. Stop when no defect remains and step 3 names nothing that hurts readability. Leave stylistic choices to the author.
- **Check the texture by script** after resizing or re-placing painted cubes: `node tools/bbmodel-uv-check.js <model.bbmodel> [texture.png] [--erase]` lists paint outside every face (stray pixels, which `--erase` clears) and transparent holes inside faces. In a task worktree, pass the texture path: the model's own link points into the main folder. An eraser pass by eye missed a column in 9 cubes (2026-11-25).

# Stave patterns

The author models the staff designs himself (his word, 2026-12-14). A stave pattern is the mask of cells `stint:carve` keeps ([Stint's contract](/technical/suite-bridges/suite-stint.md), "The workpiece is a mask of cells"), 16 cells to a block, and a guide's boxes are half-open `{x0, y0, z0, x1, y1, z1}` in cells, which is a Blockbench cube's `from` and `to` as they stand. So a pattern is a Java Block/Item project of unrotated cubes on whole numbers.

- **The template:** `art/blockbench/staves/stave-template.bbmodel`, written by a script in the 5.0 file shape of the NPC projects: one example shaft, and a locked, unexported frame of thin bars round a 16 by 32 by 16 log with a ring at one block. Its rules for the author are in [the folder's README](../../art/blockbench/staves/README.md).
- **The check:** `node tools/stave-boxes.js <file.bbmodel> [--size x,y,z]` fails on a cube off the whole numbers, rotated, inflated, outside the log, or a pattern in more than one piece, and otherwise prints `{"boxes": [...]}` for a guide. Cubes that are not exported, or sit under a group that is not, are left out.
- **One cell at a time:** `tools/blockbench/stave_cells.js`, a plugin written for the author's "target one cell and either extrude or remove that cell" (2026-12-14), adds the tools Add Cell and Remove Cell, with a marker on the cell a click would take. Removing cuts every cube holding the cell into at most six boxes, height first; adding grows the clicked cube when its face is one cell and otherwise makes a 1 by 1 by 1 cube. It was written from Blockbench 5.2.4's own bundled code (`resources/app.asar`: a tool's `onCanvasClick` gets `{type, element, face, intersects}`, locked elements are skipped, the scene is shifted by half a block for formats without a centred grid, `add_cube`'s undo and `Canvas.updateView` calls). `node tools/test-stave-cells.js` tests the cell arithmetic and runs the tools against stand-ins for Blockbench's classes; four mutants of the arithmetic fail it.
- **Run in the real editor (2026-12-14, Blockbench 5.2.4, through the MCP's `risky_eval`):** the plugin was loaded on the author's word with `new Plugin().loadFromFile({path}, false)`, which skips Blockbench's "only load plugins you trust" confirm, and is remembered as a file plugin at its path in this repository, so an edit to the file takes effect on Blockbench's next start or a plugin reload. Both tools landed on the toolbar (`Toolbox.add`). In a scratch Java Block/Item project, with clicks made through Blockbench's own `Preview.raycast` at screen points projected from model points: a click on a shaft's wide east face made a 1 by 1 by 1 cube at the right cell, a click on that cube's face grew it, the marker stood on the cell a click would add, Remove Cell cut the shaft into four boxes with the clicked cell gone (130 cells left of 131), and three undos and redos restored each state. `Undo` does not exist while no project is open. That run was of 0.1.0; a review against the asar then failed it on its error path (`Undo.cancelEdit()` does not revert, so a click failing part-way left a change with no undo step), and 0.1.1 ends a failed edit with what it reached, keeps Mirror Modeling out of its edits, maps a new cell's UVs as `add_cube` does, steps off its tools before unloading, and says when a cube it cannot cut still fills the cell. The re-review passed, and 0.1.2 takes its smaller points (a failed edit is ended only if the plugin began it, with the aspects it began with, and cancelled with a revert if even that fails). 0.1.1 and then 0.1.2 were reloaded into the author's Blockbench (`plugin.reload()`), the tools once each on the toolbar, with his template open and untouched; their changed paths ran only against the stand-ins.
- **Not checked (2026-12-14):** how the tools and the marker look on screen (Blockbench's window was hidden, so its screenshot was stale), and the template opened by hand, though it shows in Blockbench's recent files with a thumbnail of its frame.
- **Set aside the same evening (the author's call, 2026-12-14):** "I think we're gonna be better suited authoring our own pattern authoring system in game." Patterns will be shaped in the game, on the suite's carving (B-197, his goal for 2026-12-15); the template, the check and the plugin stay as they are and nothing more is added to them, so the Tidy Cells action offered for the plugin is not built.
- **Open:** whether the log is one block or two (the test workpiece is one; the contract's log is two); whether the held staff's item model comes from the same project; how a pattern reaches the game (Cantrip's frames, Stint's segment 16).

# Plugins

| Plugin (id) | Use here | State |
|---|---|---|
| Blockbench MCP (loaded from URL, not in the plugin list) | Claude drives Blockbench | Installed 2026-11-20 |
| GeckoLib Models & Animations (`geckolib`) | Every animated machine | Installed 2026-11-20 (4.2.5) |
| Resource Pack Utilities (`resource_pack_utilities`, min 5.0.2) | Batch re-export, frame-to-spritesheet for animated screens, missing-texture check | Installed 2026-11-20 |
| Group Exporter (`outliner_group_exporter`) | Splits a big model into per-block Java models | Installed 2026-11-20; untested on 5.2 |
| Asset Browser (`asset_browser`) | Vanilla textures and models as scale and palette references | Installed 2026-11-20 |
| Re-export on Save (`reexport_on_save`), Texture Stitcher (`texture_stitcher`) | Keep exports in sync; one sheet for GeckoLib | Installed 2026-11-20 |
| Plaster (`plaster`) | Fix texture bleed | Optional, not installed |
| Easy Model Entities Exporter (`easy_model_entities`) | NPC models for Easy NPC ([custom NPCs](/playbooks/custom-npcs.md)); adds the `eme_entity` format | Installed by the author 2026-11-21, from Blockbench's plugin list (the reviewed release) |

Considered and left out: `pbr_preview` (Blockbench 4 only), `multi-layer` (Forge's old format; NeoForge's per-element `render_type` covers it), `animated_java` and other display-entity tools, VoxelShape generators (MBD2 sets shapes in its editor), and third-party Minecraft MCP servers (small, unvetted, and duplicating blockbench-mcp, `tools/placeholder-art.mjs` and `reference/vanilla/`).[^plugins]

# The headless server (not installed)

The same repository has a stdio server that edits `.bbmodel` files without Blockbench: validation against Java limits and GeckoLib rules, Java block and Bedrock exports, and PNG contact-sheet renders (Node 23.6 or later and a GPU; about 130 MB downloaded on the first render). Several agents can use it while the author works in Blockbench, but Blockbench doesn't reload a file changed on disk, so never edit one file in both.[^mcp] If adopted: pin it to a tag (`github:jasonjgardner/blockbench-mcp-plugin#v1.10.1`), give it `--root art/blockbench` and a second `--root minecraft/kubejs/assets` so linked textures render.

# Open questions

- Does MBD2 load a GeckoLib model from `kubejs/assets` when its resource location is typed in? Its file picker only browses `minecraft/ldlib2/assets/<namespace>/`, which is outside git.
- Do Sodium and Iris (with shaders) honour `neoforge_data` light on block-model faces?
- Does MBD2's GeckoLib renderer work on GeckoLib 4.9.3 (built against 4.8.4)? Shared with [Multiblocked2](/technical/mods/core-and-tooling/mbd2.md).
- Does Blockbench's own Flip rename left and right parts (a session's note, 2026-11-22), or could it replace a mirror script?

[^mcp]: blockbench-mcp README, `headless/README.md` (tools, limits, rendering) and `server/net.ts`/`net-security.ts` (loopback listen and Host checks) at v1.10.1; GeckoLib tool conditions and the 5.5 basis from a research subagent's read of the source, 2026-11-20.
[^plugins]: `plugins.json` entries checked 2026-11-20: `geckolib` 4.2.5 (min 5.0.0, max 6.0.0), `animation_utils` 4.1.3 (max 5.0.0), `resource_pack_utilities` 1.10.0 (min 5.0.2), `outliner_group_exporter` 1.0.0, `asset_browser` 1.2.2, `reexport_on_save` 2.0.0, `texture_stitcher` 1.0.7, `plaster` 1.1.0. Issue #901 and the bezier setting from the plugin's repository, via the research subagent.
[^gl]: `node tools/jar.js grep` on the jar: `_glowmask` in `cache/texture/AutoGlowingTexture.class`; no `bezier` easing (research subagent).
[^mbd2]: Research subagent's read of the MBD2 source at v21.1.3: GeckoLib renderer options (glowing layer, translucent, scheduled state animations), `MachineCustomKeyframeEvent`, the file picker's `ldlib2/assets` folders.
[^nf]: `node tools/jar.js grep` and `class` on `neoforge-21.1.265-client.jar` (Prism's libraries folder): `neoforge_data` in `BlockElement$Deserializer` and `BlockElementFace$Deserializer`; `BlockElement$Deserializer.getAngle` accepts an absolute angle of 0, 22.5 or 45 and throws "Invalid rotation" otherwise; `block_light` and `sky_light` are fields of `net/neoforged/neoforge/client/model/ExtraFaceData` in `neoforge-21.1.265-universal.jar` (2026-11-20).
[^check]: The connection check run by a separate session, 2026-11-20 (Blockbench 5.2.2, MCP plugin 1.10.1, GeckoLib plugin 4.2.5): tool counts from the tools' `enabled` flags, `list_export_formats`, the round trip and the two tool failures; it found Enable risky_eval switched on.
[^npcs]: The nine NPC modelling sessions' final reports to their parent session, 2026-11-21 to 22 (Blockbench 5.2.2, MCP plugin 1.10.1, Easy Model Entities Exporter); the Smith's notes were first written in `art/blockbench/npcs/README.md`, then moved here.
[^probe]: `initialize` returned serverInfo "Blockbench MCP" 1.10.1; `tools/list` with no project open returned 18 tools (2026-11-20).
