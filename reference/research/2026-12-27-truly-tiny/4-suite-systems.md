---
title: "Truly tiny 4: the suite's systems"
summary: Each mod of the suite for a user at 1/16, read in its code, with what works, what breaks, what to change and the size of the work.
kind: reference
status: active
updated: 2026-12-27
---

# Truly Tiny 4: The Suite's Systems

Part of [Truly tiny](README.md), which explains the marks [C], [P], [W], [G]. Paths are below `suite/<mod>/src/main/java/dev/acemagex/<mod>/`. Three readers went through the code; the claims the design rests on were opened a second time. **Nothing was run in the game.**

**The pattern:** almost everything aims from the eyes with vanilla's reach, so it *works* at once. What breaks is always the same: an offset written for a 1.8 block body (a hand 0.3 below the eyes), which at 1/16 lies inside the floor. The mend is one helper in Heddle: "this offset, times the body's size".

## Heddle, the Shared Library

Works as it is. Outlines are drawn in pixels; props and scenes accept any size above 0 [C `api/PropPose.java`]; picking and claims use the two reach attributes [C `claim/InputClaimsImpl.java:174`, `client/Picker.java:216`]. **Change:** the size helper, and one place that says how a length, a speed and a push scale. Small. **It comes first**, since every row below uses it.

## Cantrip and Photon Effects

- **Now:** a full-power caster 11 cm high. Ranges, radii, speeds and pushes are full size: a burst of radius 3 reaches 27 body heights to each side. The hand is fixed at 0.25 below, 0.3 beside and 0.6 before the eyes [C `world/Shows.java:90`], so **the charge and the cast play inside the floor**; the bolt's start and the flash too [C `client/BoltRenderer.java:40`, `client/CastClient.java:267`]. A target counts 0.3 larger on each side, so tiny ones are easy to hit [C `world/Aim.java:30`]; a burst asks sight only to the body's middle, so a pebble shelters you.
- **Change, looks:** those four offsets times the size. Done in Cantrip 0.26.0.
- **Change, spells that shrink with the caster:** there is no single place. A factor goes in at 10 to 12: bolts, lines and bursts [C `engine/Battle.java:1980-1995`], areas (2024-2042), chain, blink, push (680), the client's prediction, the bolt's gravity, the summoning range. The engine is pure, so the size is handed in as a number, equal on both sides. Medium.
- **Photon effects, before any question of size:** by the code, none of them shows in today's pack, for anyone. Photon's effects are particles that name no world [C Photon `FXObject.java:155`], and Immersive Portals neither moves nor draws a particle whose world isn't the current one [C its `MixinParticleEngine`, `RenderStates.shouldRenderParticle`]. A player reports the same [P issue 75 of `iPortalTeam/ImmersivePortalsModForNeo`, open]. Found by the sister study; not looked at in the game. It needs a mend whether or not anyone is ever tiny, as a job of its own. No spell uses a Photon effect yet [P `knowledge/technical/photon-effects.md`], so it blocks nothing here.
- **Photon effects at 1/16:** Heddle plays them from 0.05 to 16 times size, so 1/16 is allowed [C Heddle `api/EffectCall.java:24`], but Cantrip mostly asks for size 1. The shipped effects are the game's own particles, of which only spread and dust shrink. In Photon's files, the widths of beams and of trails that stand alone, gravity and two of the three size modes ignore size [C Photon `TrailParticle`, `BeamParticle`, `ParticleEmitter`]. A rule for whoever writes effects ("size mode Hierarchy, no trail width") plus passing the size: small. Remaking the particle effects as layered ones: medium.
- **First version:** on after the offset mend; summons off.

## Qualia

Works: looks follow the body's box. Three showcase quales set the same size attribute and would stack with tiny [C `effect/showcase_livestock.json` and two more]. **Change:** decide whether a scale quale may touch a tiny player. None to small.

## Effluvia

- **Now:** harm asks only whether the body touches the *block* that holds gas, not the layer [C `cloud/CloudBlock.java:113`]. One layer of heavy gas (1/8 block) covers you whole; a rising gas under the ceiling poisons you on the floor below it.
- **Change:** test the body against the layer's slab, in that one place. It mends a small wrong for full-size players too. Small.
- **First version:** on after it. A trace of heavy gas is deadly to the tiny: good danger, by design.

## Stint

Works: reach is vanilla's, sessions run by the distance from the feet [C `run/Sessions.java:51`]. The top of a full-size workpiece is out of sight from below. A vein's face and a sawn log are cliffs you climb about on while you work. Nothing to change. Carving *small* at 1/16 is another matter: cells of 1/256, no.

## Helve

Works: parts may be of any size, sockets and text at 1/16 included [C Heddle `api/PropPose.java:30`]. **This makes tiny chests and stations possible without new drawing code.** The fan opens at 1.5 blocks from the eyes, the same in the picture at any size [C `client/FanRing.java:10`], and nothing in the world covers it, a tiny wall included [P `suite/helve/docs/fans.md`]. Nothing to change. Limit: one surface of a kind per real block, 48 parts [C `api/Surfaces.java:16`].

## Hand and Hearth, Anneal

- **Hand and Hearth:** table tops can't be seen or reached from the floor; standing on the table you work among giant food. No change to use it. A tiny kitchen is its own station with the same rules core: large, later.
- **Anneal:** works in rules. The carried piece's sparks play at eyes + 0.8 ahead - 0.35, under the floor [C `client/AnnealClient.java:92`]: one offset. Small.
- **First version:** both as they are; an 11 cm smith at a full-size anvil may be refused as a matter of taste.

## Trellis

- **Now:** plants, grass and weeds have a wide outline without collision [C `core/world/TileBlocks.java:120-217`]. A tiny gardener stands *inside* it, and a ray that starts inside a shape hits it at once: **you can only touch the plant you stand in**. Meanwhile a bed is a forest, and pests are beasts 0.5 wide that don't attack.
- **Beginning a garden** is out of reach once a tiny hand reaches 1 block: the first sockets hang 2 blocks ahead and 2.1 up [C `wiring/SeedSockets.java:54, 81`], 2.8 from a tiny eye, and Helve accepts a press up to reach + 1 [C Helve `surface/PressGate.java:10`].
- **Change:** no outline for a body that stands in it, in 4 or 5 places, and the sockets' place times the size. Small.
- **First version:** on after it. The best place in the whole pack to be tiny.

## Pollard

Felling works at full reach; a falling tree hurts a tiny body like any other. A two-block log can be carried on an 11 cm shoulder. **Change:** refuse carrying and dragging while tiny [C `log/Carriers.java:106`]. Small. **First version:** carrying off.

## Lode, Knack, Gobo, Cotter, Snag

- **Lode:** rods count blocks and are drawn in hand. Works, nothing to do.
- **Knack:** only speeds up digging. Off, if tiny players don't break real blocks.
- **Gobo:** the spell editor, does nothing in play. **Cotter:** recipes and pipe ends. Nothing to do.
- **Snag:** records late pictures; size means nothing to it. It is the tool to measure the first tiny blocks with.

## Haft and Helm

Works; tools and armour shrink with the model. A broken-off part appears 0.2 below the eyes, inside the floor [C `wear/FlyingHead.java:58`]; a long handle adds a whole block of reach, to be scaled with the rest. Small.

## Nock

- **Now:** the arrow starts at the floor, at full size, speed and damage [C the game's `AbstractArrow.java:115`, `item/LongbowItem.java:119`].
- **Change:** start height, speed, damage and the drawn arrow by the shooter's size. Medium, since other bows need the same through an event.
- **First version:** bows off while tiny; making them works.

## Instinct

**Tiny creatures that find their way among tiny blocks.**

- **Now:** the map already keeps heights and footprints in 1/16 of a block [C `way/Floors.java:30-81`], but a creature may only stand in the *middle of a block column*, in 8 directions [C `way/Here.java:82, 106`]. Inside one block there is a single place, so no steering. Its follower is content within 0.2 to 0.25 block, five body widths. A step below 1/16 counts as none [C `world/Walks.java:318`]. Changes inside a block entity aren't noticed [C `world/Land.java:16`].
- **Change, the good way:** a second map in which **one tiny cell is one column**, fed to the same way-finding code, with every number times 16 on the way in and out. The body is then 0.6 by 1.8 again, and all rules and limits hold as designed. The way-finding part never reads the world itself, which is what makes this possible. A search covers 256 times the places per area, but the limit of 20,000 places holds the cost [P its page]; the reach is 32 real blocks a side. Medium to large.
- **The poor way:** a finer grid inside the way-finder: about 11 classes. The plain game's way-finding uses whole blocks and is useless here.
- **First version:** tiny people who stand, sit, turn and talk, or walk a drawn line. No steering until the second map exists.

**Big hunters after tiny prey:** the Leshy and hounds sense by distance alone, through walls, at 30 blocks [C `world/Senses.java:173-190`]; they miss prey more than 0.11 below their feet [C `world/Tasks.java:580-595`]; a throw of 1.8 is sixteen times the flight in body terms. **Change:** sense by size and sight, reach downward, scale the push. Small. **First version:** they ignore tiny players.

## Tendon

Feet and legs follow a creature's scale. A big foot finds the topmost surface of each block at its spot [C `client/LevelGround.java:66`], so it stands on tiny roofs, never in the street below one. **Change:** look through all boxes under the foot. Small. **First version:** works, looks a little off.
