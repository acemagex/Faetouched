# The Leshy's states (B-224, for B-225)

Every state it can be in, what follows from each, and every way from one to another. One path is active at a time, such as `hunting > travel > sprint`. The tree that runs this is B-225's to design; this page says what it must be able to say. All numbers are placeholders but the clips' ticks, which are measured, and the author's three distances. A tick is a twentieth of a second.

The author's words are in `knowledge/systems/leshy.md`; the plan and the reasons in [README.md](README.md).

## 1. What each state decides

`Box` is width x height in blocks. `Tendon` is the mod that bends its limbs to the ground. `Hits` is what the state may hurt.

| State | Clip | Speed, blocks a tick | Box | Tendon | Hits | Longest |
|---|---|---|---|---|---|---|
| **calm** | | | | | nothing | none |
| calm > stand | idle | 0 | 1.9 x 4.95 | on | | 200, then stroll |
| calm > stroll | walk | 0.0453 | 1.9 x 4.95 | on | | 600, then stand |
| calm > called (by command) | as travel | as travel | as travel | on | | none |
| **hunting** | | | | | nothing | none |
| hunting > notice | idle, turning to the player at 4 degrees a tick (walk's steps) | 0 | 1.9 x 4.95 | on | | 40 |
| hunting > travel > walk | walk | 0.0453 | 1.9 x 4.95 | on | | none |
| hunting > travel > jog | jog | 0.1576 | 1.9 x 4.5 | on | | none |
| hunting > travel > sprint | sprint | 0.3502 | 1.9 x 3.4 | on | | none |
| hunting > travel > cross > leap > lead | sprint, brought round to the wind-up; from standing, its pose blending into it | 0.3502; 0 from standing | 1.9 x 3.4; 4.95 from standing | on | | 10; 4 from standing |
| ... > leap > wind-up | `jump` (18) or `jump_stand` (22) | the clip's own way | 1.9 x 4.95 | on | | the clip's |
| ... > leap > air | the same clip, held at its end; from 9.7 ticks before the ground the landing's clip, reaching for it | the arc's | 1.9 x 3.4 | fades by itself | | the arc's, 12 to 34 |
| ... > leap > land on hands | `land`, its 10 ticks from the ground on | the clip's own way | 1.9 x 3.4 | on | | 10 |
| ... > leap > land on feet | `land_feet`, its 25 ticks from the ground on | the clip's own way: 0.40 blocks, nearly all of it in the first 6 ticks | 1.9 x 3.4, then 4.95 from the 15th tick | on | | 25 |
| hunting > travel > cross > climb (clips made; nothing moves it up yet) | `climb_2` (40.7 ticks) or `climb_3` (54.7): hands on at 7 or 9, off the ground at 13 or 15, both feet up at 35 or 49 | the clip's own way: up first, then 2.2 ahead | 1.9 x 4.95 | hands held to the ledge | | the clip's |
| hunting > search | walk | 0.0453 | 1.9 x 4.95 | on | | 100 |
| **attacking** | | | | | | |
| attacking > gore > drop | `gore`, the copy in step with the stride, begun after a 2-tick blend: ticks 0 to 18 of the move, 0 to 16 of the clip, its head down for all but the first few | 0.3502 | 1.9 x 3.4 | on | nothing yet | 18 |
| attacking > gore > hook | `gore`, 18 to 22 | 0.3502 | 1.9 x 3.4 | on | once: damage, push, stun | 4 |
| attacking > gore > follow through | `gore`, 22 to 36 | 0.3502 | 1.9 x 3.4 | on | nothing | 14 |
| attacking > grab > reach | `grab`, 0 to 10.7 (the hand shuts at 10.7) | 0 | 1.9 x 4.95 | legs on, that arm off | takes hold, at 9 to 11 | 11 |
| attacking > grab > lift | `grab`, 10.7 to 26 (up at 22) | 0 | 1.9 x 4.95 | the same | | 15 |
| attacking > grab > miss | `grab_miss`, 16.7 ticks, begun where the hand would shut | 0 | 1.9 x 4.95 | on | | 17 |
| attacking > carry | `carry`, copy for copy the walk with that hand held up; standing, the end of `grab` held | 0.0453 | 1.9 x 4.95 | the same | | 160 |
| attacking > throw > wind-up | `throw`, 0 to 16 (lets go at 16); the right foot steps back and comes home | 0 | 1.9 x 4.95 | the same | | 16 |
| attacking > throw > follow through | `throw`, 16 to 38.7 | 0 | 1.9 x 4.95 | on | the thrown player, by the wall | 23 |
| **recovering** | | | | | | |
| recovering > turn | walk, turning | 0 | 1.9 x 4.95 | on | | 45 |
| recovering > breathe | idle | 0 | 1.9 x 4.95 | on | | 20 |
| recovering > falling | the pose it had, or the hang of `jump` | gravity's | 1.9 x 3.4 | fades by itself | | until it stands |
| **dead** | idle held (no clip yet) | 0 | as it was | off | | vanilla's 20 |

Every clip named here is made. `/leshy gore`, `grab` and `miss` show them; nothing else plays them, and the climbs are shown by nothing yet.

**The box never grows into a block, and no state waits for it.** The state changes when its line says so; the box keeps its old height until the higher one is free (`leshyBox`, built). So nothing is held for ever under a low roof: the creature walks on with a low box until it is out.

## 2. What the conditions read

Named facts, worked out once a tick or less. A tree that reads only these runs without a world.

| Fact | Meaning | Worked out |
|---|---|---|
| `calmed` | a command said calm (`/leshy calm`); kept with the creature | on change |
| `senses(player)` | survival or adventure, alive, same world, and within 30 blocks; crouching, within 10; crouching and behind it, within 5. Behind: the half circle at the back of its body | every 10 ticks |
| `prey` | the player it is after: the nearest it senses with a way to them | in calm, every 10 ticks; hunting, kept |
| `gap` | blocks from its middle to the prey's, level; `rise`, how much higher they stand | every tick |
| `off` | degrees between its heading and its way | every tick |
| `pace`, `standing_on` | the pace it goes at; whether it stands on ground | every tick |
| `way` | `straight` (clear line), `round` (the path finder's), `none`; and whether what is ahead is `steep` | every 10 ticks |
| `crossing` | the best way over what cuts its line, or null and why not: `{ kind, from, to, ticks, plan }`. Today the one kind is `leap` | when `way` is not straight, every 10 ticks |
| `t` | ticks in this state | every tick |
| `since(x)` | ticks since it last left state x | every tick |
| `held` | the player in its hand | on change |
| `hurt` | damage taken since the state began, and from whom | on change |
| `wall` | the nearest wall 3 or more high it can throw at, with where to stand; null if none | on entering carry, then every 20 ticks |

## 3. Every transition

First true wins, from the top. A state marked **committed** is left only by the lines that name it.

### From anywhere, committed or not

| When | To | Also |
|---|---|---|
| it dies | dead | let go of `held`; gravity back on |
| it is unloaded or removed | (gone) | the same, before it is saved. Loaded again, it starts in calm, or in falling if it is in the air |
| it is carried off its plan by more than 0.3 blocks | recovering > falling | the plan is cancelled on the client |
| in water or lava deeper than a block, not in a leap | calm > stroll to the nearest dry ground | nothing made for swimming |

### From any state that is not committed

| When | To |
|---|---|
| `calmed` | calm |
| not standing on ground for 8 ticks | recovering > falling |

### Calm

| From | When | To |
|---|---|---|
| stand, stroll, called | not `calmed`, and `prey` | hunting > notice |
| any of it | `/leshy come` | called |
| called | within 4 blocks, or `/leshy stay` | stand |
| stand | `t` > 60 to 200, by chance | stroll |
| stroll | arrived, or too long | stand |

### Hunting

| From | When | To |
|---|---|---|
| any but a leap | prey dead, gone, in another world, creative or spectator | calm > stand |
| any but a leap | `gap` > 45 | calm > stand |
| any but a leap | `way` none and no `crossing` for 100 ticks | search; a second time, calm > stand |
| notice | `off` < 45, or too long | travel > walk |
| travel > any but cross | `gap` <= 3.5, `rise` within 2, `off` < 30, pace not sprint, `since(grab)` > 60 | attacking > grab |
| travel > sprint | `gap` will be 3.5 to 5 in 12 ticks, as fast as it closes now, `rise` within 1.5, `off` < 10, `way` straight, `since(gore)` > 60 | attacking > gore |
| travel > sprint | `crossing` is there, and its start is where it is or ahead | cross > leap > lead |
| travel > walk, jog | `crossing` is there and from standing, only in the 40 ticks after land on feet | cross > leap > lead, standing |
| travel > walk | `off` < 3, and `t` > 8 | jog |
| travel > jog | `off` < 3, `way` straight and not steep, `gap` > 8, `t` > 8 | sprint |
| travel > jog, sprint | `off` > 45 | walk |
| travel > sprint | `way` not straight, or steep | jog |
| search | `senses(prey)` with a way | travel > walk |
| search | too long | calm > stand |

**The hunt's own pace rule:** it does not slow as it comes near. Called by a command it still jogs from 16 blocks and walks from 8, so `/leshy come` ends softly; hunting, it keeps its sprint down to the gore. If it comes within 8 blocks at a jog it stays at a jog, and the grab is what follows.

### The leap: committed from the wind-up to the end of the landing

| From | When | To |
|---|---|---|
| lead, out of the sprint | `crossing` no longer holds (looked at again at tick 4) | travel > sprint |
| lead | 10 ticks, or 4 from standing | wind-up |
| wind-up | its landing is no longer free (looked at at its 10th tick, the top of the rear) | recovering > breathe |
| wind-up | 18 or 22 ticks | air |
| air | the arc ends, landing higher by 1.5 or more | land on feet |
| air | the arc ends, level or lower | land on hands |
| land on hands | 10 ticks | travel > sprint |
| land on feet | 25 ticks | travel > walk: it judges again |

Prey lost in the air changes nothing until it has landed.

### Attacking

| From | When | To |
|---|---|---|
| gore > drop | 18 ticks | hook |
| gore > drop | the way ahead closes within 2 blocks | recovering > turn |
| gore > hook | 4 ticks, hit or not | follow through |
| gore > follow through | 14 ticks, and `gap` < 12, hit or missed | recovering > turn, which leads to the grab |
| gore > follow through | 14 ticks, and farther | travel > sprint |
| grab > reach | 11 ticks; prey in the hand's reach and nothing between | lift |
| grab > reach | 11 ticks; not | miss |
| grab > miss | its end | recovering > breathe |
| grab > lift | 15 ticks | carry, or throw > wind-up if it already stands right for its `wall` |
| carry | it stands right for its `wall` | throw > wind-up |
| carry | no `wall`, or 160 ticks | throw > wind-up, over open ground the way it faces |
| lift, carry, wind-up | `hurt` by the held player reaches 15; the held player dies, logs out, changes world, turns creative; the hand and the seat come 3 blocks apart | recovering > breathe, with the player let go |
| throw > wind-up | 16 ticks | follow through, the player let go with the throw's speed |
| throw > follow through | 23 ticks | recovering > breathe |

Gore is committed from the hook; grab from the reach; throw all through. Carry is not: `calmed` puts the player down.

### Recovering

| From | When | To |
|---|---|---|
| turn | `off` < 30, `gap` <= 4, not sprinting | attacking > grab |
| turn | `off` < 30, or too long | hunting > travel > walk |
| breathe | 20 ticks; prey still there | hunting > travel > walk |
| breathe | 20 ticks; no prey | calm > stand |
| falling | stands again, and fell 1.5 blocks or more | `land_feet` from its landing on, then breathe |
| falling | stands again | breathe |
| falling | 200 ticks | breathe |

## 4. The body

In blocks; a tick is a twentieth of a second. **Box** is what is hit and what collides. **Room** is what the model really fills about the creature's middle, antlers apart: where it is more than the box, the body goes into walls.

| Pose | Box, wide x high | Room ahead | behind | to each side | up | Antlers up to | Speed, a tick | Tightest circle, radius |
|---|---|---|---|---|---|---|---|---|
| Standing | 1.9 x 4.95 | 1.4 | 0.5 | 1.5 | 5.0 | 7.2 | 0 | turns on the spot |
| Walk | 1.9 x 4.95 | 1.6 | 1.0 | 1.8 | 4.8 | 7.0 | 0.045 | 0.6 |
| Jog | 1.9 x 4.5 | 2.3 | 1.3 | 1.7 | 4.4 | 6.7 | 0.158 | 2.3 |
| Sprint | 1.9 x 3.4 | 3.3 | 1.6 | 1.9 | 3.4 | 5.6 | 0.350 | 5.0 |
| Gore, in the sprint | 1.9 x 3.4 | 3.3; the antlers 4.5 to 4.8, 1.1 to 2.8 up and 2.8 to each side, at ticks 4 to 6 of the move (2 to 4 of the clip) | 1.6 | 1.9 | 3.4 | 5.6 | 0.350 | none: a straight line |
| Grab, hold and throw | 1.9 x 4.95 | the hand shuts on a body 1.7 ahead of its middle, 0.2 to its right, 1.7 up; holds it 1.2 ahead, 1.0 to the right, 4.9 up; carries it 2.2 ahead, 0.6 to 0.9 right, 4.7 up; lets go 1.5 ahead, 0.8 right, 3.9 up | 0.6 in the wind-up, where the hand is 2.0 to its right | 2.4 | 5.0 | 7.2 | 0; 0.045 carrying | turns on the spot |
| Climb, 2 or 3 blocks | 1.9 x 4.95 | its middle 1.1 before the face at the start, 1.1 beyond the edge at the end; the hands lie 0.24 beyond the edge | 0.5 | 1.5 | 5.0 over where it stands | 7.2 | the clip's | none |
| Leap: wind-up to flight | 4.95 rearing, 3.4 in the air | 3.8 | 1.6 (2.0 from standing) | 2.3 | 4.9 | 7.1 | up to 0.62 | none: a straight line |
| Landing on hands | 1.9 x 3.4 | 3.7 | 1.4 | 2.2 | 3.4 | 5.5 | 0.35 to 0.2 and back | none |
| Landing on feet | 3.4, then 4.95 | 2.1 | 1.1 | 2.2 | 5.0 | 7.1 | 0 after 0.4 blocks | none |

| Other facts | | From |
|---|---|---|
| Turning | at most 4 degrees a tick at any pace; slower while it turns; it stands while its way is more than 60 degrees off, and drops to a walk past 45 | `LESHY_TURN`, vanilla's move control, the scripts; measured 4.0 at a walk (`M1`). The circles for jog and sprint are worked out from that, not measured |
| Highest step | 1 block, in its stride | `step_height`; `M1` |
| Long stairs | no sprint where it rises or falls 6 blocks within 8 | `LESHY_STEEP`; `M1` |
| Reach by hand | shoulder 3.9 up, arm 2.3 to the wrist and 3.3 to the claw tips. Standing upright a straight arm would get the claws to 7.2 up; the highest any clip takes them is 4.9 | the model; the clips |
| Claws at their lowest | 0.6 over the ground standing and walking, 0.8 at a jog | the clips |
| Leg, hip to sole | 2.4; Tendon lowers the body by up to 1.25 to reach a lower foot | the model; `tendon/leshy.json` |
| Level ground a leap needs before it leaves | 5.3 out of the sprint (3.5 of lead, 1.8 of wind-up), 1.2 from standing | `gait/leshy.json`, `moves` and `joins` |
| Level ground it needs where it lands | 2.8 on its hands and 5 more to run on; 0.4 on its feet and 2 more | the same; `LESHY_LEAP` |
| A leap's reach | 4 to 14 ahead, 6 up, 12 down; 12 to 34 ticks in the air | `LESHY_LEAP`, placeholders |
| Clear air a leap is checked for | 2.1 wide and 4.3 high along the whole arc, more than its box: its eyes must not pass through a block | `LESHY_LEAP` |
| What the path finder takes it for | 2 wide and 5 high at every pace | its registered size |

**What to make of it:** a way two blocks wide holds its box and not its arms, at any pace. To go without reaching into walls it wants four across, and in the sprint three and a half clear ahead of its middle when it stops or turns.

The rooms, the circles and the ground a leap needs: `node prototypes/leshy-moves/body.js`, from the model, the clips and the scripts the game loads; run it again after a change to any of them. The gore's antlers: `node prototypes/leshy-moves/gore-gate.js`. The climbs: `node prototypes/leshy-moves/climb-gate.js`. Where the hand has whoever it holds, tick by tick: `moves.grab.hold`, `moves.carry.hold` and `moves.throw.hold` in the gait file (`tools/mob-export.js`).

## 5. Where a tree is strained

1. **Two clocks.** The server decides; the client shows it one to three ticks later and must not decide again. So the client is told `state, when it began, the plan`, never asked.
2. **Clips that blend.** A change out of the sprint or the walk may have to wait up to 6 ticks for the right moment of the stride. That belongs to the drawing, not to the tree, but for the lead, whose 10 ticks exist for it.
3. **Who falls.** `falling` has no move of its own; any state can drop into it, and it must come out where the fall began being wrong, not where it left.
4. **The held player** is state outside the tree (a seat, a rider). Every exit from lift, carry and wind-up must let go: one leaving action on their common parent, not six copies.
5. **The climb** will sit beside the leap under `cross`, with the same shape: a start, an end, a cost, a plan, committed until it stands.
