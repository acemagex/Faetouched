---
title: Armour Making, the Slices
summary: The order to build armour making in: what each slice lets you play and proves, how large it is, what runs side by side, and the art and sound for each.
kind: proposal
status: draft
date: 2026-12-30
updated: 2026-12-30
depends_on:
  - knowledge/gameplay/professions/armour-making-build.md
relates_to:
  - knowledge/gameplay/professions/armour-making.md
---

# Armour Making: the Slices

**A draft; nothing here is built,** and nothing begins before the author has corrected [the reading](armour-making.md) and answered the questions. What each slice adds to is in [the build](armour-making-build.md).

**The plate comes first.** It is the riskiest step for the feel: aiming, counting, turning, bending and cooling metal meet in one act. Six of the nine types have plates in this proposal, and players of other games tire of just this. Dragging over rings is close to tracing, which exists.

## In Order

Sizes are guesses in lines of Java without tests, beside something already built.

| | Slice | What it proves | Size |
|---|---|---|---|
| **1** | **One plate, one stake.** A small knee plate on Anneal's own anvil, with its hearth and hammer: about nine spots, one to four rings each, turned by hand, bending as it is hit | Whether hammering spot by spot feels good, and whether the heat gives enough time | 1,200; Nock's arrow table is 700 |
| **2** | **One sheet of mail.** About 12 by 12 rings on a plain test board | Whether dragging is pleasant, and that the rings cost no frames | 900 |
| **3** | **Groundwork, nothing to see.** A trace begins part-way; Haft and Helm learns to use Stint and Helve; how a form keeps pieces safe in a crash | That half-done seams survive leaving, lifting and a restart | 400 |
| **4** | **The form, with the test doublet that exists.** Its cloth, its lining and a plate or mail are laid on by hand, stitched and riveted, taken off and worn | Joins that open as segments arrive; work taken up by a friend | 1,300; Cantrip's staff workshop is 2,900 |
| **5** | **Leather and cloth.** Punch, cut, lay and sew on a plain test bench | That four acts of tracing and clicking don't feel the same | 700 |
| **6** | **One whole piece.** The workbench joins 1, 2 and 5; type and piece are picked; segments fly. A chest of rigid plate, then one of mail | The whole path from choice to wearing, and how long it takes | 1,900, with Anneal's door for other mods |
| **7** | **Many like parts.** A brigandine chest, then plates linked into mail | That strips, scales and small plates don't get tedious. Eight of the nine types need it | 700 |
| **8** | **Head, legs and feet** for rigid plate and mail, mixed on form and body | Four pieces at once | 500 |
| **9** | **The other seven types,** one after another | That a new type needs only files and pictures | Few lines; about 80 segment files |

Altogether that is somewhat more than Anneal (6,300).

## Side by Side

- **1, 2 and 3 can run at once.** 1 and 2 each add a step to Stint and a drawing to Heddle, and 3 changes tracing in Stint. The files differ, so only the merges and version numbers meet.
- **4 and 5 can run at once after 3.** Both add to Haft and Helm, in folders of their own.
- **6 waits for 1, 2, 4 and 5.** 7 waits for 6, and 8 for 7, since a foot of rigid plate has bands.
- **In 9 every type stands alone,** and pictures can be drawn from slice 6 on.

**The author plays 1, 2, 4, 5, 6 and 7** before what builds on them goes on. If the plate has to change after its test, 2 to 5 stand as they are.

## Art and Sound the Author Supplies

Agents make placeholders for all of it, so no slice waits. The names below are planned and don't exist yet. Pictures and models lie under `minecraft/kubejs/assets/faetouched/`, and sounds in its `sounds/armour/`.

### 1. Plate

| File | What |
|---|---|
| `models/heddle_prop/armour_stake_ball.json`, `textures/block/armour_stake_ball.png` | The ball stake that stands on the anvil |
| `textures/block/armour_sheet_metal.png`, 32 x 32 | The metal of every plate being shaped |
| `textures/block/armour_hit_ring.png`, 16 x 16 | One ring, drawn once for each blow still due |
| `textures/item/armour_knee_flat.png`, `textures/item/armour_knee.png` | The plate before and after |
| `sheet_blow.ogg`, `spot_done.ogg`, `plate_done.ogg` | Sounds |

### 2. Mail

| File | What |
|---|---|
| `models/heddle_prop/armour_ring_open.json`, `models/heddle_prop/armour_ring_closed.json`, `textures/block/armour_ring.png` | A ring, open and linked |
| `models/block/armour_ring_board.json`, `textures/block/armour_ring_board.png` | The board they lie on |
| `textures/item/armour_loose_rings.png`, `textures/item/armour_mail_sheet.png` | The items |
| `ring_link.ogg`, `sheet_done.ogg` | Sounds |

### 4. Form

| File | What |
|---|---|
| `models/block/armour_form_lower.json`, `models/block/armour_form_upper.json`, `textures/block/armour_form.png` | The fitting form, two blocks tall |
| `textures/block/armour_thread.png`, `armour_rivet.png`, `armour_lace.png` in the same folder, 16 x 16 | What each join leaves behind. The bench sews with the same thread |
| `stitch.ogg`, `rivet.ogg`, `lace.ogg`, `join_done.ogg` | Sounds |

### 5. Leather and cloth

| File | What |
|---|---|
| `textures/block/armour_leather.png`, `textures/block/armour_cloth.png`, 32 x 32 | The hide and the cloth being worked |
| `models/heddle_prop/armour_stretching_frame.json`, `models/heddle_prop/armour_sewing_place.json`, with one texture each of the same name in `textures/block/` | The two places |
| `textures/item/armour_cut_leather.png`, `textures/item/armour_sewn_cloth.png` | The items |
| `punch.ogg`, `cut.ogg`, `lay_cloth.ogg` | Sounds |

### 6 to 9

| Slice | File | What |
|---|---|---|
| 6 | `models/block/armour_workbench_left.json`, `armour_workbench_right.json` beside it, `textures/block/armour_workbench.png` | The workbench, planned two blocks wide, with hammer, punch, shears and needle on it |
| 6 | `models/heddle_prop/armour_stake_deep.json`, `armour_stake_long.json`, `armour_stake_edge.json` beside it, with a texture each | Three more stakes |
| 6 | `segment_fly.ogg`, `segment_land.ogg` | Sounds |
| 6 to 9 | `textures/item/armour_<type>_<piece>_<segment>.png` | One picture for each segment in [the table of types](armour-making.md#the-nine-types), about 105 in all |
| 6 to 9 | `textures/item/armour_<type>_<piece>.png` | One for each finished piece, 36 |
| 6 to 9 | `textures/models/armor/armour_<type>_layer_1.png` and `_layer_2.png` | The look on the body, 18 pictures, if each type gets its own |

Slices 3 and 7 need no art of their own. **No new animation clip is needed:** the hammer and tools move with the swings that exist.
