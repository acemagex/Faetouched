---
title: "Truly tiny 5: the rest of the pack"
summary: Create, GeckoLib, sound, the map, the HUD and the pack's other movement mods for a player at 1/16, read in their code.
kind: reference
status: active
updated: 2026-12-27
---

# Truly Tiny 5: The Rest of the Pack

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G]. Paths are in the clones under `reference/source/<mod>`, matching the versions in [modlist.csv](../../modlist.csv). A reader went through them; the lines on Create, Steppy, GeckoLib, Better Combat and Sound Physics were opened twice. Nothing was run.

## Create 6.0.10

- **Contraptions, trains, lifts:** collide with a body of any size and carry it. They lift it onto any side up to its step height [C `ContraptionCollider.java:166`], so an unmended 0.6 puts a tiny player on top of everything. Scaling step height mends it. No work of its own.
- **Belts, fans, wheels:** speeds are fixed, so a slow belt is a race track, 16 times as fast in body lengths. Crushing wheels take anyone. Saws and drills spare the outer 0.1 of their block [C `SawBlock.java:156`], where a tiny player can stand and watch the blade: good theatre.
- **Wrench, value boxes, goggles:** go by the point you look at, so they work.
- **Funnels, deployers, presses:** move items and don't care.
- **As a place:** a factory at 1/16 is the strongest scenery the pack has, and it is already there.
- **Change:** none beyond step height; seats need a look (posture not checked). None to small. **First version:** on. Tiny blocks *on* a contraption: refuse at first.

## GeckoLib 4.9.6

Models and armour follow the size attribute [C `GeoEntityRenderer.java:244`]; boxes follow the creature. **Shadows don't:** the renderer never overrides the shadow's radius, so a tiny Leshy would cast its full 1.3 block disc. **Change:** set the radius times size, one patch or one line per creature. Small. Any existing creature can then be a tiny one, with a new skin. **First version:** on.

## Sound

- **Now:** pitch, loudness and distance ignore size [C `LivingEntity.java:2074`]. A step sounds every 1.7 blocks, that is every 27 tiny blocks: you seem to glide.
- **Sound Physics** bends both ends of a sound's path by about 0.35 to 0.5 block and takes the clearest [C `SoundPhysics.java:537-560`]: a tiny room or wall muffles nothing.
- **Change:** steps by body lengths, tiny voices higher and quieter; for a tiny listener the big world lower and nearer (the thump of a cow's foot). Gulliver does both and offers a slider [P its README]. Small, client only. Sound Physics: one patch, later.
- **First version:** worth doing early. In Pikmin 4 the makers got scale from footsteps and loud, low voices as much as from the camera [P nintendo.com, Ask the Developer 10].

## The Map and the HUD

- **JourneyMap, Surveyor:** draw position only. Nothing to do. JourneyMap's jar was not read [G].
- **Jade:** uses your reach and grows boxes by 0.3 when picking, so tiny things are easy to read [C `overlay/RayTracing.java:80, 119`]. It would name the container block: a small plugin tells it which cell you look at.
- **AppleSkin, BetterF3, tooltips:** nothing to do.

## Movement and Body Mods, One by One

| Mod | For a tiny player | First version |
|---|---|---|
| Steppy | **Sets base step height to 1.25 on every move** [C `SteppyPlayerMixin`]. A modifier of ours that multiplies the total turns it into 0.078; one that sets or adds would lose | mended by our modifier |
| Better Combat | Multiplies the reach *attribute* by size [C `BetterCombatMod.java:45`]: 0.19 block for a sword today, and **0.06** once we set reach to 1 block, since it shrinks twice. Its setting `entity_scale_attack_range_influence` must then be 0 | on after that setting |
| Wall-Jump TXF | Fixed push of 0.45, rise 0.55: shoots you 12 body widths sideways each tick. Its double jump is on as well | both off |
| Aileron (better elytra flight) | Not read; belongs with the wings [G] | off |
| Streams Reflowing (rivers that flow) | Not read. Rivers push with the current, so expect to be swept off [G] | on, look once |
| Better Climbing | Fixed, faster ladders | off |
| Hang Glider | Drawn half a block too low | off; a leaf glider of our own later |
| Icarus, Icarus: Re-Winged | Fixed flight speed | off |
| Do a Barrel Roll, Rolling Down in the Deep | Turn the view by input | works |
| Watut (typing and idle signs) | Drawn 1.2 and 2.6 blocks above the feet | hide, or times size |
| Effortless Building | Works at full reach with full blocks | off |
| Entity Culling | Tests boxes against whole blocks; no lower limit. The container must not count as solid | works |
| Player Animator (poses) | Applied after the scale | works |
| Dynamic Trees 1.7.2 | Branches and roots collide as drawn; falling trees hurt any size | works |
| Comforts, Waystones, Gravestone, Zombie Awareness, In Control | Nothing about size found, apart from In Control's config, which was not read for it | works |

**Turning things off** needs one list, "not while tiny", read by the part that makes the player small: items by tag, keys by mod. Mods with no switch per player need a small patch each.

## Rules for the Pack's Own Scripts

- Where a script sets a creature's box itself, the box ignores the attribute (`faetouched_leshy.js:500`, 1.9 by 4.95) [C]; sizes given when the creature is registered do follow. Only matters if one is to exist in tiny.
- Effects and particles that scripts place at "y + 1" float far above a tiny target. Use the box's height.
