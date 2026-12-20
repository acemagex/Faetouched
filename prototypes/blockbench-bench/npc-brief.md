# Brief: the {{NAME}}, an NPC model in Blockbench

Build a Blockbench model of the **{{NAME}}**, a fae townsperson in a Minecraft 1.21.1 modpack, from the picture `reference/{{ID}}.{{EXT}}`. The model is for Easy NPC, which renders Blockbench models through the Easy Model Entities mod (EME). You work alone: nobody will answer questions, so make your own calls and note them.

You drive Blockbench through the `blockbench` MCP tools. That Blockbench window is yours alone. Work only inside this folder.

## What to hand in

All in `out/`:

- `{{ID}}.bbmodel`: the project.
- `{{ID}}.png`: its one texture, linked from the project, not embedded.
- `notes.md`: your plan (silhouette, what you kept from the picture, what you simplified, the bone tree), the final height, cube and bone counts, and any problems you hit with the tools.

## Direction

- **Be ambitious, don't mirror the picture.** The picture gives the character, palette and props. The model is your own take, and better is fine. A bold take that reads well beats a safe copy.
- **Make it feel at home in Minecraft.** The picture carries more detail than Minecraft takes (dense hair, soft gradients, tiny parts). Simplify into clean, readable blocks. Next to a player or a villager it should look like it belongs.
- **Structure it for others to work on:** clear names, a tidy outliner, a tidy texture layout. An artist will paint over your texture and an animator will rig from your bones.
- **Prepare it for animation**, which comes later (see "Rig").
- When this brief and the picture pull different ways, decide which wins for this model and say so in one line of your plan.

## Format

- Make a new project in the **Easy Model Entity** format (`eme_entity`). It opens with no skeleton: make the bones yourself.
- Mark the model with the MCP plugin's `ai_used` and `ai_agents` fields.

## Style and scale

- **Work on the pixel grid.** Cube sizes and positions are whole pixels. Box UV at one texel per pixel, as vanilla mobs do. Use `inflate` only for overlay layers (a coat over the body, a hat band), the way the player's outer layer works.
- **Rotate cubes only for accents** (an ear, a horn, a tool head), and only at multiples of 22.5 degrees. Everything else stays axis-aligned.
- **Height and proportions follow the character:** a player is 32 px (2 blocks). This cast is stylised, often with big heads, and stands roughly 24 to 43 px tall. That range is a guide, not a rule: take the character's shape from its picture and let its proportions, and with them its height, vary as that shape needs.
- **Cubes:** enough to read clearly from 10 blocks away and no more, somewhere around 40 to 150 (EME's hard limit is 512 cubes and 128 bones).
- **Keep the silhouette strong.** The profession should be readable from its outline alone: a tool, a hat, an apron, a pack.

## Rig

- **Required bones**, lowercase: {{BONES}}, as siblings at the top, like vanilla's humanoid model. Pivots at the real joints: the neck for `head`, the shoulders for the arms, the hips for the legs{{WING_PIVOTS}}.
- **Left and right are the character's own.** With the face toward -Z, the character's left is at **-X** in Blockbench (EME turns a pivot into (-x, 24-y, z)). So `left_arm` sits at -X and `right_arm`, which holds the tool, at +X.
- **Every part that could move gets its own child bone**, pivoted where it attaches: ears, hair tufts, horns, antennae, coat tails, a satchel, goggles that flip up and so on, each named for what it is (`left_ear`, `coat_tail`).
- **Held tool:** a child bone of `right_arm` named for the tool (`tool_hammer`, `tool_pick`), pivoted at the grip. Also add `right_hand` and `left_hand` groups at the grip points, where EME draws held items.
- **The rest pose sits in the cubes.** Every bone's own rotation stays 0. Stand in a neutral pose: arms down or slightly out, feet apart, facing the front.
- **Name every cube** (`hat_brim`, `coat_front`, never `cube`) and put every cube inside a named group.

## Texture (a placeholder)

- One 64x64 or 128x64 or 128x128 texture. UV islands don't overlap, left and right limbs get their own areas, and the layout is tidy enough for an artist to paint over.
- **Flat colours only**, from the picture's palette, at most one light and one dark shade per face, filled with Blockbench's paint tools. No image generator, no detailed painting.
- No stray paint outside the faces, and no transparent holes inside them.

## Not in this job

Animations, exports to the game, glow or translucency.

## How to work

1. Look at the picture closely and write your plan into `out/notes.md` first.
2. **Block out the whole figure and fill base colours before your first look.** A blank linked texture renders every cube invisible, so fill each cube's base colour (`paint_fill_tool`, `fill_mode: "element"`) before the first render.
3. **Make the first review about silhouette and proportions only**, from the four views (front, back, side, three-quarter). Fix those before any detail paint.
4. Then add detail, checking the four views after each major step. **Review each render this way**, so a review neither praises itself nor chases taste:
   1. Describe what the render shows, plainly, before judging: what reads from 10 blocks away, and what doesn't.
   2. List the checkable defects and fix them all: gaps, flicker on shared planes, paint on the wrong face, stray pixels, broken rules from this brief.
   3. Check the take against your own plan and this brief's aims (a readable silhouette, the character's role, at home in Minecraft), not against taste or the picture's details. Name the one change that would most help readability, if any, and make it or say why not.
   4. Stop when no defect remains and step 3 names nothing that hurts readability.
5. Before you finish, render the four views once more and describe in `notes.md` what you'd still improve.
6. Save the project to `out/{{ID}}.bbmodel` and the texture to `out/{{ID}}.png`, then check both files exist and that the project links the texture rather than embedding it.
7. Leave the project open in Blockbench. Don't close it or answer a save prompt.

Never use the `risky_eval` tool. Accept no terms or licences.

## Known tool quirks (Blockbench 5.2.2, MCP plugin 1.10.1)

- **Full paths:** Blockbench's tools take the full path of a file in this folder (not `out/{{ID}}.png` but this folder's full path followed by `out\{{ID}}.png`); a relative path, a URL, `..` or a path outside this folder is refused. Anything you save goes under `out/`.
- **Not available:** `emulate_clicks`, `risky_eval`, texture sets, and Blockbench actions that open files, export through a dialog, save the project in place, close it, share it, or change plugins or settings.
- **Modes:** paint tools appear only in Paint mode, and `modify_cube` and its relatives only in Edit mode (`set_mode`). Each switch drops the other mode's tools; if loading them straight after a switch finds nothing, try again a moment later.
- **UV size:** a new project's UV size is 16 x 16. Set it with `trigger_action project_window`, then `fill_dialog` with `{"texture_size":[128,64]}` (or your chosen size) while that dialog is open.
- **Linked texture:** `out/{{ID}}.png` is already there, a blank 128x64 PNG. Load it with `create_texture` (its full path as `data`; the call may time out but still load it); `save_textures` through `trigger_action` then writes your paint back to it with no dialog. A texture made without a file would need a Save dialog, which nobody can click.
- **Painting:** `draw_shape_tool`'s `blend_mode` and `opacity` stick as Blockbench's paint settings, so pass `blend_mode: "default"` and `opacity: 255` on every call. Rectangle ends are inclusive. `paint_fill_tool` with `fill_mode: "element"` fills a cube's whole box-UV layout in one call: fill base colours that way, then paint details. Erase with `eraser_tool`, not a transparent rectangle.
- **Saving:** no tool saves a project directly. `export_model` with codec `project`, a `path` and `options: {"bitmaps": false}` writes the `.bbmodel` without embedding the texture. Check the written file for a `data:` texture source; if one is there, export again.
- **Rotation order:** a cube turns about X, then Y, then Z, so to turn a part about its own length, build it along X.
- **Overlays:** a part as wide as what it wraps (a collar on the body) flickers where faces share a plane: move it a pixel or inflate it.
- **Camera:** the orthographic zoom works backwards: a small value (about 0.3) frames a 40 px model.
- **Resizing a painted cube:** remove and re-place it, erasing its old UV area first, or the old paint stays.
