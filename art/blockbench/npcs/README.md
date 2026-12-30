# Profession NPC models

One Blockbench model per profession, for Easy NPC through Easy Model Entities (EME). The author's Midjourney pictures in `reference/` set each character's look. This file is the brief for the sessions that build the models (the author's request, 2026-11-21) and the record of where each one stands. The pipeline's rules (bone names, limits, export) are in [custom NPCs](../../../knowledge/guides/custom-npcs/index.md). Blockbench itself is covered in the [Blockbench playbook](../../../knowledge/guides/blockbench/index.md).

## The cast

The first round (2026-11-21 to 22) was built one at a time in this order, each session reading the models finished before it. The redo (B-072, 2026-11-25 to 26) built two candidates for each profession but the Tailor for the author to pick from, one profession at a time, and each candidate saw only its own reference and the brief, no other cast model (the author's call, 2026-11-25; [the bench README](../../../prototypes/blockbench-bench/README.md), "NPC candidates").

| # | ID | Profession | Reference | Body (EME preset) | State |
|---|---|---|---|---|---|
| 1 | `smith` | Smith | `reference/smith.png` | `humanoid_still` | draft: B-072 candidate A (Gemini Neon xhigh), picked by the author (2026-11-25) over candidate B and the first rough model (in git history, `6b2ab9a`): 36 px tall to the bun (31 to the cap crown), 70 cubes, 19 bones; a petite big-headed fae smith with a coral-pink bun tilted back behind a dark cap, chunky goggles raised on the cap band, swept pointed ears (pink with amber hollows, angled 22.5°), stepped bangs and cheek locks, a cream blouse with puffed sleeves, a flared tan leather apron with a pocket, belt and back ties, a left-hip pouch with a chisel, oversized dark gauntlets, cuffed chestnut boots, and a cross-peen forging hammer held forward in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |
| 2 | `mason` | Mason | `reference/mason.webp` | `humanoid_still` | draft: B-072 candidate B (Gemini Neon xhigh), picked by the author (2026-11-25) over candidate A and the first rough model (in git history, `6b2ab9a`, with the author's snout and skin repaint): 35 px to the horn peaks (32 to the hair crown), 66 cubes, 17 bones; a caprine fae mason with curled, banded brown ram horns, long drooping two-tone goat ears, a short muzzle with a pink nose (the run's own, no snout was asked for), a shaggy grey wool cap with a swooping forelock and side locks, a stone-grey bib apron with leather straps, a dark belt with a brass buckle and a taupe apron skirt, a right-hip tool pouch and a back-left chisel, leather bracers, dark shorts over bare shins, tan-capped boots, and a forged sledgehammer in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |
| 3 | `prospector` | Prospector | `reference/prospector.webp` | `humanoid_still` | draft: B-072 candidate B (Gemini Neon xhigh), picked by the author (2026-11-25) over candidate A and the first rough model (in git history, `6b2ab9a`): 31 px to the horn tips (28 to the helmet ridge, 24 to the head top), 58 cubes, 18 bones; a stocky orange goblin under a wide-brimmed slate miner's helmet with a brass-and-cream headlamp and two stubby dark horns through the crown (the reference's hat tufts, read as horns), wide three-step ears swept out at 22.5°, a boxy snout and big eyes, a dark vest over a striped shirt with a buckled belt, oversized dark gauntlets and boots, a backpack, a hip pouch, a tufted tail, and a pick held in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |
| 4 | `cultivator` | Cultivator | `reference/cultivator.png` | `humanoid_still` | draft: B-072 candidate B (Gemini Neon xhigh), picked by the author (2026-11-25) over candidate A and the first rough model (in git history, `6b2ab9a`): 36 px to the crown peak (the 14 x 9 x 10 head at 19 to 28), 72 cubes, 18 bones; a wide, flat-topped cream head mossing to green, under a sweeping, asymmetric teal leaf crown in five frond groups with a forelock over the right brow, long pointed ears swept back 22.5°, an ochre tunic with gold rolled cuffs, brown braces with sage clips, rust trousers, a woven herb basket on the back with a seed pouch, and a double-sided cultivator hoe-and-fork in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |
| 5 | `alchemist` | Alchemist | `reference/alchemist.png` | `humanoid_still` | draft: B-072 candidate A (Gemini Neon xhigh), picked by the author (2026-11-25) over candidate B and the first rough model (in git history, `6b2ab9a`): 36 px to the head cork (the pink head at 18 to 28), 71 cubes, 24 bones; a coral-pink goblin with a huge wide head, low dark eyes, gold freckles and long stepped ears swept back 22.5° (a gold earring on the left), a mint glass bottle neck and chunky cork rising from the crown, a draped dark-teal cap down the back-left with moss sprouts on the right temple, a wrapped teal cowl, a magenta tunic under a dark belt with a cream pouch, a hip vial, a satchel and strapped back vials, a green-and-terracotta apron skirt, and a big layered green-brew flask with a vapour puff in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |
| 6 | `metallurgist` | Metallurgist | `reference/metallurgist.png` | `humanoid_still` | draft: B-072 candidate A (Gemini Neon xhigh), picked by the author (2026-11-26) over candidate B and the first rough model (in git history, `6b2ab9a`): 35 px to the hair tuft (31 to the top of the head), 80 cubes, 18 bones; a pale fennec-like fae with huge pink-lined ears tilted 22.5°, a spiky white tuft, chunky black forge goggles over fiery eyes, a pink snout, a rust bandana, a slim pale tunic, a belt with an iron buckle, two pouches and a short leather apron flap, rust-banded arms in oversized charcoal-and-rust gauntlets, a cross-peen hammer in the right hand, a back pack with a crucible, a copper ingot and tongs, cuffed burgundy boots over pink paws; texture by the run (a placeholder until the author's pass); built with left at -X |
| 7 | `enchanter` | Enchanter | `reference/enchanter.png` | `humanoid_still` | draft: B-072 candidate B (Gemini Neon xhigh), picked by the author (2026-11-26) over candidate A and the first rough model (in git history, `6b2ab9a`): 42 px to the staff's top ray (41 to the horn tips, 30 to the top of the head), 70 cubes, 17 bones; a pale fawn fae with tall stepped mossy-to-olive horns rising from teal mounts, broad ears angled 22.5°, big dark eyes, a slender torso with a sage collar, a teal chest rune and waist sash, front and back woven aprons, a pointed back cowl, a left-hip satchel with a rolled scroll, teal bracers and ankle wraps, hoofed feet, and a tall wooden staff gripped in the forward-stepped right hand, topped by a notched medallion with a sky-blue crystal; texture by the run (a placeholder until the author's pass); built with left at -X |
| 8 | `tailor` | Tailor | `reference/tailor.png` | `humanoid_still` | draft: the B-054 benchmark's Gemini Neon xhigh run 2, picked by the author (2026-11-25) over the first rough model (in git history, `6b2ab9a`): 43 px tall to the ear tips (33 to the skull crown), 76 cubes, 18 bones; a tall hare-eared fae with two-tone upright ears (pale blades, taller midnight-teal crests, angled out 22.5°), a tapered pale-lilac muzzle with a plum nose and dark mane, a stepped crimson funnel collar, a gold measuring tape with tick marks over the lapels, layered midnight-blue pagoda shoulders over flared crimson cuffs, a cinched crimson tailcoat open over a pale waistcoat, split coat skirts and a back tail, a wrist pincushion with two pins on the left, a navy hip satchel with a spool and bodkin, and open steel shears with brass loops in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |
| 9 | `artificer` | Artificer | `reference/artificer.png` | `winged_humanoid_still` (keeps legs too) | draft: B-072 candidate A (Gemini Neon xhigh), picked by the author (2026-11-25) over candidate B and the first rough model (in git history, `6b2ab9a`): 37 px to the antenna clubs (31 to the goggle tops, 30 to the cap crown), 80 cubes, 24 bones; a sky-blue fairy with tall crimson antennae ending in clubs, a leather flight cap with big flip-up goggles and red lenses, rose ears, a pale bib apron with a flap over a leather harness, two belt pouches and a backpack, striped sleeves and leggings, blue boots, two pairs of pale-blue wings (upper angled, lower level, each its own bone under `left_wing` and `right_wing`), and a brass-and-steel C-jaw wrench held forward in the right hand; texture by the run (a placeholder until the author's pass); built with left at -X |

## The author's direction

- **Be ambitious, don't mirror the picture.** The reference gives the character, palette and props. Each model is its own take, and better is fine. Aim high: a bold take that reads well beats a safe copy.
- **Variance is welcome.** The reference is a starting point, not a target to match. Two good models of one character may differ in proportions, height and detail; that is wanted (the author's call, 2026-11-25, B-069).
- **When the brief, the cast and the reference pull different ways,** decide which wins for this model, and say so in one line of your plan.
- **Make it feel at home in Minecraft.** Several references carry more detail than Minecraft takes (dense voxel hair, soft gradients, tiny parts). Simplify into clean, readable blocks. Next to a player or a villager, it should look like it belongs.
- **Structure it for others to work on**, the author included: clear names, a tidy outliner, a tidy texture layout.
- **Prepare it for animation**, which comes later (see "Rig" below).

## Format and files

- Make a new project with File > New > **Easy Model Entity** (format `eme_entity`). If the dialog offers a preset skeleton for the body, start from it and keep its pivots.
- Save the project as `art/blockbench/npcs/<id>.bbmodel`.
- Save one texture as `minecraft/kubejs/assets/faetouched/textures/entity/<id>.png`, linked from the project, not embedded. That is the path EME's export uses.
- Mark the model with the MCP plugin's `ai_used` and `ai_agents` fields.

## Style and scale

- **Work on the pixel grid.** Cube sizes and positions are whole pixels. Use box UV at one texel per pixel, as vanilla mobs do. Use `inflate` only for overlay layers (a coat over the body, a hat band), the way the player's outer layer works.
- **Rotate cubes only for accents** (an ear, a horn, a tool head), and only at multiples of 22.5°. Leave everything else axis-aligned.
- **Height and proportions follow the character:** a player is 32 px (2 blocks). Take each character's shape from its reference, and let its proportions, and with them its height, vary as that shape needs. The cast stands about 24 to 43 px tall (2026-11-25); that range is a guide, not a rule (the author's call, 2026-11-25, B-069).
- **Cubes:** enough to read clearly from 10 blocks away and no more. Somewhere around 40 to 150 is plenty (EME's hard limit is 512 cubes and 128 bones).
- **Keep the silhouette strong.** The profession should be readable from its outline alone: a tool, a hat, an apron, a pack.

## Rig (prepared for animation)

- **Required bones**, lowercase, as in the playbook's table:
  - `humanoid_still`: `head`, `body`, `left_arm`, `right_arm`, `left_leg`, `right_leg`.
  - `winged_humanoid_still`: `left_wing` and `right_wing` as well.
- **Hierarchy:** like vanilla's humanoid model, with the required bones as siblings at the top (unless the preset skeleton nests them). Pivots go at the real joints:
  - the neck for `head`;
  - the shoulders for the arms;
  - the hips for the legs;
  - the wing roots for the wings.
- **Left and right are the character's own.** With the face toward -Z, the character's left is at **-X** in Blockbench: EME's parser turns a pivot into (-x, 24-y, z), the same flip as Blockbench's Bedrock codec. So `left_arm` sits at -X and `right_arm` (with the tool) at +X. Corrected 2026-11-21 after a review; the Smith was built mirrored and was flipped on 2026-11-22.
- **Every part that could move gets its own child bone**, with its pivot where it attaches: ears, hair tufts, horns, antennae, a tail, coat tails or a skirt, a satchel, goggles that flip up, wings. Name each one for what it is (`left_ear`, `goggles`, `coat_tail`).
- **Held tool:** make it a child bone of `right_arm` (`tool_hammer`, `tool_pickaxe`, ...), pivoted at the grip, so it can be hidden or swapped later. Also add a `right_hand` group (and `left_hand`) at the grip point, where EME draws real held items (its hand anchors).
- **The rest pose sits in the cubes.** Every bone's own rotation stays at 0, so later animations start from zero. Stand in a neutral pose: arms down or slightly out, feet apart, facing the front.
- **Give every cube a name** (`hat_brim`, `apron_front`, never `cube`), and put every cube inside a named group.

## Texture (a placeholder)

- One 64x64 or 128x128 texture (EME warns above 128). The UV islands don't overlap, the left and right limbs get their own areas, and the layout is tidy enough for the author to paint over.
- **Placeholder paint only** (the project's rule): flat colours from the reference's palette, at most one light and one dark shade per face, filled with Blockbench's paint tools. No image generator and no detailed painting. The author makes the final textures. Add the texture to the placeholder list at the end of this file.

## Not in this pass

Animations, the export into `kubejs`, and glow or translucency (EME sets those per texture by command). Keep the model ready for them; don't do them.

## How each session works

1. Read this file and the playbook sections it links. (The first round's sessions also read the `.bbmodel` files already finished; the B-072 candidates see no other cast model, by the author's call of 2026-11-25.)
2. Look at the reference closely and write a short plan: the silhouette, which details to keep and which to simplify, the bone tree, and your ambition for this model.
3. Build in Blockbench through the MCP tools. Block out the whole figure and fill base colours first (a blank texture renders every cube invisible), and make the first review about silhouette and proportions only. Then add detail. Check with offscreen views (front, back, side and three-quarter) after each major step, against your plan (in the first round, also next to the earlier models), with the reference as a guide. Review each render as the [Blockbench playbook](../../../knowledge/guides/blockbench/models-and-exports.md) "Modeling Discipline & Automated Checks" says: describe, fix defects, check against your plan's aims, stop when nothing hurts readability. After resizing painted cubes, run `node tools/bbmodel-uv-check.js` on the model.
4. Save, then close the project so Blockbench is clean for the next session. If a save prompt appears, stop and say so rather than answering it blind.
5. Update your row in the table above (state `rough model done`, plus height, cube and bone counts, and a one-line note) and add your notes below.
6. Commit nothing. The session that started you checks the model and commits it.

The rules that apply throughout:
- Touch only your own files, your row and your notes section here.
- Use `risky_eval` only on a test copy, never on port 3000, the author's own window (the author's call, 2026-12-30).
- Blockbench is shared, and only one session uses it at a time.
- Report every tool failure or workaround in your final message.

## Notes per model

(Each session adds a short section: choices made, what was simplified, the bone tree, open points.)

### Smith, B-072 draft (2026-11-25)

Candidate A of two Gemini Neon xhigh runs from `reference/smith.png` and the per-profession brief (`prototypes/blockbench-bench/npc-brief.md`), with no other cast model in view (the author's call, 2026-11-25). The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-smith-a\out\notes.md` (outside the repository); candidate B stays in `npc-smith-b`. The run was stopped once by the author before it opened a project and resumed in the same conversation (B-072).

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 18 0) with `hat`, `goggles` (to flip down), `hair_bun`, `left_ear`, `right_ear`, `left_hair_lock`, `right_hair_lock`; `body` with `apron_front`, `apron_tie`, `hip_pouch`; `left_arm` with `left_hand`; `right_arm` with `right_hand` and `tool_hammer` (both at the grip, 5 8 -1); `left_leg`, `right_leg`.
- **Proportions:** its own, not the first round's standard below: hips at 9, shoulders at 18, the head 19 to 28, so the face sits a little lower than a player's.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-25).

**Open points** (from the run's notes and the comparison):
- The `hair_bun` bone's pivot sits at y 30, 1 px above its cubes' base (29) after the run lowered the bun; harmless at rest, worth moving before animating it.
- The goggle strap hides mostly behind the bun from the back.
- The hammer always shows; when Easy NPC gives the NPC a held item, hide `tool_hammer`.
- Not checked in game (export and animations are later passes).

### Smith, first rough model (2026-11-21, superseded)

**Superseded on 2026-11-25 (B-072):** the Smith is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`); the other first-round models below were built to its cast standard.

**The cast standard** (later models match these unless their character says otherwise). Units are pixels, ground at y 0, face toward -Z (north), the character's left at -X (see "Rig"). The Smith was first built mirrored and was flipped across X by script on 2026-11-22: cubes, pivots, rotations and box-UV faces, with the names kept.

| Part | Size (w x h x d) | Placement (left, right) | Joint (pivot) |
|---|---|---|---|
| Legs | 3 x 7 x 3 (pants 4 + boots 3) | x -4..-1 and 1..4, z -2..1; boots 1 px longer forward | hips (-2.5 left, +2.5 right; 7, -0.5) |
| Body | 8 x 7 x 4 | x -4..4, y 7..14, z -2..2 | neck (0, 14, 0) |
| Arms | 3 x 7 x 3 | x -7..-4 and 4..7, y 7..14, z -2..1 | shoulders (-5.5 left, +5.5 right; 13, -0.5) |
| Head | 10 x 9 x 8 | x -5..5, y 14..23, z -4..4 | neck (0, 14, 0) |
| Hands | (empty groups) | where EME draws held items | grips (-5.5 left, +5.5 right; 8, -0.5) |

So the body is 14 px to the shoulders, the head 9 px, and hats and hair go on top: the Smith is 28 px with cap and bun, a little shorter than a player (32). The face sits on the head's north face, below a 2 px fringe: eyes 1 x 2 at columns 3 and 8 of the face, 4 rows down. Limbs are 3 deep, offset to z -2..1 (flush with the body front) so every position stays a whole pixel; their pivots sit at z -0.5.

**Choices.** Kept from the reference: pink hair with side locks and a big bun, the dark cap with copper goggles, long elf ears with orange insides, white rolled sleeves, leather gauntlets, the tan apron, a tool pouch. Left out as scenery: anvil, forge, bucket, the glowing ingot. Added as the profession's signature: a sledgehammer hanging from the right hand, head down by the boot, and tongs sticking out of the pouch. The goggles sit on the cap's front, ready to flip down over the eyes. The ears are 3 tapering cubes each (5, 3, 2 px long), tilted up 22.5 degrees and swept back 22.5 degrees. Simplified: the dense voxel hair became a few flat blocks (back slab, side panels, fringe, two locks, bun with a tie and a top), and the apron straps are thin overlays.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`
  - `hair`: `hair_back`, `hair_side_left`, `hair_side_right`, `hair_fringe`
    - `left_lock`, `right_lock`: one lock each
  - `hair_bun`: `bun`, `bun_tie`, `bun_top`
  - `left_ear`, `right_ear`: base, mid, tip
  - `cap`: `cap_crown`, `cap_brim`, `cap_button`
    - `goggles`: `goggle_strap` (inflate 0.25), two lenses, `goggle_bridge`
- `body`: `torso`, `belt` (inflate 0.25), `apron_bib`, two `apron_strap_*` (inflate 0.1), `apron_knot`
  - `apron_skirt`: `apron_front` (pivot at the waist, so it can swing)
  - `tool_pouch`: `pouch`, `pouch_flap` (inflate 0.25), `pouch_tongs`
- `left_arm`: `arm_left`, `sleeve_left` and `glove_left` (overlays, inflate 0.25)
  - `left_hand` (empty)
- `right_arm`: the same three
  - `right_hand` (empty)
  - `tool_hammer`: `hammer_handle`, `hammer_head` (pivot at the grip)
- `left_leg`, `right_leg`: leg and boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), rows sorted by height. Flat colours, the face and a few accents (eyes, blush, mouth, inner ears, lenses, cap band, apron hem, fringe and lock edges, boot soles). Painted with Blockbench's rectangle tool; a check confirmed every island pixel is painted and nothing outside them is.

**Open points**
- The texture is linked by an absolute path (`C:\Users\Ace\...`); Blockbench wrote no relative path. Fine on this machine; the export will copy the PNG anyway.
- The hammer always shows; when Easy NPC gives the NPC a held item, hide `tool_hammer` (or the item will overlap it).
- Not checked in game (export and animations are later passes).
- The flip script left `mirror_uv: true` on all 45 cubes (the others have none), and the texture's own UV size reads 16 x 16 where the others have 128 x 64. Both are likely harmless for EME 2.6.0 (a review, 2026-11-22), but check the Smith's texture faces in game at export.

**Tool notes:** the Smith session's notes on painting, textures, the UV size, modes and saving are now in the [Blockbench playbook](../../../knowledge/guides/blockbench/setup-and-mcp.md) "MCP Tool Quirks". Read them before building.

### Mason, B-072 draft (2026-11-25)

Candidate B of two Gemini Neon xhigh runs from `reference/mason.webp` (handed to the run as a PNG) and the per-profession brief, with no other cast model in view and no mention of the first round's snout (the author's calls, 2026-11-25). The run's own plan, bone tree, texture layout and notes are in `C:\Users\Ace\blockbench-bench\runs\npc-mason-b\out\notes.md` (outside the repository); candidate A stays in `npc-mason-a`.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 20 0) with `left_ear`, `right_ear`, `left_horn`, `right_horn`, `hair_fringe`; `body` with `apron_flap`, `satchel` (right hip), `belt_chisel` (back left); `left_arm` with `left_hand`; `right_arm` with `right_hand` and `tool_hammer` (both at the grip, 7 11 0); `left_leg`, `right_leg`.
- **Proportions:** its own: hips at 10, shoulders at 18, the hair crown at 32 (a player's height), the horns to about 35.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-25). It replaces the first round's sheet with the author's repaint (in git history).

**Open points** (from the run's notes):
- The ears could take a little more width or a stepped tuft, closer to the reference's flared ears.
- The right hand could use a knuckle accent where it grips the hammer.
- The hammer always shows; when Easy NPC gives the NPC a held item, hide `tool_hammer`.
- Not checked in game (export and animations are later passes).

### Mason, first rough model (2026-11-21, superseded)

**Superseded on 2026-11-25 (B-072):** the Mason is now the B-072 draft above. This section describes the first rough model and the author's additions to it, kept in git history (`6b2ab9a` and later); the author's uncommitted edits of 2026-11-23 were discarded by the author's call (2026-11-25).

Follows the Smith's cast standard with the corrected sides: the character's left at **-X**, so `left_*` bones sit at negative X and `right_arm` with the hammer at +X. Face toward -Z, ground at y 0. 29 px to the horn tips, 25 px to the top of the hair.

**Choices.** Kept from the reference: goat horns, big swept-out ears, grey-white hair, the cream shirt with rolled sleeves, the grey apron with a bib pocket, a brown belt with a brass buckle, dark grey shorts, brown boots, a satchel and a stone hammer. Palette kept to stone and dust (greys, cream, pale skin, brown leather), apart from the Smith's pinks and copper. Changes from the picture:
- the shaggy voxel hair became flat blocks: a top slab 1 px wider than the head, a back slab with notched strands painted on, side panels, two front locks, a fringe of three uneven tufts and a small raised tuft on the crown;
- the horns are three cubes each (rising base, a mid piece going back, a tip curling down), tilted 22.5° outward with ridges painted on;
- the ears are three stepped cubes each (4, 3, 2 px long, flat on top and tapering below), swept back 22.5°;
- the satchel moved from the right hip to the **left back hip**, so it no longer collides with the hammer, and gained a chisel sticking out of it as the trade's second tool;
- the hammer hangs from the right hand and swings 22.5° forward from the grip, so its 3 x 3 x 5 stone head sits in front of the boot rather than beside it; a leather binding wraps the handle;
- leather bracers on both wrists, the shorts as an overlay over a bare shin, and boots with a lighter cuff.

**The author's changes** (made in Blockbench during the build, kept as they are):
- **`head_snout`**, a 4 x 3 x 2 snout below the eyes (from (-2, 14, -6) to (2, 17, -4), in `head`), with a pink nose. This session moved only its UV to its own island at (0, 55) and copied the author's paint there pixel for pixel; the back face, hidden inside the head, got the neighbouring skin colour.
- **The skin** on the head and ears repainted paler (`#EBE2D8`, with `#E0D2C1` and `#DBC4AC` shading).
- The author's first snout paint is still at the snout's old UV spot, the 35 pixels at x 0..7, y 0..4 that are now outside every island. Left as it is, not moved; clear it when replacing the texture.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`, `head_snout` (the author's)
  - `hair`: `hair_top`, `hair_back`, `hair_side_left`, `hair_side_right`, `hair_crown_tuft`
    - `fringe`: `fringe_left`, `fringe_mid`, `fringe_right` (pivot at the hairline)
    - `left_lock`, `right_lock`: one lock each
  - `left_ear`, `right_ear`: base, mid, tip (pivots where they meet the head)
  - `left_horn`, `right_horn`: base, mid, tip (pivots at the horn roots, (-+3, 24, 0))
- `body`: `torso`, `apron_bib`, `bib_pocket`, two `apron_strap_*` (inflate 0.1), `belt` (inflate 0.25)
  - `apron_skirt`: `apron_front` (pivot at the waist)
  - `satchel`: `satchel_bag`, `satchel_flap` (inflate 0.25), `satchel_buckle`, `satchel_strap`, `satchel_chisel` (pivot at the belt, (-4.5, 8, 2.5))
- `left_arm`: `arm_left`, `sleeve_left` and `bracer_left` (overlays, inflate 0.25)
  - `left_hand` (empty)
- `right_arm`: the same three
  - `right_hand` (empty)
  - `tool_hammer`: `hammer_handle`, `hammer_binding` (inflate 0.25), `hammer_head` (pivot at the grip, (5.5, 8, -0.5))
- `left_leg`, `right_leg`: leg, `shorts_*` (inflate 0.25), boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), rows sorted by height, the snout's island in the free strip at the bottom. Flat colours with a few accents: eyes, blush, mouth, inner ears, horn ridges, hair shadow and strand ends, sleeve cuffs and rolls, apron hem and dust specks, buckles, chisel grip, bracer edges, shorts hems, boot cuffs and soles, the hammer's light top, dark underside and chips. A check after saving: every island pixel is painted, and the only paint outside the islands is the author's old snout paint (above).

**Open points**
- The texture is linked by an absolute path, as with the Smith.
- The hammer always shows; hide `tool_hammer` when Easy NPC gives the NPC a held item.
- The hair's top slab with its shadow row can read as a cap from some angles; the author's final texture can settle that.
- Not checked in game (export and animations are later passes).

### Prospector, B-072 draft (2026-11-25)

Candidate B of two Gemini Neon xhigh runs from `reference/prospector.webp` (handed to the run as a PNG) and the per-profession brief, with no other cast model in view (the author's call, 2026-11-25). Run after Gemini's five-hour window refilled; picked by the author the same session. The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-prospector-b\out\notes.md` (outside the repository); candidate A stays in `npc-prospector-a`.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 15 0) with `helmet`, `left_ear`, `right_ear`, `left_horn`, `right_horn`; `body` with `backpack`, `hip_pouch`, `tail` (with `tail_tip`); `left_arm` with `left_hand`; `right_arm` with `right_hand` and `tool_pick` (both at the grip, 7 8 -3); `left_leg`, `right_leg`.
- **Proportions:** its own, stocky: hips at 7, shoulders at 15, a 9 px head to 24, the helmet to 28, the horns to 31.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-25).

**Open points** (from the run's notes):
- The reference's two dark hat tufts became horns poking through the helmet, and the run added a tail; both are the run's own reading, for the author to keep or change.
- The overalls front and the helmet band could take a strap or buckle detail for the texture pass.
- The pick always shows; when Easy NPC gives the NPC a held item, hide `tool_pick`.
- Not checked in game (export and animations are later passes).

### Prospector, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-25 (B-072):** the Prospector is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`).

Follows the Smith's cast standard (body, limbs, 10 x 9 x 8 head, joints) with left at **-X**: `left_*` bones at negative X, `right_arm` with the pick at +X. Face toward -Z, ground at y 0. 32 px to the hat tufts' tips, 28 px to the hat crown, 23 px to the top of the head: the tallest of the three so far, but only through the hat.

**Choices.** Kept from the reference: orange skin, the wide slate hat with two dark "ear" tufts, big drooping ears, big dark eyes under the brim, a big nose, the dark vest over an orange-and-black striped shirt, sleeves and trousers, the belt with a big pale buckle, heavy dark gloves, dark boots, an ore pouch and a pickaxe. Palette kept to orange, slate and black, apart from the Smith's pinks and copper and the Mason's greys and cream. Changes from the picture:
- **Silhouette:** a 16 x 14 brim (3 px past the head all round, 1 px below the head's top so the eyes sit in its shade), the ears 3 cubes each (4, 3, 2 px long) reaching past the brim, drooping 22.5° and swept back 22.5°, and the pick leaning 22.5° outward from the right hand so its head stands beside the brim.
- **The pick** is a prospector's pick rather than a plain pickaxe: a long point toward the front (blade and a dipped tip) and a flat 3 x 3 hammer poll at the back, on a 17 px handle with a leather wrap above the glove. Its head points front to back, so from straight ahead it shows end-on; it reads fully from the side and three-quarter views. Turned 22.5° in either direction, the poll or the point clips the brim by about a pixel (checked by a script that samples the rotated cubes), so it stays at 0.
- **Added:** a small headlamp on the hat front (a yellow lens, ready for EME's emissive texture later), a grin with one tooth, sideburns and a back slab of dark hair under the brim.
- **The sack** hangs from the belt at the **left back hip** (like the Mason's satchel, so it clears the left arm), a burlap bag with a rolled rim, a gold nugget and a cyan gem poking out, and a strap up to the belt.
- **Simplified:** the vest is painted on the torso (it opens over a striped shirt strip in front), the stripes are painted rows, the gloves are one overlay each (inflate 0.5, the only overlay thicker than 0.25, for the heavy look), and the boots got a black cuff overlay.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`, `head_nose`
  - `hair`: `hair_back`, `sideburn_left`, `sideburn_right`
  - `left_ear`, `right_ear`: base, mid, tip (pivots where they meet the head, (-+5, 19, -0.5))
  - `hat`: `hat_brim`, `hat_crown`, `hat_band` (inflate 0.25), `hat_crown_top`, `hat_lamp` (pivot (0, 22, 0), so the whole hat can tip or come off)
    - `left_hat_tuft`, `right_hat_tuft`: base and tip, leaning 22.5° outward (pivots (-+3, 28, 0))
- `body`: `torso`, `belt` (inflate 0.25), `belt_buckle`
  - `ore_sack`: `sack_bag`, `sack_rim` (inflate 0.25), `sack_ore_gold`, `sack_ore_gem`, `sack_strap` (pivot at the belt, (-4.5, 8, 1.5))
- `left_arm`: `arm_left`, `glove_left` (inflate 0.5)
  - `left_hand` (empty)
- `right_arm`: `arm_right`, `glove_right` (inflate 0.5)
  - `right_hand` (empty)
  - `tool_pickaxe`: `pick_handle`, `pick_wrap` (inflate 0.25), `pick_collar`, `pick_blade_front`, `pick_tip_front`, `pick_neck`, `pick_poll` (pivot at the grip, (5.5, 8, -0.5); every cube turned [0, 0, -22.5] about it)
- `left_leg`, `right_leg`: leg, `cuff_*` (inflate 0.25), boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), shelf-packed by height. Flat colours with a few accents: hairline and temples, eyes, cheek shadow, mouth and tooth, nostril row, inner ears, brim edge and underside, band stitches, crown shadow row, lamp lens, the shirt strip and vest edges in front, buckle frame, sleeve and trouser stripes, glove cuffs, boot bands and soles, sack base and patches, ore highlights, handle end, the blade's light top and dark underside, the poll's light striking face. A check after saving: all 3,596 island pixels match the plan, and nothing is painted outside the islands.

**Open points**
- The texture is linked by an absolute path, as with the Smith and the Mason.
- The pick always shows; hide `tool_pickaxe` when Easy NPC gives the NPC a held item.
- From straight ahead the pick head shows end-on (see above); a narrower brim would let it turn 22.5° and show from the front, if the author prefers that trade.
- The headlamp's lens is a candidate for an emissive texture slot in the export pass.
- Not checked in game (export and animations are later passes).

### Cultivator, B-072 draft (2026-11-25)

Candidate B of two Gemini Neon xhigh runs from `reference/cultivator.png` and the per-profession brief, with no other cast model in view (the author's call, 2026-11-25). The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-cultivator-b\out\notes.md` (outside the repository); candidate A stays in `npc-cultivator-a`. The reference is empty-handed with no pack; the run added the hoe and the herb basket for the profession's silhouette, as the brief asks.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 18 0) with `left_ear`, `right_ear`, `hair_bang_frond`, `hair_crest`, `hair_left_fronds`, `hair_right_frond`, `hair_back_fronds`; `body` with `herb_pack` (with `seed_pouch`); `left_arm` with `left_hand`; `right_arm` with `right_hand` (6 8 0) and `tool_cultivator` (7 8 -1, at the grip); `left_leg`, `right_leg`.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-25).

**Open points** (from the run's notes):
- The reference's leaf mass sweeps further behind the left ear; one more lower-left frond would come closer.
- The herb basket sits against the back straps with no tie; two painted straps would show how it hangs.
- `right_hand` (6 8 0) and `tool_cultivator` (7 8 -1) pivot a pixel apart, unlike the other drafts, where they share the grip point; worth aligning before animating.
- The hoe always shows; when Easy NPC gives the NPC a held item, hide `tool_cultivator`.
- Not checked in game (export and animations are later passes).

### Cultivator, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-25 (B-072):** the Cultivator is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`).

Follows the Smith's cast standard (body, limbs, joints) with left at **-X**: `left_*` bones at negative X, `right_arm` with the trowel at +X. Face toward -Z, ground at y 0. 34 px to the tip of the top leaf (33.5 at its rotated corner), 28 to the top of the crown base, 24 to the top of the head.

**Choices.** Kept from the reference: the pale cube head greening toward the top, small pointed ears, low-set eyes, the big teal leafy crown, the mustard shirt with rolled cuffs, brown braces with green clips, rust-red baggy trousers, brown gloves and boots. Palette kept to turnip cream and green, teal, mustard and rust, apart from the Smith's pinks and copper, the Mason's greys and the Prospector's orange and slate. Changes from the picture:
- **The head as a root vegetable:** the 10 x 8 x 8 head sits on an 8 x 1 x 6 taper and a 2 x 1 x 2 neck, so it narrows toward the body like a turnip's root end (same neck pivot as the cast). The green top is a ragged painted band (dark top row, a light row with cream gaps, a few drips) under a dark green top face; blush, a small mouth and a jaw shade below.
- **The crown is the silhouette:** an 8 x 2 x 6 leafy base hides the top of the head, and eight leaves fan out from it at 45° steps, each tapering in three cubes (6 x 2 blade, 4 x 1 mid, 2 x 1 point) with a light vein on top and dark undersides. Tilts vary for a loose, windblown look: front-left, left and back droop 22.5° (the left one hangs past the head's side), back-left, back-right and right rise 22.5°, front-right rises 45°, and a short top leaf stands at 67.5°, leaning back. The left and right leaves are built along X and rolled 45° about their own length, so their broad faces show from the front instead of a thin edge (the first try, flat slabs, read as sticks from the front). Two leaf shades alternate so neighbouring leaves stay apart.
- **The ears** are two cubes each (2 x 2 base, 2 x 1 tip), raised 22.5° and swept back 22.5°, with a pink inner ear.
- **Clothes:** the trousers come up high (a waist overlay over the shirt's lower half), the braces are thin overlays over the shoulders front and back, the clips are painted on the waistband, the rolled cuffs are chunky overlays (inflate 0.5, as in the reference), the gloves are overlays (inflate 0.25), and baggy trouser bottoms puff out over the boots (inflate 0.5).
- **Added:** a hand trowel hanging from the right hand, turned 45° forward about the grip so the blade points ahead of the boot (handle, iron ferrule, steel blade with a light front and dark back, and a tip); a seed pouch at the **left back hip** (the cast's spot, clear of the left arm) with a rim, a strap up to the waistband, seed dots and a green sprout poking out.
- **Simplified:** the reference's dense voxel leaves became the eight blocky leaves above, and the shirt's collar and buttons are painted.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `neck`, `head_taper`, `head_base`
  - `left_ear`, `right_ear`: base and tip (pivots where they meet the head, (-+5, 19, -0.5))
  - `leaves`: `leaf_crown_base` (pivot (0, 24, 0), so the whole crown can sway)
    - `leaf_front_left`, `leaf_left`, `leaf_back_left`, `leaf_back`, `leaf_back_right`, `leaf_right`, `leaf_front_right`, `leaf_top`: `<leaf>_blade`, `<leaf>_mid`, `<leaf>_point` (pivots at the crown's centre at each leaf's root height, (0, 26 or 27, 0))
- `body`: `torso`, `trousers_waist` (inflate 0.25), `brace_left`, `brace_right` (inflate 0.1)
  - `seed_pouch`: `pouch_bag`, `pouch_rim` (inflate 0.25), `pouch_strap`, `pouch_sprout_stem`, `pouch_sprout_leaf` (pivot at the belt, (-4.5, 8, 1.5))
- `left_arm`: `arm_left`, `cuff_left` (inflate 0.5), `glove_left` (inflate 0.25)
  - `left_hand` (empty)
- `right_arm`: the same three
  - `right_hand` (empty)
  - `tool_trowel`: `trowel_handle`, `trowel_ferrule`, `trowel_blade`, `trowel_tip` (pivot at the grip, (5.5, 8, -0.5); every cube turned [45, 0, 0] about it)
- `left_leg`, `right_leg`: leg, `trouser_puff_*` (inflate 0.5), boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart). Flat colours with a few accents: the head's ragged green band and jaw shade, eyes, blush, mouth, inner ears, leaf veins and dark undersides, stems showing round the crown base, the collar and buttons, the shirt's lower shade, brace clips, the waistband's dark hem, pouch base and seeds, cuff tops, glove knuckle rows, trouser-puff hems, boot bands and soles, the trowel's handle end and steel. A check after saving: all 3,200 island pixels match the plan, and nothing is painted outside the islands.

**Open points**
- The texture is linked by an absolute path, as with the other three.
- The trowel always shows; hide `tool_trowel` when Easy NPC gives the NPC a held item.
- The leaf bones share the crown's centre as their pivot rather than each leaf's own root, which is simpler to sway; move a pivot out to the leaf's root if an animation needs it to flap from there.
- The gap between the legs under the trousers is the cast standard's; very baggy trousers could fill it with a seat cube in `body` if the author prefers.
- Not checked in game (export and animations are later passes).

### Alchemist, B-072 draft (2026-11-25)

Candidate A of two Gemini Neon xhigh runs from `reference/alchemist.png` and the per-profession brief, with no other cast model in view (the author's call, 2026-11-25). The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-alchemist-a\out\notes.md` (outside the repository); candidate B stays in `npc-alchemist-b`.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 18 0) with `head_cork` (to pop), `head_cap` (with `cap_tail`), `left_ear` (with `left_earring`), `right_ear`, `head_moss`; `body` with `scarf_tail`, `apron_front`, `coat_tail`, `belt_pouch`, `hip_flask`, `satchel`, `back_vials`; `left_arm` with `left_hand`; `right_arm` with `right_hand` and `tool_flask` (both at the grip, 7 7 -2; the flask carries `flask_vapor`); `left_leg`, `right_leg`.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-25).

**Open points** (from the run's notes):
- The ears could tip up a little at the ends for more life.
- `apron_front` and `coat_tail` swing from the belt (y 10) so legs can clear them; a walk cycle in Easy NPC will show whether that is enough.
- The flask always shows; when Easy NPC gives the NPC a held item, hide `tool_flask`.
- Not checked in game (export and animations are later passes).

### Alchemist, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-25 (B-072):** the Alchemist is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`).

Follows the Smith's cast standard (body, limbs, joints) with left at **-X**: `left_*` bones at negative X, `right_arm` with the bottle at +X. Face toward -Z, ground at y 0. 32 px to the top of the flask's cork, 24 to the top of the hood, 23 to the top of the head.

**Choices.** Kept from the reference: the pink goblin with a wide square head, small round black eyes and long pointed ears, the teal hood with a corked flask as its topknot, the teal scarf, the patched green coat with red and ochre patches, round bottles and a pouch at the belt, dark trousers, red socks and brown shoes, and the big bottle of green brew with a puff above it. Palette kept to goblin pink, teal, moss green, pale aqua glass, green brew and cork, apart from the Smith's pinks and copper (the skin is a cooler, deeper pink than the Smith's hair), the Mason's greys, the Prospector's orange and slate and the Cultivator's cream, mustard and rust. Changes from the picture:
- **The head is wider than the cast's** (12 x 8 x 8 instead of 10 x 9 x 8), for the reference's wide square goblin head; it sits on the scarf at y 15, with the cast's neck pivot.
- **The flask topknot is the silhouette:** a 6 x 4 x 6 glass flask on the hood (brew in its bottom two rows, a highlight), a 4 x 1 x 4 shoulder, a 2 x 1 x 2 neck and a chunky 4 x 2 x 4 cork. The hood behind it is a brim over the forehead, a top, a back panel, a slouch behind the flask and a drape hanging down the back.
- **The ears** are three tapering cubes each (3, 3, 2 px long, flat below), raised 22.5° and swept back 22.5°, with a deep pink inner ear.
- **The held bottle** is a 5 x 5 x 5 glass jar with a shoulder, neck and 3 x 3 cork, held at the hand in front of the right hip (the hand grips its back), with bubbles and a highlight painted on. The puff floats above the cork in its own bone. The arm hangs straight (the rest pose sits in the cubes), so the bottle is carried rather than held up as in the picture.
- **The scarf** wraps the neck (10 x 2 x 6) with one end hanging down the front, right of centre, and one down the back on the left, each with a light fringe and its own bone.
- **The coat:** the torso is painted as the coat, with a leather bandolier from the left shoulder to the right hip (front and back) carrying two small vials (red and purple) as cubes; the coat skirt flares to 10 x 3 x 6 below the belt, open at the front, with patches and stitches. It ends at y 4, so a strip of trousers and the red socks show above the shoes, as in the reference.
- **Belt kit:** a red potion bottle at the left front hip, a purple one at the right back hip and a pouch with a brass buckle at the left back hip (the cast's spot), each its own bone, tucked 1 px into the coat skirt so they don't float.
- **Simplified:** the reference's busy clutter (many pouches, straps, a layered scarf and a lumpy hood) became the few blocks above; the cuffs are red overlays (inflate 0.25) and the hands are painted pink under them.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`
  - `left_ear`, `right_ear`: base, mid, tip (pivots where they meet the head, (-+6, 19, -0.5))
  - `hood`: `hood_brim`, `hood_top`, `hood_back`, `hood_slouch` (pivot (0, 23, 0), so the whole hood can tip)
    - `hood_tail`: `hood_tail_drape` (pivot (-1, 24, 5), where it hangs from the slouch)
    - `flask_topknot`: `flask_body`, `flask_shoulder`, `flask_neck`, `flask_cork` (pivot (0, 24, -1), at the flask's base, so it can wobble)
- `body`: `torso`, `belt` (inflate 0.25), `belt_buckle`
  - `scarf`: `scarf_wrap` (pivot (0, 14, 0))
    - `scarf_end_front`: `scarf_front_cloth` (pivot (2, 13, -2.5))
    - `scarf_end_back`: `scarf_back_cloth` (pivot (-3, 13, 2.5))
  - `bandolier`: `vial_upper`, `vial_lower` (pivot (0, 13, -2.5))
  - `coat_tail`: `coat_skirt` (pivot at the waist, (0, 7, 0), so it can swing)
  - `belt_bottle_front`: `front_bottle_glass`, `front_bottle_cork` (pivot (-2.5, 7, -3.5), at the belt)
  - `belt_bottle_back`: `back_bottle_glass`, `back_bottle_cork` (pivot (3.5, 7, 3.5))
  - `belt_pouch`: `pouch_bag`, `pouch_flap` (inflate 0.25) (pivot (-3.5, 7, 3))
- `left_arm`: `arm_left`, `cuff_left` (inflate 0.25)
  - `left_hand` (empty)
- `right_arm`: the same two
  - `right_hand` (empty)
  - `tool_bottle`: `bottle_glass`, `bottle_shoulder`, `bottle_neck`, `bottle_cork` (pivot at the grip, (5.5, 7, -2))
    - `bottle_puff`: `puff_low`, `puff_top` (pivot at the cork, (6.5, 13, -4.5))
- `left_leg`, `right_leg`: leg and boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), first-fit packed by height. Flat colours with a few accents: eyes with a glint, yellow cheeks, mouth, jaw shade, inner ears, the hood's dark band and lower edges and light tops, the brew rows, glass highlights and bubbles in both bottles, cork tops and undersides, the bandolier, coat patches with a stitch each, the skirt's open front and dark hem, scarf edges and fringes, vial corks, pouch base and buckle, pink hands, red socks and dark soles. A check after saving: all 3,436 island pixels match the plan, and nothing is painted outside the islands.

**Open points**
- The texture is linked by an absolute path, as with the other four.
- The bottle always shows; hide `tool_bottle` (with its puff) when Easy NPC gives the NPC a held item.
- The held bottle clips 1 px into the coat skirt's front corner (x 4..5, z -3..-2, y 5..7), hidden inside the glass while it's opaque; it would show if the glass is made translucent in the export pass.
- The glass (flask, jar, belt bottles, vials) and the puff are candidates for EME's translucent and emissive texture slots in the export pass.
- The skin shows as a thin band under the hood's back panel (the head's lowest row, at the nape); lengthen `hood_back` by 1 px if the author would rather hide it.
- Not checked in game (export and animations are later passes).

### Metallurgist, B-072 draft (2026-11-26)

Candidate A of two Gemini Neon xhigh runs from `reference/metallurgist.png` and the per-profession brief, with no other cast model in view (the author's call, 2026-11-25). The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-metallurgist-a\out\notes.md` (outside the repository); candidate B stays in `npc-metallurgist-b`.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 22 0) with `goggles` (pivoted at the brow, to flip up), `left_ear`, `right_ear`, `hair_tuft`; `body` with `scarf`, `apron`, `pouch_left`, `pouch_right`, `pack` (crucible, copper ingot, tongs); `left_arm` with `left_hand`; `right_arm` with `right_hand` (6 8 -1) and `tool_hammer` (6 9 -1, a cross-peen forging hammer); `left_leg`, `right_leg`.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-26).

**Open points** (from the run's notes):
- Some pivots sit up to 1 px off their cubes after late moves (`left_ear`, `right_ear`, `tool_hammer`, both hands): the run's tools can't move a group's pivot in place. Worth fixing before animation.
- The gauntlets sit slightly outboard of the forearms; a flared wrist step could smooth the join.
- The hammer always shows; when Easy NPC gives the NPC a held item, hide `tool_hammer`.
- Not checked in game (export and animations are later passes).

### Metallurgist, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-26 (B-072):** the Metallurgist is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`).

Follows the Smith's cast standard (10 x 9 x 8 head, body, limbs, joints) with left at **-X**: `left_*` bones at negative X, `right_arm` with the tongs at +X. Face toward -Z, ground at y 0. 28 px to the ear tips and the top of the tuft, 23 to the top of the head; the ears span 28 px across (x -14 to 14).

**Choices.** Kept from the reference: the pale pinkish-white fae, huge pink bat ears, the fluffy white tuft, big square dark-framed glasses with glowing lenses, a small pink nose, the rust-orange scarf, the white smock with pink and orange scorch marks, a dark tool belt with pouches, heavy dark gloves (the right one heat-scorched orange, as in the picture), white shorts, bare pink shins and thick padded boots with pink soles. Palette kept to pale skin and fur, coral pink, black, forge orange, rust, scorched white, charcoal and maroon: the white and forge-orange read apart from the Smith's pink hair and copper, the Mason's greys, the Prospector's orange and slate, the Cultivator's cream and teal and the Alchemist's goblin pink and teal. Changes from the picture:
- **The ears are the silhouette:** four flat stepped cubes each (4, 3, 2, 2 px long; 6, 5, 3, 1 px tall), flat on top so the steps make a jagged lower edge, raised 22.5° and swept back 22.5° about the head's top corner. The base is 2 px thick, the rest 1 px. A pale inner ear with a coral rim in front, darker backs.
- **The glasses are the focal point:** two oversized 5 x 5 square frames (each four 1 px bars, so the lens sits flush inside), standing 1 px proud of the face and 1 px past the head's sides, a bridge and short temples back toward the ears. The **lenses are their own 3 x 3 x 1 cubes with their own UV islands** (`lens_left` at (25, 27), `lens_right` at (34, 27), each net 8 x 4), ready for EME's emissive texture slot: forge orange with a hot yellow glint in the top corner and a deep red bottom row. The eyes are hidden behind them, as in the reference. The whole `glasses` bone pivots at the brow, (0, 20, -4), so it can flip up.
- **The tuft** is a stepped white puff off-centre toward +X (5 x 2 x 4 base, 3 x 2 x 2 middle, 2 x 1 x 1 tip) with a lock over the forehead, the head's top and back painted as white fur.
- **The signature tool:** smithing tongs through the right hand (two 1 px arms that bend out and grip with two jaws) holding a 4 x 3 x 5 graphite crucible beside the right boot, with a light rim, molten metal on top with a hot centre, a drip over the front rim and a narrower foot. The crucible is its own bone under `tool_tongs`, pivoted at the jaws, so it can swing.
- **The scarf** wraps under the head (10 x 2 x 6) with a knot in front and two loose ends, each its own bone, splayed 22.5° apart about their tops, with a light fringe.
- **Clothes:** the smock is painted on the torso and a smock hem overlay (inflate 0.5) below the belt, so the legs show white shorts at the top and a strip of bare pink shin; the gauntlets are overlays (inflate 0.5, the Prospector's heavy look) with a lighter cuff row; the boots have a padded cuff overlay (inflate 0.5) with a steel stud in front, and pink soles and toes.
- **Belt kit:** a pouch at the left front hip and one at the right back hip with a steel file sticking out, each with a steel buckle on its flap and its own bone. The right hip stays clear for the crucible.
- **Simplified:** the reference's voxel shading, the soft gradient on the skin and the clutter at the belt became the flat blocks above.
- **Fixed during the build:** the scarf wrap first sat at y 13..15, where its sides were flush with the head's sides and z-fought in the back view; it moved down 1 px (with the knot) to sit under the head. Positions only, so no UV changed.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`, `head_nose`
  - `glasses`: `lens_left`, `lens_right`, `frame_left_top`, `frame_left_bottom`, `frame_left_outer`, `frame_left_inner`, the same four `frame_right_*`, `glasses_bridge`, `temple_left`, `temple_right` (pivot (0, 20, -4), at the brow)
  - `hair_tuft`: `tuft_base`, `tuft_mid`, `tuft_tip`, `tuft_fringe` (pivot (1, 23, -1))
  - `left_ear`, `right_ear`: base, mid, upper, tip (pivots at the head's top corners, (-+5, 21, 0))
- `body`: `torso`, `belt` (inflate 0.25), `belt_buckle`
  - `scarf`: `scarf_wrap`, `scarf_knot` (pivot (0, 14, 0))
    - `scarf_end_left`: `scarf_left_cloth` (pivot (-1, 11, -2.5))
    - `scarf_end_right`: `scarf_right_cloth` (pivot (1, 11, -2.5))
  - `smock_skirt`: `smock_hem` (inflate 0.5) (pivot at the waist, (0, 7, 0))
  - `belt_pouch_front`: `pouch_front_bag`, `pouch_front_flap` (inflate 0.25) (pivot (-2.5, 7, -3))
  - `belt_pouch_back`: `pouch_back_bag`, `pouch_back_flap` (inflate 0.25), `pouch_back_file` (pivot (2.5, 7, 3))
- `left_arm`: `arm_left`, `glove_left` (inflate 0.5)
  - `left_hand` (empty)
- `right_arm`: `arm_right`, `glove_right` (inflate 0.5)
  - `right_hand` (empty)
  - `tool_tongs`: `tongs_arm_front`, `tongs_arm_back`, `tongs_bend_front`, `tongs_bend_back`, `tongs_jaw_front`, `tongs_jaw_back` (pivot at the grip, (5.5, 8, -0.5))
    - `crucible`: `crucible_body`, `crucible_foot` (pivot at the jaws, (6.5, 4, -0.5))
- `left_leg`, `right_leg`: leg, boot, `boot_pad_*` (inflate 0.5)

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), first-fit packed by height into the top 38 rows. Flat colours with a few accents: the fur top and back of the head, blush, mouth, the nose's underside, the lens glow, the frames' light tops, the tuft's shaded rows, inner ears and dark ear backs, scorch marks on the smock, hem and sleeves, a soot spot, the buckle, scarf edges and fringes, pouch bases and buckles, the file's tip, the glove cuffs and right-glove scorch, the tongs' bends, the crucible's rim, melt and drip, white shorts, pink soles and the boot studs. A check after saving: all 2,910 island pixels match the plan, and nothing is painted outside the islands; a script compared every cube, UV offset, pivot and parent in the saved file with the spec: 0 mismatches.

**Open points**
- The texture is linked by an absolute path, as with the other five.
- The tongs and crucible always show; hide `tool_tongs` (with its crucible) when Easy NPC gives the NPC a held item.
- The lenses and the crucible's melt are the candidates for EME's emissive texture slot in the export pass; the melt shares `crucible_body`'s island, so give it its own cube if it should glow apart from the crucible.
- The crucible sits on the ground beside the right boot (its foot at y 0), so in a walk animation it would drag unless the arm lifts it.
- Not checked in game (export and animations are later passes).

### Enchanter, B-072 draft (2026-11-26)

Candidate B of two Gemini Neon xhigh runs from `reference/enchanter.png` and the per-profession brief, with no other cast model in view (the author's call, 2026-11-25). The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-enchanter-b\out\notes.md` (outside the repository); candidate A stays in `npc-enchanter-a`.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 21 0) with `left_ear`, `right_ear`, `left_horn`, `right_horn`; `body` with `back_cowl`, `front_apron`, `back_apron`, `satchel`; `left_arm` with `left_hand`; `right_arm` with `right_hand` (6 13 -3) and `tool_staff` (7.5 13 -3.5, on the staff's axis); `left_leg`, `right_leg`.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-26).

**Open points** (from the run's notes):
- The right arm's cubes step forward to grip the staff at rest while the left hangs straight; a mirrored walk cycle will need its own staff-hold pose for `right_arm`.
- From the side, the staff's 1 px medallion reads thin; a 2 px collar or stepped petals would add depth.
- The staff always shows; when Easy NPC gives the NPC a held item, hide `tool_staff`.
- Not checked in game (export and animations are later passes).

### Enchanter, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-26 (B-072):** the Enchanter is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`).

Follows the Smith's cast standard (10 x 9 x 8 head, body, limbs, joints) with left at **-X**: `left_*` bones at negative X, `right_arm` with the staff at +X. Face toward -Z, ground at y 0. 33 px to the staff's top knob (33.3 at its rotated corner) and the horn tops (33.2), 23 to the top of the head; the ears span about 25 px (x -12.7 to 12.7), the staff head reaches x 19.9.

**Choices.** Kept from the reference: the small pale fae (a cool lilac-grey, apart from the Metallurgist's warm white), long curling green horns, broad droopy pale-tan ears, a teal stripe down the forehead, big dark eyes, the simple pale robe patterned in green and teal, and a long wooden staff with a carved round head holding a blue gem. Palette kept to lilac-grey, sage, teal, parchment, olive wood, sapphire and violet: the sage-and-parchment robe and violet book read apart from the Cultivator's teal leaves and the Alchemist's teal hood, which are bluer and sit on mustard and moss. Changes from the picture:
- **Rest pose, not the crouch:** standing straight, arms down; animation adds the stoop.
- **The horns and staff are the silhouette.** Each horn is four cubes (a dark root, a mid piece stepped back 1 px, a light upper piece stepped out, and a tip hooking outward) tilted 22.5° outward about its root, so the pair makes a tall V with curled ends, banded dark to light. The **staff leans 22.5° outward** about the grip (the Prospector's pick trick), so its head stands clear of the horns and ears: a 2 x 2 shaft through the outside of the fist with a green grip wrap, two teal bands and a dark butt, a teal binding ring, and a round head built as a 4 x 6 core crossed by a 6 x 4 bar with three knobs (top and sides), a carved light rim and dark sides.
- **The gem** (`staff_gem_stone`, 2 x 2 x 4) runs through the staff head and shows 1 px proud on both faces, in its own bone `staff_gem` and its own UV island (offset (101, 25)), ready for EME's emissive slot: sapphire with a light glint and a deep corner on each face.
- **The ears** are three stepped cubes each (4 x 4, 3 x 3, 2 x 2, flat below), swept back 22.5° and drooping 22.5°, with a pale inner ear in front.
- **The robe:** the torso painted parchment with a teal centre panel and sage patches round the sides and back; a sage collar overlay with a teal edge, a dark teal sash (inflate 0.25 each), a sage stole in two strips down the front with teal tassel rows (its own bone), and a hem bone with a skirt overlay (inflate 0.5) banded in sage and teal patches plus a 1 px teal flare at the bottom. Wide robe cuffs (inflate 0.5) over each arm, with the pale hands showing below.
- **Added:** a violet spellbook with gold runes and a gold clasp at the **left back hip** (the cast's spot), hung from the sash by a strap, as the trade's second prop; pale sage leggings and olive shoes with a small curled toe.
- **Fixed during the build:** the cuffs first sat at y 8..11 and hid the hands; they moved up 1 px (positions only, so no UV changed).
- **Clearances checked by script** (rotated corners): the staff's butt clears the robe hem by 0.4 px, the staff passes in front of the right ear, and the horns, ears and staff head never meet.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`
  - `left_ear`, `right_ear`: base, mid, tip (pivots at the head's sides, (-+5, 20, 0))
  - `left_horn`, `right_horn`: base, mid, upper, tip (pivots at the horn roots, (-+3, 23, 0); every cube turned 22.5° outward about Z)
- `body`: `torso`, `robe_collar` (inflate 0.25), `sash` (inflate 0.25)
  - `stole`: `stole_left`, `stole_right` (pivot (0, 14, -2.5))
  - `robe_hem`: `robe_skirt` (inflate 0.5), `robe_flare` (pivot at the waist, (0, 7, 0))
  - `belt_book`: `book_cover`, `book_clasp`, `book_strap` (pivot (-2.5, 8, 3.5))
- `left_arm`: `arm_left`, `sleeve_left` (inflate 0.5)
  - `left_hand` (empty)
- `right_arm`: `arm_right`, `sleeve_right` (inflate 0.5)
  - `right_hand` (empty)
  - `tool_staff`: `staff_shaft`, `staff_wrap` (inflate 0.25), `staff_ring`, `staff_head_core`, `staff_head_bar`, `staff_knob_top`, `staff_knob_left`, `staff_knob_right` (pivot at the grip on the staff's axis, (7, 8, -2); every cube turned [0, 0, -22.5] about it)
    - `staff_gem`: `staff_gem_stone` (pivot at the gem's rotated centre, (15.8, 29.25, -2), so it can spin or pulse)
- `left_leg`, `right_leg`: leg, shoe, `shoe_*_toe`

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), first-fit packed by height into the top 37 rows. Flat colours with a few accents: the teal stripe over the head with a dark end at the brow, big eyes, blush, mouth and jaw shade, inner ears and dark ear backs, horn bands, the robe's teal panel and sage patches, collar edge, sash knot, stole tassels, the skirt's patch band, the book's pages, runes and spine, hands, cuff bands, the staff's bands, butt, rim and sides, the gem's glint and deep corner, shoe soles. A check after saving: all 2,976 island pixels match the plan, and nothing is painted outside the islands; a script compared every cube, UV offset, pivot and parent in the saved file with the spec: 0 mismatches.

**Open points**
- The texture is linked by an absolute path, as with the other six.
- The staff always shows; hide `tool_staff` (with its gem) when Easy NPC gives the NPC a held item.
- The gem is the candidate for EME's emissive texture slot in the export pass; it has its own island, so it can glow alone.
- The staff passes the outside front of the fist rather than through its centre (so it clears the head and ears); an animation that swings the arm carries it along, but a close look shows the gap.
- Not checked in game (export and animations are later passes).

### Tailor, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-25 (B-069):** the Tailor is now the B-054 benchmark's Gemini Neon xhigh run 2 (the row in "The cast" describes it; its own plan and notes are in `C:\Users\Ace\blockbench-bench\runs\neon-xhigh-2\out\notes.md`, outside the repository). This section describes the first rough model, kept in git history at `6b2ab9a`, and none of its bones, sizes or texture layout apply to the current file.

Taller and slimmer than the cast standard, as the brief allows, with left at **-X**: `left_*` bones at negative X, `right_arm` with the shears at +X. Face toward -Z, ground at y 0. 35 px to the ear tips (35.3 at their rotated corners), 29 to the hair crest, 27 to the top of the head; the shears reach x 10.7.

**Proportions (the Tailor's own, not the cast's):**

| Part | Size (w x h x d) | Placement | Joint (pivot) |
|---|---|---|---|
| Legs | 3 x 9 x 3 (trousers 6 + boots 3) | x -4..-1 and 1..4; boots 1 px longer forward | hips (-+2.5, 9, -0.5) |
| Body | 8 x 9 x 4 | x -4..4, y 9..18, z -2..2 | neck (0, 18, 0) |
| Arms | 3 x 9 x 3 | x -7..-4 and 4..7, y 9..18, z -2..1 | shoulders (-+5.5, 17, -0.5) |
| Head | 8 x 8 x 8, on a 2 px collar | x -4..4, y 19..27, z -4..4 | neck (0, 19, 0) |
| Hands | (empty groups) | where EME draws held items | grips (-+5.5, 10, -0.5) |

So the shoulders sit at 18 (the cast's 14) and the head is narrower (8 against 10): the long legs, body and coat, the long muzzle and the upright ears make the vertical silhouette. The widths and depths of limbs and body are the cast's, so poses and animations carry over.

**Choices.** Kept from the reference: the pale fae with a long llama-like muzzle and a dark nose, tall navy-blue ears and hair rising straight up, the long crimson coat with navy lapels and cuffs and a pale cream front panel, navy trousers and boots, the navy satchel at the hip. Palette: moon-white skin with a blue cast, plum nose, steel-blue hair and ears, crimson, navy, cream, brass, mustard tape, rose, steel; the crimson and navy tailcoat reads apart from the earlier seven (the Alchemist's red patches and socks are small accents on teal and moss). Changes from the picture:
- **The muzzle:** a 4 x 4 x 5 snout low on the face (the Mason's `head_snout` as precedent) with a 2 x 1 x 3 bridge stepping up to the brow, a one-row plum nose with two nostrils at the tip, a mouth line and a shaded jaw. The eyes sit on either side of the bridge, below a 2 px fringe. A first paint with a two-row nose read as an open mouth from the front, so it was cut to one row.
- **The ears** are three cubes each (3 x 4 x 2 base, 2 x 3 x 1 mid, 1 x 2 x 1 tip), standing straight up and tilted 22.5° outward about their roots on the head's top, with a pink inner strip up the front. A short hair crest stands between them, the back of the head is a hair slab, and the top and upper sides are painted hair.
- **The coat is the silhouette:** the torso painted crimson with a cream panel and two brass buttons; a high navy collar overlay (inflate 0.25, under the head so it doesn't z-fight); navy lapels and a cream cravat with a brass pin as 1 px cubes on the chest; a skirt 8 x 5 x 6 (deeper than the torso, open over the cream front) ending in a 10 x 1 x 7 navy **hem flare** that makes an A-line down to the boot tops; and two **swallowtails** behind (3 x 7 x 1 each, own bones), lined in cream and reaching 1 px below the hem. The hem was added after the first base-colour check, when the coat stopped short of the boots.
- **Added as the trade's tools:** big **tailor's shears** hanging from the right hand (lacquered handles with loop holes, a brass rivet proud of both faces, two steel blades of different lengths with a light outer edge), leaning 22.5° outward about the grip like the Prospector's pick so they stand clear of the coat; a mustard **measuring tape** with tick marks round the neck (a strip behind the collar, the two ends hanging unevenly over the lapels, steel tips), its own bone; a rose **pincushion** with pin heads on the left cuff, its own bone.
- **The satchel** hangs at the left hip against the skirt's side (navy bag, lighter flap, brass buckle, a strap up to the waist), under the left arm.
- **Clearances checked by script** (rotated corners): the shears' handles clear the skirt by 0.5 px and their blades pass outside the hem; the ear bases' lower outer corners dip 0.8 px below the head's top, just outside its sides, so the roots read as attached.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`, `head_snout`, `snout_bridge`
  - `hair`: `hair_back`, `hair_fringe`, `hair_crest` (pivot (0, 27, 0))
  - `left_ear`, `right_ear`: base, mid, tip (pivots at the ear roots, (-+3, 27, 0); every cube turned 22.5° outward about Z)
- `body`: `torso`, `coat_collar` (inflate 0.25), `lapel_left`, `lapel_right`, `cravat`
  - `measuring_tape`: `tape_left`, `tape_right`, `tape_back` (pivot (0, 18, 0))
  - `coat_skirt`: `coat_skirt_cloth`, `coat_hem` (pivot at the waist, (0, 9, 0))
  - `left_coat_tail`: `coat_tail_left` (pivot (-2.5, 9, 3.5)); `right_coat_tail`: `coat_tail_right` (pivot (2.5, 9, 3.5))
  - `satchel`: `satchel_bag`, `satchel_flap` (inflate 0.25), `satchel_buckle`, `satchel_strap` (pivot at the waist, (-4.5, 9, 0))
- `left_arm`: `arm_left`, `cuff_left` (inflate 0.5)
  - `left_hand` (empty)
  - `pincushion`: `pincushion_pad` (pivot (-7.5, 11, -1))
- `right_arm`: `arm_right`, `cuff_right` (inflate 0.5)
  - `right_hand` (empty)
  - `tool_shears`: `shears_handles`, `shears_rivet`, `shears_blade_outer`, `shears_blade_inner` (pivot at the grip, (5.5, 10, -0.5); every cube turned [0, 0, 22.5] about it)
- `left_leg`, `right_leg`: leg and boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs apart), first-fit packed by height into the top 42 rows (the hem's island added below the others without moving any). Flat colours with a few accents: hair over the head's top, back and upper sides, eyes, the nose and nostrils, mouth and jaw shade, inner ears and dark ear backs, ragged hair ends, the cream panel and buttons, navy shoulders, the back seam and waist buttons, collar and lapel edges, the cravat's pin, tape ticks and steel tips, the skirt's open front, navy hem and pocket flaps, the tails' cream lining and buttons, the satchel flap edge, pale hands, cuff edges and cream cuff linings, pin heads, the shears' loop holes, light and dark blade edges, boot bands and soles. A check after saving: all 2,882 island pixels match the plan, and nothing is painted outside the islands; a script compared every cube, UV offset, pivot and parent in the saved file with the spec: 0 mismatches.

**Open points**
- The texture is linked by an absolute path, as with the other seven.
- The shears always show; hide `tool_shears` when Easy NPC gives the NPC a held item.
- The legs are hidden under the coat down to the boot tops, so a walk animation shows mostly the boots and the swinging coat; the skirt and hem are one bone at the waist and could follow the legs a little in the walk clip.
- The Tailor stands taller than the cast (shoulders at 18): Easy NPC's pose screens use the same bone names, but the shorter `humanoid_still` hitbox may need raising in the export pass.
- Not checked in game (export and animations are later passes).

### Artificer, B-072 draft (2026-11-25)

Candidate A of two Gemini Neon xhigh runs from `reference/artificer.png` and the per-profession brief (with the wing bones), with no other cast model in view (the author's call, 2026-11-25). The run's own plan, bone tree, texture layout and review log are in `C:\Users\Ace\blockbench-bench\runs\npc-artificer-a\out\notes.md` (outside the repository); candidate B stays in `npc-artificer-b`. The reference's hands are empty; the run gave it a wrench for the profession's silhouette, as the brief asks.

- **Bone tree** (every bone's rotation is 0): `head` (neck, 0 20 0) with `goggles` (to flip down), `left_ear`, `right_ear`, `left_antenna`, `right_antenna`; `body` (0 10 0, at the waist) with `apron_flap`, `left_pouch`, `right_pouch`, `backpack`; `left_arm` with `left_hand`; `right_arm` with `right_hand` and `tool_wrench` (both at the grip, 5 13 -1); `left_leg`, `right_leg`; `left_wing` (root -2 17 3) with `left_wing_upper` and `left_wing_lower`; `right_wing` the same, mirrored.
- **Texture:** 128 x 64, box UV, every island apart; `tools/bbmodel-uv-check.js` finds no stray pixels and no holes (2026-11-25).

**Open points** (from the run's notes and the check):
- `body` pivots at the waist (y 10), not at the neck as the first round's models did; harmless at rest, worth a look before animating a body bend.
- The lower wings are level; a 22.5° droop could read more like dragonfly wings.
- From dead front the wrench's 1 px jaws read thin.
- The wrench always shows; when Easy NPC gives the NPC a held item, hide `tool_wrench`.
- Not checked in game (export and animations are later passes).

### Artificer, first rough model (2026-11-22, superseded)

**Superseded on 2026-11-25 (B-072):** the Artificer is now the B-072 draft above. This section describes the first rough model, kept in git history (`6b2ab9a`).

Smaller than the cast, as the brief allows, and the one winged character (`winged_humanoid_still`, keeping both legs). Left at **-X**: `left_*` bones at negative X, `right_arm` with the wrench at +X. Face toward -Z, ground at y 0. 29 px to the antenna knobs (29.3 at their rotated corners), 24 to the top of the goggles and the upper wing tips (24.1), 22 to the cap, 21 to the top of the head; the wings span x -15.3 to 15.3, the ears x -10.3 to 10.3.

**Proportions (the Artificer's own, not the cast's):**

| Part | Size (w x h x d) | Placement | Joint (pivot) |
|---|---|---|---|
| Legs | 2 x 6 x 2 (leggings 4 + boots 2) | x -3..-1 and 1..3, z -1..1; boots 1 px longer forward | hips (-+2, 6, 0) |
| Body | 6 x 6 x 4 | x -3..3, y 6..12, z -2..2 | neck (0, 12, 0) |
| Arms | 2 x 6 x 2 | x -5..-3 and 3..5, y 6..12, z -1..1 | shoulders (-+4, 11, 0) |
| Head | 10 x 9 x 8 (the cast's) | x -5..5, y 12..21, z -4..4 | neck (0, 12, 0) |
| Hands | (empty groups) | where EME draws held items | grips (-+4, 7, 0) |
| Wings | 1 px slabs | z 4..5, behind the head's back face, rooted on the pack at x -+2 | roots (-+2, 10, 4.5); upper (-+2, 10.5, 4.5), lower (-+2, 9, 4.5) |

So the frame is 12 px to the shoulders (the cast's 14) with 2 px limbs, under the cast's full-size head: a chibi fairy whose head, goggles and wings carry the silhouette. The 2 px limbs are centred on whole pixels, so their pivots sit at z 0 (the cast's 3 px limbs use z -0.5).

**Choices.** Kept from the reference: the blue skin and big dark eyes, two pairs of translucent pale-blue insect wings (upper and lower), red-brown antennae ending in a knob, big pink-red goggles on a brown leather cap, pink ears, brown hair under the cap, a brown leather harness with pouches, striped sleeves and leggings, gloves and blue boots. Palette: sky-blue skin, rose ears, red-brown antennae, brown leather, pink-red lenses, ice-white shirt, dusty-rose tunic, blue-and-white and pink-and-peach stripes, denim gloves, copper and brass, steel. The sky-blue skin and pale-blue wings read apart from the earlier eight (the Tailor's steel-blue is only on hair and ears, over moon-white skin). Changes from the picture:
- **Rest pose, not the flight pose:** feet on the ground, arms down; EME's winged preset animates the flying (pixie-style).
- **The wings are the silhouette.** Each wing is three 1 px slabs (a narrow root piece, a broad middle, a tip) built straight out along X from the pack, then turned about the root: the upper pair raised 22.5° with the blade growing upward from the root line, so its top edge climbs to the goggles; the lower pair dipped 22.5° with the blade growing downward. A first try with narrow upper slabs raised 45° read as crossed sticks (an X from behind), so the upper blades were made broad and less steep. Each pair is its own child bone (`left_wing_upper`, `left_wing_lower`, ...) pivoted at the root, so the four can flap apart; `left_wing` and `right_wing` (the required bones) hold them. Painted with a light leading edge, one darker vein running across all three pieces at the same height, and a darker outer edge on the tips.
- **The wings' own UV block:** all twelve wing nets sit together at the bottom of the sheet (y 44..62, x 0..70), the left wing's six in one row and the right wing's in the next, so the author can paint them as one translucent area.
- **A clockwork gear pack** (copper, brass rivets and side gears) carries the wings, with a **brass wind-up key** behind it (shaft and a 6 x 4 bow with two holes, its own bone pivoted on the shaft so it can turn). This is the trade's signature: the wings attach to a machine the artificer built. The wings stand just behind the head's back face (back to back with it, so no z-fight).
- **The goggles** are pushed up on the cap: two 5 x 5 leather frames standing 1 px proud of the face and reaching 2 px above the cap, with **bulging 3 x 3 lenses as their own cubes and UV islands** (`goggle_lens_left`, `goggle_lens_right`), standing a further 1 px out, pink-red with a light glint and a deep bottom row. A strap (inflate 0.5) runs round the cap with a brass buckle on each side. The `goggles` bone pivots at the strap, (0, 21, 0), so it can flip down over the eyes.
- **The antennae** are three cubes each (a stalk with a dark root, an upper stalk and a 3 x 2 x 2 knob pointing outward), leaning 22.5° outward about their roots on the cap.
- **The ears** are three tapering rose cubes each (3, 2, 1 px long), raised 22.5° and swept back 22.5°, with a pale inner ear in front and darker backs.
- **The tool:** a chunky steel wrench hanging from the right hand (a leather-wrapped grip through the fist, a 4 x 2 head with two jaws at the bottom), leaning 22.5° outward about the grip so it clears the tunic and the front pouch. Its jaws stay 0.7 px above the ground.
- **Clothes and kit:** the ice-white shirt with a blue neck showing at the collar, two harness straps (inflate 0.1) with brass rivets front and back, a belt (inflate 0.25) with a brass buckle, a dusty-rose tunic hem (inflate 0.5) over the legs, a leather pouch at the right front hip and one at the left back hip (the cast's spot), each with a flap and a brass stud.
- **Simplified:** the reference's soft wing gradients and many small straps became the flat slabs and few overlays above; the brown hair is painted on the head's sides and back under the cap.

**Bone tree** (every bone's rotation is 0; cubes are inside every group except the two hands):

- `head`: `head_base`
  - `left_ear`, `right_ear`: base, mid, tip (pivots at the head's sides, (-+5, 16.5, 0); every cube turned [0, ±22.5, ∓22.5])
  - `cap`: `cap_crown` (inflate 0.25), `cap_top` (pivot (0, 21, 0), so the whole cap can tip)
    - `goggles`: `goggle_strap` (inflate 0.5), `goggle_frame_left`, `goggle_frame_right`, `goggle_lens_left`, `goggle_lens_right` (pivot (0, 21, 0))
  - `left_antenna`, `right_antenna`: base, mid, tip (pivots at the roots, (-+2, 21, 0); every cube turned 22.5° outward about Z)
- `body`: `torso`, `harness_belt` (inflate 0.25), `harness_strap_left`, `harness_strap_right` (inflate 0.1)
  - `tunic_skirt`: `tunic_hem` (inflate 0.5) (pivot at the waist, (0, 6, 0))
  - `belt_pouch_front`: `pouch_front_bag`, `pouch_front_flap` (inflate 0.25) (pivot (2, 6, -2.5))
  - `belt_pouch_back`: `pouch_back_bag`, `pouch_back_flap` (inflate 0.25) (pivot (-2, 6, 2.5))
  - `gear_pack`: `pack_box`, `pack_lid` (inflate 0.25) (pivot (0, 9, 2))
    - `winding_key`: `key_shaft`, `key_bow` (pivot (0, 9, 4), on the shaft)
- `left_wing` (pivot (-2, 10, 4.5)):
  - `left_wing_upper`: `wing_left_upper_base`, `_mid`, `_tip` (pivot (-2, 10.5, 4.5); every cube turned [0, 0, -22.5])
  - `left_wing_lower`: `wing_left_lower_base`, `_mid`, `_tip` (pivot (-2, 9, 4.5); every cube turned [0, 0, 22.5])
- `right_wing`: the same, mirrored (pivots at x +2, turns negated)
- `left_arm`: `arm_left`, `glove_left` (inflate 0.25)
  - `left_hand` (empty)
- `right_arm`: `arm_right`, `glove_right` (inflate 0.25)
  - `right_hand` (empty)
  - `tool_wrench`: `wrench_handle`, `wrench_head`, `wrench_jaw_inner`, `wrench_jaw_outer` (pivot at the grip, (4, 7, 0); every cube turned [0, 0, 22.5] about it)
- `left_leg`, `right_leg`: leg and boot

**Texture.** 128 x 64, box UV at one texel per pixel, every cube with its own island (no overlaps, left and right limbs and wings apart): the body, head and props first-fit packed by height into the top 35 rows, the wings pinned in their own block below. Flat colours with a few accents: big eyes with a glint, a mauve nose, blush, the jaw shade, brown hair on the head's sides and back, inner ears and dark ear backs, the cap's dark band and light seam, the goggle frames' light tops and dark bottoms, lens glints and deep rows, the strap buckles, the antennae's dark roots and light knobs, the shirt's open collar and lower shade, the harness rivets and buckle, the tunic's dark hem, pouch studs, the pack's rivets and side gears, the key's light edge and holes, sleeve and legging stripes, glove cuffs, the wrench's grip wrap and light head, wing edges and veins, boot bands and soles. A check after saving: all 3,408 island pixels match the plan, and nothing is painted outside the islands; a script compared every cube, UV offset, pivot and parent in the saved file with the spec: 0 mismatches.

**Open points**
- The texture is linked by an absolute path, as with the other eight.
- The wrench always shows; hide `tool_wrench` when Easy NPC gives the NPC a held item.
- The wings and the lenses are the candidates for EME's translucent slot in the export pass (the lenses also for emissive); both have their own islands. EME sets translucency per texture slot, so the wings may need a second texture if only they should be see-through.
- `winged_humanoid_still` is one of EME's experimental presets: the export dialog offers it only after "Show experimental presets" is turned on, and how Easy NPC's pixie animation drives `left_wing`/`right_wing` (and whether it moves the upper and lower child bones) is untested.
- The wings rest spread; a folded rest pose would make the NPC narrower on the ground if the author prefers, with the spread pose left to the flight animation.
- Not checked in game (export and animations are later passes).

## Placeholder textures

(Each texture listed here stays a placeholder until the author replaces it.)

- `minecraft/kubejs/assets/faetouched/textures/entity/smith.png` (128 x 64): Smith, flat colours with one light and one dark shade from the reference's palette, painted by B-072's candidate A run (Gemini Neon xhigh), 2026-11-25; replaces the first round's sheet of 2026-11-21.
- `minecraft/kubejs/assets/faetouched/textures/entity/mason.png` (128 x 64): Mason, flat colours with one light and one dark shade from the reference's palette, painted by B-072's candidate B run (Gemini Neon xhigh), 2026-11-25; replaces the first round's sheet of 2026-11-21 and the author's skin and snout repaint (in git history).
- `minecraft/kubejs/assets/faetouched/textures/entity/prospector.png` (128 x 64): Prospector, flat colours with one light and one dark shade from the reference's palette (orange skin, slate, black stripes), painted by B-072's candidate B run (Gemini Neon xhigh), 2026-11-25; replaces the first round's sheet of 2026-11-22.
- `minecraft/kubejs/assets/faetouched/textures/entity/cultivator.png` (128 x 64): Cultivator, flat colours with one light and one dark shade from the reference's palette (turnip cream and green, teal leaves, mustard, rust), painted by B-072's candidate B run (Gemini Neon xhigh), 2026-11-25; replaces the first round's sheet of 2026-11-22.
- `minecraft/kubejs/assets/faetouched/textures/entity/alchemist.png` (128 x 64): Alchemist, flat colours from the reference's palette (goblin pink, teal hood and scarf, moss coat with red and ochre patches, pale aqua glass with green brew, cork), made 2026-11-22; replaced 2026-11-25 by the sheet B-072's candidate A run (Gemini Neon xhigh) painted, flat colours with one light and one dark shade from the same palette.
- `minecraft/kubejs/assets/faetouched/textures/entity/metallurgist.png` (128 x 64): Metallurgist, flat colours from the reference's palette (pale skin and white fur, coral ears, black frames with forge-orange lenses, rust scarf, scorched white smock, charcoal gauntlets, graphite crucible with molten metal, maroon boots), made 2026-11-22; replaced 2026-11-26 by the sheet B-072's candidate A run (Gemini Neon xhigh) painted, flat colours with one light and one dark shade from the same palette.
- `minecraft/kubejs/assets/faetouched/textures/entity/enchanter.png` (128 x 64): Enchanter, flat colours from the reference's palette (lilac-grey skin with a teal stripe, sage horns, tan ears, parchment robe patched in sage and teal, olive wood staff with a sapphire gem, violet spellbook with gold), made 2026-11-22; replaced 2026-11-26 by the sheet B-072's candidate B run (Gemini Neon xhigh) painted, flat colours with one light and one dark shade from the same palette.
- `minecraft/kubejs/assets/faetouched/textures/entity/artificer.png` (128 x 64): Artificer, flat colours from the reference's palette (sky-blue skin, rose ears, red-brown antennae, brown leather cap, harness, pouches and goggle frames, pink-red lenses, ice-white shirt, dusty-rose tunic, blue-and-white striped sleeves, pink-and-peach striped leggings, denim gloves, blue boots, copper pack with a brass key, steel wrench, pale-blue wings with darker veins and light leading edges in their own block at the bottom of the sheet), made 2026-11-22; replaced 2026-11-25 by the sheet B-072's candidate A run (Gemini Neon xhigh) painted, flat colours with one light and one dark shade from the same palette.
- `minecraft/kubejs/assets/faetouched/textures/entity/tailor.png` (128 x 64): Tailor, painted by the B-054 benchmark's Gemini Neon xhigh run 2 in Blockbench with the MCP plugin's paint tools, from the reference's palette (pale lilac skin with a plum nose and dark mane, midnight-teal ear crests, crimson tailcoat with midnight-blue shoulders and piping, steel-blue trim, pale waistcoat, gold measuring tape with ticks, steel shears with brass loops, velvet pincushion, navy satchel); replaced the 2026-11-22 flat-colour placeholder on 2026-11-25.
