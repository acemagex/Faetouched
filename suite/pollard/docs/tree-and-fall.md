---
title: "Pollard: The Tree and Its Fall"
summary: "How Pollard finds a Dynamic Trees tree, works out its lean, fells it one of four ways, breaks its branches and counts the wood; commands and tests."
kind: spec
status: active
updated: 2026-12-25
covers:
  - suite/pollard/src/main/java/dev/acemagex/pollard/rules/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/tree/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/command/**
  - suite/pollard/src/main/java/dev/acemagex/pollard/test/**
  - suite/pollard/src/test/java/dev/acemagex/pollard/**
  - suite/pollard/testing/**
depends_on:
  - suite/heddle/docs/architecture.md
relates_to:
  - knowledge/gameplay/professions/felling-by-the-lean.md
---

# The Tree and Its Fall

## Packages

| Package | Holds |
|---|---|
| `rules` | Plain rules, no Dynamic Trees class: the lean, the notch's hold, the saw, the limbs, the wood's share, what a data file may say |
| `tree` | All that names Dynamic Trees: a standing trunk, the target kind, the felling, the outcome |
| `fell`, `item` | [Felling by hand](by-hand.md): its steps and its items |
| `log` | [The felled log](felled-log.md): the entity, its landing, the work on it |
| `client` | What a client draws of both, and [the leaning trees](leaning.md) |
| `command` | `/pollard` |
| `test` | The server rows, behind Heddle's test switch |

On the server Pollard listens to no tick. Stint keeps the work on a tree; all Pollard saves is the logs that lie about. While nobody fells a tree it costs nothing.

## The Lean

`Lean.at(base)` works a tree's lean out from the position of its lowest trunk block: two draws of SplitMix64, seeded by the position. The first draw `u` gives `7 * u²` degrees, the second the direction, at any angle. It is the same on client and server and in every world. A client [draws the tree so](leaning.md).

**Changing it changes every tree in every world.** `LeanTest` holds the figures.

## The Target Kind: `pollard:tree`

A touch on a trunk, at most 4 blocks above its foot, finds the tree. A touch on a thick trunk's bark counts as its middle. The tree is known by its lowest trunk block, which is its one member.

| Setting | Default | Meaning |
|---|---|---|
| `min_radius` | 5 | Radius of the lowest trunk block in pixels, 1 to 24 |
| `min_height` | 3 | Blocks of straight trunk, 1 to 64 |
| `species` | any | List of Dynamic Trees species IDs |
| `with` | any | What a player's main hand must hold: an item, or a tag with `#` |
| `sneaking` | `false` | Whether a player must sneak |

- **Too thin or too short:** refused, with a word to the player.
- **A tree the player may not take down** (Heddle's touch guards for breaking it): refused, with the guard's reason. Work that has begun asks again [where its steps do](by-hand.md), and at the fall.
- **Another species, a limb, roots, a touch too high, the wrong hand or no sneaking:** not this kind. Nor is a plant whose log is not in `#minecraft:logs`, such as the cactus and the giant mushrooms of Dynamic Trees Plus.
- **Numbers:** `radius`, `height`, `lean` (degrees).
- **Gone** once the trunk is gone, is of another family, is lower than when it was found, or is more than a pixel thinner (losing its bark takes one). **Unknown** while its chunk is not loaded; the kind never loads one.
- **Claims** every Dynamic Trees branch and trunk bark, but no roots.

## The Outcome: `pollard:fell`

<!-- schema: rule#/$defs/outcome -->
```json
{ "type": "pollard:fell", "toward": "lean", "log": false }
```

It fells the target's tree, or the one at the question's position when there is no target. `toward` is `north`, `east`, `south`, `west`, `lean` (the default: the nearest of the four to its lean), `away` (the way the player faces; without a player, its lean) or `aimed` (what the notch and the hinge of the tree's Stint record make of its lean; without a record, its lean). With `log` the tree leaves [a log](felled-log.md) in place of its kept wood; without it, the default, all its wood drops.

**Asked first,** in this order: Heddle's touch guards, then for a player the game's break event, which claims listen to. If either says no, the tree stands and the player is told why. Heddle asks its guards once more from that event, as for any break, so a guard that refuses a player's breaking refuses their felling too.

**The fall is Dynamic Trees' own:** its cut, its falling tree, its sounds, the hurt it does, and the wood at the foot when it is down. Pollard gives the direction and the wood. The outcome does not wear the axe, as chopping does: the back cut has done that.

## Which Branches Break

`Limbs` takes the cut tree apart. The **stem** goes from the foot straight up. It goes on sideways only where the trunk itself bends: into wood as thick as the trunk (a pixel less at most) and thicker than all else there together. It ends where the trunk forks, and what only sticks out from its top is not part of it. Everything that grows off the stem in one piece is a **limb**. It hangs to the side where most of its wood is.

| Where the limb hangs | What happens |
|---|---|
| Within 45 degrees of the fall | Breaks |
| Within 45 degrees of the side away from it | Stays |
| Between those | Breaks if a tip of it comes to lie in a solid block. Leaves are not solid |

## The Wood

A falling tree gives what chopping it gives, with the same tool. Dynamic Trees counts a log for every 4,096 voxels and a stick for every eighth of one left over. The kept wood is counted that way; the broken wood gives the sticks still missing from the whole tree's count. So no wood is won or lost, whichever way it falls. A log that is left holds the kept wood, and gives it as it is cut up. How the tree was felled decides [how good the wood is](felled-log.md#how-good-the-wood-is), never how much there is.

A family that has no stick, as a nether fungus may, gives its whole wood as logs. The leaves' drops are Dynamic Trees' own.

## Commands

Operators only. Each takes the tree looked at, or one at a position, touched anywhere.

| Command | Does |
|---|---|
| `/pollard tree [position]` | Reads a tree: species, foot, thickness, height, lean |
| `/pollard fell <toward> [position]` | Fells it, asking the same guards |
| `/pollard test row <name>` | Runs a server row; only with `-Dheddle.test=true` |

## Tests

- **JUnit** (`node tools/suite.js gradle :pollard:test`): the rules, the settings and the language file. No test loads a Dynamic Trees class.
- **Server rows** (`testing/world.json`), on a bare server with Dynamic Trees: `node tools/headless-test.js run --bare --jvm-prop heddle.test=true --commands suite/pollard/testing/world.json --wait 60`, with the Dynamic Trees, Heddle, Stint and Pollard jars as `--extra-mod` each. (`tools/suite.js server --bare` only shows that the mods load.) They plant trees block by block, so each count of logs and sticks can be worked out on paper. The rows of felling by hand look for a spot near by whose tree leans as they need, and two stand-ins do each act through Stint's interface. The rows of the log fell a whole oak to the north and work on what it leaves; those of moving one lay a bare stem and let a stand-in walk off with it. No server row holds a mouse button: the picks and all that is drawn need a client.
- **Planted faults** (`testing/world-faults.json`): `node tools/suite.js world-faults --mod pollard`. Each must stop at its own row.
