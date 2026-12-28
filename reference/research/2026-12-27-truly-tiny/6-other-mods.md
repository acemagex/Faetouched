---
title: "Truly tiny 6: how others did it"
summary: "Size mods and small-block mods compared: what they scale, what they gave up, bugs, licence, and whether to take one in or build."
kind: reference
status: active
updated: 2026-12-27
---

# Truly Tiny 6: How Others Did It

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G]. Read on 2026-12-27 through GitHub and Modrinth. Read for the approach; no code or art was copied. No mod was installed or run, and nobody was contacted.

## Bodies

| Mod | NeoForge 1.21.1 | Licence | What it scales | Known trouble |
|---|---|---|---|---|
| **Gulliver Unbound** (Thiov) | 1.7.1, 2026-12-13 | All rights reserved | Nearly all of pages 1 and 2: speed (root of size), jump, step, falls, reach, damage, knockback, noticing, sounds, particles, near plane, bob, camera, name tags. Plus trampling, carrying, eating, riding chickens, a paper glider, a fishing-rod hook | Sizes 1/8 to 8; down to 1/32 "experimental". Mended: tiny creatures vanishing at a few blocks (26), camera in the floor (20), step height broken beside step mods (7), no start with Sable (38). Under 300 downloads on Modrinth |
| **Pehkui** (Virtuoel) | 3.8.3 beta, June 2024 | MIT | 30 separate scales, from reach to held items | No NeoForge release since. A second scale beside the game's own. Its gravity hook looks inert [C, by a reader]. Boxes out of step, shots passing through big bodies (557, 624) |
| **Immersive Portals** | 6.0.7, in the pack | Apache-2.0 | Size and camera distance, on the game's attribute | Reach, speed, step and jump never follow (for speed: issue 1815); near plane untouched |
| **Shrink** (gigabit101) | 2.0.2.53, 2025 | LGPL-3.0 | The size attribute only | Its author once refused smaller sizes because players see through walls (58) |
| The game itself | `generic.scale` | - | Box, eyes, model, shadow | Mojang's list: see-through walls (MC-267376), tiny things vanish nearby, "works as intended" (MC-278269), ranged mobs aim at full height (MC-278700), growing pushes you through walls (MC-305081) |

**Nobody lives at 1/16 without patches.** The same five mends turn up in every serious one: near plane, bob, camera probes, drawing distance, step height. They match the list on [page 1](1-moving-and-seeing.md), found from the game's code alone.

**Verdict: build it.** The attributes do most, the mends are small, and size must be one number that Cantrip, Instinct and Heddle can ask. Gulliver is the best *trial*: it shows the feel of nearly everything before we write a line. As a lasting part it brings rules we may not want (monsters that eat you, dyes that resize you), and code we may read but not change.

## Blocks

| Mod | NeoForge 1.21.1 | Licence | How | Known trouble |
|---|---|---|---|---|
| **Lilliput Unbound** (Thiov) | 1.0.0, 2026-12-13 | All rights reserved | Way B: a hidden level per scale, real blocks in it, bodies moved in its units, creatures that find their way in it, tiny furnaces, crops, water | 1/8 the smallest by default; at 1/16 "no working client yet" (D188). "Iris and shader packs are not tested yet." Scaled water a shade off with Sodium. Two weeks old. The tests are its author's own [P] |
| **TinyBlocks** (therappha) | 0.6.0 alpha, 2026-11-01 | CC BY-NC-SA 4.0 | Way C: 16 x 16 x 16 real blocks in one block entity, 1/2 to 1/16; Create machines too; shrinks you | **Needs Sable**, a physics library not in the pack. Hoppers and plates don't see things (109), faked places make the real world generate chunks (116), fluids odd (127, 128) |
| **LittleTiles** (CreativeMD) | 1.6.0-pre247 beta, 2026-12 | LGPL-3.0 | Way A for shapes: boxes on a grid of 16 or finer in one block entity, own drawing threads with Sodium and Iris code, doors and moving parts | Switches off two Lithium patches. A crash while building chunks opened the day of this research (1430) |
| **Chisels & Bits** | 21.1.43, 2026-12-16 | MIT | Way A for shapes: palette plus bits, merged faces, cached models and shapes | Crash with Iris shaders and Sodium still open; its keeper: "not fixable against modern sodium versions" for now (1385) |
| **Tiny Redstone** | 6.1.6, 2026-08 | GPL-3.0 | 8 x 8 panels of hand-written parts | Drawn each frame; loops capped by hand |
| **FramedBlocks**, **Copycats+** (in the pack) | yes | LGPL-3.0; Copycats+ all rights reserved | Real shapes wearing another block's picture, as model data | No cells. Good proof that model data works with Sodium |
| **Create Bits 'n' Bobs** (in the pack) | 2.3.5 | MIT | - | Despite the name, nothing of the kind |
| **Sable** | 2.x | PolyForm Shield | Moving pieces of world. Its positions have a size field, but its body collision never uses one [C] | Not a way to tiny blocks as it is |

**What they gave up:** Chisels & Bits and LittleTiles gave up *function* and are the ones that lasted. TinyBlocks and Lilliput run *everything*, and most of their work and bugs lie there. That supports the author's limit.

**What they measured:** only TinyBlocks publishes figures [P `docs/performance.md`]: the chunk mesh is worth 40 to 60% more frames; merging fine outlines costs 167 ms; rebuilding a faked world per piece cost 22.6 ms a tick before it was mended, 0.03 after.

**Verdict: build way A, small.** None fits as it stands: LittleTiles and Chisels & Bits are shapes with their own renderer trouble beside our Sodium, Iris and Lithium; TinyBlocks needs Sable and may not be used commercially or mixed into MIT code; Lilliput is the only one with tiny creatures and water, but is two weeks old, untested with shaders and closed to changes.

**When to think again:** if the author wants working tiny furnaces, crops and water, taking Lilliput in beats building B ourselves. It deserves a second look in about three months: Iris support, 1/16, and whether its author keeps at it.

## What Games Teach About the Feel

1. **Fast and heavy beats correct.** Grounded doubled gravity; in a VR study of 44 people shrunk tenfold, most called normal-scale physics the more real [P inverse.com; arxiv.org/abs/1912.01947].
2. **True proportions "don't feel right".** Grounded's cans are larger than life beside its ants [P gamesradar.com]. Props may cheat.
3. **Everyday things give the scale:** a coin, a teacup, a boot. Pikmin leaves the exact size vague on purpose [P nintendo.com].
4. **Look up.** A low camera, tall things, light through leaves.
5. **The same place at two sizes** is the joy of The Minish Cap: a puddle becomes a lake [P Wikipedia]. That is the strongest argument for *true* shrinking over a separate dimension.
