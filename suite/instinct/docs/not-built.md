---
title: "Instinct: Decided and Not Built"
summary: "What the author and the design have decided for creatures that think and the code does not do yet, each with what happens until then."
kind: reference
status: active
updated: 2027-01-01
relates_to:
  - suite/instinct/docs/in-the-game.md
  - suite/instinct/docs/way-finding.md
  - knowledge/world/creatures/guardians.md
---

# Decided and Not Built

Checked against the code on 2026-12-26. Whoever builds one of these takes it off the list in the same pull request. Steps are those of [the design](../../../knowledge/archive/proposals/state-tree.md), notes those of [the author](../../../reference/research/2026-12-17-state-tree-survey/12-author-notes.md) on it. The author's later choices stand over both: the unseen seat, the gore's 18 ticks, the hounds' rules.

## Words the game refuses

The shelf has them, so `instinct.js check` takes them. A tree that uses one is refused as the game loads it.

| Word | For | Until then |
|---|---|---|
| aspect `pose` | a clip looped or held as long as a state lasts | `play` a clip that is long enough |
| task `shoot` | something sent flying at a mark of a clip | `throw`, for one it holds |
| task `give` | a Heddle outcome run once | the `then` of a `hit` |
| `wade` among the `ways` | going through shallow water | it goes round. One with a `way` in its body file wades as deep as that says |
| fact `dry_ground` | leaving deep water: the trial's Leshy has a state for it, `flounder` | it keeps out of water, and does not swim out of what it is pushed into |

## The body

- **Aims** (note 5, step 2): the head and each hand follow a target of their own, held in `while`. Today `face` turns the whole body, head and all.
- **The held player's body turned past upright** (note 6, step 4). Their look is turned; they sit upright.
- **Felling trees at a sprint** (note 10, step 4b), and going through leaves. Today it goes round both.
- **A leap by one line in the body file** (note 7), for ordinary creatures. Today a script has to register the type ([Crossings](in-the-game.md#crossings)).
- **Letting itself down a ledge** (step 7): the search knows it, and no creature plays it.
- **Hands held to the ledge by Tendon** in a climb (step 9). Today the clip is all there is.

## The way and the area

- **Wandering by its own way-finding:** `wander` and `stroll` go by the game's, but for one that flies. The search lacks [some things too](way-finding.md#not-built), and [swimming](way-finding-water.md#what-it-cannot-do-yet) others.
- **More of flying:** a creature flies, and [that page](way-finding-air.md#what-it-cannot-do-yet) says what it lacks: a height kept on the way, others in the air seen, the debug view.
- **A guardian that flies: do not make one that flies a guardian.** One that never touches the ground never counts as standing well (`Life.feel`, `Stands`, `Keeper`). It would come back at home on the ground, or over deep water be taken out of the world, and [its land opened](guardians.md#the-record).
- **Routes of the game's that keep to the area.** One that leads out [counts as none](area.md#who-and-what-is-outside), though a longer one inside may be there. Instinct's own way-finding [finds that one](way-finding-walk.md#how-it-is-moved), so a creature with an area is better off with a `way`.
- **A way home from where it last stood:** its floor, room and area are looked at, not whether a way leads home from there.
- **A map kept for an area** (note 1, step 8).
- **A place chosen beneath the surface,** for a guardian that lives there. [On the surface](places.md) it is.
- **Room to run, and a wall to throw at,** as something that a place must have.

## A creature that hunts in water

Nobody has decided that there is to be one. What is there: one that [swims](way-finding-water.md#swimming) goes after whoever it hunts, over the water and down to them, keeps its breath, and strikes whoever is beside it at its own height. What it lacks, in the order in which it would need it:

| | What | Until then | How much it is |
|---|---|---|---|
| 1 | Pictures of it swimming, and of its blows in the water | it plays those it has on land, upright | the author's art; the state plays them as it does any other |
| 2 | A blow up or down: a `hit` that reaches over and under it, a lunge that goes aslant, a body that leans where it goes | a `hit` takes whoever is at its height, a clip `carries` it level, and it turns only to the side | the largest piece |
| 3 | Keeping to the water, for one that is not to come out; and a pace in it above that on land | it comes out at any bank it can, and is as fast in water as on land at the most | small |
| 4 | Lurking and wandering under water | where no way has it go it floats at the surface, if it breathes air; `wander` goes by the game's, over the water | middling |
| 5 | Caves whose mouth lies deep | on its way to somebody beyond, it finds no opening more than three blocks under the surface; to somebody in the water itself it dives however deep they are | one number, but each place along a wall in deep water then costs more |
| 6 | A home under water, for a guardian | as for one that flies: afloat it never counts as standing well | middling, and only for a guardian |

It can wait with the rest: which way a current runs, lily pads, boats and shoals.

## Groups

- **A swarm of bats** for the Leshy (note 3, step 12), which needs flocking.
- **One map of arrows for a pack** (note 3). Today each finds its own way.
- **Whoever is called keeps to the caller's area** (note 3). Today they may come up or be put down outside it, and go in.

## For whoever writes a creature

- **Numbers turned while playing, and a fact set by command** (step 5). Today a number changes with `/reload`, and `/instinct tell` sets a `told` word and no other fact.

## Kinds of creatures

- **Walls and ceilings,** then **bodies in segments** (note 4, steps 13 and 14).
- **Searches on another thread, and a map kept for a dungeon** (notes 2 and 8, step 11), if measuring shows a need.
