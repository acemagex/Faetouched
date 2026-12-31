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
  - knowledge/gameplay/professions/armour-making-worked-out.md
---

# Armour Making: the Slices

**A draft. Slices 1 and 2 are in the game since 2026-12-31 and wait to be played** (2 as a test board: [how it works](../../../suite/stint/docs/linking.md)); nothing else is. The author said go for 1, 2 and 3 on 2026-12-30. [Their answers](armour-making.md#what-the-author-settled) are worked in. What each slice adds to is in [the build](armour-making-build.md).

**The plate comes first.** It is the riskiest step for the feel: aiming, counting, turning, bending and cooling metal meet in one act. Six of the nine types have plates in this proposal, and players of other games tire of exactly this. Dragging over rings is close to tracing, which exists.

## In Order

Sizes are guesses in lines of Java without tests, beside something already built.

| | Slice | What it proves | Size |
|---|---|---|---|
| **1** | **One plate, one stake.** A small knee plate on Anneal's own anvil, with its hearth and hammer: about six marks in a set order, one to three rings each, some twelve hits in all, turned by hand, bending as it is hit. Cold metal cracks, a missed hit leaves a dent to hammer out | Whether hammering mark by mark feels good, and whether one heat lasts a step | 1,400; Nock's arrow table is 700 |
| **2** | **One sheet of mail.** 12 by 12 rings on a plain test board, along a [lit path](armour-making-worked-out.md#dragging-along-a-lit-path). It works lying and upright, since the form needs it too | Whether dragging is pleasant in a set order, and that the rings cost no frames | 1,000 |
| **3** | **Groundwork, nothing to see.** A trace begins part-way; Haft and Helm learns to use Stint and Helve; how a form keeps pieces safe in a crash | That half-done seams survive leaving, lifting and a restart | 400 |
| **4** | **Parts on the body.** The test doublet shows its cloth and its plate or mail when worn | That each part shows, and [what it costs](armour-making-worked-out.md#what-it-costs-in-frames) with 1, 10 and 30 people in armour, before 100 parts are drawn | 900 |
| **5** | **The form, with the test doublet.** Its parts are laid on by hand, stitched and riveted, taken off and worn, mended and taken apart | Joins that open as segments arrive; work taken up by a friend; one place for all of it | 1,900; Cantrip's staff workshop is 2,900 |
| **6** | **Leather and cloth.** Punch, cut, lay and sew on a plain test bench | That four acts of tracing and clicking don't feel the same | 700 |
| **7** | **One whole piece.** The workbench with its tools joins 1, 2 and 6; type and piece are picked at the form; segments fly. A chest of rigid plate, then one of mail, its sheets linked on the form | The whole path from choice to wearing, and the five minutes | 2,000, with Anneal's door for other mods |
| **8** | **Many like parts.** A brigandine chest, then plates linked into mail | That 24 small parts with one or two hits each don't get tedious. Eight of the nine types need it | 700 |
| **9** | **Head, legs and feet** for rigid plate and mail, mixed on form and body | Four pieces at once | 500 |
| **10** | **The other seven types,** one after another | That a new type needs only files, models and pictures | Few lines; about 80 segment files |

Altogether about 9,500, one and a half times Anneal (6,300).

## Side by Side

- **1, 2, 3 and 4 can run at once.** 1 and 2 each add a step to Stint and a drawing to Heddle, 3 changes tracing in Stint, and 4 stays in what Haft and Helm draws. The files differ, so only the merges and version numbers meet.
- **5 waits for 3 and 4.** 6 waits for 3 and can run beside 5, in a folder of its own. Both sew: whichever starts first makes the placeholders for thread and stitch.
- **7 waits for 1, 2, 5 and 6.** 8 waits for 7, and 9 for 8, since a foot of rigid plate has bands.
- **In 10 every type stands alone.** Models and pictures can be drawn once 4 is played.

**The author plays 1, 2, 4, 5, 6, 7 and 8** before what builds on them goes on. If the plate has to change after its test, 2 to 6 stand as they are.

## Art and Sound the Author Supplies

Agents make placeholders for all of it, so no slice waits. The files of slices 1 and 2 exist as placeholders, but for the two sounds of slice 2; the other names are planned. Pictures and models lie under `minecraft/kubejs/assets/faetouched/`, and sounds in its `sounds/armour/`.

### 1. Plate

How it works and every key: [Plates](../../../suite/anneal/docs/plates.md).

| File | What |
|---|---|
| `models/heddle_prop/armour_stake_ball.json`, `textures/block/armour_stake_ball.png` | The ball stake that stands on the anvil |
| `textures/block/armour_sheet_metal.png`, 32 x 32 | The metal of every plate being shaped |
| `textures/block/armour_hit_ring.png`, `textures/block/armour_dent.png`, `textures/block/armour_turn_arrow.png`, 16 x 16 | One ring, drawn once for each hit still due; a dent; the arrow that says which way to turn, pointing right |
| `textures/item/armour_knee_flat.png` | The flat plate, as an item |
| `models/item/armour_knee.json` | The finished knee, a small model painted with the sheet's metal |
| `sheet_hit.ogg`, `sheet_dent.ogg`, `mark_done.ogg`, `plate_done.ogg` | Sounds, in `suite/anneal/src/main/resources/assets/anneal/sounds/`, since any plate uses them |

### 2. Mail

| File | What |
|---|---|
| `models/heddle_prop/armour_ring_open.json`, `models/heddle_prop/armour_ring_closed.json`, `textures/block/armour_ring.png` | A ring, open and linked |
| `models/block/armour_ring_board.json`, `textures/block/armour_ring_board.png` | The board they lie on |
| `textures/item/armour_loose_rings.png`, `textures/item/armour_mail_sheet.png` | The items |
| `ring_link.ogg`, `sheet_done.ogg` | Sounds |

### 4. Parts on the body

| File | What |
|---|---|
| `models/armour/haft_plate.json`, `textures/armour/haft_plate_model.png` | The doublet's plate, a small model |
| `textures/armour/haft_doublet_cloth.png`, `textures/armour/haft_mail.png` | Its cloth and its mail, painted on the shape of the game's armour, 64 x 32 |

### 5. Form

| File | What |
|---|---|
| `models/block/armour_form_lower.json`, `models/block/armour_form_upper.json`, `textures/block/armour_form.png` | The fitting form, two blocks tall |
| `textures/block/armour_thread.png`, `armour_rivet.png`, `armour_lace.png` in the same folder, 16 x 16 | What each join leaves behind. The bench sews with the same thread |
| `stitch.ogg`, `rivet.ogg`, `lace.ogg`, `join_done.ogg` | Sounds |

### 6. Leather and cloth

| File | What |
|---|---|
| `textures/block/armour_leather.png`, `textures/block/armour_cloth.png`, 32 x 32 | The hide and the cloth being worked |
| `models/heddle_prop/armour_stretching_frame.json`, `models/heddle_prop/armour_sewing_place.json`, with one texture each of the same name in `textures/block/` | The two places |
| `textures/item/armour_cut_leather.png`, `textures/item/armour_sewn_cloth.png` | The items |
| `punch.ogg`, `cut.ogg`, `lay_cloth.ogg` | Sounds |

### 7 to 10

| Slice | File | What |
|---|---|---|
| 7 | `models/block/armour_workbench_left.json`, `armour_workbench_right.json` beside it, `textures/block/armour_workbench.png` | The workbench, planned two blocks wide, with a bare place for each tool |
| 7 | `models/heddle_prop/armour_tool_hammer.json`, and the same for `punch`, `shears` and `needle`, with a texture each | The four tools, on the bench and in the hand |
| 7 | `models/heddle_prop/armour_stake_deep.json`, `armour_stake_long.json`, `armour_stake_edge.json` beside it, with a texture each | Three more stakes |
| 7 | `tool_take.ogg`, `tool_back.ogg`, `segment_fly.ogg`, `segment_land.ogg` | Sounds |
| 7 to 10 | `models/armour/<type>_<piece>_<segment>.json`, `textures/armour/<type>_<piece>_<segment>_model.png` | **One small model for each hard part,** 56 in all. It serves on the body, on the form and in the hand |
| 7 to 10 | `textures/armour/<type>_<piece>_<segment>.png`, `textures/item/armour_<type>_<piece>_<segment>.png` | **Two pictures for each soft part,** 54 parts: as worn, and as an item |

The segments are those of [the table of types](armour-making.md#the-nine-types); three are both, plates linked into mail. A finished piece draws itself from its parts and needs no picture. Slices 3 and 8 need no files beyond these. **No new animation clip is needed:** hammer and tools move with the swings that exist.
