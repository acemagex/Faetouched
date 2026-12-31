---
title: "The Leshy: Design, Locomotion & Fight"
summary: Five-block forest guardian — export pipeline, stride-matched gaits, pace transitions, pose-adaptive hitbox, its own way-finding, leap plan and fight design.
kind: spec
status: active
updated: 2026-12-30
covers:
  - minecraft/kubejs/startup_scripts/faetouched_leshy.js
  - minecraft/kubejs/server_scripts/faetouched_leshy.js
  - minecraft/kubejs/data/faetouched/instinct/leshy.*.json
  - minecraft/kubejs/server_scripts/faetouched_leshy_leap.js
  - art/blockbench/mobs/leshy.mob.json
  - tools/mob-export.js
  - tools/mob-paces.js
depends_on:
  - knowledge/world/creatures/guardians.md
  - knowledge/world/creatures/leshy-rig-and-ik.md
  - suite/tendon/docs/index.md
  - suite/instinct/docs/index.md
relates_to:
  - knowledge/world/creatures/hunting-together.md
  - knowledge/guides/cascadeur/index.md
  - knowledge/guides/blockbench/index.md
---

# The Leshy: Design, Locomotion & Fight

`faetouched:leshy` is Faetouched's first custom creature — a five-block-tall forest lord (33 bones, 133 cubes; ~7 blocks to antler tips) built on EntityJS + GeckoLib + [Tendon](../../../suite/tendon/docs/index.md) IK. It is put down by command only (`/leshy spawn`, `come`, `stay`, `walk`, `jog`, `sprint`, `jump`, `course`, `auto`, `gore`, `grab`, `miss`, `alone`, `hounds`, `info`, `remove`; see `COMMANDS.md`). Textures and glowmasks are placeholders awaiting final author art.

## Invariants

- **Never hand-edit generated mob files:** Run `node tools/mob-export.js leshy` (~15 s) after changing `leshy_v2.bbmodel`, `leshy_v2_walk|jog|sprint.glb`, texture, or glowmask. Restart the game after clip edits; existing world entities cache walking speed, so respawn via `/leshy remove` + `/leshy spawn`.
- **Clips never rescale playback speed mid-stride:** GeckoLib multiplies total elapsed clip time by speed (jumping the pose). Movement speed matches each clip's measured stride instead.
- **Pose-adaptive hitbox (`1.9` wide):** Height adjusts every tick on both sides — `4.95` standing/walking/rearing, `4.5` jogging, `3.4` sprinting/leaping/landing — while registered bounding size stays `1.9 × 4.95` so vanilla pathfinding still requires 2×5 clearance. Never grows into a block; stays crouched under roofs without suffocating. (Do not hook NeoForge's global entity-size event from KubeJS — chunk-gen threads would deadlock on Rhino's script lock.)
- **Territorial sensing (author call, 2026-12-17):** Attacks any sensed player within **30 blocks** standing, **10 blocks** crouching, or **5 blocks** crouching behind it.
- **Stair speed cap:** Drops from sprint to jog 12 blocks before any 6+ block rise/fall within 8 blocks until < 2 blocks remain (prevents airborne outrunning at 7 blocks/s).

## Locomotion & Pace Transitions

| Pace | Stride | Speed (blocks/s) | Max Ground Slide (Clip) |
|---|---|---:|---|
| Walk | 2.17 blocks / 2.40 s | 0.91 | 0.22 px |
| Jog | 3.36 blocks / 1.07 s | 3.15 | 0.24 px |
| Sprint (all fours) | 5.60 blocks / 0.80 s | 7.00 | feet 0.44 px; R palm 0.88 px; L palm 2.76 px |

- **Speed & steering:** Server switches pace via transient `movement_speed` (never saved); client chooses clips from actual displacement. Turns at most 4° a tick and steps up a full block with no hopping. Wherever its tree sends it (after its prey, to its caller, home, to a wall with whom it holds) it goes by [a way of its own](#its-own-way-built); strolls and the paces shown by command go by the game's (`SmoothSwimmingMoveControl`, straight one-point paths on clear ground, vanilla pathfinding round obstacles).
- **8-phase clip copies:** Because GeckoLib blends to frame 0 of the next clip, `mob-export.js` writes 8 phase-shifted copies (the plain name, then `.1` to `.7`) per gait and `tools/mob-paces.js` precomputes optimal phase, delay (≤ 6 ticks), and blend (3–8 ticks) across 16 stride slices with joint-velocity limits. Worst-case transition slide drops from 1.56–4.20 blocks down to **0.32–0.78 blocks** between paces (with 60% hysteresis to stop flickering); a stop slides 0.85 from the walk and 1.0 to 1.1 from a jog or a sprint.
- **Placeholder recall distances (`/leshy come`):** Sprint > 24 blocks, jog > 12 blocks, walk final 8 blocks.
- **Its hounds** also come by `/leshy hounds [count]`; `stay`, `come`, `auto` and `remove` act on them too. `alone` keeps it from howling for them, until `auto`.

## The Hunt (Built — By Itself)

`data/faetouched/instinct/leshy.tree.json` says what it does and when, and holds every number; [Instinct](../../../suite/instinct/docs/index.md) plays it. `leshy.body.json` repeats the paces, boxes and clip lengths of the gait file (`tools/test-leshy-moves.js` compares them).

- **Hunts** whom it senses in its area, a sphere of 48 blocks round where it was put down, down to 15 below the surface, and [never leaves it, not even to pursue](guardians.md#invariants-author-calls-2026-12-17): turns to them, walks, jogs, goes on all fours beyond 8 blocks, and does not slow as it comes near. On stairs and round obstacles it jogs.
- **Howls for its hounds** as it begins a new hunt (author call, 2026-12-25), at most every half minute while its land stays loaded, and stands about two seconds for it, a second or two longer where nothing near hides them. They come near by unseen, else from farther off, else out of the ground (author call, 2026-12-25), and run off once the hunt is over: [how many come, when, and how they go](hunting-together.md#howl-and-answer).
- **Gores** out of its sprint: one blow as its antlers hook, at the sprint's pace. It **shows it 18 ticks, about 0.9 seconds, before it strikes** (author call, 2026-12-24): its head goes down and stays down while it charges straight on, so whoever gets 2.8 blocks to the side in time is spared: 13 of the 18 ticks at a walk, 10 at a sprint. The blow itself begins 5 blocks from them (the author's figure), so the head goes down about 9 blocks from one who stands, later for one who runs away. It throws them along its way, runs on past, stops before a wall or a drop, and turns back. Damage (8), reach (4.5, and 2.8 to a side) and push (1.1) are placeholders.
- **Stuns whom it gores** with the status `faetouched:gored`: they cannot walk, jump or cast for **1.5 seconds** (30 ticks; author call, 2026-12-23).
- **Broken** (its guard, by [Cantrip](../../../suite/cantrip/docs/index.md)) it staggers: it stands and does nothing until its guard is back, in the middle of a gore too, but never in the air. Without Cantrip 0.6.0 it gores with neither stun nor stagger.
- **Grabs** whom it has caught at less than a sprint, or finds within 4 blocks once it has turned back from a gore: it reaches out, and whoever is still within 4 blocks as its hand shuts, 11 ticks later, is lifted. It walks with them to the nearest wall or tree three blocks high within 13 blocks, as far as it gets in 160 ticks, and throws them straight at it from 6 blocks off; with none it throws them the way it faces. The wall does the harm (6, whatever armour they wear), its hand none.
- **Getting free:** whoever is in its hand can still strike it, wherever they look, and 15 half hearts from them make it let go; sneaking does nothing; it is also let go if it dies, staggers or is calmed. After a throw, a miss or a lost hold it stands and breathes for 20 ticks, and does not grab again for 60. All these numbers are placeholders.
- **Held on an unseen seat** (author call, 2026-12-25) that rides at the Leshy's hand: a player who rode the Leshy itself could be let steer it, by the game or another mod.
- **Your view is turned to its eyes** for as long as it holds you, always and with no setting (author call, 2026-12-17 and 2026-12-25), eased over a third of a second; then your own view comes back ([how](../../../suite/instinct/docs/in-the-game.md#holding-and-throwing)).
- **Leads its hounds** ([Hunting Together](hunting-together.md)): with a pack about it, it asks for the room to gore 15 ticks before its head goes down, they clear its way, and none bites meanwhile. Alone it gores as ever.
- **Out of reach** (author call, 176 A): it stares, looks for a way once, then leaves them be for 20 seconds, unless they hurt it or come near.
- **Led out of its area** (by `/leshy come`), it jogs home once it is calm. Led deep under its land, it strolls home.
- **Alone** for 5 seconds it heals, full in ten. Unloaded, it comes back fresh where it last stood well, or at home if that is blocked.
- **Moves shown by command** (`walk` to `miss`) stand before the hunt: the tree waits in its state `shown`, and the scripts' goals move it.
- **Leaps by itself** where its way leads over a leap, because walking is cut short or takes longer, hunting or called: out of its sprint with the edge in reach, else from standing. For 5 seconds it does not land where it last leapt from.
- **Climbs by itself** a ledge two or three blocks up, with its hands, where its way leads over it, hunting or called: it comes up to the ledge, turns square to it, and is up in two to three seconds. A ledge four or five blocks up it leaps, from two to five blocks before it, and one of two or three out of a full sprint too, which happens where it comes from far at a slant.
- **Deep water** it goes round, and out of water it is pushed into it comes on foot, by the nearest shore. Whoever is at the bottom of a deep pond it doesn't reach. It does not swim.

## Its Own Way (Built)

It finds its way by [Instinct's own way-finding](../../../suite/instinct/docs/way-finding-walk.md), not the game's. **The author's word, 2026-12-27:** "Yes, new rules", for this way-finding together with two changed rules. The hounds go [by it too](hunting-together.md#the-hound), by the author's word of 2026-12-28.

- **It jogs and sprints along a bend.** On a way of its own it faces along the way, not at whom it goes to. So it takes a faster pace while they are less than 90 degrees off, and falls back to a walk beyond 100. Straight at them within 3 degrees (called) or 15 (hunting) was the rule before, and kept it at a walk.
- **It steps down two blocks at the most.** From three it lands hard, in a clip of 32 ticks, and sets off anew.
- **Its leap and its climb** stand in `way` of its body file, with the numbers of what `faetouched_leshy_leap.js` offers. Change both together, or its way has leaps in it that nobody plays. Its `gravity` stands in the body file alone and can be turned in the game.

Measured on 2026-12-27 on the author's stored test land (`prototypes/way-finding/real-land`), the same trips each time, Instinct 0.26.0, one run each:

| | arrived | seconds, same trips | bumps | falls | ms a tick | dearest tick, ms |
|---|---|---|---|---|---|---|
| Called, the game's way | 17 of 19 | 222.4 | 4 | 3 | 0.441 | 43.5 |
| Called, its own, old rules | 18 of 19 | 222.5 | 1 | 5 | 0.280 | 10.0 |
| Called, its own, new rules | 18 of 19 | 161.8 | 1 | 1 | 0.268 | 5.9 |
| Hunting, the game's way | 11 of 13 | 67.4 | 3 | 2 | 0.321 | 12.6 |
| Hunting, its own, old rules | 12 of 13 | 59.8 | 0 | 3 | 0.208 | 3.9 |
| Hunting, its own, new rules | 12 of 13 | 46.9 | 0 | 0 | 0.216 | 4.1 |

The times a tick are rough: the same thing measured twice that day differed by 19 to 29 %. Those of its own way leave out the search for ways, which runs outside its own tick: 0.03 ms a tick more with the new rules, 1.6 at the dearest. The dearest tick of the called trips is firmer: with the game's way it fell on the same trip both times. No run reaches the goal at the bottom of a pond. For leaps up a ledge it needs Instinct 0.26.1, which finds the same ways on this land: none of the trips has such a ledge.

## Leap System (Built)

- **`leshyLeap` planner (`server_scripts/faetouched_leshy_leap.js`):** Evaluates range 4–14 blocks, height +6 up to -12 down, safe landing footprint (+0.5 block margin, non-burning, standing clearance, exit path), and run-up (5.3 blocks sprinting, 1.2 standing). Targets ≥ 1.5 blocks higher land **feet-first** (`land_feet` → standing recovery); even/lower targets land **hands-first** (`land` → sprint momentum).
- **Spread over ticks (`leshyAsk`):** Both planners, `leshyLeap` and `leshyClimb`, search step by step within the time Instinct gives all looks (5 ms a tick). From standing the Leshy waits for its answer; at a sprint it runs on, and the search is made for where it will be 4 to 20 ticks later (fewer near the edge), twice as many as the last leap took to find, by the step that Instinct gives (`ask.stepX()`, `ask.stepZ()`). It drops a leap it found too late, 0.3 blocks beside, or no longer toward its goal. One look is made as the server starts, because the first is the dearest.
- **Deterministic dual-side playback:** Server computes one arc plan and sends it once; server and client execute the same function (cutting brake skate from 0.4 → 0.05 blocks and landing hover from 7 → 2 ticks). Requires 20 ticks of steady sprint before a sprint-leap, routes through a sprint phase copy over 10 ticks to lift feet cleanly, and cancels into a fall if pushed > 0.3 blocks off-plan or reloaded mid-air.
- **Always rendered when loaded:** Bypasses frustum box culling because antlers, head, and arms extend up to 2.4 blocks past the crouched 1.9-wide box.

## Climb (Built)

- **`leshyClimb` planner (the leap's file):** the ledge is 2 or 3 blocks up (0.1 either way), within 7 blocks, whichever way it is turned, square to one of the four sides, and as wide and deep as its box, with ground under both hands. It steps up to a block aside for that. Overhead it wants its own height clear before the ledge and on it.
- **Played like the leap:** one plan, told once, followed on both sides: up to the foot at its walk, then the clip's own way. While its hands carry it its place is set, not pushed, since its body passes through the ledge's corner; a climb broken off there puts it back at the foot, where it may climb again at once, or up there once it is over the edge. [Tendon](../../../suite/tendon/docs/index.md) leaves its limbs alone meanwhile.

## Fight Moves & Upcoming Pathfinding (Designed)

`/leshy gore`, `grab` and `miss` show the clips alone (timings in `prototypes/leshy-moves/states.md`); the gore and the grab are built (The Hunt, above). Drops, sounds and hit parts of its own for head and shoulders are not. Where one may appear as a guardian is in `leshy.guardian.json`, [switched off](guardians.md).

- **Slopes (author call, 2026-12-17):** Future pathing should switch movement states by terrain: it climbs ledges with its hands (above), and is still to go up 1-block slopes straight via IK without block-by-block right-angle turns (acceptable CPU budget since players rarely meet more than one Leshy at once).
- **How its clips should feel (the author):** good weight, and a quick but noticeable wind-up before a jump. After landing it judges again whether to jump once more or run on. The clips are drafts that the author may redo.
- **Trees in its way:** at a sprint it is to break them down with its hands without slowing (the author, 2026-12-12), through [Dynamic Trees' own felling](../../technical/mods/worldgen/dynamictrees.md#felling). Not built.
- **A swarm of bats** it can summon, after the hounds (the author, 2026-12-17). Not built.
- **A head or a hand that follows a target of its own,** apart from the way the body goes (the author, 2026-12-12). Not built as a general ability; the hold's view and the hunt's looks are single cases.

## Open Questions

- Drops, sound design (author-owned), remaining fight moves, and in which biomes it lives (now `#minecraft:is_forest`, a placeholder).
- A ledge six blocks up: its leap script could play it (`up: 6`), but `way` in its body file says 5, as it was measured, so its way never leads up one.

## Sources

- Archived v1 snapshot: [leshy.md](../../archive/pilot-v1-world/leshy.md).
- How other games move creatures, warn, surround and cross water, with five proposed steps: [creature movement](../../../reference/research/2026-12-24-creature-movement.md) (research; decides nothing).
- Clip authoring & move states: `art/blockbench/mobs/leshy-v2-locomotion-report.md` (where its figures differ, this page's hold), `prototypes/leshy-moves/states.md`.
