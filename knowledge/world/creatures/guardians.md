---
title: Territorial Boss Guardians
summary: Author design spec (B-227) for boss and miniboss area guardians — spawn validation, 48-block block-edit lock, depth caps, persistence, and anti-cheese rules.
kind: spec
status: active
updated: 2026-12-30
relates_to:
  - suite/instinct/docs/guardians.md
  - suite/instinct/docs/places.md
  - knowledge/world/creatures/leshy-design.md
  - knowledge/world/creatures/index.md
---

# Territorial Boss Guardians

> **Status ([issue 44](https://github.com/acemagex/Faetouched/issues/44)):** the invariants are the author's calls, and so are the defaults below them (their yes of 2026-12-30). **Built, for a creature that a command makes a guardian: the lock, its messages, the particle field on the edge, coming back and healing** ([how it works](../../../suite/instinct/docs/guardians.md)). **Built, and on since 2027-01-01: choosing places,** with the Leshy as the first guardian ([how it works](../../../suite/instinct/docs/places.md)). Leshies appear by themselves in land that nobody has explored (the author, 2027-01-01: "Yes, now"); `appears` in `leshy.guardian.json` switches it. A next guardian waits for its own yes. Every boss and miniboss spec binds to this page. The lock needs Instinct 0.29.0, the field on the edge 0.30.0, coming back 0.31.0 and places 0.32.0: `reference/modlist.csv` says which version is installed.

## Invariants (Author Calls, 2026-12-17)

- **Validated placement, never random pack spawns:** Bosses and minibosses (such as [The Leshy](leshy-design.md)) first select a candidate location matching biome/world conditions, validate that the creature can actually navigate the local terrain, and only then spawn.
- **Spherical defended territory:** a sphere round the place where it spawned.
- **Anti-cheese block & machine lock:** While the guardian lives, **no player** may place blocks, break blocks, use buckets, trigger explosions, or operate machines inside the territory. Doors and chests remain usable.
- **Outside-the-ring immunity:** Attacks or projectiles hitting the guardian from *outside* its defended area deal **zero damage**, with a feedback message explaining why.
- **Vertical depth caps:**
  - **Surface guardians:** Protected volume extends only **10–20 blocks below the surface** (initial default: `15`, configurable) so underground mining is not arbitrarily blocked.
  - **Underground guardians:** Protected volume excludes the **top 5 layers of surface blocks**.
  - **What the surface is (author call, 2026-12-26):** the land as it really is, read from its blocks once, as the guardian is placed: no trees, the lowest within 8 blocks. Chosen over asking the world generator because it matches the ground, streams and land raised by structures too. What was built there before counts as land, and nothing built later does. [How it is read](../../../suite/instinct/docs/area.md#the-surface).
- **Guardian tree-felling:** A guardian may fell trees inside its own territory using standard breaking behaviour; felled trees do not auto-replant.
- **Permanent liberation on defeat:** Once the guardian is killed, the territory is unlocked permanently for all players.
- **Chunk persistence & leash:** Unloading chunks stores the guardian's **last standing position** (not merely its home origin). On chunk reload, it respawns at that last valid spot (falling back to home if obstructed) at **full health**. It never leaves its territory, and quickly de-aggros and regenerates whenever no player remains inside.
- **Never out, not even to pursue (author call, 2026-12-26):** a chase past the edge would feel better, but out there players can build and break, and would cheat the fight with it. The chase is given up for that reason, in the author's words "unfortunately that's the reason for that sacrifice". It is no oversight to mend: the edge stops the guardian, whoever it hunts.

### Told to the author with these, and not changed

Three defaults that the author was told of on 2026-12-17 and let stand. They did not ask for them, so they are no invariants:

- **A radius of about 48 blocks for the Leshy,** wider than the 30 it senses. Still only that: it was not among the defaults they said yes to on 2026-12-30.
- **A message on going in and out.** An author call since 2026-12-30, as default 3.
- **Never where players have built or spent much time.** The time is an author call since 2026-12-30, as default 1. For what is built nobody looks: who built there has mostly been near for longer than those 5 minutes.

## Defaults (Author Calls, 2026-12-30)

The author accepted these, and changed how the edge is shown (3). **All numbers are placeholders to be tuned in play.**

| # | Question | Default |
|---|---|---|
| 1 | When is a place chosen? | **Once, when its land is first explored.** Land explored before guardians exist never gets one. A place is refused if anyone has spent more than 5 minutes in any part of the area |
| 2 | How many? | **At most one in each square of 1,024 blocks**, only where its biome fits (a large forest, for the Leshy). None within 1,000 blocks of world spawn. Two areas never touch |
| 3 | How is the edge shown? | **A message on crossing, and a sparse field of short-lived particles on the sphere,** in the part of it within about 24 blocks of the player, thinning out with distance. In the author's words: "It should not be a film/barrier, but just a sparse field of ephemeral particles." Nothing from far away |
| 4 | What does a refused action feel like? | **A short sound, a spark and a few words**, for a refused block and for a hit from outside |
| 5 | What still works inside? | **Doors, gates, trapdoors, chests, barrels and graves.** Every other block that is used by clicking counts as a machine |
| 6 | What if a player dies there? | **Their grave appears and gives everything back**, while the guardian lives |
| 7 | What if its land is spoiled, and it can stand nowhere? | **The area opens until it can stand again.** An operator command frees an area for good, so no lock outlives its guardian |
| 8 | Do wards keep it away? | **No.** A [ward](wards.md) stops ordinary spawns only. Claim raids, when designed, can't take land inside a guardian's area |

**Two more, from Instinct's design:** it heals after 5 seconds with no player in its area, and is whole in 10. Pets don't count as players. A place is also refused if it has spots the guardian can't reach a player on, or pits a player can't climb out of.

## What the Lock Can and Can't Stop

Built as below, on Heddle's touch guards and the game's own events; server tests hold each line that says yes, but the one on stone from lava and water.

| Change | Stopped? | How |
|---|---|---|
| A player breaking or placing | Yes | Heddle asks its guards already |
| Explosions, from inside or outside | Yes | The same: blocks in the area are spared |
| Buckets and machines, by hand | Yes | The click is refused |
| Pistons | Yes | The game's event for them, by where each block comes from and lands: one outside can't push in |
| Lava or water making stone at the edge | Yes | Heddle asks already |
| **Water and lava flowing in** | **No** | The game has no event for it, and the author ruled out changing the server's own code for it (2026-12-11) |
| **Fire spreading in** | **No** | None found in the game's fire code |
| **Dispensers outside** | **No** | They are not asked |
| **Create drills and moving builds** | **No** | A drill breaks blocks with no player, so the game asks nobody |

**For the holes** (the author's yes, 2026-12-30): live with them, and undo nothing. The guardian treats a changed block as new land and finds another way. If players use one to cheat in play, that one gets its own fix.

## Notes for the Build

- **Home:** Instinct, which needs the area's shape for the guardian's routes. The lock, the messages and the creature all ask that one shape.
- **Time spent in a place** is kept by the game for each chunk (`getInhabitedTime`).
- **Graves:** the Gravestone Mod places a grave without asking, and crouching on it returns the items without a player's break. Breaking one by hand would be refused, so the guard lets `gravestone:gravestone` through.
- **The record of a guardian is the truth, not the creature,** so a crash can't leave two or none. The game has no way to keep a creature out of its chunk's file, so a copy found there is thrown away.
- **The Leshy's numbers** are in `minecraft/kubejs/data/faetouched/instinct/leshy.guardian.json`: at least 60 % of its ground within its walk, at most 50 blocks on which a player is out of its reach, 100 in holes too narrow for it, 50 in pits, and no village. Spots in trees are counted and refuse nothing, since it is to fell the trees of its land. **These are placeholders to tune after play, and not the author's calls:** they hear of them when they are asked whether a Leshy may appear by itself.
- **How rare that is:** 4 of 16 squares have a place for a Leshy, with 128 places thought of in each (`tries`, a placeholder too). That was counted in the whole pack on 2026-12-30, in the squares around where one world begins, so it is one in 4 give or take a good deal. 8 of the 16 have no forest large enough, so more tries change little there. The limit of 50 decides much of the rest: with 75, 4 instead of 2 of 40 places in an earlier run pass. It stays at 50, because a spot out of its reach is a fight without risk.

## Sources

- Defaults: [Instinct's design](../../archive/proposals/state-tree.md), section 7 and its notes on other games; Heddle's [touch guards](../../../suite/heddle/docs/actions-and-guards.md); Minecraft 1.21.1, Create 6.0.10 and Gravestone Mod 1.0.40 source.
- The invariants: a summary of what the author wrote and answered on 2026-12-17 (171 A, 172, 173 A and 180). Their own words are in [mobs.md](../../archive/pilot-v1-world/mobs.md), under "Guardians".
